package com.example.theekshanamotorsbilling.data

import com.example.theekshanamotorsbilling.model.*
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreSettings
import com.google.firebase.firestore.ListenerRegistration
import com.google.firebase.firestore.PersistentCacheSettings
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.tasks.await
import java.util.UUID

class GarageRepository {

    private val db: FirebaseFirestore = FirebaseFirestore.getInstance().apply {
        // Enable Offline Persistence so the garage works without internet
        val settings = FirebaseFirestoreSettings.Builder()
            .setLocalCacheSettings(PersistentCacheSettings.newBuilder().build())
            .build()
        firestoreSettings = settings
    }

    private val jobsRef = db.collection("job_cards")
    private val partsRef = db.collection("parts_catalog")
    private val billsRef = db.collection("bills")
    private val quotesRef = db.collection("quotations")
    private val bikeModelsRef = db.collection("saved_bike_models")
    private val workIssuesRef = db.collection("saved_work_issues")
    private val servicesRef = db.collection("saved_services")

    // =========================================================================
    // 1. REAL-TIME STREAMS (Auto-updates across multiple garage phones)
    // =========================================================================

    fun getJobCardsFlow(): Flow<List<JobCard>> = callbackFlow {
        val listener: ListenerRegistration = jobsRef
            .addSnapshotListener { snapshot, error ->
                if (error != null) return@addSnapshotListener
                val list = snapshot?.documents?.mapNotNull { doc ->
                    doc.toObject(JobCard::class.java)?.copy(id = doc.id)
                }?.sortedByDescending { it.createdAt } ?: emptyList()
                trySend(list)
            }
        awaitClose { listener.remove() }
    }

    fun getCatalogPartsFlow(): Flow<List<CatalogPart>> = callbackFlow {
        val listener: ListenerRegistration = partsRef
            .addSnapshotListener { snapshot, error ->
                if (error != null) return@addSnapshotListener
                val list = snapshot?.documents?.mapNotNull { doc ->
                    doc.toObject(CatalogPart::class.java)?.copy(id = doc.id)
                } ?: emptyList()
                trySend(list)
            }
        awaitClose { listener.remove() }
    }

    fun getBillsFlow(): Flow<List<Bill>> = callbackFlow {
        val listener: ListenerRegistration = billsRef
            .addSnapshotListener { snapshot, error ->
                if (error != null) return@addSnapshotListener
                val list = snapshot?.documents?.mapNotNull { doc ->
                    doc.toObject(Bill::class.java)?.copy(id = doc.id)
                }?.sortedByDescending { it.createdAt } ?: emptyList()
                trySend(list)
            }
        awaitClose { listener.remove() }
    }

    fun getQuotationsFlow(): Flow<List<Quotation>> = callbackFlow {
        val listener: ListenerRegistration = quotesRef
            .addSnapshotListener { snapshot, error ->
                if (error != null) return@addSnapshotListener
                val list = snapshot?.documents?.mapNotNull { doc ->
                    doc.toObject(Quotation::class.java)?.copy(id = doc.id)
                }?.sortedByDescending { it.createdAt } ?: emptyList()
                trySend(list)
            }
        awaitClose { listener.remove() }
    }

    // =========================================================================
    // 2. SMART INDIAN BIKE PARTS PRIORITY FILTER
    // =========================================================================

    fun sortPartsForBikeModel(
        allParts: List<CatalogPart>,
        selectedBikeModel: String,
        searchQuery: String = ""
    ): List<CatalogPart> {
        val filtered = if (searchQuery.isBlank()) {
            allParts
        } else {
            allParts.filter {
                it.name.contains(searchQuery, ignoreCase = true) ||
                        it.compatibleModels.any { m -> m.contains(searchQuery, ignoreCase = true) }
            }
        }

        // Priority 1: Exact bike model match -> Priority 2: Universal -> Priority 3: Others
        return filtered.sortedWith(
            compareBy<CatalogPart> { part ->
                when {
                    selectedBikeModel.isNotBlank() && part.compatibleModels.any {
                        it.equals(selectedBikeModel, ignoreCase = true)
                    } -> 0
                    part.compatibleModels.any { it.equals("Universal", ignoreCase = true) } -> 1
                    else -> 2
                }
            }.thenByDescending { it.usageCount }
        )
    }

