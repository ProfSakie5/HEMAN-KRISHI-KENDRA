package com.example

import com.example.data.local.SeedCatalogProvider
import com.example.data.model.BusinessConfig
import com.example.data.model.InvoiceTaxPoint
import com.example.data.model.OrderStatus
import com.example.data.model.ProductCategory
import com.example.domain.gst.GstCalculator
import com.example.domain.validation.InputValidator
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class GstAndValidationUnitTest {

    @Test
    fun `seed catalog covers all 10 required agricultural categories with valid HSN codes`() {
        val catalog = SeedCatalogProvider.buildSampleCatalog()
        val presentCategories = catalog.map { it.categoryId }.toSet()
        for (cat in ProductCategory.entries) {
            assertTrue("Missing category: ${cat.displayName}", presentCategories.contains(cat.id))
        }
        assertEquals(10, ProductCategory.entries.size)
        assertTrue(catalog.all { GstCalculator.isValidHsn(it.hsnCode) })
        assertTrue(catalog.all { it.isDemoSample })
    }

    @Test
    fun `intra-state GST splits evenly into CGST and SGST with exact total`() {
        val summary = GstCalculator.calculateOrderSummary(
            lines = listOf(
                GstCalculator.TaxableLineInput(
                    productId = "p1",
                    productName = "Pruning Secateur",
                    sku = "SKU1",
                    hsnCode = "82015000",
                    unitLabel = "1 pc",
                    quantity = 2,
                    unitBasePriceExclTax = 380.0,
                    gstRatePercent = 12.0
                ),
                GstCalculator.TaxableLineInput(
                    productId = "p2",
                    productName = "Tomato Seeds",
                    sku = "SKU2",
                    hsnCode = "12099190",
                    unitLabel = "10 g",
                    quantity = 1,
                    unitBasePriceExclTax = 240.0,
                    gstRatePercent = 0.0
                )
            ),
            supplierStateCode = "27",
            recipientStateCode = "27",
            configuredShippingCharge = 50.0,
            freeShippingThreshold = 1500.0
        )

        assertTrue(summary.isIntraState)
        assertEquals(1000.0, summary.subtotalExclTax, 0.001)
        assertEquals(45.60, summary.totalCgst, 0.001)
        assertEquals(45.60, summary.totalSgst, 0.001)
        assertEquals(0.0, summary.totalIgst, 0.001)
        assertEquals(91.20, summary.totalTax, 0.001)
        assertEquals(50.0, summary.shippingCharge, 0.001)
        assertEquals(1141.20, summary.grandTotal, 0.001)
    }

    @Test
    fun `inter-state GST charges IGST and waives shipping above threshold`() {
        val summary = GstCalculator.calculateOrderSummary(
            lines = listOf(
                GstCalculator.TaxableLineInput(
                    productId = "p1",
                    productName = "Drip Filter",
                    sku = "SKU3",
                    hsnCode = "84212190",
                    unitLabel = "1 unit",
                    quantity = 2,
                    unitBasePriceExclTax = 1250.0,
                    gstRatePercent = 12.0
                )
            ),
            supplierStateCode = "27",
            recipientStateCode = "24",
            configuredShippingCharge = 120.0,
            freeShippingThreshold = 2000.0
        )

        assertFalse(summary.isIntraState)
        assertEquals(2500.0, summary.subtotalExclTax, 0.001)
        assertEquals(0.0, summary.totalCgst, 0.001)
        assertEquals(0.0, summary.totalSgst, 0.001)
        assertEquals(300.0, summary.totalIgst, 0.001)
        assertEquals(0.0, summary.shippingCharge, 0.001)
        assertEquals(2800.0, summary.grandTotal, 0.001)
    }

    @Test
    fun `invoice tax point policy enforces configured eligibility`() {
        assertFalse(
            GstCalculator.isEligibleForInvoiceAtStatus(
                OrderStatus.PLACED,
                InvoiceTaxPoint.ON_ORDER_CONFIRMATION,
                false
            )
        )
        assertTrue(
            GstCalculator.isEligibleForInvoiceAtStatus(
                OrderStatus.CONFIRMED,
                InvoiceTaxPoint.ON_ORDER_CONFIRMATION,
                false
            )
        )
        assertFalse(
            GstCalculator.isEligibleForInvoiceAtStatus(
                OrderStatus.OUT_FOR_DELIVERY,
                InvoiceTaxPoint.ON_DELIVERY_SUPPLY,
                false
            )
        )
        assertTrue(
            GstCalculator.isEligibleForInvoiceAtStatus(
                OrderStatus.DELIVERED,
                InvoiceTaxPoint.ON_DELIVERY_SUPPLY,
                false
            )
        )
        assertFalse(
            GstCalculator.isEligibleForInvoiceAtStatus(
                OrderStatus.DELIVERED,
                InvoiceTaxPoint.AUTHORIZED_MANUAL_ISSUE,
                false
            )
        )
        assertTrue(
            GstCalculator.isEligibleForInvoiceAtStatus(
                OrderStatus.PLACED,
                InvoiceTaxPoint.AUTHORIZED_MANUAL_ISSUE,
                true
            )
        )
    }

    @Test
    fun `input validators verify GSTIN state match, phone, and pincode`() {
        assertTrue(GstCalculator.isValidGstin("27ABCDE1234F1Z5"))
        assertFalse(GstCalculator.isValidGstin("INVALID123"))

        assertTrue(InputValidator.validateIndianPhone("9876543210").isValid)
        assertFalse(InputValidator.validateIndianPhone("1234567890").isValid)
        assertTrue(InputValidator.validatePincode("422001").isValid)
        assertFalse(InputValidator.validatePincode("001234").isValid)

        val mismatchConfig = BusinessConfig(
            legalBusinessName = "HEMAN KRISHI KENDRA",
            gstin = "24ABCDE1234F1Z5",
            businessStateCode = "27",
            businessStateName = "Maharashtra"
        )
        assertFalse(InputValidator.validateBusinessConfig(mismatchConfig).isValid)
    }

    @Test
    fun `indian currency words formatting is accurate`() {
        assertEquals(
            "Rupees One Thousand Two Hundred Fifty and Fifty Paise Only",
            GstCalculator.amountInIndianWords(1250.50)
        )
    }
}
