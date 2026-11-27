package com.example.ui.orders

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.view.View
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import androidx.recyclerview.widget.LinearLayoutManager
import com.example.data.local.entity.OrderWithDetails
import com.example.data.model.BusinessConfig
import com.example.data.model.InvoiceTaxPoint
import com.example.data.model.OrderStatus
import com.example.data.model.PaymentMethod
import com.example.data.model.PaymentStatus
import com.example.databinding.ActivityOrderDetailBinding
import com.example.domain.invoice.GstInvoicePdfGenerator
import com.example.ui.adapters.OrderLineAdapter
import com.example.ui.adapters.StatusTimelineAdapter
import com.example.ui.common.BaseThemedActivity
import com.example.ui.common.Formatters
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.google.android.material.snackbar.Snackbar
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.launch
import java.io.File

class OrderDetailActivity : BaseThemedActivity() {

    private lateinit var binding: ActivityOrderDetailBinding
    private var orderId: Long = -1L
    private var latestOrder: OrderWithDetails? = null
    private var latestConfig: BusinessConfig = BusinessConfig()
    private var generatedPdfFile: File? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityOrderDetailBinding.inflate(layoutInflater)
        setContentView(binding.root)

        applyTopSystemBarInsets(binding.toolbar)
        applyBottomSystemBarInsets(binding.scrollOrderDetail)
        binding.toolbar.setNavigationOnClickListener { finish() }

        orderId = intent.getLongExtra(EXTRA_ORDER_ID, -1L)

        binding.rvOrderItems.layoutManager = LinearLayoutManager(this)
        binding.rvStatusHistory.layoutManager = LinearLayoutManager(this)

        binding.btnGenerateInvoice.setOnClickListener { handleInvoiceGeneration() }
        binding.btnViewInvoice.setOnClickListener { handleViewInvoice() }
        binding.btnPrintInvoice.setOnClickListener { handlePrintInvoice() }
        binding.btnShareInvoice.setOnClickListener { handleShareInvoice() }
        binding.btnAdvanceStatus.setOnClickListener { advanceOrderStatusLocally() }
        binding.btnConfirmCodPaid.setOnClickListener { confirmCodPaymentLocally() }
        binding.btnCancelOrder.setOnClickListener { confirmCancelOrder() }

