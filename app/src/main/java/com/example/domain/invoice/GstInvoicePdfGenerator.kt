package com.example.domain.invoice

import android.content.Context
import android.content.Intent
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.os.Bundle
import android.os.CancellationSignal
import android.os.ParcelFileDescriptor
import android.print.PageRange
import android.print.PrintAttributes
import android.print.PrintDocumentAdapter
import android.print.PrintDocumentInfo
import android.print.PrintManager
import androidx.core.content.FileProvider
import com.example.data.local.entity.OrderWithDetails
import com.example.data.model.BusinessConfig
import com.example.data.model.InvoiceTaxPoint
import com.example.data.model.PaymentStatus
import com.example.domain.gst.GstCalculator
import com.example.ui.common.Formatters
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream

/**
 * Generates print-ready A4 (595 x 842 pt) GST Tax Invoice PDF documents using Android's native
 * [PdfDocument] API and writes to app-private filesDir/invoices/ (requires zero storage permissions).
 */
object GstInvoicePdfGenerator {

    private const val PAGE_WIDTH = 595
    private const val PAGE_HEIGHT = 842
    private const val MARGIN = 32f

    fun generateInvoicePdf(
        context: Context,
        orderWithDetails: OrderWithDetails,
        config: BusinessConfig
    ): Result<File> {
        return try {
            val order = orderWithDetails.order
            val items = orderWithDetails.items
            val invoicesDir = File(context.filesDir, "invoices").apply { mkdirs() }
            val safeFileName = (order.invoiceNumber ?: order.orderNumber)
                .replace(Regex("[^A-Za-z0-9_-]"), "_") + ".pdf"
            val outputFile = File(invoicesDir, safeFileName)

            val document = PdfDocument()
            val pageInfo = PdfDocument.PageInfo.Builder(PAGE_WIDTH, PAGE_HEIGHT, 1).create()
            val page = document.startPage(pageInfo)
            val canvas = page.canvas

            drawInvoicePage(canvas, orderWithDetails, config)

            document.finishPage(page)
            FileOutputStream(outputFile).use { fos ->
                document.writeTo(fos)
            }
            document.close()

            Result.success(outputFile)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    private fun drawInvoicePage(
        canvas: Canvas,
        orderWithDetails: OrderWithDetails,
        config: BusinessConfig
    ) {
        val order = orderWithDetails.order
        val items = orderWithDetails.items

        val brandGreen = Color.rgb(27, 94, 32)
        val darkText = Color.rgb(24, 29, 23)
        val mutedText = Color.rgb(90, 98, 88)
        val lightFill = Color.rgb(241, 246, 239)
        val warnFill = Color.rgb(254, 247, 224)
        val warnText = Color.rgb(141, 91, 0)
        val borderColor = Color.rgb(198, 206, 194)

        val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = brandGreen
            textSize = 18f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val headingPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = darkText
            textSize = 11f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val bodyPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = darkText
            textSize = 9.5f
        }
        val mutedPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = mutedText
            textSize = 8.5f
        }
        val rightBodyPaint = Paint(bodyPaint).apply { textAlign = Paint.Align.RIGHT }
        val rightBoldPaint = Paint(headingPaint).apply { textAlign = Paint.Align.RIGHT }
        val fillPaint = Paint().apply { style = Paint.Style.FILL; color = lightFill }
        val borderPaint = Paint().apply {
            style = Paint.Style.STROKE
            color = borderColor
            strokeWidth = 0.8f
        }

        var y = MARGIN

        // Top warning banner if GSTIN is unconfigured or order is a demo sample
        if (!config.isGstinConfigured || order.isDemoOrder) {
            val warnBg = Paint().apply { style = Paint.Style.FILL; color = warnFill }
            val warnLabel = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = warnText
                textSize = 8.5f
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            }
            canvas.drawRect(MARGIN, y, PAGE_WIDTH - MARGIN, y + 26f, warnBg)
            canvas.drawRect(MARGIN, y, PAGE_WIDTH - MARGIN, y + 26f, borderPaint)
            val bannerText = buildString {
                if (!config.isGstinConfigured) append("DRAFT / PROFORMA — Business GSTIN not configured. ")
                if (order.isDemoOrder) append("SAMPLE CATALOG ORDER — Verify official rates before tax filing.")
            }
            canvas.drawText(bannerText.take(96), MARGIN + 8f, y + 16f, warnLabel)
            y += 34f
        }

