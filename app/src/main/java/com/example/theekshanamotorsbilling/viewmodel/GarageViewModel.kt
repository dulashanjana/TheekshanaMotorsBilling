package com.example.theekshanamotorsbilling.viewmodel

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.theekshanamotorsbilling.data.GarageRepository
import com.example.theekshanamotorsbilling.model.*
import com.example.theekshanamotorsbilling.utils.CustomerCommsHelper
import com.example.theekshanamotorsbilling.utils.QuotationPdfGenerator
import com.example.theekshanamotorsbilling.utils.ThermalPrinterManager
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import java.util.Locale
import java.util.UUID

class GarageViewModel : ViewModel() {

    private val repo = GarageRepository()

    val jobCards: StateFlow<List<JobCard>> = repo.getJobCardsFlow()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val catalogParts: StateFlow<List<CatalogPart>> = repo.getCatalogPartsFlow()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val bills: StateFlow<List<Bill>> = repo.getBillsFlow()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val quotations: StateFlow<List<Quotation>> = repo.getQuotationsFlow()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val savedBikeModels: StateFlow<List<SavedBikeModel>> = repo.getSavedBikeModelsFlow()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val savedWorkIssues: StateFlow<List<SavedWorkIssue>> = repo.getSavedIssuesFlow()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val savedServices: StateFlow<List<SavedServiceItem>> = repo.getSavedServicesFlow()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private val _toastMessage = MutableStateFlow<String?>(null)
    val toastMessage: StateFlow<String?> = _toastMessage

    init {
        viewModelScope.launch {
            repo.seedInitialPartsIfEmpty()
        }
    }

    fun clearToast() {
        _toastMessage.value = null
    }

    // Merge default + learned bike models sorted by most used
    fun getMergedBikeModels(): List<SavedBikeModel> {
        val defaults = GarageConstants.POPULAR_BIKE_MODELS
            .filter { it != "Other / Universal" }
            .map { SavedBikeModel(id = it, name = it, usageCount = 0) }
        val map = LinkedHashMap<String, SavedBikeModel>()
        defaults.forEach { map[it.name.lowercase()] = it }
        savedBikeModels.value.forEach { saved ->
            map[saved.name.lowercase()] = saved
        }
        return map.values.sortedByDescending { it.usageCount }
    }

    // Merge default + learned work issues sorted by most used
    fun getMergedWorkIssues(): List<SavedWorkIssue> {
        val defaults = GarageConstants.COMMON_COMPLAINTS
            .map { SavedWorkIssue(id = it, name = it, usageCount = 0) }
        val map = LinkedHashMap<String, SavedWorkIssue>()
        defaults.forEach { map[it.name.lowercase()] = it }
        savedWorkIssues.value.forEach { saved ->
            map[saved.name.lowercase()] = saved
        }
        return map.values.sortedByDescending { it.usageCount }
    }

    // Merge default + learned services (with updated prices!) sorted by most used
    fun getMergedServices(): List<SavedServiceItem> {
        val defaults = GarageConstants.DEFAULT_SERVICES
            .map { SavedServiceItem(id = it.name, name = it.name, defaultPrice = it.defaultPrice, usageCount = 0) }
        val map = LinkedHashMap<String, SavedServiceItem>()
        defaults.forEach { map[it.name.lowercase()] = it }
        savedServices.value.forEach { saved ->
            map[saved.name.lowercase()] = saved
        }
        return map.values.sortedByDescending { it.usageCount }
    }

    private fun normalizeBikeNumber(raw: String): String {
        return raw.uppercase(Locale.getDefault()).replace(Regex("[^A-Z0-9]"), "")
    }

    fun findPreviousBikeInfo(bikeNumber: String): Pair<String, String>? {
        val target = normalizeBikeNumber(bikeNumber)
        if (target.length < 4) return null

        val prevJob = jobCards.value.find { normalizeBikeNumber(it.bikeNumber) == target }
        if (prevJob != null) return Pair(prevJob.bikeModel, prevJob.customerPhone)

        val prevBill = bills.value.find { normalizeBikeNumber(it.bikeNumber) == target }
        if (prevBill != null) return Pair(prevBill.bikeModel, prevBill.customerPhone)

        val prevQuote = quotations.value.find { normalizeBikeNumber(it.bikeNumber) == target }
        if (prevQuote != null) return Pair(prevQuote.bikeModel, prevQuote.customerPhone)

        return null
    }

    fun getSmartSortedParts(bikeModel: String, query: String): List<CatalogPart> {
        return repo.sortPartsForBikeModel(catalogParts.value, bikeModel, query)
    }

