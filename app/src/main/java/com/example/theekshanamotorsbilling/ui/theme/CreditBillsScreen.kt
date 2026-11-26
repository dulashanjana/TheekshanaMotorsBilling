package com.example.theekshanamotorsbilling.ui

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.theekshanamotorsbilling.model.Bill
import com.example.theekshanamotorsbilling.model.GarageConstants
import com.example.theekshanamotorsbilling.utils.CustomerCommsHelper
import com.example.theekshanamotorsbilling.utils.formatBikeNumberForPrint
import com.example.theekshanamotorsbilling.utils.matchesBikeNumberSearch
import com.example.theekshanamotorsbilling.viewmodel.GarageViewModel
import java.net.URLEncoder
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun CreditBillsScreen(
    viewModel: GarageViewModel,
    showBackButton: Boolean = true,
    onBack: () -> Unit,
    onSelectBill: (Bill) -> Unit
) {
    val context = LocalContext.current
    val allBills by viewModel.bills.collectAsState()

    var searchQuery by remember { mutableStateOf("") }
    var billToSettle by remember { mutableStateOf<Bill?>(null) }

    val unpaidBills = remember(allBills) {
        allBills.filter { it.paymentStatus.equals("UNPAID", ignoreCase = true) }
            .sortedByDescending { it.createdAt }
    }

    val filteredUnpaid = remember(unpaidBills, searchQuery) {
        val q = searchQuery.trim()
        if (q.isEmpty()) unpaidBills
        else unpaidBills.filter {
            matchesBikeNumberSearch(it.bikeNumber, q) ||
                    it.customerName.contains(q, ignoreCase = true) ||
                    it.customerPhone.contains(q, ignoreCase = true) ||
                    it.billNumber.contains(q, ignoreCase = true)
        }
    }

    val totalPendingAmount = remember(unpaidBills) {
        unpaidBills.sumOf { it.grandTotal }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(BgWhite)
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(16.dp)
    ) {
        // Top Header
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (showBackButton) {
                IconButton(onClick = onBack) {
                    Icon(Icons.Default.ArrowBack, contentDescription = "Back", tint = TextBlack)
                }
            }
            Column(
                modifier = Modifier
                    .weight(1f)
                    .padding(start = if (showBackButton) 4.dp else 0.dp)
            ) {
                Text(
                    text = "Unpaid / Credit Bills",
                    fontSize = 20.sp,
                    fontWeight = FontWeight.Bold,
                    color = TextBlack,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "Pending customer payments & reminders",
                    fontSize = 12.sp,
                    color = TextMuted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }

        Spacer(Modifier.height(10.dp))

        // Total Pending Summary Banner
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .background(Color(0xFFFEF2F2), RoundedCornerShape(10.dp))
                .border(1.5.dp, Color(0xFFDC2626), RoundedCornerShape(10.dp))
                .padding(14.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .padding(end = 8.dp)
                ) {
                    Text(
                        text = "TOTAL PENDING CREDIT",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color(0xFF991B1B),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = "Rs. ${String.format(Locale.US, "%,.2f", totalPendingAmount)}",
                        fontSize = 22.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color(0xFFDC2626),
                        maxLines = 1,
                        softWrap = false,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Text(
                    text = "${unpaidBills.size} ${if (unpaidBills.size == 1) "Bill" else "Bills"}",
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color(0xFF991B1B),
                    softWrap = false
                )
            }
        }

        Spacer(Modifier.height(10.dp))

        // Search Bar
        OutlinedTextField(
            value = searchQuery,
            onValueChange = { searchQuery = it },
            placeholder = {
                Text(
                    text = "Search Bike No, Name, Mobile or Bill #...",
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            },
            leadingIcon = { Icon(Icons.Default.Search, contentDescription = null, tint = TextMuted) },
            trailingIcon = {
                if (searchQuery.isNotEmpty()) {
                    IconButton(onClick = { searchQuery = "" }) {
                        Icon(Icons.Default.Clear, contentDescription = "Clear", tint = TextMuted)
                    }
                }
            },
            singleLine = true,
            modifier = Modifier
                .fillMaxWidth()
                .bringIntoViewOnFocus()
        )

        Spacer(Modifier.height(12.dp))

        LazyColumn(
            modifier = Modifier
                .weight(1f)
                .imePadding(),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            if (filteredUnpaid.isEmpty()) {
                item {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .border(1.dp, BorderGray, RoundedCornerShape(8.dp))
                            .padding(24.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = if (unpaidBills.isEmpty()) {
                                "No unpaid bills! All customer accounts are settled."
                            } else {
                                "No unpaid bill matching \"$searchQuery\"."
                            },
                            color = TextMuted
                        )
                    }
                }
            } else {
                items(filteredUnpaid, key = { it.id }) { bill ->
                    val dateStr = SimpleDateFormat("dd MMM yyyy", Locale.getDefault()).format(Date(bill.createdAt))
                    val daysAgo = ((System.currentTimeMillis() - bill.createdAt) / (1000 * 60 * 60 * 24)).toInt()
                    val ageText = when (daysAgo) {
                        0 -> "Today"
                        1 -> "1 day ago"
                        else -> "$daysAgo days ago"
                    }

                    val titleText = if (bill.bikeNumber == "COUNTER SALE" || bill.bikeNumber.isBlank()) {
                        "COUNTER SALE (Parts)"
                    } else {
                        "${formatBikeNumberForPrint(bill.bikeNumber)} (${bill.bikeModel})"
                    }

                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(CardGray, RoundedCornerShape(10.dp))
                            .border(1.dp, BorderGray, RoundedCornerShape(10.dp))
                            .clickable { onSelectBill(bill) }
                            .padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = titleText,
                                fontWeight = FontWeight.Bold,
                                fontSize = 16.sp,
                                color = TextBlack,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier
                                    .weight(1f)
                                    .padding(end = 8.dp)
                            )
                            Text(
                                text = "${bill.billNumber} • $ageText",
                                fontWeight = FontWeight.Bold,
                                fontSize = 12.sp,
                                color = Color(0xFFDC2626),
                                softWrap = false
                            )
                        }

                        if (bill.customerName.isNotBlank() || bill.customerPhone.isNotBlank()) {
                            val custInfo = listOfNotNull(
                                bill.customerName.takeIf { it.isNotBlank() },
                                bill.customerPhone.takeIf { it.isNotBlank() }
                            ).joinToString(" • ")
                            Text(
                                text = custInfo,
                                fontSize = 13.sp,
                                color = TextBlack,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }

                        Text(
                            text = "Bill Date: $dateStr",
                            fontSize = 12.sp,
                            color = TextMuted,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )

                        Divider(color = BorderGray)

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Due: Rs. ${String.format(Locale.US, "%,.2f", bill.grandTotal)}",
                                fontWeight = FontWeight.Bold,
                                fontSize = 17.sp,
                                color = Color(0xFFDC2626),
                                maxLines = 1,
                                softWrap = false,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier
                                    .weight(1f)
                                    .padding(end = 8.dp)
                            )

                            if (bill.customerPhone.isNotBlank()) {
                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    CallCustomerButton(
                                        phoneNumber = bill.customerPhone,
                                        label = "Call",
                                        onClick = { CustomerCommsHelper.callCustomer(context, bill.customerPhone) }
                                    )
                                    OutlinedButton(
                                        onClick = { sendWhatsAppCreditReminder(context, bill) },
                                        shape = RoundedCornerShape(8.dp),
                                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp)
                                    ) {
                                        Text(
                                            text = "WhatsApp",
                                            fontSize = 12.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = Color(0xFF16A34A),
                                            softWrap = false
                                        )
                                    }
                                }
                            }
                        }

                        Button(
                            onClick = { billToSettle = bill },
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 42.dp),
                            shape = RoundedCornerShape(8.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = Color(0xFF16A34A),
                                contentColor = Color.White
                            )
                        ) {
                            Icon(Icons.Default.CheckCircle, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(
                                text = "MARK AS PAID",
                                fontWeight = FontWeight.Bold,
                                fontSize = 13.sp,
                                maxLines = 1,
                                softWrap = false,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
        }
    }

    // Settle Payment Method Dialog
    if (billToSettle != null) {
        var selectedMethod by remember { mutableStateOf("Cash") }
        AlertDialog(
            onDismissRequest = { billToSettle = null },
            title = {
                Text("Settle Bill ${billToSettle!!.billNumber}", fontWeight = FontWeight.Bold, color = TextBlack)
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = "Amount Received: Rs. ${String.format(Locale.US, "%,.2f", billToSettle!!.grandTotal)}",
                        fontWeight = FontWeight.Bold,
                        fontSize = 15.sp,
                        color = TextBlack
                    )
                    Text("Select Payment Method:", fontSize = 13.sp, color = TextMuted)
                    FlowRow(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        listOf("Cash", "Card", "Bank Transfer").forEach { method ->
                            GarageSelectChip(
                                text = method,
                                selected = selectedMethod == method,
                                onClick = { selectedMethod = method }
                            )
                        }
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.markBillAsPaid(billToSettle!!, selectedMethod)
                        billToSettle = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF16A34A))
                ) {
                    Text("CONFIRM PAID", fontWeight = FontWeight.Bold, softWrap = false)
                }
            },
            dismissButton = {
                TextButton(onClick = { billToSettle = null }) {
                    Text("Cancel", color = TextMuted)
                }
            }
        )
    }
}

