package com.example.theekshanamotorsbilling.utils

import android.annotation.SuppressLint
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothManager
import android.content.Context
import com.example.theekshanamotorsbilling.model.Bill
import com.example.theekshanamotorsbilling.model.GarageConstants
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import java.io.OutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID

fun normalizePlate(raw: String): String =
    raw.uppercase(Locale.getDefault()).replace(Regex("[^A-Z0-9]"), "")

fun matchesBikeNumberSearch(bikeNumber: String, query: String): Boolean {
    if (query.isBlank()) return true
    val cleanQuery = normalizePlate(query)
    val cleanBike = normalizePlate(bikeNumber)
    return if (cleanQuery.isNotEmpty()) {
        cleanBike.contains(cleanQuery) || bikeNumber.contains(query.trim(), ignoreCase = true)
    } else {
        bikeNumber.contains(query.trim(), ignoreCase = true)
    }
}

fun formatBikeNumberForPrint(raw: String): String {
    val upper = raw.trim().uppercase(Locale.getDefault())
    if (upper.isBlank() || upper == "COUNTER SALE") return upper

    val clean = normalizePlate(upper)
    if (clean.isBlank() || clean == "COUNTERSALE") return upper

    // Split into [prefix] - [last 4 digits] when longer than 4 chars:
    // "BCX5566" -> "BCX - 5566"
    // "BBB6666" -> "BBB - 6666"
    // "845784"  -> "84 - 5784"
    // "876755"  -> "87 - 6755"
    // "1247766" -> "124 - 7766"
    return if (clean.length > 4) {
        val prefix = clean.dropLast(4)
        val suffix = clean.takeLast(4)
        "$prefix - $suffix"
    } else {
        clean
    }
}

object ThermalPrinterManager {

    // Standard Serial Port Profile (SPP) UUID used by Bluetooth thermal printers
    private val SPP_UUID: UUID = UUID.fromString("00001101-0000-1000-8000-00805F9B34FB")

    // ESC/POS Printer Commands
    private val CMD_INIT = byteArrayOf(0x1B, 0x40)
    private val CMD_ALIGN_LEFT = byteArrayOf(0x1B, 0x61, 0x00)
    private val CMD_ALIGN_CENTER = byteArrayOf(0x1B, 0x61, 0x01)
    private val CMD_BOLD_ON = byteArrayOf(0x1B, 0x45, 0x01)
    private val CMD_BOLD_OFF = byteArrayOf(0x1B, 0x45, 0x00)
    private val CMD_TEXT_NORMAL = byteArrayOf(0x1D, 0x21, 0x00)
    private val CMD_TEXT_LARGE = byteArrayOf(0x1D, 0x21, 0x11) // Double width & double height
    private val CMD_FEED_LINES = byteArrayOf(0x1B, 0x64, 0x04)
    private val CMD_TEAR_FEED = byteArrayOf(0x1B, 0x64, 0x06) // Extra feed before tearing customer copy
    private val CMD_PAPER_CUT = byteArrayOf(0x1D, 0x56, 0x41, 0x10) // Auto-cut for 80mm printers that support cutter

    // Pause duration after Customer Copy so you can tear it off automatically (5 seconds)
    private const val TEAR_DELAY_MS = 5000L

    // 80mm paper fits 48 normal characters (or 24 large double-width characters) per line
    private const val PAPER_CHARS_80MM = 48

    @SuppressLint("MissingPermission")
    suspend fun printBillDualCopy(
        context: Context,
        bill: Bill,
        includeOfficeCopy: Boolean = false
    ): Result<String> = withContext(Dispatchers.IO) {
        try {
            val bluetoothManager = context.getSystemService(Context.BLUETOOTH_SERVICE) as? BluetoothManager
            val adapter: BluetoothAdapter? = bluetoothManager?.adapter

            if (adapter == null || !adapter.isEnabled) {
                return@withContext Result.failure(Exception("Bluetooth is OFF. Please turn on Bluetooth."))
            }

            // Find paired thermal printer (XPrinter, Saguan, Rongta, POS, PA802A, etc.)
            val pairedDevices: Set<BluetoothDevice> = adapter.bondedDevices ?: emptySet()
            val printerDevice = pairedDevices.firstOrNull { device ->
                val name = device.name?.lowercase() ?: ""
                name.contains("printer") ||
                        name.contains("xprinter") ||
                        name.contains("xp-") ||
                        name.contains("802a") ||
                        name.contains("p802") ||
                        name.contains("theekshana") ||
                        name.contains("saguan") ||
                        name.contains("sg-") ||
                        name.contains("pos") ||
                        name.contains("mpt") ||
                        name.contains("rpp") ||
                        name.contains("mtp") ||
                        name.contains("gp-")
            } ?: return@withContext Result.failure(
                Exception("Thermal printer not connected. Pair your 80mm printer in Bluetooth settings first.")
            )

            val socket = printerDevice.createRfcommSocketToServiceRecord(SPP_UUID)
            adapter.cancelDiscovery()
            socket.connect()

            val out: OutputStream = socket.outputStream

            // 1. Print Customer Copy & feed paper so it can be torn easily
            writeSingleReceipt(out, bill, copyLabel = "CUSTOMER COPY")
            out.write(CMD_TEAR_FEED)
            out.write(CMD_PAPER_CUT)
            out.flush()

            // 2. Automatically wait a few seconds so you can tear Customer Copy without pressing any button
            if (includeOfficeCopy) {
                delay(TEAR_DELAY_MS)

                // 3. Automatically Print Garage / Office Copy
                writeSingleReceipt(out, bill, copyLabel = "GARAGE / OFFICE COPY")
                out.write(CMD_TEAR_FEED)
                out.write(CMD_PAPER_CUT)
                out.flush()
            }

            delay(500L)
            socket.close()

            val msg = if (includeOfficeCopy) "Printed Customer + Office Copies!" else "Printed Customer Copy!"
            Result.success(msg)
        } catch (e: Exception) {
            Result.failure(Exception("Printer error: ${e.message}"))
        }
    }