    fun createNewJobCard(
        bikeNumber: String,
        bikeModel: String,
        customerName: String,
        customerPhone: String,
        technician: String,
        complaints: List<String>
    ): JobCard {
        val nextNum = (jobCards.value.size + 101)
        val job = JobCard(
            id = UUID.randomUUID().toString(),
            jobNumber = "JOB-$nextNum",
            bikeNumber = bikeNumber.trim().uppercase(),
            bikeModel = bikeModel.trim(),
            customerName = customerName.trim(),
            customerPhone = customerPhone.trim(),
            technician = technician,
            complaints = complaints,
            status = JobStatus.IN_PROGRESS.name
        )
        repo.saveJobCard(job)
        // Auto-learn Bike Model & Work Issues for future suggestions
        repo.recordBikeModelUsage(bikeModel, savedBikeModels.value)
        repo.recordWorkIssuesUsage(complaints, savedWorkIssues.value)

        _toastMessage.value = "Job ${job.jobNumber} Created!"
        return job
    }

    fun updateJobItems(job: JobCard, updatedItems: List<LineItem>) {
        // Detect if user edited a Service price or Spare Part price -> save for future jobs!
        updatedItems.forEach { newItem ->
            val oldItem = job.items.find { it.id == newItem.id }
            if (oldItem == null) {
                // Newly added service -> increment usage & save price
                if (!newItem.isPart) {
                    repo.saveOrUpdateServicePrice(
                        serviceName = newItem.name,
                        newPrice = newItem.unitPrice,
                        incrementUsage = true,
                        existing = savedServices.value
                    )
                }
            } else if (oldItem.unitPrice != newItem.unitPrice && newItem.unitPrice > 0) {
                // Price was edited by user -> permanently update default price!
                if (newItem.isPart) {
                    repo.updateCatalogPartPrice(
                        partName = newItem.name,
                        quality = newItem.quality,
                        newPrice = newItem.unitPrice,
                        existingParts = catalogParts.value
                    )
                } else {
                    repo.saveOrUpdateServicePrice(
                        serviceName = newItem.name,
                        newPrice = newItem.unitPrice,
                        incrementUsage = false,
                        existing = savedServices.value
                    )
                }
            }
        }
        repo.saveJobCard(job.copy(items = updatedItems))
    }

    fun addPartAndAutoSave(
        job: JobCard,
        partName: String,
        quality: String,
        quantity: Int,
        unitPrice: Double
    ) {
        repo.autoSavePartToCatalog(
            name = partName,
            bikeModel = job.bikeModel,
            quality = quality,
            unitPrice = unitPrice,
            existingParts = catalogParts.value
        )

        val currentItems = job.items.toMutableList()
        val existingIdx = currentItems.indexOfFirst {
            it.isPart && it.name.equals(partName.trim(), ignoreCase = true) && it.quality == quality
        }

        if (existingIdx >= 0) {
            val old = currentItems[existingIdx]
            currentItems[existingIdx] = old.copy(quantity = old.quantity + quantity, unitPrice = unitPrice)
        } else {
            currentItems.add(
                LineItem(
                    id = UUID.randomUUID().toString(),
                    name = partName.trim(),
                    isPart = true,
                    quality = quality,
                    quantity = quantity,
                    unitPrice = unitPrice
                )
            )
        }
        repo.saveJobCard(job.copy(items = currentItems))
    }

    fun duplicatePartVariant(part: CatalogPart) {
        val newQuality = if (part.quality == PartQuality.GENUINE.name) {
            PartQuality.LOCAL.name
        } else {
            PartQuality.GENUINE.name
        }
        repo.autoSavePartToCatalog(
            name = part.name,
            bikeModel = part.compatibleModels.firstOrNull() ?: "Universal",
            quality = newQuality,
            unitPrice = part.unitPrice,
            existingParts = catalogParts.value
        )
        _toastMessage.value = "Created ${PartQuality.valueOf(newQuality).label} copy of ${part.name}"
    }

    fun generateBillFromJob(
        context: Context,
        job: JobCard,
        discount: Double = 0.0,
        paymentStatus: String = "PAID",
        paymentMethod: String = "Cash",
        sendAutoJobReadySms: Boolean = true
    ): Bill {
        val billNum = "#${String.format(Locale.US, "%03d", bills.value.size + 1)}"
        val finalTotal = (job.grandTotal - discount).coerceAtLeast(0.0)
        val methodToSave = if (paymentStatus == "PAID") paymentMethod else "Pending"

        val bill = Bill(
            id = UUID.randomUUID().toString(),
            billNumber = billNum,
            jobId = job.id,
            bikeNumber = job.bikeNumber,
            bikeModel = job.bikeModel,
            customerName = job.customerName,
            customerPhone = job.customerPhone,
            items = job.items,
            partsTotal = job.partsTotal,
            laborTotal = job.laborTotal,
            discount = discount,
            grandTotal = finalTotal,
            paymentStatus = paymentStatus,
            paymentMethod = methodToSave
        )
        repo.saveBillAndCompleteJob(bill, job.id)

        // Job complete වෙද්දී "Job Completed / Ready" SMS එක auto යවන්න
        if (sendAutoJobReadySms && bill.customerPhone.isNotBlank()) {
            CustomerCommsHelper.sendAutoJobReadySms(
                context = context,
                phoneNumber = bill.customerPhone,
                bikeNumber = bill.bikeNumber,
                totalAmount = bill.grandTotal
            )
        }
        _toastMessage.value = "Bill $billNum Saved!"
        return bill
    }