private fun sendWhatsAppCreditReminder(context: Context, bill: Bill) {
    val digits = bill.customerPhone.filter { it.isDigit() }
    val waNumber = when {
        digits.startsWith("94") && digits.length == 11 -> digits
        digits.startsWith("0") && digits.length == 10 -> "94${digits.substring(1)}"
        digits.length == 9 -> "94$digits"
        else -> digits
    }

    val vehicleLabel = if (bill.bikeNumber == "COUNTER SALE" || bill.bikeNumber.isBlank()) {
        "Spare Parts Purchase"
    } else {
        "Bike ${formatBikeNumberForPrint(bill.bikeNumber)}"
    }

    val message = "Hello${if (bill.customerName.isNotBlank()) " ${bill.customerName}" else ""}, " +
            "this is a friendly payment reminder from ${GarageConstants.GARAGE_NAME} regarding your pending bill " +
            "${bill.billNumber} ($vehicleLabel) of Rs. ${String.format(Locale.US, "%,.2f", bill.grandTotal)}. " +
            "Thank you!"

    try {
        val url = "https://api.whatsapp.com/send?phone=$waNumber&text=${URLEncoder.encode(message, "UTF-8")}"
        val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url)).apply {
            setPackage("com.whatsapp")
        }
        context.startActivity(intent)
    } catch (e: Exception) {
        Toast.makeText(context, "WhatsApp not installed", Toast.LENGTH_SHORT).show()
    }
}