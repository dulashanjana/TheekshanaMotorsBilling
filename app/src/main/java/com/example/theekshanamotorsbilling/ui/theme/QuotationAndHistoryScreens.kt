package com.example.theekshanamotorsbilling.ui

import android.app.DatePickerDialog
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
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
import com.example.theekshanamotorsbilling.model.*
import com.example.theekshanamotorsbilling.utils.FinancialReportPdfGenerator
import com.example.theekshanamotorsbilling.utils.QuotationPdfGenerator
import com.example.theekshanamotorsbilling.utils.formatBikeNumberForPrint
import com.example.theekshanamotorsbilling.utils.matchesBikeNumberSearch
import com.example.theekshanamotorsbilling.viewmodel.GarageViewModel
import java.text.SimpleDateFormat
import java.util.*

// =========================================================================
// SCREEN 5: QUOTATIONS LIST & A4 PDF BUILDER
// =========================================================================
@Composable
fun QuotationsScreen(
    viewModel: GarageViewModel,
    onJobConverted: () -> Unit
) {
    val context = LocalContext.current
    val quotations by viewModel.quotations.collectAsState()
    var showCreateForm by remember { mutableStateOf(false) }

    if (showCreateForm) {
        CreateQuotationScreen(
            viewModel = viewModel,
            onBack = { showCreateForm = false }
        )
        return
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(BgWhite)
            .imePadding()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text(
            text = "QUOTATIONS / ESTIMATES",
            fontSize = 20.sp,
            fontWeight = FontWeight.Bold,
            color = TextBlack,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )

        PrimaryActionButton(
            text = "+ NEW A4 QUOTATION / ESTIMATE",
            onClick = { showCreateForm = true }
        )

        LazyColumn(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            items(quotations, key = { it.id }) { quote ->
                val displayQuoteBikeNo = formatBikeNumberForPrint(quote.bikeNumber)
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(CardGray, RoundedCornerShape(8.dp))
                        .border(1.dp, BorderGray, RoundedCornerShape(8.dp))
                        .padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "${quote.quoteNumber} - $displayQuoteBikeNo",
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
                            text = "Rs. ${String.format(Locale.US, "%,.2f", quote.grandTotal)}",
                            fontWeight = FontWeight.Bold,
                            fontSize = 16.sp,
                            color = TextBlack,
                            softWrap = false
                        )
                    }
                    Text(
                        text = "Model: ${quote.bikeModel}  |  Items: ${quote.items.size}",
                        fontSize = 13.sp,
                        color = TextMuted,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        SecondaryOutlineButton(
                            text = "A4 PDF -> WhatsApp",
                            onClick = { QuotationPdfGenerator.generateAndShareQuotationPdf(context, quote, shareToWhatsApp = true) },
                            modifier = Modifier.weight(1f)
                        )
                        if (!quote.isConvertedToJob) {
                            Button(
                                onClick = {
                                    viewModel.convertQuoteToJob(quote, "")
                                    onJobConverted()
                                },
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 48.dp),
                                shape = RoundedCornerShape(8.dp),
                                colors = ButtonDefaults.buttonColors(containerColor = ActionBlue)
                            ) {
                                Text(
                                    text = "Convert to Job",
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
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun CreateQuotationScreen(
    viewModel: GarageViewModel,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val allCatalogParts by viewModel.catalogParts.collectAsState()

    var bikeNumber by remember { mutableStateOf("") }
    var selectedModel by remember { mutableStateOf(GarageConstants.POPULAR_BIKE_MODELS.first()) }
    var customBikeModel by remember { mutableStateOf("") }
    var customerName by remember { mutableStateOf("") }
    var customerPhone by remember { mutableStateOf("") }

    var partSearch by remember { mutableStateOf("") }
    var itemsList by remember { mutableStateOf<List<LineItem>>(emptyList()) }
    var showAddPartDialog by remember { mutableStateOf(false) }

    val activeBikeModel = if (selectedModel == "Other / Universal" && customBikeModel.isNotBlank()) {
        customBikeModel.trim()
    } else {
        selectedModel
    }

    val sortedParts = remember(allCatalogParts, activeBikeModel, partSearch) {
        viewModel.getSmartSortedParts(activeBikeModel, partSearch)
    }

    val total = itemsList.sumOf { it.lineTotal }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(BgWhite)
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(16.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack) {
                Icon(Icons.Default.ArrowBack, contentDescription = "Back", tint = TextBlack)
            }
            Text(
                text = "New A4 Quotation",
                fontSize = 20.sp,
                fontWeight = FontWeight.Bold,
                color = TextBlack,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }

        LazyColumn(
            modifier = Modifier
                .weight(1f)
                .imePadding(),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // 1. Bike Number with Auto-Fill for Phone & Model
            item {
                OutlinedTextField(
                    value = bikeNumber,
                    onValueChange = { input ->
                        bikeNumber = input.uppercase()
                        val match = viewModel.findPreviousBikeInfo(input)
                        if (match != null) {
                            if (GarageConstants.POPULAR_BIKE_MODELS.contains(match.first)) {
                                selectedModel = match.first
                            } else {
                                selectedModel = "Other / Universal"
                                customBikeModel = match.first
                            }
                            if (customerPhone.isBlank()) customerPhone = match.second
                        }
                    },
                    label = { Text("Bike Number *", maxLines = 1, overflow = TextOverflow.Ellipsis) },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .bringIntoViewOnFocus()
                )
            }

            item {
                OutlinedTextField(
                    value = customerPhone,
                    onValueChange = { customerPhone = it },
                    label = { Text("Customer Mobile Number", maxLines = 1, overflow = TextOverflow.Ellipsis) },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .bringIntoViewOnFocus()
                )
            }

            item {
                OutlinedTextField(
                    value = customerName,
                    onValueChange = { customerName = it },
                    label = { Text("Customer Name", maxLines = 1, overflow = TextOverflow.Ellipsis) },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .bringIntoViewOnFocus()
                )
            }

            // 2. Full Bike Models + Custom Model Input
            item {
                Text("Select Bike Model:", fontWeight = FontWeight.Bold, fontSize = 14.sp, color = TextBlack)
                Spacer(Modifier.height(6.dp))
                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    GarageConstants.POPULAR_BIKE_MODELS.forEach { model ->
                        GarageSelectChip(
                            text = model,
                            selected = selectedModel == model,
                            onClick = { selectedModel = model }
                        )
                    }
                }

                if (selectedModel == "Other / Universal") {
                    Spacer(Modifier.height(8.dp))
                    OutlinedTextField(
                        value = customBikeModel,
                        onValueChange = { customBikeModel = it },
                        label = { Text("Type Bike Model Name (e.g. Honda CD 125)", maxLines = 1, overflow = TextOverflow.Ellipsis) },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .bringIntoViewOnFocus()
                    )
                }
            }

            // 3. Saved Spare Parts Search & Quick Pick
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Add Spare Parts (${allCatalogParts.size} saved):",
                        fontWeight = FontWeight.Bold,
                        fontSize = 14.sp,
                        color = TextBlack,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier
                            .weight(1f)
                            .padding(end = 8.dp)
                    )
                    TextButton(onClick = { showAddPartDialog = true }) {
                        Icon(Icons.Default.Add, contentDescription = null, tint = ActionBlue)
                        Text("New Part", color = ActionBlue, fontWeight = FontWeight.Bold, softWrap = false)
                    }
                }
                OutlinedTextField(
                    value = partSearch,
                    onValueChange = { partSearch = it },
                    placeholder = { Text("Search saved parts (Oil, Filter, Brake pad...)", maxLines = 1, overflow = TextOverflow.Ellipsis) },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .bringIntoViewOnFocus()
                )
            }

            item {
                if (sortedParts.isNotEmpty()) {
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(sortedParts.take(15)) { part ->
                            val qLabel = PartQuality.values().find { it.name == part.quality }?.shortTag ?: ""
                            Column(
                                modifier = Modifier
                                    .width(175.dp)
                                    .background(CardGray, RoundedCornerShape(8.dp))
                                    .border(1.5.dp, BorderGray, RoundedCornerShape(8.dp))
                                    .clickable {
                                        val existingIdx = itemsList.indexOfFirst {
                                            it.isPart && it.name.equals(part.name, ignoreCase = true) && it.quality == part.quality
                                        }
                                        itemsList = if (existingIdx >= 0) {
                                            itemsList.mapIndexed { idx, item ->
                                                if (idx == existingIdx) item.copy(quantity = item.quantity + 1) else item
                                            }
                                        } else {
                                            itemsList + LineItem(
                                                id = UUID.randomUUID().toString(),
                                                name = part.name,
                                                isPart = true,
                                                quality = part.quality,
                                                quantity = 1,
                                                unitPrice = part.unitPrice
                                            )
                                        }
                                    }
                                    .padding(10.dp)
                            ) {
                                Text(
                                    text = part.name,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 14.sp,
                                    color = TextBlack,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "[$qLabel] Rs. ${part.unitPrice.toInt()}",
                                    fontSize = 13.sp,
                                    color = TextMuted,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Spacer(Modifier.height(6.dp))
                                Text("+ TAP TO ADD", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = ActionBlue, softWrap = false)
                            }
                        }
                    }
                }
            }

            // 4. Quick Service / Labor Chips for Quotation
            item {
                Text("Add Services / Labor:", fontWeight = FontWeight.Bold, fontSize = 14.sp, color = TextBlack)
                Spacer(Modifier.height(6.dp))
                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    GarageConstants.DEFAULT_SERVICES.forEach { srv ->
                        val isSelected = itemsList.any { !it.isPart && it.name == srv.name }
                        GarageSelectChip(
                            text = "${srv.name} (${srv.defaultPrice.toInt()})",
                            selected = isSelected,
                            onClick = {
                                itemsList = if (isSelected) {
                                    itemsList.filterNot { !it.isPart && it.name == srv.name }
                                } else {
                                    itemsList + LineItem(
                                        id = UUID.randomUUID().toString(),
                                        name = srv.name,
                                        isPart = false,
                                        quantity = 1,
                                        unitPrice = srv.defaultPrice
                                    )
                                }
                            }
                        )
                    }
                }
            }

            if (itemsList.isNotEmpty()) {
                item {
                    Text("Quotation Items (${itemsList.size}):", fontWeight = FontWeight.Bold, color = TextBlack)
                }
                items(itemsList, key = { it.id }) { item ->
                    LineItemEditableRow(
                        item = item,
                        onQuantityChange = { q -> itemsList = itemsList.map { if (it.id == item.id) it.copy(quantity = q) else it } },
                        onPriceChange = { p -> itemsList = itemsList.map { if (it.id == item.id) it.copy(unitPrice = p) else it } },
                        onRemove = { itemsList = itemsList.filterNot { it.id == item.id } }
                    )
                }
            }
        }

        Divider(color = BorderGray)
        Spacer(Modifier.height(8.dp))
        Text(
            text = "ESTIMATE TOTAL: Rs. ${String.format(Locale.US, "%,.2f", total)}",
            fontSize = 18.sp,
            fontWeight = FontWeight.Bold,
            color = TextBlack,
            maxLines = 1,
            softWrap = false,
            overflow = TextOverflow.Ellipsis
        )
        Spacer(Modifier.height(8.dp))
        PrimaryActionButton(
            text = "SAVE & SHARE A4 PDF ON WHATSAPP",
            enabled = bikeNumber.isNotBlank() && itemsList.isNotEmpty(),
            onClick = {
                viewModel.saveAndShareQuotation(
                    context = context,
                    bikeNumber = bikeNumber,
                    bikeModel = activeBikeModel,
                    customerName = customerName,
                    customerPhone = customerPhone,
                    notes = "Valid for 14 days from issue date.",
                    items = itemsList,
                    shareToWhatsApp = true
                )
                onBack()
            }
        )
    }

    if (showAddPartDialog) {
        AddCustomPartDialog(
            defaultName = partSearch,
            onDismiss = { showAddPartDialog = false },
            onConfirm = { name, quality, qty, price ->
                itemsList = itemsList + LineItem(
                    id = UUID.randomUUID().toString(),
                    name = name,
                    isPart = true,
                    quality = quality,
                    quantity = qty,
                    unitPrice = price
                )
                partSearch = ""
            }
        )
    }
}