    // =========================================================================
    // 3. AUTO-SAVE NEW PART & DUPLICATE VARIANT (Genuine <-> Local)
    // =========================================================================

    fun autoSavePartToCatalog(
        name: String,
        bikeModel: String,
        quality: String,
        unitPrice: Double,
        existingParts: List<CatalogPart>
    ) {
        val cleanName = name.trim()
        if (cleanName.isEmpty()) return

        val existing = existingParts.find {
            it.name.equals(cleanName, ignoreCase = true) && it.quality == quality
        }

        if (existing != null) {
            // Update price & increment usage count
            val updatedModels = (existing.compatibleModels + bikeModel).distinct()
            partsRef.document(existing.id).update(
                mapOf(
                    "unitPrice" to unitPrice,
                    "usageCount" to existing.usageCount + 1,
                    "compatibleModels" to updatedModels
                )
            )
        } else {
            val id = UUID.randomUUID().toString()
            val models = if (bikeModel.isBlank()) listOf("Universal") else listOf(bikeModel)
            val newPart = CatalogPart(
                id = id,
                name = cleanName,
                compatibleModels = models,
                quality = quality,
                unitPrice = unitPrice,
                usageCount = 1
            )
            partsRef.document(id).set(newPart)
        }
    }

    fun updateCatalogPartPrice(
        partName: String,
        quality: String,
        newPrice: Double,
        existingParts: List<CatalogPart>
    ) {
        val match = existingParts.find {
            it.name.equals(partName.trim(), ignoreCase = true) && it.quality == quality
        }
        if (match != null && match.unitPrice != newPrice && newPrice > 0) {
            partsRef.document(match.id).update("unitPrice", newPrice)
        }
    }

    fun savePartWithModels(
        name: String,
        quality: String,
        unitPrice: Double,
        compatibleModels: List<String>
    ) {
        val cleanModels = compatibleModels.map { it.trim() }.filter { it.isNotBlank() }
            .ifEmpty { listOf("Universal") }
        val newId = UUID.randomUUID().toString()
        val newPart = CatalogPart(
            id = newId,
            name = name.trim(),
            quality = quality,
            unitPrice = unitPrice,
            compatibleModels = cleanModels,
            usageCount = 1
        )
        partsRef.document(newId).set(newPart)
    }

    fun updateCatalogPartFull(part: CatalogPart) {
        if (part.id.isBlank()) return
        partsRef.document(part.id).set(part)
    }

    fun deleteCatalogPart(partId: String) {
        if (partId.isBlank()) return
        partsRef.document(partId).delete()
    }

    // =========================================================================
    // 4. SMART AUTO-LEARNING (BIKE MODELS, WORK ISSUES & SERVICE PRICES)
    // =========================================================================

    fun getSavedBikeModelsFlow(): Flow<List<SavedBikeModel>> = callbackFlow {
        val listener = bikeModelsRef.addSnapshotListener { snap, _ ->
            val list = snap?.documents?.mapNotNull { it.toObject(SavedBikeModel::class.java) } ?: emptyList()
            trySend(list)
        }
        awaitClose { listener.remove() }
    }

    fun recordBikeModelUsage(modelName: String, existing: List<SavedBikeModel>) {
        val clean = modelName.trim()
        if (clean.isBlank() || clean == "Other / Universal") return
        val match = existing.find { it.name.equals(clean, ignoreCase = true) }
        if (match != null) {
            bikeModelsRef.document(match.id).set(match.copy(usageCount = match.usageCount + 1))
        } else {
            val id = clean.lowercase().replace(Regex("[^a-z0-9]"), "_")
            bikeModelsRef.document(id).set(SavedBikeModel(id = id, name = clean, usageCount = 1))
        }
    }

