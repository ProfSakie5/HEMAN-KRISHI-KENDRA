package com.example

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.example.data.local.entity.OrderEntity
import com.example.data.local.entity.OrderItemEntity
import com.example.data.local.entity.OrderStatusHistoryEntity
import com.example.data.local.entity.OrderWithDetails
import com.example.data.model.BusinessConfig
import com.example.data.model.OrderStatus
import com.example.data.model.PaymentMethod
import com.example.data.model.PaymentStatus
import com.example.domain.invoice.GstInvoicePdfGenerator
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ExampleRobolectricTest {

    @Test
    fun `app name matches Heman Krishi Kendra`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val appName = context.getString(R.string.app_name)
        assertEquals("Heman Krishi Kendra", appName)
    }

    @Test
    fun `gst invoice pdf generator produces non-empty pdf file`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val sampleOrder = OrderWithDetails(
            order = OrderEntity(
                id = 1L,
                orderNumber = "HKK-20261127-0001",
                customerName = "Ramesh Patel",
                contactNumber = "9876543210",
                deliveryAddressFormatted = "Plot 14, Krishi Nagar, Nashik, Maharashtra (27) - 422001",
                deliveryStateName = "Maharashtra",
                deliveryStateCode = "27",
                buyerGstin = "",
                subtotalExclTax = 500.0,
                totalCgst = 12.5,
                totalSgst = 12.5,
                totalIgst = 0.0,
                totalTax = 25.0,
                shippingCharge = 0.0,
                grandTotal = 525.0,
                paymentMethod = PaymentMethod.CASH_ON_DELIVERY.name,
                paymentStatus = PaymentStatus.PENDING_COD.name,
                orderStatus = OrderStatus.CONFIRMED.name,
                isIntraState = true,
                invoiceNumber = "HKK-INV-2611-00001",
                invoiceGeneratedAt = System.currentTimeMillis(),
                invoiceTaxPointApplied = "ON_ORDER_CONFIRMATION",
                isDemoOrder = true
            ),
            items = listOf(
                OrderItemEntity(
                    id = 1L,
                    orderId = 1L,
                    productId = "fert_npk_19_19_19",
                    productName = "Water-Soluble NPK 19:19:19",
                    sku = "HKK-FN-301",
                    hsnCode = "31052000",
                    unitLabel = "1 kg Pouch",
                    quantity = 2,
                    unitBasePriceExclTax = 250.0,
                    gstRatePercent = 5.0,
                    taxableValue = 500.0,
                    cgstAmount = 12.5,
                    sgstAmount = 12.5,
                    igstAmount = 0.0,
                    lineTotalInclTax = 525.0
                )
            ),
            statusHistory = listOf(
                OrderStatusHistoryEntity(
                    id = 1L,
                    orderId = 1L,
                    status = OrderStatus.PLACED.name,
                    note = "Placed"
                )
            )
        )

        val result = GstInvoicePdfGenerator.generateInvoicePdf(
            context = context,
            orderWithDetails = sampleOrder,
            config = BusinessConfig()
        )
        assertTrue(result.isSuccess)
        val file = result.getOrThrow()
        assertTrue(file.exists() && file.length() > 0L)
    }
}
