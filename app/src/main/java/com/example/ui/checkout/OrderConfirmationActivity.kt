package com.example.ui.checkout

import android.content.Context
import android.content.Intent
import android.os.Bundle
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import com.example.MainActivity
import com.example.R
import com.example.data.model.OrderStatus
import com.example.data.model.PaymentMethod
import com.example.data.model.PaymentStatus
import com.example.databinding.ActivityOrderConfirmationBinding
import com.example.ui.common.BaseThemedActivity
import com.example.ui.common.Formatters
import com.example.ui.orders.OrderDetailActivity
import kotlinx.coroutines.launch

class OrderConfirmationActivity : BaseThemedActivity() {

    private lateinit var binding: ActivityOrderConfirmationBinding
    private var orderId: Long = -1L

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityOrderConfirmationBinding.inflate(layoutInflater)
        setContentView(binding.root)

        applyTopSystemBarInsets(binding.toolbar)
        applyBottomSystemBarInsets(binding.root)

        orderId = intent.getLongExtra(EXTRA_ORDER_ID, -1L)

        binding.btnViewOrderDetails.setOnClickListener {
            if (orderId > 0L) {
                startActivity(OrderDetailActivity.createIntent(this, orderId))
                finish()
            }
        }

        binding.btnContinueShopping.setOnClickListener {
            val intent = Intent(this, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
                putExtra(MainActivity.EXTRA_SELECT_TAB, R.id.nav_home)
            }
            startActivity(intent)
            finish()
        }

        observeOrder()
    }

    private fun observeOrder() {
        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                appContainer.commerceRepository.observeOrderById(orderId).collect { details ->
                    if (details == null) return@collect
                    val o = details.order
                    binding.tvConfirmOrderNumber.text = o.orderNumber
                    val status = OrderStatus.fromName(o.orderStatus).displayName
                    val payStatus = PaymentStatus.entries.firstOrNull { it.name == o.paymentStatus }?.displayName
                        ?: o.paymentStatus

                    binding.tvConfirmSummary.text = buildString {
                        appendLine("Date: ${Formatters.formatDateTime(o.createdAt)}")
                        appendLine("Customer: ${o.customerName} (${o.contactNumber})")
                        appendLine("Delivery Address: ${o.deliveryAddressFormatted}")
                        appendLine()
                        appendLine("Items: ${details.items.sumOf { it.quantity }} unit(s)")
                        appendLine("Subtotal (Excl. GST): ${Formatters.formatInr(o.subtotalExclTax)}")
                        appendLine("Total GST: ${Formatters.formatInr(o.totalTax)}")
                        if (o.shippingCharge > 0.0) {
                            appendLine("Shipping: ${Formatters.formatInr(o.shippingCharge)}")
                        }
                        appendLine("Grand Total: ${Formatters.formatInr(o.grandTotal)}")
                        appendLine()
                        appendLine("Payment Method: ${PaymentMethod.CASH_ON_DELIVERY.displayName}")
                        appendLine("Payment Status: $payStatus")
                        append("Order Status: $status")
                        if (o.isDemoOrder) {
                            append("\n\nNote: Recorded locally in Demo / Sample Catalog Mode.")
                        }
                    }
                }
            }
        }
    }

    companion object {
        private const val EXTRA_ORDER_ID = "extra_order_id"

        fun createIntent(context: Context, orderId: Long): Intent =
            Intent(context, OrderConfirmationActivity::class.java).putExtra(EXTRA_ORDER_ID, orderId)
    }
}
