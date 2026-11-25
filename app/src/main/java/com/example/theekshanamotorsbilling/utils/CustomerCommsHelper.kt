package com.example.theekshanamotorsbilling.utils

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.telephony.SmsManager
import android.widget.Toast
import androidx.core.content.ContextCompat
import com.example.theekshanamotorsbilling.model.Bill
import com.example.theekshanamotorsbilling.model.GarageConstants
import java.net.URLEncoder
import java.util.Locale

object CustomerCommsHelper {

    // 1. 1-Tap Direct Phone Call to Customer
    fun callCustomer(context: Context, phoneNumber: String) {
        val cleanPhone = phoneNumber.trim()
        if (cleanPhone.isBlank()) {
            Toast.makeText(context, "Customer phone number is empty!", Toast.LENGTH_SHORT).show()
            return
        }
        val hasCallPermission = ContextCompat.checkSelfPermission(
            context, Manifest.permission.CALL_PHONE
        ) == PackageManager.PERMISSION_GRANTED

        val intent = if (hasCallPermission) {
            Intent(Intent.ACTION_CALL, Uri.parse("tel:$cleanPhone"))
        } else {
            Intent(Intent.ACTION_DIAL, Uri.parse("tel:$cleanPhone"))
        }
        context.startActivity(intent)
    }

    // 2. Automated Normal SMS when Job is Completed (English)
    fun sendAutoJobReadySms(
        context: Context,
        phoneNumber: String,
        bikeNumber: String,
        totalAmount: Double
    ) {
        val cleanPhone = phoneNumber.trim()
        if (cleanPhone.isBlank()) return

        val formattedBike = formatBikeNumberForPrint(bikeNumber)
        val message = "${GarageConstants.GARAGE_NAME}: Your bike ($formattedBike) repair/service is now completed and ready for pickup. " +
                "Total Bill: Rs. ${String.format(Locale.US, "%,.2f", totalAmount)}. " +
                "Contact: ${GarageConstants.GARAGE_PHONE}"

        sendDirectNormalSms(context, cleanPhone, message, "Job Completed SMS sent to customer!")
    }

    // 3. Normal SMS with Full Itemized Bill (when 'Normal SMS Bill' button is tapped)
    fun sendAutoBillSms(context: Context, bill: Bill) {
        val cleanPhone = bill.customerPhone.trim()
        if (cleanPhone.isBlank()) {
            Toast.makeText(context, "Customer phone number is empty!", Toast.LENGTH_SHORT).show()
            return
        }

        val isCounterSale = bill.bikeNumber == "COUNTER SALE" || bill.bikeNumber.isBlank()
        val vehicleLine = if (isCounterSale) {
            "Type: Counter Sale (Parts)"
        } else {
            "Bike: ${formatBikeNumberForPrint(bill.bikeNumber)} (${bill.bikeModel})"
        }

        val itemsLines = bill.items.joinToString("\n") { item ->
            val label = if (item.isPart) "${item.name} x${item.quantity}" else item.name
            "- $label: Rs.${String.format(Locale.US, "%,.2f", item.lineTotal)}"
        }

        val statusLine = if (bill.paymentStatus == "PAID") {
            "Status: PAID (${bill.paymentMethod})"
        } else {
            "Status: UNPAID"
        }

        val message = "${GarageConstants.GARAGE_NAME} - Bill ${bill.billNumber}\n" +
                "$vehicleLine\n" +
                "$itemsLines\n" +
                "Total: Rs. ${String.format(Locale.US, "%,.2f", bill.grandTotal)}\n" +
                "$statusLine\n" +
                "Thank you!"

        sendDirectNormalSms(context, cleanPhone, message, "Bill SMS sent via Normal SMS!")
    }

    private fun sendDirectNormalSms(
        context: Context,
        phoneNumber: String,
        message: String,
        successToast: String
    ) {
        val hasSmsPermission = ContextCompat.checkSelfPermission(
            context, Manifest.permission.SEND_SMS
        ) == PackageManager.PERMISSION_GRANTED

        if (hasSmsPermission) {
            try {
                val smsManager: SmsManager = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                    context.getSystemService(SmsManager::class.java)
                } else {
                    @Suppress("DEPRECATION")
                    SmsManager.getDefault()
                }
                val parts = smsManager.divideMessage(message)
                smsManager.sendMultipartTextMessage(phoneNumber, null, parts, null, null)
                Toast.makeText(context, successToast, Toast.LENGTH_SHORT).show()
            } catch (e: Exception) {
                openSmsAppFallback(context, phoneNumber, message)
            }
        } else {
            openSmsAppFallback(context, phoneNumber, message)
        }
    }

    private fun openSmsAppFallback(context: Context, phoneNumber: String, message: String) {
        val smsIntent = Intent(Intent.ACTION_SENDTO, Uri.parse("smsto:$phoneNumber")).apply {
            putExtra("sms_body", message)
        }
        context.startActivity(smsIntent)
    }

    // 4. WhatsApp Itemized Text Receipt
    fun sendBillViaWhatsApp(context: Context, bill: Bill) {
        val sb = StringBuilder()
        sb.append("*${GarageConstants.GARAGE_NAME}*\n")
        sb.append("${GarageConstants.GARAGE_ADDRESS}\n")
        sb.append("--------------------------------\n")
        sb.append("*Bill No:* ${bill.billNumber}\n")
        sb.append("*Bike No:* ${formatBikeNumberForPrint(bill.bikeNumber)} (${bill.bikeModel})\n")
        sb.append("--------------------------------\n")
        bill.items.forEach { item ->
            val label = if (item.isPart) "${item.name} x${item.quantity}" else item.name
            sb.append("• $label - Rs. ${String.format(Locale.US, "%,.2f", item.lineTotal)}\n")
        }
        sb.append("--------------------------------\n")
        sb.append("*TOTAL: Rs. ${String.format(Locale.US, "%,.2f", bill.grandTotal)}*\n")
        sb.append("Thank you! Ride Safe.")

        val formattedPhone = formatSriLankanWhatsAppNumber(bill.customerPhone)
        val encodedText = URLEncoder.encode(sb.toString(), "UTF-8")

        val url = if (formattedPhone.isNotBlank()) {
            "https://wa.me/$formattedPhone?text=$encodedText"
        } else {
            "https://wa.me/?text=$encodedText"
        }

        val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url))
        context.startActivity(intent)
    }

    private fun formatSriLankanWhatsAppNumber(rawPhone: String): String {
        val digits = rawPhone.filter { it.isDigit() }
        return when {
            digits.startsWith("94") && digits.length == 11 -> digits
            digits.startsWith("0") && digits.length == 10 -> "94" + digits.substring(1)
            digits.length == 9 -> "94$digits"
            else -> ""
        }
    }
}