package com.example.domain.gst

import com.example.data.model.InvoiceTaxPoint
import com.example.data.model.OrderStatus
import java.math.BigDecimal
import java.math.RoundingMode

object GstCalculator {

    private val GSTIN_REGEX = Regex("^[0-9]{2}[A-Z]{5}[0-9]{4}[A-Z][1-9A-Z]Z[0-9A-Z]$")
    private val HSN_REGEX = Regex("^[0-9]{4}([0-9]{2})?([0-9]{2})?$")
    private val HUNDRED = BigDecimal("100")
    private val TWO = BigDecimal("2")

    data class TaxableLineInput(
        val productId: String,
        val productName: String,
        val sku: String,
        val hsnCode: String,
        val unitLabel: String,
        val quantity: Int,
        val unitBasePriceExclTax: Double,
        val gstRatePercent: Double
    )

    data class CalculatedLine(
        val productId: String,
        val productName: String,
        val sku: String,
        val hsnCode: String,
        val unitLabel: String,
        val quantity: Int,
        val unitBasePriceExclTax: Double,
        val gstRatePercent: Double,
        val taxableValue: Double,
        val cgstAmount: Double,
        val sgstAmount: Double,
        val igstAmount: Double,
        val totalTax: Double,
        val lineTotalInclTax: Double
    )

    data class OrderTaxSummary(
        val lines: List<CalculatedLine>,
        val isIntraState: Boolean,
        val subtotalExclTax: Double,
        val totalCgst: Double,
        val totalSgst: Double,
        val totalIgst: Double,
        val totalTax: Double,
        val shippingCharge: Double,
        val grandTotal: Double
    )

    fun isValidGstin(gstin: String): Boolean {
        val cleaned = gstin.trim().uppercase()
        return GSTIN_REGEX.matches(cleaned)
    }

    fun isValidHsn(hsn: String): Boolean = HSN_REGEX.matches(hsn.trim())

    fun isIntraStateSupply(supplierStateCode: String, recipientStateCode: String): Boolean {
        val sup = supplierStateCode.trim()
        val rec = recipientStateCode.trim()
        if (sup.isBlank() || rec.isBlank()) {
            // Default to intra-state estimation only when supplier state is not yet configured;
            // invoice generator clearly discloses unconfigured state/GSTIN.
            return true
        }
        return sup == rec
    }

    fun calculateUnitPriceInclTax(basePriceExclTax: Double, gstRatePercent: Double): Double {
        val base = BigDecimal.valueOf(basePriceExclTax.coerceAtLeast(0.0))
        val rate = BigDecimal.valueOf(gstRatePercent.coerceAtLeast(0.0))
        val tax = base.multiply(rate).divide(HUNDRED, 2, RoundingMode.HALF_UP)
        return base.add(tax).setScale(2, RoundingMode.HALF_UP).toDouble()
    }

