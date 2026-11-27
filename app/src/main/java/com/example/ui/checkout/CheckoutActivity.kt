package com.example.ui.checkout

import android.app.Activity
import android.content.Intent
import android.os.Bundle
import androidx.activity.result.contract.ActivityResultContracts
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import com.example.data.local.entity.CartItemWithProduct
import com.example.data.local.entity.DeliveryAddressEntity
import com.example.data.model.BusinessConfig
import com.example.databinding.ActivityCheckoutBinding
import com.example.domain.gst.GstCalculator
import com.example.domain.validation.InputValidator
import com.example.ui.address.AddressBookActivity
import com.example.ui.common.BaseThemedActivity
import com.example.ui.common.Formatters
import com.google.android.material.snackbar.Snackbar
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.launch

class CheckoutActivity : BaseThemedActivity() {

    private lateinit var binding: ActivityCheckoutBinding

    private var selectedAddressId: Long? = null
    private var currentAddress: DeliveryAddressEntity? = null
    private var currentBusinessConfig: BusinessConfig = BusinessConfig()
    private var currentCartItems: List<CartItemWithProduct> = emptyList()
    private var prefilledCustomerFields = false
    private var isSubmitting = false

    private val addressPickerLauncher = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            val pickedId = result.data?.getLongExtra(AddressBookActivity.RESULT_ADDRESS_ID, -1L) ?: -1L
            if (pickedId > 0L) {
                selectedAddressId = pickedId
                refreshSelectedAddressFromLatest()
            }
        }
    }

    private var latestAddresses: List<DeliveryAddressEntity> = emptyList()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityCheckoutBinding.inflate(layoutInflater)
        setContentView(binding.root)

        applyTopSystemBarInsets(binding.toolbar)
        applyBottomSystemBarInsets(binding.bottomCheckoutBar)
        binding.toolbar.setNavigationOnClickListener { finish() }

        binding.btnSelectAddress.setOnClickListener {
            addressPickerLauncher.launch(AddressBookActivity.createSelectionIntent(this))
        }
        binding.cardSelectedAddress.setOnClickListener {
            addressPickerLauncher.launch(AddressBookActivity.createSelectionIntent(this))
        }

        binding.btnPlaceOrder.setOnClickListener {
            submitCodOrder()
        }

        observeCheckoutData()
    }

    private fun observeCheckoutData() {
        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                combine(
                    appContainer.commerceRepository.observeCartItems(),
                    appContainer.commerceRepository.observeAddresses(),
                    appContainer.commerceRepository.observeProfile(),
                    appContainer.businessConfigRepository.businessConfigFlow
                ) { cart, addresses, profile, config ->
                    Quad(cart, addresses, profile, config)
                }.collect { (cart, addresses, profile, config) ->
                    currentCartItems = cart
                    latestAddresses = addresses
                    currentBusinessConfig = config

                    if (!prefilledCustomerFields && profile != null) {
                        prefilledCustomerFields = true
                        binding.etCustomerName.setText(profile.fullName)
                        binding.etCustomerPhone.setText(profile.phoneNumber)
                        binding.etBuyerGstin.setText(profile.buyerGstin)
                    }

                    refreshSelectedAddressFromLatest()
                    renderSummary()
                }
            }
        }
    }

    private fun refreshSelectedAddressFromLatest() {
        val chosen = selectedAddressId?.let { id -> latestAddresses.firstOrNull { it.id == id } }
            ?: latestAddresses.firstOrNull { it.isDefault }
            ?: latestAddresses.firstOrNull()
        currentAddress = chosen
        selectedAddressId = chosen?.id

        if (chosen == null) {
            binding.tvSelectedAddressTitle.text = "No delivery address saved"
            binding.tvSelectedAddressBody.text =
                "Tap Manage / Select to add your farm, village, or home delivery address."
        } else {
            binding.tvSelectedAddressTitle.text = "${chosen.label.ifBlank { "Delivery Address" }} • ${chosen.recipientName}"
            binding.tvSelectedAddressBody.text = "${chosen.formattedAddress()}\nMobile: ${chosen.phoneNumber}"
        }
        renderSummary()
    }

    private fun renderSummary() {
        if (currentCartItems.isEmpty()) {
            binding.tvCheckoutItemsList.text = "Your cart is currently empty."
            binding.tvCheckoutTaxBreakdown.text = ""
            binding.tvCheckoutGrandTotal.text = "Grand Total: ₹0.00"
            binding.btnPlaceOrder.isEnabled = false
            return
        }

        val summary = GstCalculator.calculateOrderSummary(
            lines = currentCartItems.map {
                GstCalculator.TaxableLineInput(
                    productId = it.product.id,
                    productName = it.product.name,
                    sku = it.product.sku,
                    hsnCode = it.product.hsnCode,
                    unitLabel = it.product.unitLabel,
                    quantity = it.cartItem.quantity,
                    unitBasePriceExclTax = it.product.basePriceExclTax,
                    gstRatePercent = it.product.gstRatePercent
                )
            },
            supplierStateCode = currentBusinessConfig.businessStateCode,
            recipientStateCode = currentAddress?.stateCode ?: currentBusinessConfig.businessStateCode,
            configuredShippingCharge = currentBusinessConfig.shippingChargeInr,
            freeShippingThreshold = currentBusinessConfig.freeShippingThresholdInr
        )

        binding.tvCheckoutItemsList.text = summary.lines.joinToString("\n") { line ->
            "• ${line.productName} × ${line.quantity} (${line.unitLabel}) — ${Formatters.formatInr(line.lineTotalInclTax)} (GST ${line.gstRatePercent.toInt()}%)"
        }

        binding.tvCheckoutTaxBreakdown.text = buildString {
            appendLine("Taxable Subtotal: ${Formatters.formatInr(summary.subtotalExclTax)}")
            if (summary.isIntraState) {
                appendLine("CGST: ${Formatters.formatInr(summary.totalCgst)}")
                appendLine("SGST: ${Formatters.formatInr(summary.totalSgst)}")
            } else {
                appendLine("IGST (Inter-State): ${Formatters.formatInr(summary.totalIgst)}")
            }
            if (summary.shippingCharge > 0.0) {
                append("Shipping Charges: ${Formatters.formatInr(summary.shippingCharge)}")
            } else {
                append("Shipping Charges: ₹0.00 (Free / Not Configured)")
            }
        }

        binding.tvCheckoutGrandTotal.text = "Payable on Delivery (COD): ${Formatters.formatInr(summary.grandTotal)}"
        binding.btnPlaceOrder.isEnabled = !isSubmitting
    }

    private fun submitCodOrder() {
        if (isSubmitting) return

        val customerName = binding.etCustomerName.text?.toString().orEmpty()
        val contactPhone = binding.etCustomerPhone.text?.toString().orEmpty()
        val buyerGstin = binding.etBuyerGstin.text?.toString().orEmpty().trim().uppercase()

        val nameCheck = InputValidator.validateName(customerName, "Customer name")
        binding.tilCustomerName.error = nameCheck.errorMessage
        if (!nameCheck.isValid) return

        val phoneCheck = InputValidator.validateIndianPhone(contactPhone)
        binding.tilCustomerPhone.error = phoneCheck.errorMessage
        if (!phoneCheck.isValid) return

        val gstinCheck = InputValidator.validateOptionalGstin(buyerGstin)
        binding.tilBuyerGstin.error = gstinCheck.errorMessage
        if (!gstinCheck.isValid) return

        val address = currentAddress
        if (address == null) {
            Snackbar.make(binding.root, "Please add and select a delivery address first.", Snackbar.LENGTH_LONG)
                .setAction("Add") {
                    addressPickerLauncher.launch(AddressBookActivity.createSelectionIntent(this))
                }.show()
            return
        }

        isSubmitting = true
        binding.btnPlaceOrder.isEnabled = false

        lifecycleScope.launch {
            val result = appContainer.commerceRepository.placeCodOrder(
                customerName = customerName,
                contactNumber = contactPhone,
                address = address,
                buyerGstin = buyerGstin,
                businessConfig = currentBusinessConfig
            )
            isSubmitting = false
            binding.btnPlaceOrder.isEnabled = true

            if (result.isSuccess) {
                val orderId = result.getOrThrow()
                startActivity(OrderConfirmationActivity.createIntent(this@CheckoutActivity, orderId))
                finish()
            } else {
                Snackbar.make(
                    binding.root,
                    result.exceptionOrNull()?.message ?: "Could not place order.",
                    Snackbar.LENGTH_LONG
                ).show()
            }
        }
    }

    private data class Quad<A, B, C, D>(val first: A, val second: B, val third: C, val fourth: D)
}
