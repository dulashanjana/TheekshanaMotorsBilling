package com.example.theekshanamotorsbilling.ui

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.onFocusEvent
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.theekshanamotorsbilling.model.*
import com.example.theekshanamotorsbilling.utils.CustomerCommsHelper
import com.example.theekshanamotorsbilling.utils.QuotationPdfGenerator
import com.example.theekshanamotorsbilling.utils.formatBikeNumberForPrint
import com.example.theekshanamotorsbilling.utils.matchesBikeNumberSearch
import com.example.theekshanamotorsbilling.viewmodel.GarageViewModel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.util.*

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun Modifier.bringIntoViewOnFocus(): Modifier {
    val bringIntoViewRequester = remember { BringIntoViewRequester() }
    val coroutineScope = rememberCoroutineScope()

    return this
        .bringIntoViewRequester(bringIntoViewRequester)
        .onFocusEvent { focusState ->
            if (focusState.isFocused) {
                coroutineScope.launch {
                    delay(250L)
                    bringIntoViewRequester.bringIntoView()
                }
            }
        }
}

// =========================================================================
// REUSABLE INLINE QUICK-ADD PART CARD (NO POPUP NEEDED WHILE BUSY)
// =========================================================================
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun QuickInlineNewPartCard(
    partName: String,
    onSaveAndAdd: (name: String, quality: String, qty: Int, price: Double) -> Unit
) {
    var qty by remember(partName) { mutableStateOf(1) }
    var priceText by remember(partName) { mutableStateOf("") }
    var selectedQuality by remember(partName) { mutableStateOf(PartQuality.GENUINE.name) }

    val parsedPrice = priceText.toDoubleOrNull() ?: 0.0
    val isValid = partName.trim().isNotEmpty() && parsedPrice > 0.0

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(CardGray, RoundedCornerShape(10.dp))
            .border(1.5.dp, ActionBlue, RoundedCornerShape(10.dp))
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Text(
            text = "+ Quick Add New Part: \"${partName.trim()}\"",
            fontWeight = FontWeight.Bold,
            fontSize = 14.sp,
            color = ActionBlue,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis
        )

        // Quality Selector Chips (GEN / OEM / LOC)
        FlowRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            PartQuality.values().forEach { q ->
                GarageSelectChip(
                    text = q.shortTag,
                    selected = selectedQuality == q.name,
                    onClick = { selectedQuality = q.name }
                )
            }
        }

        // Quantity (- 1 +) & Unit Price (Rs.) Row
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Quantity Stepper
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .background(BgWhite, RoundedCornerShape(8.dp))
                    .border(1.dp, BorderGray, RoundedCornerShape(8.dp))
                    .padding(horizontal = 4.dp)
            ) {
                IconButton(
                    onClick = { if (qty > 1) qty-- },
                    modifier = Modifier.size(36.dp)
                ) {
                    Text("-", fontSize = 18.sp, fontWeight = FontWeight.Bold, color = TextBlack)
                }
                Text(
                    text = "$qty",
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Bold,
                    color = TextBlack,
                    maxLines = 1,
                    softWrap = false,
                    modifier = Modifier.padding(horizontal = 8.dp)
                )
                IconButton(
                    onClick = { qty++ },
                    modifier = Modifier.size(36.dp)
                ) {
                    Text("+", fontSize = 18.sp, fontWeight = FontWeight.Bold, color = TextBlack)
                }
            }

            // Unit Price Input
            OutlinedTextField(
                value = priceText,
                onValueChange = { priceText = it },
                label = { Text("Unit Price (Rs.) *", maxLines = 1, overflow = TextOverflow.Ellipsis) },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                singleLine = true,
                modifier = Modifier
                    .weight(1f)
                    .bringIntoViewOnFocus()
            )
        }

        Button(
            enabled = isValid,
            onClick = { onSaveAndAdd(partName.trim(), selectedQuality, qty, parsedPrice) },
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 46.dp),
            shape = RoundedCornerShape(8.dp),
            colors = ButtonDefaults.buttonColors(containerColor = ActionBlue)
        ) {
            Text(
                text = "SAVE TO CATALOG & ADD",
                fontWeight = FontWeight.Bold,
                fontSize = 13.sp,
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

// =========================================================================
// SCREEN 1: DASHBOARD & ACTIVE JOBS (WITH QUICK PARTS SALE BUTTON)
// =========================================================================
@Composable
fun DashboardScreen(
    viewModel: GarageViewModel,
    onNewBikeClick: () -> Unit,
    onCounterSaleClick: () -> Unit = {},
    onBikeHistoryClick: () -> Unit = {},
    onCreditBillsClick: () -> Unit = {},
    onPartsCatalogClick: () -> Unit = {},
    onOpenJobClick: (String) -> Unit
) {
    val context = LocalContext.current
    val jobs by viewModel.jobCards.collectAsState()
    val bills by viewModel.bills.collectAsState()

    var activeJobSearch by remember { mutableStateOf("") }

    val activeJobs = remember(jobs) {
        jobs.filter { it.status != JobStatus.COMPLETED.name }
            .sortedByDescending { it.createdAt }
    }

    val filteredActiveJobs = remember(activeJobs, activeJobSearch) {
        if (activeJobSearch.isBlank()) {
            activeJobs
        } else {
            val q = activeJobSearch.trim()
            activeJobs.filter { job ->
                matchesBikeNumberSearch(job.bikeNumber, q) ||
                        job.jobNumber.contains(q, ignoreCase = true) ||
                        job.bikeModel.contains(q, ignoreCase = true) ||
                        job.customerName.contains(q, ignoreCase = true) ||
                        job.customerPhone.contains(q, ignoreCase = true) ||
                        job.technician.contains(q, ignoreCase = true)
            }
        }
    }

    val startOfDay = Calendar.getInstance().apply {
        set(Calendar.HOUR_OF_DAY, 0)
        set(Calendar.MINUTE, 0)
        set(Calendar.SECOND, 0)
    }.timeInMillis
    val todayBills = bills.filter { it.createdAt >= startOfDay }
    val todayTotal = todayBills.sumOf { it.grandTotal }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(BgWhite)
            .imePadding(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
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
                        text = GarageConstants.GARAGE_NAME,
                        fontSize = 22.sp,
                        fontWeight = FontWeight.Bold,
                        color = TextBlack,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "${GarageConstants.GARAGE_ADDRESS} • Tel: ${GarageConstants.GARAGE_PHONE}",
                        fontSize = 12.sp,
                        color = TextMuted,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                OutlinedButton(
                    onClick = onPartsCatalogClick,
                    shape = RoundedCornerShape(8.dp),
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp)
                ) {
                    Text(
                        text = "Parts Catalog",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        color = ActionBlue,
                        maxLines = 1,
                        softWrap = false
                    )
                }
            }
        }

        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .background(CardGray, RoundedCornerShape(8.dp))
                        .border(1.dp, BorderGray, RoundedCornerShape(8.dp))
                        .padding(14.dp)
                ) {
                    Column {
                        Text(
                            text = "TODAY'S BILLS",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            color = TextMuted,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = "Rs. ${String.format(Locale.US, "%,.0f", todayTotal)}",
                            fontSize = 20.sp,
                            fontWeight = FontWeight.Bold,
                            color = TextBlack,
                            maxLines = 1,
                            softWrap = false,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "${todayBills.size} completed",
                            fontSize = 12.sp,
                            color = TextMuted,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .background(CardGray, RoundedCornerShape(8.dp))
                        .border(1.dp, BorderGray, RoundedCornerShape(8.dp))
                        .padding(14.dp)
                ) {
                    Column {
                        Text(
                            text = "ACTIVE BIKES",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            color = TextMuted,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = "${activeJobs.size}",
                            fontSize = 20.sp,
                            fontWeight = FontWeight.Bold,
                            color = TextBlack,
                            maxLines = 1,
                            softWrap = false
                        )
                        Text(
                            text = "In garage now",
                            fontSize = 12.sp,
                            color = TextMuted,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }

        item {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                PrimaryActionButton(
                    text = "+ NEW BIKE JOB CARD",
                    onClick = onNewBikeClick
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    SecondaryOutlineButton(
                        text = "+ PARTS SALE",
                        onClick = onCounterSaleClick,
                        modifier = Modifier.weight(1f)
                    )
                    SecondaryOutlineButton(
                        text = "BIKE HISTORY",
                        onClick = onBikeHistoryClick,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }

        item {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "ACTIVE JOBS (${filteredActiveJobs.size})",
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold,
                    color = TextBlack
                )

                OutlinedTextField(
                    value = activeJobSearch,
                    onValueChange = { activeJobSearch = it },
                    placeholder = { Text("Search Bike No, Job #, Name or Phone...", maxLines = 1, overflow = TextOverflow.Ellipsis) },
                    leadingIcon = {
                        Icon(Icons.Default.Search, contentDescription = "Search", tint = TextMuted)
                    },
                    trailingIcon = {
                        if (activeJobSearch.isNotEmpty()) {
                            IconButton(onClick = { activeJobSearch = "" }) {
                                Icon(Icons.Default.Clear, contentDescription = "Clear", tint = TextMuted)
                            }
                        }
                    },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .bringIntoViewOnFocus()
                )
            }
        }

        if (filteredActiveJobs.isEmpty()) {
            item {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(1.dp, BorderGray, RoundedCornerShape(8.dp))
                        .padding(24.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = if (activeJobs.isEmpty()) {
                            "No active bikes. Tap '+ NEW BIKE JOB CARD' to start."
                        } else {
                            "No active bike matching '$activeJobSearch'."
                        },
                        color = TextMuted
                    )
                }
            }
        } else {
            items(filteredActiveJobs) { job ->
                val techSuffix = if (job.technician.isNotBlank()) "  •  Tech: ${job.technician}" else ""
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(CardGray, RoundedCornerShape(8.dp))
                        .border(1.5.dp, BorderGray, RoundedCornerShape(8.dp))
                        .clickable { onOpenJobClick(job.id) }
                        .padding(14.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = formatBikeNumberForPrint(job.bikeNumber),
                            fontSize = 19.sp,
                            fontWeight = FontWeight.Bold,
                            color = TextBlack,
                            maxLines = 1,
                            softWrap = false,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier
                                .weight(1f)
                                .padding(end = 8.dp)
                        )
                        Text(
                            text = job.jobNumber,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold,
                            color = TextMuted,
                            maxLines = 1,
                            softWrap = false
                        )
                    }
                    Text(
                        text = "${job.bikeModel}$techSuffix",
                        fontSize = 14.sp,
                        color = TextBlack,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (job.complaints.isNotEmpty()) {
                        Text(
                            text = "Work: ${job.complaints.joinToString(", ")}",
                            fontSize = 13.sp,
                            color = TextMuted,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Spacer(Modifier.height(10.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Total: Rs. ${String.format(Locale.US, "%,.2f", job.grandTotal)}",
                            fontWeight = FontWeight.Bold,
                            fontSize = 16.sp,
                            color = TextBlack,
                            maxLines = 1,
                            softWrap = false,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier
                                .weight(1f)
                                .padding(end = 8.dp)
                        )
                        if (job.customerPhone.isNotBlank()) {
                            CallCustomerButton(
                                phoneNumber = job.customerPhone,
                                label = "Call",
                                onClick = { CustomerCommsHelper.callCustomer(context, job.customerPhone) }
                            )
                        }
                    }
                }
            }
        }
    }
}

// =========================================================================
// SCREEN 2: NEW BIKE INTAKE FORM (SMART TOP CHIPS + AUTO-SUGGEST DROPDOWNS)
// =========================================================================
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun NewBikeIntakeScreen(
    viewModel: GarageViewModel,
    onBack: () -> Unit,
    onJobCreated: (String) -> Unit,
    onViewBikeHistory: (String) -> Unit = {}
) {
    val savedModelsState by viewModel.savedBikeModels.collectAsState()
    val savedIssuesState by viewModel.savedWorkIssues.collectAsState()

    val allBikeModels = remember(savedModelsState) { viewModel.getMergedBikeModels() }
    val topBikeModelChips = remember(allBikeModels) { allBikeModels.take(8).map { it.name } }

    val allWorkIssues = remember(savedIssuesState) { viewModel.getMergedWorkIssues() }

    var bikeNumber by remember { mutableStateOf("") }
    var selectedModel by remember { mutableStateOf(topBikeModelChips.firstOrNull() ?: "Bajaj Pulsar 150") }
    var customBikeModel by remember { mutableStateOf("") }
    var customerName by remember { mutableStateOf("") }
    var customerPhone by remember { mutableStateOf("") }
    var technician by remember { mutableStateOf("") }
    var selectedComplaints by remember { mutableStateOf<List<String>>(emptyList()) }
    var issueInput by remember { mutableStateOf("") }

    val visibleIssueChips = remember(allWorkIssues, selectedComplaints) {
        val top8 = allWorkIssues.take(8).map { it.name }
        (top8 + selectedComplaints).distinct()
    }

    val modelSuggestions = remember(customBikeModel, allBikeModels) {
        if (customBikeModel.isBlank()) emptyList()
        else allBikeModels.filter {
            it.name.contains(customBikeModel.trim(), ignoreCase = true) &&
                    !it.name.equals(customBikeModel.trim(), ignoreCase = true)
        }.take(5)
    }

    val issueSuggestions = remember(issueInput, allWorkIssues, selectedComplaints) {
        if (issueInput.isBlank()) emptyList()
        else allWorkIssues.filter {
            it.name.contains(issueInput.trim(), ignoreCase = true) &&
                    !selectedComplaints.any { sel -> sel.equals(it.name, ignoreCase = true) }
        }.take(5)
    }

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
                text = "New Bike Intake",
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
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                val allBills by viewModel.bills.collectAsState()
                val pastBillsForBike = remember(allBills, bikeNumber) {
                    val normalizedInput = bikeNumber.uppercase(Locale.getDefault())
                        .replace(Regex("[^A-Z0-9]"), "")
                    if (normalizedInput.length < 4) emptyList()
                    else allBills.filter {
                        val normalizedSaved = it.bikeNumber.uppercase(Locale.getDefault())
                            .replace(Regex("[^A-Z0-9]"), "")
                        normalizedSaved == normalizedInput
                    }.sortedByDescending { it.createdAt }
                }

                OutlinedTextField(
                    value = bikeNumber,
                    onValueChange = { input ->
                        bikeNumber = input.uppercase()
                        val match = viewModel.findPreviousBikeInfo(input)
                        if (match != null) {
                            if (topBikeModelChips.any { it.equals(match.first, ignoreCase = true) }) {
                                selectedModel = topBikeModelChips.first { it.equals(match.first, ignoreCase = true) }
                            } else {
                                selectedModel = "Other / Universal"
                                customBikeModel = match.first
                            }
                            if (customerPhone.isBlank()) customerPhone = match.second
                        }
                    },
                    label = { Text("Bike Number (e.g. WP BBD-4521) *", maxLines = 1, overflow = TextOverflow.Ellipsis) },
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Characters),
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .bringIntoViewOnFocus()
                )

                // Live Previous Service History Preview Card
                if (pastBillsForBike.isNotEmpty()) {
                    val lastBill = pastBillsForBike.first()
                    val lastDate = java.text.SimpleDateFormat("dd MMM yyyy", Locale.getDefault())
                        .format(Date(lastBill.createdAt))
                    val lastItemsSummary = lastBill.items.take(3).joinToString(", ") { it.name }

                    Spacer(Modifier.height(8.dp))
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(CardGray, RoundedCornerShape(8.dp))
                            .border(1.5.dp, ActionBlue, RoundedCornerShape(8.dp))
                            .clickable { onViewBikeHistory(bikeNumber.trim()) }
                            .padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = "RETURNING BIKE (${pastBillsForBike.size} Past Visits)",
                                fontWeight = FontWeight.Bold,
                                fontSize = 12.sp,
                                color = ActionBlue,
                                modifier = Modifier.weight(1f)
                            )
                            Text(
                                text = "View All >",
                                fontWeight = FontWeight.Bold,
                                fontSize = 12.sp,
                                color = ActionBlue,
                                softWrap = false
                            )
                        }
                        Text(
                            text = "Last Visit: $lastDate • Rs. ${String.format(Locale.US, "%,.0f", lastBill.grandTotal)}",
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 13.sp,
                            color = TextBlack
                        )
                        if (lastItemsSummary.isNotBlank()) {
                            Text(
                                text = "Last Work: $lastItemsSummary",
                                fontSize = 12.sp,
                                color = TextMuted,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
            item {
                OutlinedTextField(
                    value = customerPhone,
                    onValueChange = { customerPhone = it },
                    label = { Text("Customer Mobile Number (for Call & SMS) *", maxLines = 1, overflow = TextOverflow.Ellipsis) },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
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
                    label = { Text("Customer Name (Optional)", maxLines = 1, overflow = TextOverflow.Ellipsis) },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .bringIntoViewOnFocus()
                )
            }

            item {
                Text("Select Bike Model (Top Used):", fontWeight = FontWeight.Bold, fontSize = 14.sp, color = TextBlack)
                Spacer(Modifier.height(6.dp))
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    (topBikeModelChips + "Other / Universal").forEach { model ->
                        FilterChip(
                            selected = selectedModel == model,
                            onClick = { selectedModel = model },
                            label = { Text(model, fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis) }
                        )
                    }
                }

                if (selectedModel == "Other / Universal") {
                    Spacer(Modifier.height(8.dp))
                    OutlinedTextField(
                        value = customBikeModel,
                        onValueChange = { customBikeModel = it },
                        label = { Text("Type or Pick Saved Bike Model (e.g. Kawasaki)...", maxLines = 1, overflow = TextOverflow.Ellipsis) },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .bringIntoViewOnFocus()
                    )
                    if (modelSuggestions.isNotEmpty()) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(CardGray, RoundedCornerShape(8.dp))
                                .border(1.dp, BorderGray, RoundedCornerShape(8.dp))
                        ) {
                            modelSuggestions.forEach { sug ->
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable { customBikeModel = sug.name }
                                        .padding(horizontal = 12.dp, vertical = 10.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = sug.name,
                                        fontWeight = FontWeight.SemiBold,
                                        color = TextBlack,
                                        modifier = Modifier
                                            .weight(1f)
                                            .padding(end = 8.dp),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text("Tap to select", fontSize = 12.sp, color = ActionBlue, softWrap = false)
                                }
                                Divider(color = BorderGray)
                            }
                        }
                    }
                }
            }

            item {
                Text("What's the Work / Issue? (Top Used):", fontWeight = FontWeight.Bold, fontSize = 14.sp, color = TextBlack)
                Spacer(Modifier.height(6.dp))
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    visibleIssueChips.forEach { issue ->
                        val isSelected = selectedComplaints.contains(issue)
                        FilterChip(
                            selected = isSelected,
                            onClick = {
                                selectedComplaints = if (isSelected) {
                                    selectedComplaints - issue
                                } else {
                                    selectedComplaints + issue
                                }
                            },
                            leadingIcon = if (isSelected) {
                                { Icon(Icons.Default.Check, contentDescription = null, modifier = Modifier.size(16.dp)) }
                            } else null,
                            label = { Text(issue, fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis) }
                        )
                    }
                }

                Spacer(Modifier.height(8.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedTextField(
                        value = issueInput,
                        onValueChange = { issueInput = it },
                        label = { Text("Search or Add Issue (e.g. HL Light)...", maxLines = 1, overflow = TextOverflow.Ellipsis) },
                        singleLine = true,
                        modifier = Modifier
                            .weight(1f)
                            .bringIntoViewOnFocus()
                    )
                    if (issueInput.isNotBlank()) {
                        Button(
                            onClick = {
                                val clean = issueInput.trim()
                                if (!selectedComplaints.any { it.equals(clean, ignoreCase = true) }) {
                                    selectedComplaints = selectedComplaints + clean
                                }
                                issueInput = ""
                            },
                            shape = RoundedCornerShape(8.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = ActionBlue)
                        ) {
                            Text("Add", fontWeight = FontWeight.Bold, softWrap = false)
                        }
                    }
                }

                if (issueSuggestions.isNotEmpty()) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(CardGray, RoundedCornerShape(8.dp))
                            .border(1.dp, BorderGray, RoundedCornerShape(8.dp))
                    ) {
                        issueSuggestions.forEach { sug ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        selectedComplaints = selectedComplaints + sug.name
                                        issueInput = ""
                                    }
                                    .padding(horizontal = 12.dp, vertical = 10.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = sug.name,
                                    fontWeight = FontWeight.SemiBold,
                                    color = TextBlack,
                                    modifier = Modifier
                                        .weight(1f)
                                        .padding(end = 8.dp),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text("+ Select", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = ActionBlue, softWrap = false)
                            }
                            Divider(color = BorderGray)
                        }
                    }
                }
            }

            item {
                Text("Assigned Technician (Optional):", fontWeight = FontWeight.Bold, fontSize = 14.sp, color = TextBlack)
                Spacer(Modifier.height(6.dp))
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    GarageConstants.TECHNICIANS.forEach { tech ->
                        val isSelected = technician == tech
                        FilterChip(
                            selected = isSelected,
                            onClick = {
                                technician = if (isSelected) "" else tech
                            },
                            label = { Text(tech, fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis) }
                        )
                    }
                }
            }
        }

        Spacer(Modifier.height(10.dp))

        PrimaryActionButton(
            text = "SAVE JOB CARD",
            enabled = bikeNumber.isNotBlank(),
            onClick = {
                val finalBikeModel = if (selectedModel == "Other / Universal" && customBikeModel.isNotBlank()) {
                    customBikeModel.trim()
                } else {
                    selectedModel
                }
                val allComplaints = buildList {
                    addAll(selectedComplaints)
                    if (issueInput.isNotBlank()) add(issueInput.trim())
                }
                viewModel.createNewJobCard(
                    bikeNumber = bikeNumber,
                    bikeModel = finalBikeModel,
                    customerName = customerName,
                    customerPhone = customerPhone,
                    technician = technician,
                    complaints = allComplaints
                )
                onBack()
            }
        )
    }
}

