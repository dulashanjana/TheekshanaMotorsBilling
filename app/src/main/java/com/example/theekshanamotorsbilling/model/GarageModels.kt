package com.example.theekshanamotorsbilling.model
import com.google.firebase.firestore.PropertyName

enum class PartQuality(val label: String, val shortTag: String) {
    GENUINE("Genuine", "GEN"),
    OEM("OEM / Branded", "OEM"),
    LOCAL("Local", "LOC")
}

enum class JobStatus(val label: String) {
    IN_PROGRESS("In Progress"),
    WAITING_PARTS("Waiting Parts"),
    COMPLETED("Completed")
}

// 1. Smart Parts Catalog Item (Firestore: parts_catalog)
data class CatalogPart(
    val id: String = "",
    val name: String = "",
    val compatibleModels: List<String> = listOf("Universal"), // e.g., ["Bajaj Pulsar 150", "Universal"]
    val quality: String = PartQuality.GENUINE.name,
    val unitPrice: Double = 0.0,
    val usageCount: Int = 1
)

// 2. Line Item used inside a Job Card, Bill, or Quotation
data class LineItem(
    val id: String = "",
    val name: String = "",
    @get:PropertyName("isPart")
    @set:PropertyName("isPart")
    var isPart: Boolean = true, // true = Spare Part, false = Service/Labor
    val quality: String = PartQuality.GENUINE.name,
    val quantity: Int = 1,
    val unitPrice: Double = 0.0
) {
    val lineTotal: Double
        get() = quantity * unitPrice
}
// 3. Active Job Card (Firestore: job_cards)
data class JobCard(
    val id: String = "",
    val jobNumber: String = "", // e.g., "JOB-101"
    val bikeNumber: String = "", // e.g., "WP BBD-4521"
    val bikeModel: String = "",
    val customerName: String = "",
    val customerPhone: String = "",
    val odometerKm: String = "",
    val technician: String = "",
    val complaints: List<String> = emptyList(),
    val items: List<LineItem> = emptyList(),
    val status: String = JobStatus.IN_PROGRESS.name,
    val createdAt: Long = System.currentTimeMillis(),
    val completedAt: Long? = null
) {
    val partsTotal: Double
        get() = items.filter { it.isPart }.sumOf { it.lineTotal }

    val laborTotal: Double
        get() = items.filter { !it.isPart }.sumOf { it.lineTotal }

    val grandTotal: Double
        get() = partsTotal + laborTotal
}

// 4. Finalized Cash Sale Bill (Firestore: bills)
data class Bill(
    val id: String = "",
    val billNumber: String = "", // e.g., "#065"
    val jobId: String = "",
    val bikeNumber: String = "",
    val bikeModel: String = "",
    val customerName: String = "",
    val customerPhone: String = "",
    val items: List<LineItem> = emptyList(),
    val partsTotal: Double = 0.0,
    val laborTotal: Double = 0.0,
    val discount: Double = 0.0,
    val grandTotal: Double = 0.0,
    val paymentStatus: String = "PAID",     // "PAID" or "UNPAID"
    val paymentMethod: String = "Cash",     // "Cash", "Card", "Bank Transfer", or "Pending"
    val createdAt: Long = System.currentTimeMillis()
)

// 5. A4 PDF Quotation / Estimate (Firestore: quotations)
data class Quotation(
    val id: String = "",
    val quoteNumber: String = "", // e.g., "QT-2026-012"
    val bikeNumber: String = "",
    val bikeModel: String = "",
    val customerName: String = "",
    val customerPhone: String = "",
    val notes: String = "Accident / Repair Estimate - Valid for 14 days",
    val items: List<LineItem> = emptyList(),
    val grandTotal: Double = 0.0,
    val createdAt: Long = System.currentTimeMillis(),
    val isConvertedToJob: Boolean = false
)
data class SavedBikeModel(
    val id: String = "",
    val name: String = "",
    val usageCount: Int = 1
)

data class SavedWorkIssue(
    val id: String = "",
    val name: String = "",
    val usageCount: Int = 1
)

data class SavedServiceItem(
    val id: String = "",
    val name: String = "",
    val defaultPrice: Double = 0.0,
    val usageCount: Int = 1
)