// =========================================================================
// SCREEN 6: CLEAN & SIMPLE BILL HISTORY + A4 PDF REPORT DOWNLOAD
// =========================================================================
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun BillHistoryScreen(
    viewModel: GarageViewModel,
    onSelectBill: (Bill) -> Unit
) {
    val context = LocalContext.current
    val bills by viewModel.bills.collectAsState()

    var search by remember { mutableStateOf("") }
    var billToMarkPaid by remember { mutableStateOf<Bill?>(null) }
    var showFinancialBreakdown by remember { mutableStateOf(false) }

    // Clean 4-Option Filter: "ALL", "TODAY", "THIS_MONTH", "CUSTOM"
    var selectedDateFilter by remember { mutableStateOf("ALL") }
    var customDateStartMillis by remember { mutableLongStateOf(0L) }

    val customDateLabel = remember(customDateStartMillis) {
        if (customDateStartMillis == 0L) "Date"
        else SimpleDateFormat("dd MMM", Locale.getDefault()).format(Date(customDateStartMillis))
    }

    val currentMonthName = remember {
        SimpleDateFormat("MMM yyyy", Locale.getDefault()).format(Date())
    }

    fun openCalendarPicker() {
        val cal = Calendar.getInstance()
        if (customDateStartMillis > 0L) {
            cal.timeInMillis = customDateStartMillis
        }
        DatePickerDialog(
            context,
            { _, year, month, dayOfMonth ->
                val picked = Calendar.getInstance().apply {
                    set(year, month, dayOfMonth, 0, 0, 0)
                    set(Calendar.MILLISECOND, 0)
                }
                customDateStartMillis = picked.timeInMillis
                selectedDateFilter = "CUSTOM"
            },
            cal.get(Calendar.YEAR),
            cal.get(Calendar.MONTH),
            cal.get(Calendar.DAY_OF_MONTH)
        ).show()
    }

    val filteredBills = remember(bills, search, selectedDateFilter, customDateStartMillis) {
        val todayStart = Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis

        val monthStart = Calendar.getInstance().apply {
            set(Calendar.DAY_OF_MONTH, 1)
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis

        val oneDayMillis = 24L * 60 * 60 * 1000

        val dateFiltered = when (selectedDateFilter) {
            "TODAY" -> bills.filter { it.createdAt >= todayStart }
            "THIS_MONTH" -> bills.filter { it.createdAt >= monthStart }
            "CUSTOM" -> {
                if (customDateStartMillis > 0L) {
                    val customEnd = customDateStartMillis + oneDayMillis
                    bills.filter { it.createdAt in customDateStartMillis until customEnd }
                } else bills
            }
            else -> bills
        }

        val q = search.trim()
        val finalFiltered = if (q.isEmpty()) {
            dateFiltered
        } else {
            dateFiltered.filter {
                matchesBikeNumberSearch(it.bikeNumber, q) ||
                        it.billNumber.contains(q, ignoreCase = true) ||
                        it.customerPhone.contains(q, ignoreCase = true) ||
                        it.customerName.contains(q, ignoreCase = true)
            }
        }
        finalFiltered.sortedByDescending { it.createdAt }
    }

    val filteredTotalAmount = remember(filteredBills) { filteredBills.sumOf { it.grandTotal } }
    val partsIncome = remember(filteredBills) {
        filteredBills.sumOf { b -> b.items.filter { it.isPart }.sumOf { it.lineTotal } }
    }
    val laborIncome = remember(filteredBills) {
        filteredBills.sumOf { b -> b.items.filterNot { it.isPart }.sumOf { it.lineTotal } }
    }
    val cashCollected = remember(filteredBills) {
        filteredBills.filter { it.paymentStatus.equals("PAID", true) && it.paymentMethod.equals("Cash", true) }
            .sumOf { it.grandTotal }
    }
    val cardBankCollected = remember(filteredBills) {
        filteredBills.filter { it.paymentStatus.equals("PAID", true) && !it.paymentMethod.equals("Cash", true) }
            .sumOf { it.grandTotal }
    }
    val creditPending = remember(filteredBills) {
        filteredBills.filterNot { it.paymentStatus.equals("PAID", true) }.sumOf { it.grandTotal }
    }

    val filterSummaryTitle = when (selectedDateFilter) {
        "TODAY" -> "Today"
        "THIS_MONTH" -> currentMonthName
        "CUSTOM" -> SimpleDateFormat("dd MMM yyyy", Locale.getDefault()).format(Date(customDateStartMillis))
        else -> "All Bills"
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(BgWhite)
            .imePadding()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Text(
            text = "PAST BILLS HISTORY",
            fontSize = 20.sp,
            fontWeight = FontWeight.Bold,
            color = TextBlack,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )

        OutlinedTextField(
            value = search,
            onValueChange = { search = it },
            placeholder = { Text("Search Bike No, Bill # or Phone...", maxLines = 1, overflow = TextOverflow.Ellipsis) },
            trailingIcon = {
                if (search.isNotEmpty()) {
                    IconButton(onClick = { search = "" }) {
                        Icon(Icons.Default.Clear, contentDescription = "Clear", tint = TextMuted)
                    }
                }
            },
            singleLine = true,
            modifier = Modifier
                .fillMaxWidth()
                .bringIntoViewOnFocus()
        )

        // Filter Chips + Calendar Date Picker
        FlowRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            GarageSelectChip(
                text = "All",
                selected = selectedDateFilter == "ALL",
                onClick = { selectedDateFilter = "ALL" }
            )
            GarageSelectChip(
                text = "Today",
                selected = selectedDateFilter == "TODAY",
                onClick = { selectedDateFilter = "TODAY" }
            )
            GarageSelectChip(
                text = "This Month",
                selected = selectedDateFilter == "THIS_MONTH",
                onClick = { selectedDateFilter = "THIS_MONTH" }
            )

            val isCustom = selectedDateFilter == "CUSTOM"
            OutlinedButton(
                onClick = { openCalendarPicker() },
                shape = RoundedCornerShape(8.dp),
                colors = ButtonDefaults.outlinedButtonColors(
                    containerColor = if (isCustom) ActionBlue else BgWhite,
                    contentColor = if (isCustom) Color.White else ActionBlue
                ),
                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.CalendarMonth,
                    contentDescription = "Pick Date",
                    modifier = Modifier.size(16.dp)
                )
                Spacer(Modifier.width(4.dp))
                Text(
                    text = customDateLabel,
                    fontWeight = FontWeight.Bold,
                    fontSize = 12.sp,
                    maxLines = 1,
                    softWrap = false
                )
            }
        }

        // Compact Summary Card + Download PDF Button
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(CardGray, RoundedCornerShape(10.dp))
                .border(1.dp, BorderGray, RoundedCornerShape(10.dp))
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { showFinancialBreakdown = !showFinancialBreakdown },
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .padding(end = 8.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = "$filterSummaryTitle (${filteredBills.size} ${if (filteredBills.size == 1) "Bill" else "Bills"})",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            color = TextMuted,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false)
                        )
                        Spacer(Modifier.width(4.dp))
                        Icon(
                            imageVector = if (showFinancialBreakdown) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                            contentDescription = "Details",
                            modifier = Modifier.size(16.dp),
                            tint = ActionBlue
                        )
                    }
                    Text(
                        text = "Rs. ${String.format(Locale.US, "%,.2f", filteredTotalAmount)}",
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Bold,
                        color = TextBlack,
                        maxLines = 1,
                        softWrap = false,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                // Download PDF Button with Download Logo
                Button(
                    onClick = {
                        FinancialReportPdfGenerator.downloadA4FinancialReport(
                            context = context,
                            periodTitle = filterSummaryTitle,
                            bills = filteredBills
                        )
                    },
                    enabled = filteredBills.isNotEmpty(),
                    shape = RoundedCornerShape(8.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = ActionBlue),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.Download,
                        contentDescription = "Download PDF",
                        modifier = Modifier.size(18.dp),
                        tint = Color.White
                    )
                    Spacer(Modifier.width(6.dp))
                    Text("PDF", fontWeight = FontWeight.Bold, fontSize = 13.sp, color = Color.White, softWrap = false)
                }
            }

            // Expandable Breakdown (Tap Summary to Open/Close)
            if (showFinancialBreakdown) {
                Divider(color = BorderGray)
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("Spare Parts Sales:", fontSize = 12.sp, color = TextMuted)
                    Text("Rs. ${String.format(Locale.US, "%,.2f", partsIncome)}", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = TextBlack, softWrap = false)
                }
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("Service / Labor Income:", fontSize = 12.sp, color = TextMuted)
                    Text("Rs. ${String.format(Locale.US, "%,.2f", laborIncome)}", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = TextBlack, softWrap = false)
                }
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = "Cash: Rs. ${String.format(Locale.US, "%,.0f", cashCollected)}  |  Card/Bank: Rs. ${String.format(Locale.US, "%,.0f", cardBankCollected)}",
                        fontSize = 11.sp,
                        color = Color(0xFF16A34A),
                        fontWeight = FontWeight.SemiBold
                    )
                    if (creditPending > 0) {
                        Text(
                            text = "Credit: Rs. ${String.format(Locale.US, "%,.0f", creditPending)}",
                            fontSize = 11.sp,
                            color = Color(0xFFDC2626),
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        }

        LazyColumn(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            if (filteredBills.isEmpty()) {
                item {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .border(1.dp, BorderGray, RoundedCornerShape(8.dp))
                            .padding(24.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text("No bills found for this date/filter.", color = TextMuted)
                    }
                }
            } else {
                items(filteredBills, key = { it.id }) { bill ->
                    val displayBikeNo = formatBikeNumberForPrint(bill.bikeNumber)
                    val dateStr = SimpleDateFormat("dd MMM yyyy, hh:mm a", Locale.getDefault()).format(Date(bill.createdAt))
                    val isPaid = bill.paymentStatus == "PAID"
                    val statusColor = if (isPaid) Color(0xFF16A34A) else Color(0xFFDC2626)

                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(CardGray, RoundedCornerShape(8.dp))
                            .border(1.dp, BorderGray, RoundedCornerShape(8.dp))
                            .clickable { onSelectBill(bill) }
                            .padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "${bill.billNumber}  •  $displayBikeNo",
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
                                text = "Rs. ${String.format(Locale.US, "%,.2f", bill.grandTotal)}",
                                fontWeight = FontWeight.Bold,
                                fontSize = 16.sp,
                                color = TextBlack,
                                softWrap = false
                            )
                        }
                        Text(
                            text = "${bill.bikeModel}  |  $dateStr",
                            fontSize = 13.sp,
                            color = TextMuted,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = if (isPaid) "PAID (${bill.paymentMethod})" else "UNPAID (Pending)",
                            fontWeight = FontWeight.Bold,
                            fontSize = 13.sp,
                            color = statusColor,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "Tap to Re-Print Copy / Send WhatsApp PDF",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = ActionBlue,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )

                        if (!isPaid) {
                            Spacer(Modifier.height(4.dp))
                            Button(
                                onClick = { billToMarkPaid = bill },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 42.dp),
                                shape = RoundedCornerShape(8.dp),
                                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF16A34A))
                            ) {
                                Text(
                                    text = "MARK AS PAID",
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 13.sp,
                                    color = Color.White,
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
    }

    billToMarkPaid?.let { targetBill ->
        var selectedMethod by remember { mutableStateOf("Cash") }
        AlertDialog(
            onDismissRequest = { billToMarkPaid = null },
            title = { Text("Mark ${targetBill.billNumber} as Paid", fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Select payment method:")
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
                Button(onClick = {
                    viewModel.markBillAsPaid(targetBill, selectedMethod)
                    billToMarkPaid = null
                }) {
                    Text("CONFIRM PAID", softWrap = false)
                }
            },
            dismissButton = {
                TextButton(onClick = { billToMarkPaid = null }) {
                    Text("Cancel")
                }
            }
        )
    }
}