// =========================================================================
// SCREEN 3: JOB DETAIL (SMART SERVICES & INLINE QUICK-ADD SPARE PARTS)
// =========================================================================
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun JobDetailScreen(
    jobId: String,
    viewModel: GarageViewModel,
    onBack: () -> Unit,
    onProceedToBill: (Bill) -> Unit
) {
    val context = LocalContext.current
    val jobs by viewModel.jobCards.collectAsState()
    val allCatalogParts by viewModel.catalogParts.collectAsState()
    val savedServicesState by viewModel.savedServices.collectAsState()
    val job = jobs.find { it.id == jobId } ?: return

    val allMergedServices = remember(savedServicesState) { viewModel.getMergedServices() }
    val topServiceChips = remember(allMergedServices) { allMergedServices.take(8) }

    var serviceSearch by remember { mutableStateOf("") }
    var showAddServiceDialog by remember { mutableStateOf(false) }
    var prefillServicePrice by remember { mutableStateOf("") }

    var partSearch by remember { mutableStateOf("") }
    var showAddPartDialog by remember { mutableStateOf(false) }

    var paymentStatus by remember { mutableStateOf("PAID") }
    var paymentMethod by remember { mutableStateOf("Cash") }

    val serviceSuggestions = remember(serviceSearch, allMergedServices) {
        if (serviceSearch.isBlank()) emptyList()
        else allMergedServices.filter {
            it.name.contains(serviceSearch.trim(), ignoreCase = true)
        }.take(5)
    }

    val sortedParts = remember(allCatalogParts, job.bikeModel, partSearch) {
        viewModel.getSmartSortedParts(job.bikeModel, partSearch)
    }

    val partsInJob = job.items.filter { it.isPart }
    val servicesInJob = job.items.filter { !it.isPart }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(BgWhite)
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(16.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .weight(1f)
                    .padding(end = 8.dp)
            ) {
                IconButton(onClick = onBack) {
                    Icon(Icons.Default.ArrowBack, contentDescription = "Back", tint = TextBlack)
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = formatBikeNumberForPrint(job.bikeNumber),
                        fontSize = 19.sp,
                        fontWeight = FontWeight.Bold,
                        color = TextBlack,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = job.bikeModel,
                        fontSize = 13.sp,
                        color = TextMuted,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            if (job.customerPhone.isNotBlank()) {
                CallCustomerButton(
                    phoneNumber = job.customerPhone,
                    label = "Call",
                    onClick = { CustomerCommsHelper.callCustomer(context, job.customerPhone) }
                )
            }
        }

        LazyColumn(
            modifier = Modifier
                .weight(1f)
                .imePadding(),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Section A: Top 8 Services Chips + Search/Add Popup
            item {
                Text("1. TAP SERVICES / LABOR (Top Used):", fontWeight = FontWeight.Bold, fontSize = 14.sp, color = TextBlack)
                Spacer(Modifier.height(6.dp))
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    topServiceChips.forEach { srv ->
                        val isSelected = servicesInJob.any { it.name.equals(srv.name, ignoreCase = true) }
                        GarageSelectChip(
                            text = "${srv.name} (${srv.defaultPrice.toInt()})",
                            selected = isSelected,
                            onClick = {
                                val updated = job.items.toMutableList()
                                if (isSelected) {
                                    updated.removeAll { !it.isPart && it.name.equals(srv.name, ignoreCase = true) }
                                } else {
                                    updated.add(
                                        LineItem(
                                            id = UUID.randomUUID().toString(),
                                            name = srv.name,
                                            isPart = false,
                                            quantity = 1,
                                            unitPrice = srv.defaultPrice
                                        )
                                    )
                                }
                                viewModel.updateJobItems(job, updated)
                            }
                        )
                    }
                }

                Spacer(Modifier.height(8.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedTextField(
                        value = serviceSearch,
                        onValueChange = { serviceSearch = it },
                        placeholder = { Text("Search or type custom service...", maxLines = 1, overflow = TextOverflow.Ellipsis) },
                        singleLine = true,
                        modifier = Modifier
                            .weight(1f)
                            .bringIntoViewOnFocus()
                    )
                    Button(
                        onClick = {
                            val clean = serviceSearch.trim()
                            val existingSrv = allMergedServices.find { it.name.equals(clean, ignoreCase = true) }
                            prefillServicePrice = existingSrv?.defaultPrice?.toInt()?.toString() ?: ""
                            showAddServiceDialog = true
                        },
                        shape = RoundedCornerShape(8.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = ActionBlue)
                    ) {
                        Text("Add", fontWeight = FontWeight.Bold, softWrap = false)
                    }
                }

                if (serviceSuggestions.isNotEmpty()) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(CardGray, RoundedCornerShape(8.dp))
                            .border(1.dp, BorderGray, RoundedCornerShape(8.dp))
                    ) {
                        serviceSuggestions.forEach { sug ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        val updated = job.items.toMutableList()
                                        updated.add(
                                            LineItem(
                                                id = UUID.randomUUID().toString(),
                                                name = sug.name,
                                                isPart = false,
                                                quantity = 1,
                                                unitPrice = sug.defaultPrice
                                            )
                                        )
                                        viewModel.updateJobItems(job, updated)
                                        serviceSearch = ""
                                    }
                                    .padding(horizontal = 12.dp, vertical = 10.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = sug.name,
                                    fontWeight = FontWeight.SemiBold,
                                    color = TextBlack,
                                    modifier = Modifier
                                        .weight(1f)
                                        .padding(end = 8.dp),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "Rs. ${sug.defaultPrice.toInt()}  + Add",
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = ActionBlue,
                                    softWrap = false
                                )
                            }
                            Divider(color = BorderGray)
                        }
                    }
                }
            }

            // Section B: Smart Parts Search & Inline Quick-Add
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "2. ADD SPARE PARTS (${allCatalogParts.size} saved):",
                        fontWeight = FontWeight.Bold,
                        fontSize = 14.sp,
                        color = TextBlack,
                        modifier = Modifier
                            .weight(1f)
                            .padding(end = 8.dp),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    TextButton(onClick = { showAddPartDialog = true }) {
                        Icon(Icons.Default.Add, contentDescription = null, tint = ActionBlue)
                        Text("New Part", color = ActionBlue, fontWeight = FontWeight.Bold, softWrap = false)
                    }
                }
                OutlinedTextField(
                    value = partSearch,
                    onValueChange = { partSearch = it },
                    placeholder = { Text("Search or type new part (Caliper ring, Oil...)", maxLines = 1, overflow = TextOverflow.Ellipsis) },
                    trailingIcon = {
                        if (partSearch.isNotEmpty()) {
                            IconButton(onClick = { partSearch = "" }) {
                                Icon(Icons.Default.Clear, contentDescription = "Clear", tint = TextMuted)
                            }
                        }
                    },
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
                                        viewModel.addPartAndAutoSave(job, part.name, part.quality, 1, part.unitPrice)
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
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text("+ TAP TO ADD", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = ActionBlue, softWrap = false)
                                    Icon(
                                        Icons.Default.ContentCopy,
                                        contentDescription = "Duplicate variant",
                                        tint = TextMuted,
                                        modifier = Modifier
                                            .size(16.dp)
                                            .clickable { viewModel.duplicatePartVariant(part) }
                                    )
                                }
                            }
                        }
                    }
                }

                // If typed part is not in catalog, show instant inline Quick-Add card right below!
                if (partSearch.isNotBlank() && sortedParts.none { it.name.equals(partSearch.trim(), ignoreCase = true) }) {
                    if (sortedParts.isNotEmpty()) Spacer(Modifier.height(8.dp))
                    QuickInlineNewPartCard(
                        partName = partSearch,
                        onSaveAndAdd = { name, quality, qty, price ->
                            viewModel.addPartAndAutoSave(job, name, quality, qty, price)
                            partSearch = ""
                        }
                    )
                }
            }

            // Section C: Added Spare Parts Only
            if (partsInJob.isNotEmpty()) {
                item {
                    Text("ADDED SPARE PARTS (${partsInJob.size}):", fontWeight = FontWeight.Bold, fontSize = 14.sp, color = TextBlack)
                }
                items(partsInJob) { item ->
                    LineItemEditableRow(
                        item = item,
                        onQuantityChange = { newQty ->
                            val updated = job.items.map { if (it.id == item.id) it.copy(quantity = newQty) else it }
                            viewModel.updateJobItems(job, updated)
                        },
                        onPriceChange = { newPrice ->
                            val updated = job.items.map { if (it.id == item.id) it.copy(unitPrice = newPrice) else it }
                            viewModel.updateJobItems(job, updated)
                        },
                        onRemove = {
                            val updated = job.items.filterNot { it.id == item.id }
                            viewModel.updateJobItems(job, updated)
                        }
                    )
                }
            }

            // Section D: Added Services & Labor Only
            if (servicesInJob.isNotEmpty()) {
                item {
                    Text("ADDED SERVICES & LABOR (${servicesInJob.size}):", fontWeight = FontWeight.Bold, fontSize = 14.sp, color = TextBlack)
                }
                items(servicesInJob) { item ->
                    LineItemEditableRow(
                        item = item,
                        onQuantityChange = {},
                        onPriceChange = { newPrice ->
                            val updated = job.items.map { if (it.id == item.id) it.copy(unitPrice = newPrice) else it }
                            viewModel.updateJobItems(job, updated)
                        },
                        onRemove = {
                            val updated = job.items.filterNot { it.id == item.id }
                            viewModel.updateJobItems(job, updated)
                        }
                    )
                }
            }

            // Section E: Payment Status & Method Selector
            item {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(CardGray, RoundedCornerShape(8.dp))
                        .border(1.dp, BorderGray, RoundedCornerShape(8.dp))
                        .padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text("PAYMENT STATUS:", fontWeight = FontWeight.Bold, fontSize = 14.sp, color = TextBlack)
                    FlowRow(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        GarageSelectChip(
                            text = "PAID",
                            selected = paymentStatus == "PAID",
                            onClick = { paymentStatus = "PAID" }
                        )
                        GarageSelectChip(
                            text = "UNPAID (Credit)",
                            selected = paymentStatus == "UNPAID",
                            onClick = { paymentStatus = "UNPAID" }
                        )
                    }

                    if (paymentStatus == "PAID") {
                        Text("PAYMENT METHOD:", fontWeight = FontWeight.Bold, fontSize = 14.sp, color = TextBlack)
                        FlowRow(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            listOf("Cash", "Card", "Bank Transfer").forEach { method ->
                                GarageSelectChip(
                                    text = method,
                                    selected = paymentMethod == method,
                                    onClick = { paymentMethod = method }
                                )
                            }
                        }
                    }
                }
            }
        }

        Divider(color = BorderGray, thickness = 1.dp)
        Spacer(Modifier.height(8.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "TOTAL BILL:",
                fontSize = 16.sp,
                fontWeight = FontWeight.Bold,
                color = TextBlack,
                softWrap = false
            )
            Text(
                text = "Rs. ${String.format(Locale.US, "%,.2f", job.grandTotal)}",
                fontSize = 22.sp,
                fontWeight = FontWeight.Bold,
                color = TextBlack,
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Ellipsis
            )
        }
        Spacer(Modifier.height(8.dp))
        PrimaryActionButton(
            text = "COMPLETE JOB & GENERATE BILL",
            enabled = job.items.isNotEmpty(),
            onClick = {
                val bill = viewModel.generateBillFromJob(
                    context = context,
                    job = job,
                    paymentStatus = paymentStatus,
                    paymentMethod = paymentMethod,
                    sendAutoJobReadySms = true
                )
                onProceedToBill(bill)
            }
        )
    }

    if (showAddServiceDialog) {
        AddCustomServiceDialog(
            defaultName = serviceSearch.trim(),
            defaultPrice = prefillServicePrice,
            onDismiss = { showAddServiceDialog = false },
            onConfirm = { srvName, srvPrice ->
                val updated = job.items.toMutableList()
                updated.add(
                    LineItem(
                        id = UUID.randomUUID().toString(),
                        name = srvName,
                        isPart = false,
                        quantity = 1,
                        unitPrice = srvPrice
                    )
                )
                viewModel.updateJobItems(job, updated)
                serviceSearch = ""
                showAddServiceDialog = false
            }
        )
    }

    if (showAddPartDialog) {
        AddCustomPartDialog(
            defaultName = partSearch,
            onDismiss = { showAddPartDialog = false },
            onConfirm = { name, quality, qty, price ->
                viewModel.addPartAndAutoSave(job, name, quality, qty, price)
                partSearch = ""
            }
        )
    }
}

