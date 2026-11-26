package com.example.theekshanamotorsbilling.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.theekshanamotorsbilling.model.Bill
import com.example.theekshanamotorsbilling.utils.CustomerCommsHelper
import com.example.theekshanamotorsbilling.utils.formatBikeNumberForPrint
import com.example.theekshanamotorsbilling.utils.matchesBikeNumberSearch
import com.example.theekshanamotorsbilling.viewmodel.GarageViewModel
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun BikeHistoryScreen(
    viewModel: GarageViewModel,
    initialBikeNumber: String = "",
    onBack: () -> Unit,
    onSelectBill: (Bill) -> Unit
) {
    val context = LocalContext.current
    val allBills by viewModel.bills.collectAsState()

    var searchQuery by remember { mutableStateOf(initialBikeNumber.uppercase()) }

    // Exclude Counter Sales so only actual bikes appear
    val bikeBills = remember(allBills) {
        allBills.filter {
            it.bikeNumber.isNotBlank() && !it.bikeNumber.equals("COUNTER SALE", ignoreCase = true)
        }.sortedByDescending { it.createdAt }
    }

    // Recent unique bikes for quick one-tap lookup
    val recentBikes = remember(bikeBills) {
        bikeBills.distinctBy { it.bikeNumber.trim().uppercase() }.take(10)
    }

    val matchingBills = remember(bikeBills, searchQuery) {
        val q = searchQuery.trim()
        if (q.isEmpty()) emptyList()
        else bikeBills.filter {
            matchesBikeNumberSearch(it.bikeNumber, q) ||
                    it.customerPhone.contains(q, ignoreCase = true) ||
                    it.customerName.contains(q, ignoreCase = true)
        }
    }

    val totalSpent = remember(matchingBills) { matchingBills.sumOf { it.grandTotal } }
    val latestRecord = matchingBills.firstOrNull()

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
            IconButton(onClick = onBack) {
                Icon(Icons.Default.ArrowBack, contentDescription = "Back", tint = TextBlack)
            }
            Column(
                modifier = Modifier
                    .weight(1f)
                    .padding(start = 4.dp)
            ) {
                Text(
                    text = "Bike Service History",
                    fontSize = 20.sp,
                    fontWeight = FontWeight.Bold,
                    color = TextBlack,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "Check past repairs, oil changes & bills",
                    fontSize = 12.sp,
                    color = TextMuted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }

        Spacer(Modifier.height(10.dp))

        // Bike Number / Phone Search Input
        OutlinedTextField(
            value = searchQuery,
            onValueChange = { searchQuery = it.uppercase() },
            label = {
                Text(
                    text = "Enter Bike No (e.g. BBD-4521) or Mobile...",
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            },
            leadingIcon = { Icon(Icons.Default.Search, contentDescription = null, tint = ActionBlue) },
            trailingIcon = {
                if (searchQuery.isNotEmpty()) {
                    IconButton(onClick = { searchQuery = "" }) {
                        Icon(Icons.Default.Clear, contentDescription = "Clear", tint = TextMuted)
                    }
                }
            },
            keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Characters),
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
            if (searchQuery.isBlank()) {
                item {
                    Text(
                        text = "RECENTLY SERVICED BIKES (Tap to View History):",
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold,
                        color = TextMuted,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                if (recentBikes.isEmpty()) {
                    item {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .border(1.dp, BorderGray, RoundedCornerShape(8.dp))
                                .padding(24.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text("No completed bike service bills yet.", color = TextMuted)
                        }
                    }
                } else {
                    items(recentBikes) { sample ->
                        val visitCount = bikeBills.count { it.bikeNumber.equals(sample.bikeNumber, ignoreCase = true) }
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(CardGray, RoundedCornerShape(8.dp))
                                .border(1.dp, BorderGray, RoundedCornerShape(8.dp))
                                .clickable { searchQuery = sample.bikeNumber }
                                .padding(12.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(
                                modifier = Modifier
                                    .weight(1f)
                                    .padding(end = 8.dp)
                            ) {
                                Text(
                                    text = formatBikeNumberForPrint(sample.bikeNumber),
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 16.sp,
                                    color = TextBlack,
                                    maxLines = 1,
                                    softWrap = false,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = sample.bikeModel,
                                    fontSize = 13.sp,
                                    color = TextMuted,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Text(
                                text = "$visitCount ${if (visitCount == 1) "Visit" else "Visits"} >",
                                fontWeight = FontWeight.Bold,
                                fontSize = 13.sp,
                                color = ActionBlue,
                                softWrap = false
                            )
                        }
                    }
                }
            } else if (matchingBills.isEmpty()) {
                item {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .border(1.dp, BorderGray, RoundedCornerShape(8.dp))
                            .padding(24.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text("No past service records found for \"$searchQuery\".", color = TextMuted)
                    }
                }
            } else {
                // Summary Card for the Searched Bike
                item {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(CardGray, RoundedCornerShape(10.dp))
                            .border(1.5.dp, ActionBlue, RoundedCornerShape(10.dp))
                            .padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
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
                                    text = formatBikeNumberForPrint(latestRecord?.bikeNumber ?: searchQuery),
                                    fontSize = 19.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = TextBlack,
                                    maxLines = 1,
                                    softWrap = false,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = latestRecord?.bikeModel ?: "",
                                    fontSize = 14.sp,
                                    color = TextMuted,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            if (!latestRecord?.customerPhone.isNullOrBlank()) {
                                CallCustomerButton(
                                    phoneNumber = latestRecord!!.customerPhone,
                                    label = "Call",
                                    onClick = { CustomerCommsHelper.callCustomer(context, latestRecord.customerPhone) }
                                )
                            }
                        }

                        if (!latestRecord?.customerName.isNullOrBlank()) {
                            Text(
                                text = "Owner: ${latestRecord!!.customerName}",
                                fontSize = 13.sp,
                                color = TextBlack,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }

                        Divider(color = BorderGray)

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Total Visits: ${matchingBills.size}",
                                fontWeight = FontWeight.Bold,
                                fontSize = 14.sp,
                                color = ActionBlue,
                                softWrap = false
                            )
                            Text(
                                text = "Total Spent: Rs. ${String.format(Locale.US, "%,.0f", totalSpent)}",
                                fontWeight = FontWeight.Bold,
                                fontSize = 14.sp,
                                color = TextBlack,
                                maxLines = 1,
                                softWrap = false,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }

                // Chronological Service / Bill Cards
                items(matchingBills) { bill ->
                    val dateStr = SimpleDateFormat("dd MMM yyyy, hh:mm a", Locale.getDefault()).format(Date(bill.createdAt))
                    val partsList = bill.items.filter { it.isPart }
                    val servicesList = bill.items.filter { !it.isPart }

                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(CardGray, RoundedCornerShape(8.dp))
                            .border(1.dp, BorderGray, RoundedCornerShape(8.dp))
                            .clickable { onSelectBill(bill) }
                            .padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .padding(end = 8.dp)
                            ) {
                                Icon(Icons.Default.History, contentDescription = null, tint = ActionBlue, modifier = Modifier.size(16.dp))
                                Text(
                                    text = dateStr,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 13.sp,
                                    color = TextBlack,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Text(
                                text = bill.billNumber,
                                fontWeight = FontWeight.Bold,
                                fontSize = 13.sp,
                                color = ActionBlue,
                                softWrap = false
                            )
                        }

                        if (servicesList.isNotEmpty()) {
                            Text(
                                text = "Services: ${servicesList.joinToString(", ") { it.name }}",
                                fontSize = 13.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = TextBlack,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                        }

                        if (partsList.isNotEmpty()) {
                            Text(
                                text = "Parts: ${partsList.joinToString(", ") { "${it.name} x${it.quantity}" }}",
                                fontSize = 13.sp,
                                color = TextMuted,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                        }

                        Divider(color = BorderGray)

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Rs. ${String.format(Locale.US, "%,.2f", bill.grandTotal)} (${bill.paymentStatus})",
                                fontWeight = FontWeight.Bold,
                                fontSize = 14.sp,
                                color = TextBlack,
                                maxLines = 1,
                                softWrap = false,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier
                                    .weight(1f)
                                    .padding(end = 8.dp)
                            )
                            Text("View Bill >", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = ActionBlue, softWrap = false)
                        }
                    }
                }
            }
        }
    }
}