    private fun writeSingleReceipt(out: OutputStream, bill: Bill, copyLabel: String) {
        val isCounterSale = bill.bikeNumber == "COUNTER SALE" || bill.bikeNumber.isBlank()
        val dateStr = SimpleDateFormat("dd/MM/yyyy hh:mm a", Locale.getDefault()).format(Date(bill.createdAt))
        val line = "-".repeat(PAPER_CHARS_80MM) + "\n"
        val doubleLine = "=".repeat(PAPER_CHARS_80MM) + "\n"

        out.write(CMD_INIT)

        // Copy Label Banner
        out.write(CMD_ALIGN_CENTER)
        out.write(CMD_BOLD_ON)
        out.write("*** $copyLabel ***\n".toByteArray())
        out.write(CMD_BOLD_OFF)

        // Garage Header
        out.write(CMD_TEXT_LARGE)
        out.write(CMD_BOLD_ON)
        out.write("${GarageConstants.GARAGE_NAME}\n".toByteArray())
        out.write(CMD_TEXT_NORMAL)
        out.write(CMD_BOLD_OFF)
        out.write("${GarageConstants.GARAGE_ADDRESS}\n".toByteArray())
        out.write("Tel: ${GarageConstants.GARAGE_PHONE}\n".toByteArray())
        out.write(doubleLine.toByteArray())

        // Bill & Vehicle / Counter Sale Details
        out.write(CMD_ALIGN_LEFT)
        out.write("Bill No : ${bill.billNumber}\n".toByteArray())
        out.write("Date    : $dateStr\n".toByteArray())
        if (isCounterSale) {
            out.write(CMD_BOLD_ON)
            out.write("Type    : COUNTER SALE (Spare Parts)\n".toByteArray())
            out.write(CMD_BOLD_OFF)
        } else {
            val formattedBikeNo = formatBikeNumberForPrint(bill.bikeNumber)
            out.write(CMD_BOLD_ON)
            out.write("Bike No : $formattedBikeNo\n".toByteArray())
            out.write(CMD_BOLD_OFF)
            out.write("Model   : ${bill.bikeModel}\n".toByteArray())
        }

        if (bill.customerName.isNotBlank()) {
            out.write("Customer: ${bill.customerName}\n".toByteArray())
        }
        if (bill.customerPhone.isNotBlank()) {
            out.write("Mobile  : ${bill.customerPhone}\n".toByteArray())
        }
        out.write(line.toByteArray())

        // Line Items Header (48-char width layout for 80mm paper)
        out.write(CMD_BOLD_ON)
        out.write(formatTwoColumnLine("ITEM / DESCRIPTION", "AMOUNT (Rs.)", PAPER_CHARS_80MM).toByteArray())
        out.write(CMD_BOLD_OFF)
        out.write(line.toByteArray())

        bill.items.forEach { item ->
            val label = if (item.isPart) "${item.name} x${item.quantity}" else item.name
            val priceStr = String.format(Locale.US, "%,.2f", item.lineTotal)
            out.write(formatTwoColumnLine(label, priceStr, PAPER_CHARS_80MM).toByteArray())
        }

        out.write(line.toByteArray())

        // Grand Total (24 large characters = 48 normal width)
        out.write(CMD_BOLD_ON)
        out.write(CMD_TEXT_LARGE)
        val totalStr = "Rs.${String.format(Locale.US, "%,.2f", bill.grandTotal)}"
        out.write(formatTwoColumnLine("TOTAL:", totalStr, maxChars = 24).toByteArray())
        out.write(CMD_TEXT_NORMAL)
        out.write(CMD_BOLD_OFF)

        out.write(line.toByteArray())

        // Payment Status (Clean Black Text)
        out.write(CMD_ALIGN_CENTER)
        out.write(CMD_BOLD_ON)
        if (bill.paymentStatus == "PAID") {
            out.write("STATUS: PAID (${bill.paymentMethod})\n".toByteArray())
        } else {
            out.write("*** UNPAID BILL ***\n".toByteArray())
        }
        out.write(CMD_BOLD_OFF)

        // Footer
        out.write("\nThank you for your business!\n".toByteArray())
        out.write("Ride Safe - ${GarageConstants.GARAGE_NAME}\n".toByteArray())
        out.write(CMD_FEED_LINES)
    }

    private fun formatTwoColumnLine(left: String, right: String, maxChars: Int = PAPER_CHARS_80MM): String {
        val cleanLeft = if (left.length > maxChars - right.length - 1) {
            left.take(maxChars - right.length - 2) + "."
        } else {
            left
        }
        val spaces = (maxChars - cleanLeft.length - right.length).coerceAtLeast(1)
        return cleanLeft + " ".repeat(spaces) + right + "\n"
    }
}