        // Document Header
        val docTitle = if (config.isGstinConfigured) "TAX INVOICE" else "PROFORMA / DRAFT GST INVOICE"
        canvas.drawText(config.legalBusinessName.take(45), MARGIN, y + 16f, titlePaint)
        val rightTitle = Paint(titlePaint).apply { textSize = 13f; textAlign = Paint.Align.RIGHT }
        canvas.drawText(docTitle, PAGE_WIDTH - MARGIN, y + 15f, rightTitle)
        y += 26f

        val supplierAddress = config.businessAddress.ifBlank {
            "[Configure Business Address in Store & GST Settings]"
        }
        val supplierGstin = config.gstin.ifBlank { "[GSTIN Not Configured]" }
        val supplierState = if (config.businessStateName.isNotBlank()) {
            "${config.businessStateName} (${config.businessStateCode})"
        } else {
            "[Business State Not Configured]"
        }

        canvas.drawText("Trade Name: ${config.tradeName}", MARGIN, y, bodyPaint)
        canvas.drawText("Invoice No: ${order.invoiceNumber ?: "DRAFT-${order.orderNumber}"}", PAGE_WIDTH - MARGIN, y, rightBoldPaint)
        y += 13f

        canvas.drawText("GSTIN: $supplierGstin", MARGIN, y, headingPaint)
        val invDate = Formatters.formatDateTime(order.invoiceGeneratedAt ?: order.createdAt)
        canvas.drawText("Invoice Date: $invDate", PAGE_WIDTH - MARGIN, y, rightBodyPaint)
        y += 13f

        canvas.drawText("Address: ${supplierAddress.take(62)}", MARGIN, y, mutedPaint)
        canvas.drawText("Order Ref: ${order.orderNumber}", PAGE_WIDTH - MARGIN, y, rightBodyPaint)
        y += 12f

        canvas.drawText("State / Code: $supplierState", MARGIN, y, mutedPaint)
        val taxPointLabel = order.invoiceTaxPointApplied?.let {
            InvoiceTaxPoint.fromName(it).displayName
        } ?: config.invoiceTaxPoint.displayName
        canvas.drawText("Tax Point: $taxPointLabel", PAGE_WIDTH - MARGIN, y, rightBodyPaint)
        y += 12f

        val contactLine = listOfNotNull(
            config.contactPhone.takeIf { it.isNotBlank() }?.let { "Ph: $it" },
            config.contactEmail.takeIf { it.isNotBlank() }?.let { "Email: $it" }
        ).joinToString(" | ").ifBlank { "Contact details not yet configured" }
        canvas.drawText(contactLine, MARGIN, y, mutedPaint)
        val payStatusLabel = PaymentStatus.entries.firstOrNull { it.name == order.paymentStatus }?.displayName
            ?: order.paymentStatus
        canvas.drawText("Payment: Cash on Delivery ($payStatusLabel)", PAGE_WIDTH - MARGIN, y, rightBodyPaint)
        y += 14f

        canvas.drawLine(MARGIN, y, PAGE_WIDTH - MARGIN, y, borderPaint)
        y += 12f

        // Customer / Place of Supply box
        canvas.drawRect(MARGIN, y, PAGE_WIDTH - MARGIN, y + 58f, fillPaint)
        canvas.drawRect(MARGIN, y, PAGE_WIDTH - MARGIN, y + 58f, borderPaint)
        canvas.drawText("BILL TO / SHIP TO (CONSIGNEE)", MARGIN + 8f, y + 14f, headingPaint)
        canvas.drawText("Name: ${order.customerName}  |  Mobile: ${order.contactNumber}", MARGIN + 8f, y + 28f, bodyPaint)
        canvas.drawText("Address: ${order.deliveryAddressFormatted.take(86)}", MARGIN + 8f, y + 41f, mutedPaint)
        val supplyType = if (order.isIntraState) "Intra-State Supply (CGST + SGST)" else "Inter-State Supply (IGST)"
        val buyerGstinText = order.buyerGstin.ifBlank { "Unregistered / B2C" }
        canvas.drawText(
            "Place of Supply: ${order.deliveryStateName} (${order.deliveryStateCode})  |  $supplyType  |  Buyer GSTIN: $buyerGstinText",
            MARGIN + 8f,
            y + 52f,
            mutedPaint
        )
        y += 70f