@Composable
fun AddCustomServiceDialog(
    defaultName: String,
    defaultPrice: String,
    onDismiss: () -> Unit,
    onConfirm: (String, Double) -> Unit
) {
    var name by remember { mutableStateOf(defaultName) }
    var priceText by remember { mutableStateOf(defaultPrice) }

    val parsedPrice = priceText.toDoubleOrNull() ?: 0.0
    val isValid = name.isNotBlank() && parsedPrice > 0.0

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text("Add Service / Labor Charge", fontWeight = FontWeight.Bold, color = TextBlack)
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Service / Repair Name *", maxLines = 1, overflow = TextOverflow.Ellipsis) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = priceText,
                    onValueChange = { priceText = it },
                    label = { Text("Charge / Price (Rs.) *", maxLines = 1, overflow = TextOverflow.Ellipsis) },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Text(
                    text = "This service & price will be saved automatically for future jobs.",
                    fontSize = 12.sp,
                    color = TextMuted
                )
            }
        },
        confirmButton = {
            Button(
                enabled = isValid,
                onClick = { onConfirm(name.trim(), parsedPrice) },
                colors = ButtonDefaults.buttonColors(containerColor = ActionBlue)
            ) {
                Text("SAVE & ADD", fontWeight = FontWeight.Bold, softWrap = false)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel", color = TextMuted)
            }
        }
    )
}