        observeOrder()
    }

    private fun observeOrder() {
        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                combine(
                    appContainer.commerceRepository.observeOrderById(orderId),
                    appContainer.businessConfigRepository.businessConfigFlow
                ) { order, config -> order to config }.collect { (details, config) ->
                    latestConfig = config
                    if (details == null) return@collect
                    latestOrder = details
                    bindOrderDetails(details, config)
                }
            }
        }
    }

    private fun bindOrderDetails(details: OrderWithDetails, config: BusinessConfig) {
        val o = details.order
        val status = OrderStatus.fromName(o.orderStatus)
        val payStatus = PaymentStatus.entries.firstOrNull { it.name == o.paymentStatus }
            ?: PaymentStatus.PENDING_COD

        binding.tvOrderDetailNumber.text = o.orderNumber
        binding.tvOrderDetailDate.text = "Placed on ${Formatters.formatDateTime(o.createdAt)}"
        binding.chipOrderStatus.text = status.displayName
        binding.chipPaymentStatus.text = "COD: ${payStatus.displayName}"
        binding.tvDemoOrderNotice.visibility = if (o.isDemoOrder) View.VISIBLE else View.GONE

        binding.tvOrderCustomerDetails.text = buildString {
            appendLine("Customer: ${o.customerName}")
            appendLine("Mobile: ${o.contactNumber}")
            appendLine("Address: ${o.deliveryAddressFormatted}")
            appendLine("Place of Supply: ${o.deliveryStateName} (${o.deliveryStateCode})")
            if (o.buyerGstin.isNotBlank()) {
                append("Buyer GSTIN: ${o.buyerGstin}")
            } else {
                append("Buyer GSTIN: Not Provided (B2C)")
            }
        }

        binding.rvOrderItems.adapter = OrderLineAdapter(details.items, o.isIntraState)
        binding.rvStatusHistory.adapter = StatusTimelineAdapter(
            details.statusHistory.sortedByDescending { it.timestamp }
        )

        binding.tvOrderTotalsSummary.text = buildString {
            appendLine("Taxable Subtotal: ${Formatters.formatInr(o.subtotalExclTax)}")
            if (o.isIntraState) {
                appendLine("CGST: ${Formatters.formatInr(o.totalCgst)}")
                appendLine("SGST: ${Formatters.formatInr(o.totalSgst)}")
            } else {
                appendLine("IGST: ${Formatters.formatInr(o.totalIgst)}")
            }
            appendLine("Total GST: ${Formatters.formatInr(o.totalTax)}")
            appendLine(
                if (o.shippingCharge > 0.0) {
                    "Configured Shipping: ${Formatters.formatInr(o.shippingCharge)}"
                } else {
                    "Shipping Charges: ₹0.00 (Free / Not Configured)"
                }
            )
            appendLine("Grand Total: ${Formatters.formatInr(o.grandTotal)}")
            append("Payment Method: ${PaymentMethod.CASH_ON_DELIVERY.displayName} (${payStatus.displayName})")
        }

        // Invoice UI state
        if (!o.invoiceNumber.isNullOrBlank()) {
            binding.tvInvoiceStatusInfo.text = buildString {
                appendLine("Invoice No: ${o.invoiceNumber}")
                o.invoiceGeneratedAt?.let { appendLine("Issued: ${Formatters.formatDateTime(it)}") }
                o.invoiceTaxPointApplied?.let {
                    appendLine("Tax Point Policy: ${InvoiceTaxPoint.fromName(it).displayName}")
                }
                if (!config.isGstinConfigured) {
                    append("Notice: Store GSTIN is not configured — PDF will be watermarked as DRAFT / PROFORMA.")
                }
            }
            binding.btnGenerateInvoice.text = "Regenerate PDF File"
            binding.layoutInvoiceActions.visibility = View.VISIBLE
        } else {
            binding.tvInvoiceStatusInfo.text = buildString {
                appendLine("Configured Tax Point: ${config.invoiceTaxPoint.displayName}")
                append(config.invoiceTaxPoint.description)
                if (!config.isGstinConfigured) {
                    append("\nNote: Store GSTIN is currently unconfigured; generated PDFs will be marked DRAFT / PROFORMA.")
                }
            }
            binding.btnGenerateInvoice.text = "Generate GST PDF Invoice"
            binding.layoutInvoiceActions.visibility = View.GONE
        }

        // Local milestone controls state
        val isTerminal = status == OrderStatus.DELIVERED || status == OrderStatus.CANCELLED
        binding.btnAdvanceStatus.isEnabled = !isTerminal
        binding.btnCancelOrder.isEnabled = !isTerminal
        binding.btnConfirmCodPaid.isEnabled =
            status != OrderStatus.CANCELLED && payStatus != PaymentStatus.COLLECTED_CONFIRMED

        val nextStatus = nextStatusAfter(status)
        binding.btnAdvanceStatus.text = nextStatus?.let { "Mark ${it.displayName}" } ?: "Completed"
    }

    private fun nextStatusAfter(status: OrderStatus): OrderStatus? = when (status) {
        OrderStatus.PLACED -> OrderStatus.CONFIRMED
        OrderStatus.CONFIRMED -> OrderStatus.PACKED
        OrderStatus.PACKED -> OrderStatus.OUT_FOR_DELIVERY
        OrderStatus.OUT_FOR_DELIVERY -> OrderStatus.DELIVERED
        OrderStatus.DELIVERED, OrderStatus.CANCELLED -> null
    }

    private fun handleInvoiceGeneration() {
        val current = latestOrder ?: return
        if (latestConfig.invoiceTaxPoint == InvoiceTaxPoint.AUTHORIZED_MANUAL_ISSUE &&
            current.order.invoiceNumber.isNullOrBlank()
        ) {
            MaterialAlertDialogBuilder(this)
                .setTitle("Authorized GST Invoice Trigger")
                .setMessage("Store policy is set to Manual Authorized Issue. Confirm that the GST time-of-supply tax point has been verified before issuing this invoice.")
                .setNegativeButton("Cancel", null)
                .setPositiveButton("Confirm & Generate") { _, _ ->
                    executeInvoiceGeneration(authorizedManualTrigger = true)
                }
                .show()
        } else {
            executeInvoiceGeneration(authorizedManualTrigger = false)
        }
    }

    private fun executeInvoiceGeneration(authorizedManualTrigger: Boolean) {
        lifecycleScope.launch {
            val issueResult = appContainer.commerceRepository.issueGstInvoiceIfEligible(
                orderId = orderId,
                businessConfig = latestConfig,
                authorizedManualTrigger = authorizedManualTrigger
            )
            if (issueResult.isFailure) {
                Snackbar.make(
                    binding.root,
                    issueResult.exceptionOrNull()?.message ?: "Invoice cannot be generated yet.",
                    Snackbar.LENGTH_LONG
                ).show()
                return@launch
            }
            val updatedOrder = issueResult.getOrThrow()
            val pdfResult = GstInvoicePdfGenerator.generateInvoicePdf(
                context = this@OrderDetailActivity,
                orderWithDetails = updatedOrder,
                config = latestConfig
            )
            if (pdfResult.isSuccess) {
                generatedPdfFile = pdfResult.getOrThrow()
                binding.layoutInvoiceActions.visibility = View.VISIBLE
                Snackbar.make(
                    binding.root,
                    "Print-ready PDF generated: ${generatedPdfFile?.name}",
                    Snackbar.LENGTH_LONG
                ).show()
            } else {
                Snackbar.make(
                    binding.root,
                    "Failed to create PDF: ${pdfResult.exceptionOrNull()?.message}",
                    Snackbar.LENGTH_LONG
                ).show()
            }
        }
    }

    private fun ensurePdfReady(onReady: (File) -> Unit) {
        val existing = generatedPdfFile
        if (existing != null && existing.exists()) {
            onReady(existing)
            return
        }
        val order = latestOrder ?: return
        val pdfResult = GstInvoicePdfGenerator.generateInvoicePdf(this, order, latestConfig)
        if (pdfResult.isSuccess) {
            generatedPdfFile = pdfResult.getOrThrow()
            onReady(generatedPdfFile!!)
        } else {
            Snackbar.make(binding.root, "Unable to prepare invoice PDF.", Snackbar.LENGTH_SHORT).show()
        }
    }

    private fun handleViewInvoice() {
        ensurePdfReady { file ->
            try {
                val viewIntent = GstInvoicePdfGenerator.buildViewPdfIntent(this, file)
                startActivity(Intent.createChooser(viewIntent, "Open GST Invoice PDF"))
            } catch (_: android.content.ActivityNotFoundException) {
                Snackbar.make(
                    binding.root,
                    "No PDF viewer app found. Opening Share menu instead.",
                    Snackbar.LENGTH_SHORT
                ).show()
                handleShareInvoice()
            }
        }
    }

    private fun handlePrintInvoice() {
        ensurePdfReady { file ->
            GstInvoicePdfGenerator.printInvoiceFile(this, file, "HemanKrishi_${file.nameWithoutExtension}")
        }
    }

    private fun handleShareInvoice() {
        ensurePdfReady { file ->
            val shareIntent = GstInvoicePdfGenerator.buildSharePdfIntent(this, file)
            startActivity(Intent.createChooser(shareIntent, "Share GST Invoice PDF"))
        }
    }

    private fun advanceOrderStatusLocally() {
        val current = latestOrder ?: return
        val next = nextStatusAfter(OrderStatus.fromName(current.order.orderStatus)) ?: return
        lifecycleScope.launch {
            val res = appContainer.commerceRepository.updateOrderStatus(
                orderId = orderId,
                newStatus = next,
                note = "Store fulfillment milestone recorded locally: ${next.displayName}."
            )
            if (res.isFailure) {
                Snackbar.make(binding.root, res.exceptionOrNull()?.message ?: "Update failed", Snackbar.LENGTH_SHORT).show()
            }
        }
    }

    private fun confirmCodPaymentLocally() {
        lifecycleScope.launch {
            val res = appContainer.commerceRepository.confirmCodPaymentCollected(
                orderId = orderId,
                note = "Cash on Delivery amount collected and confirmed locally."
            )
            if (res.isSuccess) {
                Snackbar.make(binding.root, "COD payment marked as Collected & Confirmed.", Snackbar.LENGTH_SHORT).show()
            } else {
                Snackbar.make(binding.root, res.exceptionOrNull()?.message ?: "Update failed", Snackbar.LENGTH_SHORT).show()
            }
        }
    }

    private fun confirmCancelOrder() {
        MaterialAlertDialogBuilder(this)
            .setTitle("Cancel COD Order?")
            .setMessage("This will mark the order and its pending COD payment as Cancelled.")
            .setNegativeButton("Keep Order", null)
            .setPositiveButton("Cancel Order") { _, _ ->
                lifecycleScope.launch {
                    appContainer.commerceRepository.updateOrderStatus(
                        orderId = orderId,
                        newStatus = OrderStatus.CANCELLED,
                        note = "Order cancelled by user."
                    )
                }
            }
            .show()
    }

    companion object {
        private const val EXTRA_ORDER_ID = "extra_order_id"

        fun createIntent(context: Context, orderId: Long): Intent =
            Intent(context, OrderDetailActivity::class.java).putExtra(EXTRA_ORDER_ID, orderId)
    }
}
