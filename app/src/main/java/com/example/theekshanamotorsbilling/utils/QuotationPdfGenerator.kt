package com.example.theekshanamotorsbilling.utils

import android.content.Context
import android.content.Intent
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.net.Uri
import android.widget.Toast
import androidx.core.content.FileProvider
import com.example.theekshanamotorsbilling.model.Bill
import com.example.theekshanamotorsbilling.model.GarageConstants
import com.example.theekshanamotorsbilling.model.Quotation
import java.io.File
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

object QuotationPdfGenerator {

    // 1. A4 Quotation PDF + WhatsApp Share
    fun generateAndShareQuotationPdf(
        context: Context,
        quotation: Quotation,
        shareToWhatsApp: Boolean = true
    ): File? {
        val pdfDocument = PdfDocument()
        val pageInfo = PdfDocument.PageInfo.Builder(595, 842, 1).create()
        val page = pdfDocument.startPage(pageInfo)
        val canvas: Canvas = page.canvas

        val titlePaint = Paint().apply {
            color = Color.BLACK
            textSize = 22f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val boldPaint = Paint().apply {
            color = Color.BLACK
            textSize = 12f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val normalPaint = Paint().apply {
            color = Color.DKGRAY
            textSize = 12f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.NORMAL)
        }
        val linePaint = Paint().apply {
            color = Color.LTGRAY
            strokeWidth = 1.5f
        }

        var y = 50f
        val leftMargin = 40f
        val rightMargin = 555f

        // SHOP HEADER
        canvas.drawText(GarageConstants.GARAGE_NAME, leftMargin, y, titlePaint)
        y += 20f
        canvas.drawText(GarageConstants.GARAGE_ADDRESS, leftMargin, y, normalPaint)
        y += 16f
        canvas.drawText("Tel: ${GarageConstants.GARAGE_PHONE}", leftMargin, y, boldPaint)

        // Document Type Badge
        val badgePaint = Paint().apply {
            color = Color.BLACK
            textSize = 18f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            textAlign = Paint.Align.RIGHT
        }
        canvas.drawText("QUOTATION / ESTIMATE", rightMargin, 50f, badgePaint)

        y += 18f
        canvas.drawLine(leftMargin, y, rightMargin, y, linePaint)
        y += 24f

        // Quotation & Bike Info
        val dateStr = SimpleDateFormat("dd MMM yyyy", Locale.getDefault()).format(Date(quotation.createdAt))
        canvas.drawText("Quotation No: ${quotation.quoteNumber}", leftMargin, y, boldPaint)
        canvas.drawText("Date: $dateStr", 380f, y, normalPaint)
        y += 18f
        canvas.drawText("Bike No: ${quotation.bikeNumber} (${quotation.bikeModel})", leftMargin, y, boldPaint)
        y += 22f

        // SEPARATE CUSTOMER DETAILS BOX
        canvas.drawLine(leftMargin, y, rightMargin, y, linePaint)
        y += 18f
        canvas.drawText("CUSTOMER DETAILS:", leftMargin, y, boldPaint)
        y += 16f
        if (quotation.customerName.isNotBlank()) {
            canvas.drawText("Customer Name: ${quotation.customerName}", leftMargin, y, normalPaint)
            y += 16f
        }
        if (quotation.customerPhone.isNotBlank()) {
            canvas.drawText("Customer Mobile: ${quotation.customerPhone}", leftMargin, y, normalPaint)
            y += 16f
        }
        y += 8f
        canvas.drawLine(leftMargin, y, rightMargin, y, linePaint)
        y += 24f

        // Table Header
        canvas.drawText("#", leftMargin, y, boldPaint)
        canvas.drawText("Item / Service Description", leftMargin + 30f, y, boldPaint)
        canvas.drawText("Qty", 360f, y, boldPaint)
        canvas.drawText("Unit (Rs.)", 410f, y, boldPaint)
        canvas.drawText("Total (Rs.)", 490f, y, boldPaint)
        y += 10f
        canvas.drawLine(leftMargin, y, rightMargin, y, linePaint)
        y += 20f

        // Line Items
        quotation.items.forEachIndexed { index, item ->
            val label = if (item.isPart) "${item.name} [${item.quality}]" else item.name
            val qtyStr = if (item.isPart) "${item.quantity}" else "-"
            canvas.drawText("${index + 1}", leftMargin, y, normalPaint)
            canvas.drawText(label.take(38), leftMargin + 30f, y, normalPaint)
            canvas.drawText(qtyStr, 360f, y, normalPaint)
            canvas.drawText(String.format(Locale.US, "%,.2f", item.unitPrice), 410f, y, normalPaint)
            canvas.drawText(String.format(Locale.US, "%,.2f", item.lineTotal), 490f, y, normalPaint)
            y += 22f
        }

        y += 10f
        canvas.drawLine(leftMargin, y, rightMargin, y, linePaint)
        y += 26f

        val totalPaint = Paint().apply {
            color = Color.BLACK
            textSize = 15f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        canvas.drawText("ESTIMATED GRAND TOTAL:", 280f, y, totalPaint)
        canvas.drawText("Rs. ${String.format(Locale.US, "%,.2f", quotation.grandTotal)}", 465f, y, totalPaint)

        y += 40f
        if (quotation.notes.isNotBlank()) {
            canvas.drawText("Notes: ${quotation.notes}", leftMargin, y, normalPaint)
            y += 20f
        }
        canvas.drawText("Thank you for choosing ${GarageConstants.GARAGE_NAME}!", leftMargin, y, boldPaint)

        pdfDocument.finishPage(page)

        val dir = File(context.cacheDir, "quotations").apply { mkdirs() }
        val file = File(dir, "${quotation.quoteNumber}_${quotation.bikeNumber.replace(" ", "_")}.pdf")

        return try {
            FileOutputStream(file).use { out -> pdfDocument.writeTo(out) }
            pdfDocument.close()
            if (shareToWhatsApp) {
                sharePdfToCustomerWhatsApp(
                    context = context,
                    pdfFile = file,
                    customerPhone = quotation.customerPhone,
                    caption = "Quotation ${quotation.quoteNumber} for Bike ${quotation.bikeNumber} - ${GarageConstants.GARAGE_NAME}"
                )
            }
            file
        } catch (e: Exception) {
            pdfDocument.close()
            Toast.makeText(context, "PDF Error: ${e.message}", Toast.LENGTH_SHORT).show()
            null
        }
    }

    // 2. A4 Invoice / Bill PDF + Direct WhatsApp Share
    fun generateAndShareBillPdf(context: Context, bill: Bill) {
        val isCounterSale = bill.bikeNumber == "COUNTER SALE" || bill.bikeNumber.isBlank()

        val pdfDocument = PdfDocument()
        val pageInfo = PdfDocument.PageInfo.Builder(595, 842, 1).create()
        val page = pdfDocument.startPage(pageInfo)
        val canvas: Canvas = page.canvas

        val titlePaint = Paint().apply {
            color = Color.BLACK
            textSize = 22f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val boldPaint = Paint().apply {
            color = Color.BLACK
            textSize = 12f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val normalPaint = Paint().apply {
            color = Color.DKGRAY
            textSize = 12f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.NORMAL)
        }
        val linePaint = Paint().apply {
            color = Color.LTGRAY
            strokeWidth = 1.5f
        }

        var y = 50f
        val leftMargin = 40f
        val rightMargin = 555f

        // SHOP HEADER
        canvas.drawText(GarageConstants.GARAGE_NAME, leftMargin, y, titlePaint)
        y += 20f
        canvas.drawText(GarageConstants.GARAGE_ADDRESS, leftMargin, y, normalPaint)
        y += 16f
        canvas.drawText("Tel: ${GarageConstants.GARAGE_PHONE}", leftMargin, y, boldPaint)

        val badgePaint = Paint().apply {
            color = Color.BLACK
            textSize = 18f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            textAlign = Paint.Align.RIGHT
        }
        val headerTitle = if (isCounterSale) "SPARE PARTS INVOICE" else "SERVICE INVOICE / BILL"
        canvas.drawText(headerTitle, rightMargin, 50f, badgePaint)

        y += 18f
        canvas.drawLine(leftMargin, y, rightMargin, y, linePaint)
        y += 24f

        // Bill & Payment Info
        val dateStr = SimpleDateFormat("dd MMM yyyy, hh:mm a", Locale.getDefault()).format(Date(bill.createdAt))
        canvas.drawText("Bill No: ${bill.billNumber}", leftMargin, y, boldPaint)
        canvas.drawText("Date: $dateStr", 350f, y, normalPaint)
        y += 18f

        val vehicleText = if (isCounterSale) {
            "Sale Type: COUNTER SALE (Spare Parts)"
        } else {
            "Bike No: ${bill.bikeNumber} (${bill.bikeModel})"
        }
        canvas.drawText(vehicleText, leftMargin, y, boldPaint)

        val payLabel = if (bill.paymentStatus == "PAID") "PAID (${bill.paymentMethod})" else "UNPAID (Pending)"
        canvas.drawText("Payment: $payLabel", 350f, y, boldPaint)
        y += 22f

        // SEPARATE CUSTOMER DETAILS
        if (bill.customerName.isNotBlank() || bill.customerPhone.isNotBlank()) {
            canvas.drawLine(leftMargin, y, rightMargin, y, linePaint)
            y += 18f
            canvas.drawText("CUSTOMER DETAILS:", leftMargin, y, boldPaint)
            y += 16f
            if (bill.customerName.isNotBlank()) {
                canvas.drawText("Customer Name: ${bill.customerName}", leftMargin, y, normalPaint)
                y += 16f
            }
            if (bill.customerPhone.isNotBlank()) {
                canvas.drawText("Customer Mobile: ${bill.customerPhone}", leftMargin, y, normalPaint)
                y += 16f
            }
            y += 8f
        }
        canvas.drawLine(leftMargin, y, rightMargin, y, linePaint)
        y += 24f

        // Table Header
        canvas.drawText("#", leftMargin, y, boldPaint)
        canvas.drawText("Item / Service Description", leftMargin + 30f, y, boldPaint)
        canvas.drawText("Qty", 360f, y, boldPaint)
        canvas.drawText("Unit (Rs.)", 410f, y, boldPaint)
        canvas.drawText("Total (Rs.)", 490f, y, boldPaint)
        y += 10f
        canvas.drawLine(leftMargin, y, rightMargin, y, linePaint)
        y += 20f

        // Line Items
        bill.items.forEachIndexed { index, item ->
            val label = if (item.isPart) "${item.name} [${item.quality}]" else item.name
            val qtyStr = if (item.isPart) "${item.quantity}" else "-"
            canvas.drawText("${index + 1}", leftMargin, y, normalPaint)
            canvas.drawText(label.take(38), leftMargin + 30f, y, normalPaint)
            canvas.drawText(qtyStr, 360f, y, normalPaint)
            canvas.drawText(String.format(Locale.US, "%,.2f", item.unitPrice), 410f, y, normalPaint)
            canvas.drawText(String.format(Locale.US, "%,.2f", item.lineTotal), 490f, y, normalPaint)
            y += 22f
        }

        y += 10f
        canvas.drawLine(leftMargin, y, rightMargin, y, linePaint)
        y += 26f

        val totalPaint = Paint().apply {
            color = Color.BLACK
            textSize = 15f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        canvas.drawText("GRAND TOTAL:", 340f, y, totalPaint)
        canvas.drawText("Rs. ${String.format(Locale.US, "%,.2f", bill.grandTotal)}", 465f, y, totalPaint)

        y += 40f
        canvas.drawText("Thank you for your business! Ride Safe.", leftMargin, y, boldPaint)

        pdfDocument.finishPage(page)

        val dir = File(context.cacheDir, "bills").apply { mkdirs() }
        val cleanBillNo = bill.billNumber.replace("#", "BILL_")
        val fileTag = if (isCounterSale) "COUNTER_SALE" else bill.bikeNumber.replace(" ", "_")
        val file = File(dir, "${cleanBillNo}_${fileTag}.pdf")

        val shareCaption = if (isCounterSale) {
            "Spare Parts Bill ${bill.billNumber} - ${GarageConstants.GARAGE_NAME}"
        } else {
            "Service Bill ${bill.billNumber} for Bike ${bill.bikeNumber} - ${GarageConstants.GARAGE_NAME}"
        }

        try {
            FileOutputStream(file).use { out -> pdfDocument.writeTo(out) }
            pdfDocument.close()
            sharePdfToCustomerWhatsApp(
                context = context,
                pdfFile = file,
                customerPhone = bill.customerPhone,
                caption = shareCaption
            )
        } catch (e: Exception) {
            pdfDocument.close()
            Toast.makeText(context, "Bill PDF Error: ${e.message}", Toast.LENGTH_SHORT).show()
        }
    }

    private fun sharePdfToCustomerWhatsApp(
        context: Context,
        pdfFile: File,
        customerPhone: String,
        caption: String
    ) {
        val uri: Uri = FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            pdfFile
        )

        val digits = customerPhone.filter { it.isDigit() }
        val waJid = when {
            digits.startsWith("94") && digits.length == 11 -> "$digits@s.whatsapp.net"
            digits.startsWith("0") && digits.length == 10 -> "94${digits.substring(1)}@s.whatsapp.net"
            digits.length == 9 -> "94$digits@s.whatsapp.net"
            else -> null
        }

        val shareIntent = Intent(Intent.ACTION_SEND).apply {
            type = "application/pdf"
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_TEXT, caption)
            if (waJid != null) {
                putExtra("jid", waJid)
            }
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            setPackage("com.whatsapp")
        }

        try {
            context.startActivity(shareIntent)
        } catch (e: Exception) {
            val fallback = Intent(Intent.ACTION_SEND).apply {
                type = "application/pdf"
                putExtra(Intent.EXTRA_STREAM, uri)
                putExtra(Intent.EXTRA_TEXT, caption)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            context.startActivity(Intent.createChooser(fallback, "Share PDF via"))
        }
    }
}