// =========================================================================
// SCREEN 4: BILL RECEIPT & DUAL-COPY PRINT + CALL + WHATSAPP PDF / SMS
// =========================================================================
@Composable
fun BillReceiptScreen(
    bill: Bill,
    viewModel: GarageViewModel,
    onBack: () -> Unit = {},
    onDone: () -> Unit
) {
    val context = LocalContext.current
    var printOfficeCopy by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(BgWhite)
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        // Top Header with Back Arrow
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onBack) {
                Icon(Icons.Default.ArrowBack, contentDescription = "Back", tint = TextBlack)
            }
            Text(
                text = "BILL GENERATED: ${bill.billNumber}",
                fontSize = 20.sp,
                fontWeight = FontWeight.Bold,
                color = TextBlack,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
        }

        LazyColumn(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .background(CardGray, RoundedCornerShape(8.dp))
                .border(1.dp, BorderGray, RoundedCornerShape(8.dp))
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            item {
                Text(GarageConstants.GARAGE_NAME, fontWeight = FontWeight.Bold, fontSize = 17.sp, color = TextBlack)
                Text(GarageConstants.GARAGE_ADDRESS, fontSize = 13.sp, color = TextMuted)
                Text("Garage Tel: ${GarageConstants.GARAGE_PHONE}", fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = TextBlack)
                Spacer(Modifier.height(4.dp))
                Divider(color = BorderGray)
            }

            item {
                val vehicleDisplay = if (bill.bikeNumber == "COUNTER SALE" || bill.bikeNumber.isBlank()) {
                    "Sale Type: COUNTER SALE (Spare Parts)"
                } else {
                    val formattedBikeNo = formatBikeNumberForPrint(bill.bikeNumber)
                    "Bike: $formattedBikeNo (${bill.bikeModel})"
                }
                Text(vehicleDisplay, fontWeight = FontWeight.Bold, fontSize = 15.sp, color = TextBlack)
                if (bill.customerName.isNotBlank()) {
                    Text("Customer Name: ${bill.customerName}", fontSize = 14.sp, color = TextBlack)
                }
                if (bill.customerPhone.isNotBlank()) {
                    Text("Customer Mobile: ${bill.customerPhone}", fontSize = 14.sp, color = TextBlack)
                }
                Spacer(Modifier.height(4.dp))
                Divider(color = BorderGray)
            }

            items(bill.items) { item ->
                val displayName = if (item.isPart) "${item.name} x${item.quantity}" else item.name
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = displayName,
                        fontSize = 14.sp,
                        color = TextBlack,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier
                            .weight(1f)
                            .padding(end = 8.dp)
                    )
                    Text(
                        text = "Rs. ${String.format(Locale.US, "%,.2f", item.lineTotal)}",
                        fontSize = 14.sp,
                        color = TextBlack,
                        softWrap = false
                    )
                }
            }

            item {
                Divider(color = BorderGray)
                Spacer(Modifier.height(4.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("TOTAL AMOUNT:", fontWeight = FontWeight.Bold, fontSize = 17.sp, color = TextBlack, softWrap = false)
                    Text(
                        text = "Rs. ${String.format(Locale.US, "%,.2f", bill.grandTotal)}",
                        fontWeight = FontWeight.Bold,
                        fontSize = 17.sp,
                        color = TextBlack,
                        softWrap = false
                    )
                }
                Spacer(Modifier.height(6.dp))
                val statusDisplay = if (bill.paymentStatus == "PAID") {
                    "Payment Status: PAID (${bill.paymentMethod})"
                } else {
                    "*** UNPAID BILL ***"
                }
                Text(
                    text = statusDisplay,
                    fontWeight = FontWeight.Bold,
                    fontSize = 15.sp,
                    color = TextBlack
                )
            }
        }

        if (bill.customerPhone.isNotBlank()) {
            CallCustomerButton(
                phoneNumber = bill.customerPhone,
                label = "Call Customer (Job Ready)",
                onClick = { CustomerCommsHelper.callCustomer(context, bill.customerPhone) },
                modifier = Modifier.fillMaxWidth()
            )
        }

        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxWidth()
                .clickable { printOfficeCopy = !printOfficeCopy }
        ) {
            Checkbox(
                checked = printOfficeCopy,
                onCheckedChange = { printOfficeCopy = it }
            )
            Text(
                text = "Print Garage/Office Copy too (2 Copies)",
                fontSize = 14.sp,
                fontWeight = FontWeight.SemiBold,
                color = TextBlack,
                modifier = Modifier.weight(1f),
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }

        PrimaryActionButton(
            text = if (printOfficeCopy) "PRINT BILL (CUSTOMER + OFFICE)" else "PRINT BILL (CUSTOMER ONLY)",
            onClick = { viewModel.printThermalBill(context, bill, printOfficeCopy) }
        )

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Button(
                onClick = { QuotationPdfGenerator.generateAndShareBillPdf(context, bill) },
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = 48.dp),
                shape = RoundedCornerShape(8.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = Color(0xFF16A34A),
                    contentColor = Color.White
                )
            ) {
                Text(
                    text = "WhatsApp Bill PDF",
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    softWrap = false,
                    overflow = TextOverflow.Ellipsis
                )
            }

            SecondaryOutlineButton(
                text = "Normal SMS Bill",
                onClick = { CustomerCommsHelper.sendAutoBillSms(context, bill) },
                modifier = Modifier.weight(1f)
            )
        }

        TextButton(
            onClick = onDone,
            modifier = Modifier.fillMaxWidth()
        ) {
            Text("BACK TO HOME", fontWeight = FontWeight.Bold, color = TextBlack, softWrap = false)
        }
    }
}