    fun getSavedIssuesFlow(): Flow<List<SavedWorkIssue>> = callbackFlow {
        val listener = workIssuesRef.addSnapshotListener { snap, _ ->
            val list = snap?.documents?.mapNotNull { it.toObject(SavedWorkIssue::class.java) } ?: emptyList()
            trySend(list)
        }
        awaitClose { listener.remove() }
    }

    fun recordWorkIssuesUsage(issues: List<String>, existing: List<SavedWorkIssue>) {
        issues.forEach { raw ->
            val clean = raw.trim()
            if (clean.isBlank()) return@forEach
            val match = existing.find { it.name.equals(clean, ignoreCase = true) }
            if (match != null) {
                workIssuesRef.document(match.id).set(match.copy(usageCount = match.usageCount + 1))
            } else {
                val id = clean.lowercase().replace(Regex("[^a-z0-9]"), "_")
                workIssuesRef.document(id).set(SavedWorkIssue(id = id, name = clean, usageCount = 1))
            }
        }
    }

    fun getSavedServicesFlow(): Flow<List<SavedServiceItem>> = callbackFlow {
        val listener = servicesRef.addSnapshotListener { snap, _ ->
            val list = snap?.documents?.mapNotNull { it.toObject(SavedServiceItem::class.java) } ?: emptyList()
            trySend(list)
        }
        awaitClose { listener.remove() }
    }

    fun saveOrUpdateServicePrice(
        serviceName: String,
        newPrice: Double,
        incrementUsage: Boolean,
        existing: List<SavedServiceItem>
    ) {
        val clean = serviceName.trim()
        if (clean.isBlank()) return
        val match = existing.find { it.name.equals(clean, ignoreCase = true) }
        if (match != null) {
            val updatedCount = if (incrementUsage) match.usageCount + 1 else match.usageCount
            servicesRef.document(match.id).set(match.copy(defaultPrice = newPrice, usageCount = updatedCount))
        } else {
            val defaultPreset = GarageConstants.DEFAULT_SERVICES.find { it.name.equals(clean, ignoreCase = true) }
            val id = clean.lowercase().replace(Regex("[^a-z0-9]"), "_")
            servicesRef.document(id).set(
                SavedServiceItem(
                    id = id,
                    name = defaultPreset?.name ?: clean,
                    defaultPrice = newPrice,
                    usageCount = 1
                )
            )
        }
    }

    // =========================================================================
    // 5. CRUD OPERATIONS (JOBS, BILLS, QUOTATIONS & CUSTOMER LOOKUP)
    // =========================================================================

    fun saveJobCard(job: JobCard) {
        val docId = job.id.ifBlank { UUID.randomUUID().toString() }
        jobsRef.document(docId).set(job.copy(id = docId))
    }

    fun updateJobStatus(jobId: String, status: JobStatus) {
        val updates = mutableMapOf<String, Any>("status" to status.name)
        if (status == JobStatus.COMPLETED) {
            updates["completedAt"] = System.currentTimeMillis()
        }
        jobsRef.document(jobId).update(updates)
    }

    fun saveBillAndCompleteJob(bill: Bill, jobId: String?) {
        val billId = bill.id.ifBlank { UUID.randomUUID().toString() }
        billsRef.document(billId).set(bill.copy(id = billId))
        if (!jobId.isNullOrBlank()) {
            updateJobStatus(jobId, JobStatus.COMPLETED)
        }
    }

    fun saveQuotation(quotation: Quotation) {
        val quoteId = quotation.id.ifBlank { UUID.randomUUID().toString() }
        quotesRef.document(quoteId).set(quotation.copy(id = quoteId))
    }

    fun convertQuotationToJob(quotation: Quotation, technician: String): JobCard {
        val jobId = UUID.randomUUID().toString()
        val jobNumber = "JOB-${(100..999).random()}"
        val newJob = JobCard(
            id = jobId,
            jobNumber = jobNumber,
            bikeNumber = quotation.bikeNumber,
            bikeModel = quotation.bikeModel,
            customerName = quotation.customerName,
            customerPhone = quotation.customerPhone,
            technician = technician,
            complaints = listOf("Approved Quotation ${quotation.quoteNumber}"),
            items = quotation.items,
            status = JobStatus.IN_PROGRESS.name
        )
        jobsRef.document(jobId).set(newJob)
        quotesRef.document(quotation.id).update("isConvertedToJob", true)
        return newJob
    }