    fun calculateOrderSummary(
        lines: List<TaxableLineInput>,
        supplierStateCode: String,
        recipientStateCode: String,
        configuredShippingCharge: Double,
        freeShippingThreshold: Double
    ): OrderTaxSummary {
        val intraState = isIntraStateSupply(supplierStateCode, recipientStateCode)

        var subtotalBd = BigDecimal.ZERO
        var totalCgstBd = BigDecimal.ZERO
        var totalSgstBd = BigDecimal.ZERO
        var totalIgstBd = BigDecimal.ZERO

        val calculatedLines = lines.map { input ->
            require(input.quantity > 0) { "Quantity must be positive for ${input.productName}" }
            require(input.unitBasePriceExclTax >= 0.0) { "Unit price cannot be negative for ${input.productName}" }
            require(input.gstRatePercent >= 0.0 && input.gstRatePercent <= 28.0) {
                "GST rate must be between 0% and 28% for ${input.productName}"
            }

            val unitPrice = BigDecimal.valueOf(input.unitBasePriceExclTax).setScale(2, RoundingMode.HALF_UP)
            val qty = BigDecimal.valueOf(input.quantity.toLong())
            val taxable = unitPrice.multiply(qty).setScale(2, RoundingMode.HALF_UP)
            val rate = BigDecimal.valueOf(input.gstRatePercent)

            val lineTax = taxable.multiply(rate).divide(HUNDRED, 2, RoundingMode.HALF_UP)
            val cgst: BigDecimal
            val sgst: BigDecimal
            val igst: BigDecimal

            if (lineTax.compareTo(BigDecimal.ZERO) == 0) {
                cgst = BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP)
                sgst = BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP)
                igst = BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP)
            } else if (intraState) {
                // Split evenly while preserving exact sum: cgst + sgst == lineTax
                cgst = lineTax.divide(TWO, 2, RoundingMode.HALF_UP)
                sgst = lineTax.subtract(cgst).setScale(2, RoundingMode.HALF_UP)
                igst = BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP)
            } else {
                cgst = BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP)
                sgst = BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP)
                igst = lineTax
            }

            val lineTotal = taxable.add(lineTax).setScale(2, RoundingMode.HALF_UP)

            subtotalBd = subtotalBd.add(taxable)
            totalCgstBd = totalCgstBd.add(cgst)
            totalSgstBd = totalSgstBd.add(sgst)
            totalIgstBd = totalIgstBd.add(igst)

            CalculatedLine(
                productId = input.productId,
                productName = input.productName,
                sku = input.sku,
                hsnCode = input.hsnCode,
                unitLabel = input.unitLabel,
                quantity = input.quantity,
                unitBasePriceExclTax = unitPrice.toDouble(),
                gstRatePercent = input.gstRatePercent,
                taxableValue = taxable.toDouble(),
                cgstAmount = cgst.toDouble(),
                sgstAmount = sgst.toDouble(),
                igstAmount = igst.toDouble(),
                totalTax = lineTax.toDouble(),
                lineTotalInclTax = lineTotal.toDouble()
            )
        }

        val totalTaxBd = totalCgstBd.add(totalSgstBd).add(totalIgstBd).setScale(2, RoundingMode.HALF_UP)
        val goodsTotal = subtotalBd.add(totalTaxBd)

        val safeShipping = configuredShippingCharge.coerceAtLeast(0.0)
        val shippingBd = if (safeShipping <= 0.0 || lines.isEmpty()) {
            BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP)
        } else if (freeShippingThreshold > 0.0 && goodsTotal >= BigDecimal.valueOf(freeShippingThreshold)) {
            BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP)
        } else {
            BigDecimal.valueOf(safeShipping).setScale(2, RoundingMode.HALF_UP)
        }

        val grandTotalBd = goodsTotal.add(shippingBd).setScale(2, RoundingMode.HALF_UP)

        return OrderTaxSummary(
            lines = calculatedLines,
            isIntraState = intraState,
            subtotalExclTax = subtotalBd.setScale(2, RoundingMode.HALF_UP).toDouble(),
            totalCgst = totalCgstBd.setScale(2, RoundingMode.HALF_UP).toDouble(),
            totalSgst = totalSgstBd.setScale(2, RoundingMode.HALF_UP).toDouble(),
            totalIgst = totalIgstBd.setScale(2, RoundingMode.HALF_UP).toDouble(),
            totalTax = totalTaxBd.toDouble(),
            shippingCharge = shippingBd.toDouble(),
            grandTotal = grandTotalBd.toDouble()
        )
    }

    /**
     * Checks whether a tax invoice may be issued at the order's current lifecycle stage
     * according to the business-configured tax point policy.
     */
    fun isEligibleForInvoiceAtStatus(
        orderStatus: OrderStatus,
        taxPoint: InvoiceTaxPoint,
        authorizedManualTrigger: Boolean
    ): Boolean {
        if (orderStatus == OrderStatus.CANCELLED) return false
        return when (taxPoint) {
            InvoiceTaxPoint.ON_ORDER_CONFIRMATION ->
                orderStatus.stepIndex >= OrderStatus.CONFIRMED.stepIndex
            InvoiceTaxPoint.ON_DELIVERY_SUPPLY ->
                orderStatus == OrderStatus.DELIVERED
            InvoiceTaxPoint.AUTHORIZED_MANUAL_ISSUE ->
                authorizedManualTrigger
        }
    }

    fun amountInIndianWords(amount: Double): String {
        val bd = BigDecimal.valueOf(amount.coerceAtLeast(0.0)).setScale(2, RoundingMode.HALF_UP)
        val rupees = bd.toLong()
        val paise = bd.remainder(BigDecimal.ONE).movePointRight(2).toInt()
        val rupeesWords = if (rupees == 0L) "Zero" else numberToIndianWords(rupees)
        return if (paise > 0) {
            "Rupees $rupeesWords and ${numberToIndianWords(paise.toLong())} Paise Only"
        } else {
            "Rupees $rupeesWords Only"
        }
    }

    private fun numberToIndianWords(n: Long): String {
        if (n == 0L) return "Zero"
        val units = arrayOf(
            "", "One", "Two", "Three", "Four", "Five", "Six", "Seven", "Eight", "Nine",
            "Ten", "Eleven", "Twelve", "Thirteen", "Fourteen", "Fifteen", "Sixteen",
            "Seventeen", "Eighteen", "Nineteen"
        )
        val tens = arrayOf("", "", "Twenty", "Thirty", "Forty", "Fifty", "Sixty", "Seventy", "Eighty", "Ninety")

        fun twoDigits(v: Int): String = when {
            v < 20 -> units[v]
            else -> listOf(tens[v / 10], units[v % 10]).filter { it.isNotBlank() }.joinToString(" ")
        }

        val parts = mutableListOf<String>()
        var rem = n
        val crores = (rem / 10_000_000L).toInt()
        if (crores > 0) {
            parts.add("${numberToIndianWords(crores.toLong())} Crore")
            rem %= 10_000_000L
        }
        val lakhs = (rem / 100_000L).toInt()
        if (lakhs > 0) {
            parts.add("${twoDigits(lakhs)} Lakh")
            rem %= 100_000L
        }
        val thousands = (rem / 1_000L).toInt()
        if (thousands > 0) {
            parts.add("${twoDigits(thousands)} Thousand")
            rem %= 1_000L
        }
        val hundreds = (rem / 100L).toInt()
        if (hundreds > 0) {
            parts.add("${units[hundreds]} Hundred")
            rem %= 100L
        }
        if (rem > 0) {
            parts.add(twoDigits(rem.toInt()))
        }
        return parts.joinToString(" ")
    }
}