        // Itemized Table Header
        val colSr = MARGIN + 4f
        val colDesc = MARGIN + 26f
        val colHsn = MARGIN + 205f
        val colQty = MARGIN + 262f
        val colRate = MARGIN + 318f
        val colTaxable = MARGIN + 382f
        val colGstPct = MARGIN + 422f
        val colTaxAmt = MARGIN + 472f
        val colTotal = PAGE_WIDTH - MARGIN - 4f

        canvas.drawRect(MARGIN, y, PAGE_WIDTH - MARGIN, y + 22f, fillPaint)
        canvas.drawRect(MARGIN, y, PAGE_WIDTH - MARGIN, y + 22f, borderPaint)
        val thPaint = Paint(headingPaint).apply { textSize = 8.5f }
        val thRight = Paint(thPaint).apply { textAlign = Paint.Align.RIGHT }
        canvas.drawText("#", colSr, y + 14f, thPaint)
        canvas.drawText("Item Description", colDesc, y + 14f, thPaint)
        canvas.drawText("HSN", colHsn, y + 14f, thPaint)
        canvas.drawText("Qty", colQty, y + 14f, thRight)
        canvas.drawText("Rate", colRate, y + 14f, thRight)
        canvas.drawText("Taxable", colTaxable, y + 14f, thRight)
        canvas.drawText("GST%", colGstPct, y + 14f, thRight)
        canvas.drawText("Tax", colTaxAmt, y + 14f, thRight)
        canvas.drawText("Total", colTotal, y + 14f, thRight)
        y += 22f

        val rowPaint = Paint(bodyPaint).apply { textSize = 8.5f }
        val rowRight = Paint(rowPaint).apply { textAlign = Paint.Align.RIGHT }

        items.forEachIndexed { index, item ->
            val rowHeight = 24f
            if (y + rowHeight > PAGE_HEIGHT - 190f) return@forEachIndexed
            canvas.drawRect(MARGIN, y, PAGE_WIDTH - MARGIN, y + rowHeight, borderPaint)

            val itemTax = item.cgstAmount + item.sgstAmount + item.igstAmount
            canvas.drawText("${index + 1}", colSr, y + 14f, rowPaint)
            canvas.drawText(item.productName.take(30), colDesc, y + 11f, rowPaint)
            canvas.drawText("${item.unitLabel} • ${item.sku}", colDesc, y + 20f, mutedPaint)
            canvas.drawText(item.hsnCode, colHsn, y + 14f, rowPaint)
            canvas.drawText("${item.quantity}", colQty, y + 14f, rowRight)
            canvas.drawText(Formatters.formatPlainAmount(item.unitBasePriceExclTax), colRate, y + 14f, rowRight)
            canvas.drawText(Formatters.formatPlainAmount(item.taxableValue), colTaxable, y + 14f, rowRight)
            canvas.drawText("${item.gstRatePercent.toInt()}%", colGstPct, y + 14f, rowRight)
            canvas.drawText(Formatters.formatPlainAmount(itemTax), colTaxAmt, y + 14f, rowRight)
            canvas.drawText(Formatters.formatPlainAmount(item.lineTotalInclTax), colTotal, y + 14f, rowRight)
            y += rowHeight
        }

        y += 14f

        // Totals & GST Tax Summary Section
        val summaryLeft = PAGE_WIDTH - MARGIN - 220f
        fun drawSummaryRow(label: String, value: String, bold: Boolean = false) {
            val lPaint = if (bold) headingPaint else bodyPaint
            val rPaint = if (bold) rightBoldPaint else rightBodyPaint
            canvas.drawText(label, summaryLeft, y, lPaint)
            canvas.drawText(value, PAGE_WIDTH - MARGIN, y, rPaint)
            y += 15f
        }

