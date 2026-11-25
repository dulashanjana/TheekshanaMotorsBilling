package com.example.theekshanamotorsbilling.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.theekshanamotorsbilling.model.*
import com.example.theekshanamotorsbilling.viewmodel.GarageViewModel
import java.util.Locale
import java.util.UUID

@Composable
fun CounterSaleScreen(
    viewModel: GarageViewModel,
    onBack: () -> Unit,
    onProceedToBill: (Bill) -> Unit
) {
    val context = LocalContext.current
    val allCatalogParts by viewModel.catalogParts.collectAsState()

    var customerName by remember { mutableStateOf("") }
    var customerPhone by remember { mutableStateOf("") }
    var partSearch by remember { mutableStateOf("") }
    var cartItems by remember { mutableStateOf<List<LineItem>>(emptyList()) }
    var showAddPartDialog by remember { mutableStateOf(false) }

    var paymentStatus by remember { mutableStateOf("PAID") }
    var paymentMethod by remember { mutableStateOf("Cash") }

    val filteredParts = remember(allCatalogParts, partSearch) {
        if (partSearch.isBlank()) {
            allCatalogParts.sortedByDescending { it.usageCount }
        } else {
            val q = partSearch.trim()
            allCatalogParts.filter {
                it.name.contains(q, ignoreCase = true) ||
                        it.compatibleModels.any { m -> m.contains(q, ignoreCase = true) }
            }.sortedByDescending { it.usageCount }
        }
    }

    val grandTotal = remember(cartItems) { cartItems.sumOf { it.lineTotal } }

    fun addOrIncrementPart(name: String, quality: String, qty: Int, price: Double) {
        viewModel.saveCounterPartToCatalog(name, quality, price)
        val current = cartItems.toMutableList()
        val idx = current.indexOfFirst {
            it.name.equals(name.trim(), ignoreCase = true) && it.quality == quality
        }
        if (idx >= 0) {
            val old = current[idx]
            current[idx] = old.copy(quantity = old.quantity + qty, unitPrice = price)
        } else {
            current.add(
                LineItem(
                    id = UUID.randomUUID().toString(),
                    name = name.trim(),
                    isPart = true,
                    quality = quality,
                    quantity = qty,
                    unitPrice = price
                )
            )
        }
        cartItems = current
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(BgWhite)
            .padding(16.dp)
    ) {
        // Top Bar
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onBack) {
                Icon(Icons.Default.ArrowBack, contentDescription = "Back", tint = TextBlack)
            }
            Column {
                Text("Quick Parts Sale", fontSize = 20.sp, fontWeight = FontWeight.Bold, color = TextBlack)
                Text("Over-the-Counter Spare Parts Bill", fontSize = 12.sp, color = TextMuted)
            }
        }

        Spacer(Modifier.height(8.dp))

        LazyColumn(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // 1. Optional Customer Info (for WhatsApp PDF / Auto SMS)
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedTextField(
                        value = customerName,
                        onValueChange = { customerName = it },
                        label = { Text("Customer Name (Opt)") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = customerPhone,
                        onValueChange = { customerPhone = it },
                        label = { Text("Mobile (WhatsApp / SMS)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            // 2. Search / Add Spare Parts
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        "SELECT SPARE PARTS (${allCatalogParts.size}):",
                        fontWeight = FontWeight.Bold,
                        fontSize = 14.sp,
                        color = TextBlack
                    )
                    TextButton(onClick = { showAddPartDialog = true }) {
                        Icon(Icons.Default.Add, contentDescription = null, tint = ActionBlue)
                        Text("New Part", color = ActionBlue, fontWeight = FontWeight.Bold)
                    }
                }

                OutlinedTextField(
                    value = partSearch,
                    onValueChange = { partSearch = it },
                    placeholder = { Text("Search part name (Brake pad, Plug, Oil...)") },
                    leadingIcon = { Icon(Icons.Default.Search, contentDescription = null, tint = TextMuted) },
                    trailingIcon = {
                        if (partSearch.isNotEmpty()) {
                            IconButton(onClick = { partSearch = "" }) {
                                Icon(Icons.Default.Clear, contentDescription = "Clear", tint = TextMuted)
                            }
                        }
                    },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }

            // 3. Horizontal Quick-Tap Part Cards + Inline Quick Add
            item {
                if (filteredParts.isNotEmpty()) {
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(filteredParts.take(15)) { part ->
                            val qLabel = PartQuality.values().find { it.name == part.quality }?.shortTag ?: ""
                            Column(
                                modifier = Modifier
                                    .width(175.dp)
                                    .background(CardGray, RoundedCornerShape(8.dp))
                                    .border(1.5.dp, BorderGray, RoundedCornerShape(8.dp))
                                    .clickable {
                                        addOrIncrementPart(part.name, part.quality, 1, part.unitPrice)
                                    }
                                    .padding(10.dp)
                            ) {
                                Text(part.name, fontWeight = FontWeight.Bold, fontSize = 14.sp, color = TextBlack, maxLines = 1)
                                Text("[$qLabel] Rs. ${part.unitPrice.toInt()}", fontSize = 13.sp, color = TextMuted)
                                Spacer(Modifier.height(6.dp))
                                Text("+ TAP TO ADD", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = ActionBlue)
                            }
                        }
                    }
                }

                // Inline Quick-Add if typed part is not in catalog
                if (partSearch.isNotBlank() && filteredParts.none { it.name.equals(partSearch.trim(), ignoreCase = true) }) {
                    if (filteredParts.isNotEmpty()) Spacer(Modifier.height(8.dp))
                    QuickInlineNewPartCard(
                        partName = partSearch,
                        onSaveAndAdd = { name, quality, qty, price ->
                            addOrIncrementPart(name, quality, qty, price)
                            partSearch = ""
                        }
                    )
                }
            }

            // 4. Cart Items
            item {
                Text(
                    "PARTS IN BILL (${cartItems.size}):",
                    fontWeight = FontWeight.Bold,
                    fontSize = 14.sp,
                    color = TextBlack
                )
            }

            if (cartItems.isEmpty()) {
                item {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .border(1.dp, BorderGray, RoundedCornerShape(8.dp))
                            .padding(20.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text("Tap any spare part above to add to bill.", color = TextMuted, fontSize = 13.sp)
                    }
                }
            } else {
                items(cartItems) { item ->
                    LineItemEditableRow(
                        item = item,
                        onQuantityChange = { newQty ->
                            cartItems = cartItems.map { if (it.id == item.id) it.copy(quantity = newQty) else it }
                        },
                        onPriceChange = { newPrice ->
                            cartItems = cartItems.map { if (it.id == item.id) it.copy(unitPrice = newPrice) else it }
                        },
                        onRemove = {
                            cartItems = cartItems.filterNot { it.id == item.id }
                        }
                    )
                }
            }

            // 5. Payment Status & Method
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
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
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
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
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
            Text("TOTAL PARTS BILL:", fontSize = 16.sp, fontWeight = FontWeight.Bold, color = TextBlack)
            Text(
                text = "Rs. ${String.format(Locale.US, "%,.2f", grandTotal)}",
                fontSize = 22.sp,
                fontWeight = FontWeight.Bold,
                color = TextBlack
            )
        }
        Spacer(Modifier.height(8.dp))
        PrimaryActionButton(
            text = "GENERATE PARTS BILL",
            enabled = cartItems.isNotEmpty(),
            onClick = {
                val bill = viewModel.generateCounterPartsBill(
                    context = context,
                    customerName = customerName,
                    customerPhone = customerPhone,
                    items = cartItems,
                    paymentStatus = paymentStatus,
                    paymentMethod = paymentMethod
                )
                onProceedToBill(bill)
            }
        )
    }

    if (showAddPartDialog) {
        AddCustomPartDialog(
            defaultName = partSearch,
            onDismiss = { showAddPartDialog = false },
            onConfirm = { name, quality, qty, price ->
                addOrIncrementPart(name, quality, qty, price)
                partSearch = ""
            }
        )
    }
}