    // =========================================================================
    // OVER-THE-COUNTER SPARE PARTS SALE (NO BIKE JOB CARD REQUIRED)
    // =========================================================================
    fun saveCounterPartToCatalog(name: String, quality: String, unitPrice: Double) {
        repo.autoSavePartToCatalog(
            name = name,
            bikeModel = "Universal",
            quality = quality,
            unitPrice = unitPrice,
            existingParts = catalogParts.value
        )
    }

    fun generateCounterPartsBill(
        context: Context,
        customerName: String,
        customerPhone: String,
        items: List<LineItem>,
        paymentStatus: String = "PAID",
        paymentMethod: String = "Cash"
    ): Bill {
        val billNum = "#${String.format(Locale.US, "%03d", bills.value.size + 1)}"
        val total = items.sumOf { it.lineTotal }
        val methodToSave = if (paymentStatus == "PAID") paymentMethod else "Pending"

        val bill = Bill(
            id = UUID.randomUUID().toString(),
            billNumber = billNum,
            jobId = "",
            bikeNumber = "COUNTER SALE",
            bikeModel = "Spare Parts",
            customerName = customerName.trim(),
            customerPhone = customerPhone.trim(),
            items = items,
            partsTotal = total,
            laborTotal = 0.0,
            discount = 0.0,
            grandTotal = total,
            paymentStatus = paymentStatus,
            paymentMethod = methodToSave
        )
        repo.saveBillAndCompleteJob(bill, "")

        if (bill.customerPhone.isNotBlank()) {
            CustomerCommsHelper.sendAutoBillSms(context, bill)
        }

        _toastMessage.value = "Counter Bill $billNum Saved!"
        return bill
    }

    fun markBillAsPaid(bill: Bill, paymentMethod: String) {
        val updatedBill = bill.copy(
            paymentStatus = "PAID",
            paymentMethod = paymentMethod
        )
        repo.saveBillAndCompleteJob(updatedBill, bill.jobId)
        _toastMessage.value = "Bill ${bill.billNumber} marked as PAID ($paymentMethod)!"
    }

    fun printThermalBill(context: Context, bill: Bill, includeOfficeCopy: Boolean) {
        viewModelScope.launch {
            val result = ThermalPrinterManager.printBillDualCopy(context, bill, includeOfficeCopy)
            _toastMessage.value = result.getOrElse { it.message ?: "Printer error" }
        }
    }

    fun saveAndShareQuotation(
        context: Context,
        bikeNumber: String,
        bikeModel: String,
        customerName: String,
        customerPhone: String,
        notes: String,
        items: List<LineItem>,
        shareToWhatsApp: Boolean
    ) {
        items.filter { it.isPart }.forEach { item ->
            repo.autoSavePartToCatalog(item.name, bikeModel, item.quality, item.unitPrice, catalogParts.value)
        }
        repo.recordBikeModelUsage(bikeModel, savedBikeModels.value)

        val quoteNum = "QT-${String.format(Locale.US, "%03d", quotations.value.size + 1)}"
        val quotation = Quotation(
            id = UUID.randomUUID().toString(),
            quoteNumber = quoteNum,
            bikeNumber = bikeNumber.trim().uppercase(),
            bikeModel = bikeModel,
            customerName = customerName.trim(),
            customerPhone = customerPhone.trim(),
            notes = notes,
            items = items,
            grandTotal = items.sumOf { it.lineTotal }
        )
        repo.saveQuotation(quotation)
        _toastMessage.value = "Quotation $quoteNum Saved!"

        if (shareToWhatsApp) {
            QuotationPdfGenerator.generateAndShareQuotationPdf(context, quotation, shareToWhatsApp = true)
        }
    }

    fun convertQuoteToJob(quotation: Quotation, technician: String) {
        val job = repo.convertQuotationToJob(quotation, technician)
        _toastMessage.value = "Converted to ${job.jobNumber}!"
    }
    fun updateCatalogPart(part: CatalogPart) {
        repo.updateCatalogPartFull(part)
        _toastMessage.value = "Updated ${part.name} (Rs. ${part.unitPrice.toInt()})"
    }

    fun deleteCatalogPart(partId: String) {
        repo.deleteCatalogPart(partId)
        _toastMessage.value = "Part removed from catalog"
    }
    fun addCatalogPartWithModels(
        name: String,
        quality: String,
        unitPrice: Double,
        compatibleModels: List<String>
    ) {
        repo.savePartWithModels(name, quality, unitPrice, compatibleModels)
        _toastMessage.value = "Saved ${name.trim()} to catalog"
    }
}