        drawSummaryRow("Taxable Subtotal:", Formatters.formatInr(order.subtotalExclTax))
        if (order.isIntraState) {
            drawSummaryRow("Total CGST:", Formatters.formatInr(order.totalCgst))
            drawSummaryRow("Total SGST:", Formatters.formatInr(order.totalSgst))
        } else {
            drawSummaryRow("Total IGST:", Formatters.formatInr(order.totalIgst))
        }
        if (order.shippingCharge > 0.0) {
            drawSummaryRow("Configured Shipping:", Formatters.formatInr(order.shippingCharge))
        } else {
            drawSummaryRow("Shipping Charges:", "₹0.00 (Free / Not Configured)")
        }
        canvas.drawLine(summaryLeft, y - 8f, PAGE_WIDTH - MARGIN, y - 8f, borderPaint)
        drawSummaryRow("GRAND TOTAL (COD):", Formatters.formatInr(order.grandTotal), bold = true)

        y += 8f
        canvas.drawText("Amount in Words:", MARGIN, y, headingPaint)
        y += 13f
        canvas.drawText(GstCalculator.amountInIndianWords(order.grandTotal), MARGIN, y, bodyPaint)

        // Declaration & Authorized Signatory Footer
        val footerY = PAGE_HEIGHT - 86f
        canvas.drawLine(MARGIN, footerY, PAGE_WIDTH - MARGIN, footerY, borderPaint)
        canvas.drawText(
            "Declaration: We declare that this invoice shows the actual price of the goods described and that all particulars are true and correct.",
            MARGIN,
            footerY + 14f,
            mutedPaint
        )
        canvas.drawText(
            "Payment Terms: Cash on Delivery (COD) only. Subject to local jurisdiction.",
            MARGIN,
            footerY + 26f,
            mutedPaint
        )
        canvas.drawText("For ${config.legalBusinessName.take(36)}", PAGE_WIDTH - MARGIN, footerY + 24f, rightBoldPaint)
        canvas.drawText("Authorized Signatory", PAGE_WIDTH - MARGIN, footerY + 52f, rightBodyPaint)
    }

    fun printInvoiceFile(context: Context, pdfFile: File, jobName: String) {
        val printManager = context.getSystemService(Context.PRINT_SERVICE) as? PrintManager ?: return
        val adapter = object : PrintDocumentAdapter() {
            override fun onLayout(
                oldAttributes: PrintAttributes?,
                newAttributes: PrintAttributes?,
                cancellationSignal: CancellationSignal?,
                callback: LayoutResultCallback?,
                extras: Bundle?
            ) {
                if (cancellationSignal?.isCanceled == true) {
                    callback?.onLayoutCancelled()
                    return
                }
                val info = PrintDocumentInfo.Builder(pdfFile.name)
                    .setContentType(PrintDocumentInfo.CONTENT_TYPE_DOCUMENT)
                    .setPageCount(1)
                    .build()
                callback?.onLayoutFinished(info, true)
            }

            override fun onWrite(
                pages: Array<out PageRange>?,
                destination: ParcelFileDescriptor?,
                cancellationSignal: CancellationSignal?,
                callback: WriteResultCallback?
            ) {
                try {
                    FileInputStream(pdfFile).use { input ->
                        FileOutputStream(destination?.fileDescriptor).use { output ->
                            input.copyTo(output)
                        }
                    }
                    callback?.onWriteFinished(arrayOf(PageRange.ALL_PAGES))
                } catch (e: Exception) {
                    callback?.onWriteFailed(e.message)
                }
            }
        }
        printManager.print(jobName, adapter, PrintAttributes.Builder().setMediaSize(PrintAttributes.MediaSize.ISO_A4).build())
    }

    fun buildViewPdfIntent(context: Context, pdfFile: File): Intent {
        val uri = FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            pdfFile
        )
        return Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(uri, "application/pdf")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
    }

    fun buildSharePdfIntent(context: Context, pdfFile: File): Intent {
        val uri = FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            pdfFile
        )
        return Intent(Intent.ACTION_SEND).apply {
            type = "application/pdf"
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_SUBJECT, "GST Invoice - ${pdfFile.nameWithoutExtension}")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
    }
}
