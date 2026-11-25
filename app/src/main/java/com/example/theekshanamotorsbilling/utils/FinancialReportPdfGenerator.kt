package com.example.theekshanamotorsbilling.utils

import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import android.widget.Toast
import androidx.core.content.FileProvider
import com.example.theekshanamotorsbilling.model.Bill
import com.example.theekshanamotorsbilling.model.GarageConstants
import java.io.File
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.*

object FinancialReportPdfGenerator {

    fun downloadA4FinancialReport(
        context: Context,
        periodTitle: String,
        bills: List<Bill>
    ) {
        if (bills.isEmpty()) {
            Toast.makeText(context, "No bills to export for this period", Toast.LENGTH_SHORT).show()
            return
        }

        val pdfDocument = PdfDocument()
        val pageWidth = 595   // Standard A4 Width
        val pageHeight = 842  // Standard A4 Height
        val margin = 40f

        val titlePaint = Paint().apply {
            color = Color.BLACK
            textSize = 20f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val subPaint = Paint().apply {
            color = Color.DKGRAY
            textSize = 10f
        }
        val sectionPaint = Paint().apply {
            color = Color.rgb(29, 78, 216) // ActionBlue
            textSize = 12f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val boldPaint = Paint().apply {
            color = Color.BLACK
            textSize = 10f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val textPaint = Paint().apply {
            color = Color.BLACK
            textSize = 9.5f
        }
        val mutedPaint = Paint().apply {
            color = Color.DKGRAY
            textSize = 9f
        }
        val linePaint = Paint().apply {
            color = Color.LTGRAY
            strokeWidth = 1f
        }
        val headerBgPaint = Paint().apply {
            color = Color.rgb(241, 245, 249)
            style = Paint.Style.FILL
        }

        // Calculate Totals
        val sortedBills = bills.sortedBy { it.createdAt }
        val grandTotal = sortedBills.sumOf { it.grandTotal }
        val partsTotal = sortedBills.sumOf { bill ->
            bill.items.filter { it.isPart }.sumOf { it.lineTotal }
        }
        val laborTotal = sortedBills.sumOf { bill ->
            bill.items.filterNot { it.isPart }.sumOf { it.lineTotal }
        }
        val paidBills = sortedBills.filter { it.paymentStatus.equals("PAID", ignoreCase = true) }
        val unpaidBills = sortedBills.filterNot { it.paymentStatus.equals("PAID", ignoreCase = true) }

        val cashTotal = paidBills.filter { it.paymentMethod.equals("Cash", ignoreCase = true) }.sumOf { it.grandTotal }
        val cardBankTotal = paidBills.filterNot { it.paymentMethod.equals("Cash", ignoreCase = true) }.sumOf { it.grandTotal }
        val creditTotal = unpaidBills.sumOf { it.grandTotal }

        var pageNumber = 1
        var pageInfo = PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageNumber).create()
        var page = pdfDocument.startPage(pageInfo)
        var canvas = page.canvas
        var y = 45f

        // Header
        canvas.drawText(GarageConstants.GARAGE_NAME, margin, y, titlePaint)
        y += 16f
        canvas.drawText("${GarageConstants.GARAGE_ADDRESS}  |  Tel: ${GarageConstants.GARAGE_PHONE}", margin, y, subPaint)
        y += 22f
        canvas.drawLine(margin, y, pageWidth - margin, y, linePaint)
        y += 22f

        val generatedDate = SimpleDateFormat("dd MMM yyyy, hh:mm a", Locale.getDefault()).format(Date())
        canvas.drawText("FINANCIAL SUMMARY REPORT: $periodTitle", margin, y, sectionPaint)
        y += 14f
        canvas.drawText("Generated on: $generatedDate  •  Total Bills: ${sortedBills.size}", margin, y, mutedPaint)
        y += 18f

        // Summary Box
        canvas.drawRect(margin, y, pageWidth - margin, y + 108f, headerBgPaint)
        y += 18f
        canvas.drawText("REVENUE BREAKDOWN", margin + 12f, y, boldPaint)
        canvas.drawText("PAYMENT COLLECTION", 320f, y, boldPaint)
        y += 16f

        canvas.drawText("Spare Parts Sales:", margin + 12f, y, textPaint)
        canvas.drawText("Rs. ${String.format(Locale.US, "%,.2f", partsTotal)}", 185f, y, boldPaint)
        canvas.drawText("Cash Received:", 320f, y, textPaint)
        canvas.drawText("Rs. ${String.format(Locale.US, "%,.2f", cashTotal)}", 445f, y, boldPaint)
        y += 15f

        canvas.drawText("Service / Labor:", margin + 12f, y, textPaint)
        canvas.drawText("Rs. ${String.format(Locale.US, "%,.2f", laborTotal)}", 185f, y, boldPaint)
        canvas.drawText("Card / Bank:", 320f, y, textPaint)
        canvas.drawText("Rs. ${String.format(Locale.US, "%,.2f", cardBankTotal)}", 445f, y, boldPaint)
        y += 15f

        canvas.drawText("TOTAL REVENUE:", margin + 12f, y + 4f, sectionPaint)
        canvas.drawText("Rs. ${String.format(Locale.US, "%,.2f", grandTotal)}", 185f, y + 4f, sectionPaint)
        canvas.drawText("Unpaid (Credit):", 320f, y + 4f, textPaint)
        canvas.drawText("Rs. ${String.format(Locale.US, "%,.2f", creditTotal)}", 445f, y + 4f, boldPaint)

        y += 42f

        // Table Header helper
        fun drawTableHeader() {
            canvas.drawRect(margin, y, pageWidth - margin, y + 22f, headerBgPaint)
            val headerY = y + 15f
            canvas.drawText("Bill #", margin + 6f, headerY, boldPaint)
            canvas.drawText("Date", 95f, headerY, boldPaint)
            canvas.drawText("Bike / Model", 175f, headerY, boldPaint)
            canvas.drawText("Parts", 330f, headerY, boldPaint)
            canvas.drawText("Labor", 400f, headerY, boldPaint)
            canvas.drawText("Total (Rs.)", 465f, headerY, boldPaint)
            y += 28f
        }

        drawTableHeader()
        val rowDateFormat = SimpleDateFormat("dd/MM/yy", Locale.getDefault())

        for (bill in sortedBills) {
            if (y > pageHeight - 60f) {
                pdfDocument.finishPage(page)
                pageNumber++
                pageInfo = PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageNumber).create()
                page = pdfDocument.startPage(pageInfo)
                canvas = page.canvas
                y = 45f
                drawTableHeader()
            }

            val bParts = bill.items.filter { it.isPart }.sumOf { it.lineTotal }
            val bLabor = bill.items.filterNot { it.isPart }.sumOf { it.lineTotal }
            val statusTag = if (bill.paymentStatus.equals("PAID", true)) "" else " [CREDIT]"
            val bikeLabel = "${bill.bikeNumber} (${bill.bikeModel})".take(24)

            canvas.drawText(bill.billNumber, margin + 6f, y, boldPaint)
            canvas.drawText(rowDateFormat.format(Date(bill.createdAt)), 95f, y, textPaint)
            canvas.drawText(bikeLabel, 175f, y, textPaint)
            canvas.drawText(String.format(Locale.US, "%,.0f", bParts), 330f, y, textPaint)
            canvas.drawText(String.format(Locale.US, "%,.0f", bLabor), 400f, y, textPaint)
            canvas.drawText("${String.format(Locale.US, "%,.0f", bill.grandTotal)}$statusTag", 465f, y, boldPaint)

            y += 8f
            canvas.drawLine(margin, y, pageWidth - margin, y, linePaint)
            y += 14f
        }

        pdfDocument.finishPage(page)

        val safePeriod = periodTitle.replace(Regex("[^A-Za-z0-9]"), "_")
        val fileName = "Theekshana_Motors_${safePeriod}_${System.currentTimeMillis() % 10000}.pdf"

        try {
            var savedUri: Uri? = null
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                val values = ContentValues().apply {
                    put(MediaStore.MediaColumns.DISPLAY_NAME, fileName)
                    put(MediaStore.MediaColumns.MIME_TYPE, "application/pdf")
                    put(MediaStore.MediaColumns.RELATIVE_PATH, Environment.DIRECTORY_DOWNLOADS)
                }
                val uri = context.contentResolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values)
                if (uri != null) {
                    context.contentResolver.openOutputStream(uri)?.use { out ->
                        pdfDocument.writeTo(out)
                    }
                    savedUri = uri
                }
            } else {
                @Suppress("DEPRECATION")
                val downloadsDir = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS)
                if (!downloadsDir.exists()) downloadsDir.mkdirs()
                val outFile = File(downloadsDir, fileName)
                FileOutputStream(outFile).use { out ->
                    pdfDocument.writeTo(out)
                }
                savedUri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", outFile)
            }

            pdfDocument.close()
            Toast.makeText(context, "Downloaded to Downloads/$fileName", Toast.LENGTH_LONG).show()

            if (savedUri != null) {
                val viewIntent = Intent(Intent.ACTION_VIEW).apply {
                    setDataAndType(savedUri, "application/pdf")
                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                }
                try {
                    context.startActivity(Intent.createChooser(viewIntent, "Open Financial Report PDF"))
                } catch (_: Exception) { }
            }
        } catch (e: Exception) {
            pdfDocument.close()
            Toast.makeText(context, "Failed to save PDF: ${e.message}", Toast.LENGTH_SHORT).show()
        }
    }
}