    // =========================================================================
    // 6. SEED COMMON SRI LANKAN / INDIAN BIKE PARTS ON FIRST RUN
    // =========================================================================

    suspend fun seedInitialPartsIfEmpty() {
        try {
            val snapshot = partsRef.limit(1).get().await()
            if (!snapshot.isEmpty) return

            val initialParts = listOf(
                CatalogPart(UUID.randomUUID().toString(), "Engine Oil 10W-30 (1L)", listOf("Universal"), PartQuality.GENUINE.name, 2650.0, 20),
                CatalogPart(UUID.randomUUID().toString(), "Engine Oil 20W-40 (1L)", listOf("Universal"), PartQuality.GENUINE.name, 2450.0, 18),
                CatalogPart(UUID.randomUUID().toString(), "Oil Filter", listOf("Bajaj Pulsar 150", "Bajaj Pulsar NS200", "TVS Apache RTR 160"), PartQuality.GENUINE.name, 650.0, 15),
                CatalogPart(UUID.randomUUID().toString(), "Air Filter Element", listOf("Bajaj Pulsar 150"), PartQuality.GENUINE.name, 1150.0, 12),
                CatalogPart(UUID.randomUUID().toString(), "Air Filter Element", listOf("Honda Dio", "TVS Ntorq 125"), PartQuality.GENUINE.name, 1350.0, 12),
                CatalogPart(UUID.randomUUID().toString(), "Front Disc Brake Pads", listOf("Bajaj Pulsar 150", "TVS Apache RTR 160", "Yamaha FZ-S V2/V3"), PartQuality.GENUINE.name, 1850.0, 14),
                CatalogPart(UUID.randomUUID().toString(), "Front Disc Brake Pads", listOf("Bajaj Pulsar 150", "TVS Apache RTR 160"), PartQuality.LOCAL.name, 950.0, 10),
                CatalogPart(UUID.randomUUID().toString(), "Rear Brake Shoe Set", listOf("Bajaj CT 100", "Bajaj Platina", "Hero Honda Splendor"), PartQuality.GENUINE.name, 1250.0, 14),
                CatalogPart(UUID.randomUUID().toString(), "Chain & Sprocket Kit", listOf("Bajaj Pulsar 150"), PartQuality.GENUINE.name, 6800.0, 10),
                CatalogPart(UUID.randomUUID().toString(), "Chain & Sprocket Kit", listOf("Bajaj CT 100", "Bajaj Platina"), PartQuality.GENUINE.name, 4900.0, 10),
                CatalogPart(UUID.randomUUID().toString(), "Clutch Plate Set", listOf("Bajaj Pulsar 150", "TVS Apache RTR 160"), PartQuality.GENUINE.name, 3400.0, 8),
                CatalogPart(UUID.randomUUID().toString(), "Spark Plug (NGK)", listOf("Universal"), PartQuality.OEM.name, 850.0, 16),
                CatalogPart(UUID.randomUUID().toString(), "Clutch Cable", listOf("Bajaj Pulsar 150", "Bajaj CT 100"), PartQuality.GENUINE.name, 750.0, 11),
                CatalogPart(UUID.randomUUID().toString(), "Accelerator Cable", listOf("Honda Dio", "TVS Ntorq 125"), PartQuality.GENUINE.name, 950.0, 9),
                CatalogPart(UUID.randomUUID().toString(), "Fork Oil Seal Set", listOf("Universal"), PartQuality.OEM.name, 1100.0, 9)
            )

            initialParts.forEach { part ->
                partsRef.document(part.id).set(part)
            }
        } catch (_: Exception) {
            // Will retry automatically when online
        }
    }
}