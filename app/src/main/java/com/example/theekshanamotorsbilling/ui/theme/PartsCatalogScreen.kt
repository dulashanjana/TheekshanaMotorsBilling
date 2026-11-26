package com.example.theekshanamotorsbilling.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.theekshanamotorsbilling.model.CatalogPart
import com.example.theekshanamotorsbilling.model.GarageConstants
import com.example.theekshanamotorsbilling.model.PartQuality
import com.example.theekshanamotorsbilling.viewmodel.GarageViewModel
import java.util.Locale

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun PartsCatalogScreen(
    viewModel: GarageViewModel,
    onBack: () -> Unit
) {
    val allParts by viewModel.catalogParts.collectAsState()

    var searchQuery by remember { mutableStateOf("") }
    var qualityFilter by remember { mutableStateOf("ALL") } // "ALL", "GENUINE", "OEM_BRANDED", "LOCAL"
    var showAddDialog by remember { mutableStateOf(false) }
    var partToEdit by remember { mutableStateOf<CatalogPart?>(null) }
    var partToDelete by remember { mutableStateOf<CatalogPart?>(null) }

    val filteredParts = remember(allParts, searchQuery, qualityFilter) {
        val q = searchQuery.trim()
        allParts.filter { part ->
            val matchesQuality = qualityFilter == "ALL" || part.quality.equals(qualityFilter, ignoreCase = true)
            val matchesQuery = q.isEmpty() ||
                    part.name.contains(q, ignoreCase = true) ||
                    part.compatibleModels.any { it.contains(q, ignoreCase = true) }
            matchesQuality && matchesQuery
        }.sortedBy { it.name.lowercase() }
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
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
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
                        text = "Spare Parts Catalog",
                        fontSize = 20.sp,
                        fontWeight = FontWeight.Bold,
                        color = TextBlack,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "${allParts.size} saved parts • Edit prices or remove",
                        fontSize = 12.sp,
                        color = TextMuted,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            Button(
                onClick = { showAddDialog = true },
                shape = RoundedCornerShape(8.dp),
                colors = ButtonDefaults.buttonColors(containerColor = ActionBlue),
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp)
            ) {
                Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(4.dp))
                Text("Add Part", fontWeight = FontWeight.Bold, fontSize = 13.sp, softWrap = false)
            }
        }

        Spacer(Modifier.height(10.dp))

        // Search Bar
        OutlinedTextField(
            value = searchQuery,
            onValueChange = { searchQuery = it },
            placeholder = {
                Text(
                    text = "Search part name or bike model...",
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

        Spacer(Modifier.height(8.dp))

        // Quality Filter Chips
        FlowRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            GarageSelectChip(
                text = "All (${allParts.size})",
                selected = qualityFilter == "ALL",
                onClick = { qualityFilter = "ALL" }
            )
            GarageSelectChip(
                text = "Genuine",
                selected = qualityFilter == PartQuality.GENUINE.name,
                onClick = { qualityFilter = PartQuality.GENUINE.name }
            )
            GarageSelectChip(
                text = "Local / Aftermarket",
                selected = qualityFilter == PartQuality.LOCAL.name,
                onClick = { qualityFilter = PartQuality.LOCAL.name }
            )
        }

        Spacer(Modifier.height(10.dp))

        LazyColumn(
            modifier = Modifier
                .weight(1f)
                .imePadding(),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            if (filteredParts.isEmpty()) {
                item {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .border(1.dp, BorderGray, RoundedCornerShape(8.dp))
                            .padding(24.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text("No spare parts found.", color = TextMuted)
                    }
                }
            } else {
                items(filteredParts, key = { it.id }) { part ->
                    val qLabel = PartQuality.values().find { it.name == part.quality }?.label ?: part.quality
                    val modelsText = part.compatibleModels.filter { it.isNotBlank() }.joinToString(", ")

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(CardGray, RoundedCornerShape(8.dp))
                            .border(1.dp, BorderGray, RoundedCornerShape(8.dp))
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
                                text = part.name,
                                fontWeight = FontWeight.Bold,
                                fontSize = 15.sp,
                                color = TextBlack,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "$qLabel • Rs. ${String.format(Locale.US, "%,.2f", part.unitPrice)}",
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 13.sp,
                                color = ActionBlue,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            if (modelsText.isNotBlank()) {
                                Text(
                                    text = "Models: $modelsText",
                                    fontSize = 12.sp,
                                    color = TextMuted,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }

                        Row(verticalAlignment = Alignment.CenterVertically) {
                            IconButton(onClick = { partToEdit = part }) {
                                Icon(Icons.Default.Edit, contentDescription = "Edit Part", tint = ActionBlue)
                            }
                            IconButton(onClick = { partToDelete = part }) {
                                Icon(Icons.Default.Delete, contentDescription = "Delete Part", tint = Color(0xFFDC2626))
                            }
                        }
                    }
                }
            }
        }
    }

    // Add New Part Dialog (With Bike Models Selector)
    if (showAddDialog) {
        CatalogPartFormDialog(
            title = "Add Spare Part",
            confirmButtonText = "ADD & SAVE",
            initialName = searchQuery.trim(),
            initialQuality = PartQuality.GENUINE.name,
            initialPrice = "",
            initialModels = listOf("Universal"),
            onDismiss = { showAddDialog = false },
            onSave = { name, quality, price, models ->
                viewModel.addCatalogPartWithModels(name, quality, price, models)
                searchQuery = ""
                showAddDialog = false
            }
        )
    }

    // Edit Part Dialog (With Bike Models Selector)
    partToEdit?.let { target ->
        CatalogPartFormDialog(
            title = "Edit Spare Part",
            confirmButtonText = "SAVE CHANGES",
            initialName = target.name,
            initialQuality = target.quality,
            initialPrice = target.unitPrice.toInt().toString(),
            initialModels = target.compatibleModels.ifEmpty { listOf("Universal") },
            onDismiss = { partToEdit = null },
            onSave = { name, quality, price, models ->
                val updated = target.copy(
                    name = name,
                    quality = quality,
                    unitPrice = price,
                    compatibleModels = models
                )
                viewModel.updateCatalogPart(updated)
                partToEdit = null
            }
        )
    }

    // Delete Confirmation Dialog
    partToDelete?.let { target ->
        AlertDialog(
            onDismissRequest = { partToDelete = null },
            title = { Text("Delete Spare Part?", fontWeight = FontWeight.Bold, color = TextBlack) },
            text = {
                Text("Are you sure you want to remove \"${target.name}\" (${target.quality}) from the catalog?")
            },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.deleteCatalogPart(target.id)
                        partToDelete = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFDC2626))
                ) {
                    Text("DELETE", fontWeight = FontWeight.Bold, softWrap = false)
                }
            },
            dismissButton = {
                TextButton(onClick = { partToDelete = null }) {
                    Text("Cancel", color = TextMuted)
                }
            }
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun CatalogPartFormDialog(
    title: String,
    confirmButtonText: String,
    initialName: String,
    initialQuality: String,
    initialPrice: String,
    initialModels: List<String>,
    onDismiss: () -> Unit,
    onSave: (name: String, quality: String, price: Double, models: List<String>) -> Unit
) {
    var partName by remember { mutableStateOf(initialName) }
    var selectedQuality by remember { mutableStateOf(initialQuality) }
    var priceText by remember { mutableStateOf(initialPrice) }

    val availableModels = remember {
        listOf("Universal") + GarageConstants.POPULAR_BIKE_MODELS.filterNot { it == "Other / Universal" }
    }

    var selectedModels by remember {
        mutableStateOf(
            initialModels.filter { availableModels.contains(it) }.ifEmpty {
                if (initialModels.isEmpty()) listOf("Universal") else emptyList()
            }
        )
    }
    var customModelsText by remember {
        mutableStateOf(
            initialModels.filterNot { availableModels.contains(it) }.joinToString(", ")
        )
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title, fontWeight = FontWeight.Bold, color = TextBlack) },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedTextField(
                    value = partName,
                    onValueChange = { partName = it },
                    label = { Text("Part Name (e.g. Front Brake Pads) *", maxLines = 1, overflow = TextOverflow.Ellipsis) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                OutlinedTextField(
                    value = priceText,
                    onValueChange = { priceText = it.filter { ch -> ch.isDigit() || ch == '.' } },
                    label = { Text("Unit Price (Rs.) *", maxLines = 1, overflow = TextOverflow.Ellipsis) },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                Text("Select Quality:", fontWeight = FontWeight.Bold, fontSize = 13.sp, color = TextBlack)
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    PartQuality.values().forEach { q ->
                        GarageSelectChip(
                            text = q.label,
                            selected = selectedQuality == q.name,
                            onClick = { selectedQuality = q.name }
                        )
                    }
                }

                Text("Compatible Bike Model(s):", fontWeight = FontWeight.Bold, fontSize = 13.sp, color = TextBlack)
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    availableModels.forEach { model ->
                        val isSelected = selectedModels.contains(model)
                        GarageSelectChip(
                            text = model,
                            selected = isSelected,
                            onClick = {
                                selectedModels = if (model == "Universal") {
                                    if (isSelected) emptyList() else listOf("Universal")
                                } else {
                                    val withoutUniversal = selectedModels.filterNot { it == "Universal" }
                                    if (isSelected) withoutUniversal - model else withoutUniversal + model
                                }
                            }
                        )
                    }
                }

                OutlinedTextField(
                    value = customModelsText,
                    onValueChange = { customModelsText = it },
                    label = { Text("Other Model(s) (e.g. Honda CD 125, Dio)", maxLines = 1, overflow = TextOverflow.Ellipsis) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            val validPrice = priceText.toDoubleOrNull() ?: 0.0
            Button(
                enabled = partName.isNotBlank() && validPrice > 0.0,
                onClick = {
                    val extraModels = customModelsText.split(",")
                        .map { it.trim() }
                        .filter { it.isNotBlank() }
                    val finalModels = (selectedModels + extraModels)
                        .distinct()
                        .ifEmpty { listOf("Universal") }

                    onSave(partName.trim(), selectedQuality, validPrice, finalModels)
                }
            ) {
                Text(confirmButtonText, fontWeight = FontWeight.Bold, softWrap = false)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("CANCEL", color = TextMuted)
            }
        }
    )
}