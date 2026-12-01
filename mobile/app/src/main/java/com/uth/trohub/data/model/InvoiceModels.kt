package com.uth.trohub.data.model

data class InvoiceSummaryResponse(
    val id: String = "",
    val propertyId: String? = null,
    val roomId: String? = null,
    val roomCode: String? = null,
    val tenantName: String? = null,
    val period: String = "",
    val totalAmount: Double = 0.0,
    val paidAmount: Double = 0.0,
    val status: String = "ISSUED",
    val dueDate: String? = null,
    val createdAt: String? = null
)

data class InvoiceItemResponse(
    val id: String = "",
    val invoiceId: String? = null,
    val itemType: String? = null,
    val type: String? = null,
    val description: String = "",
    val quantity: Double? = null,
    val unitPrice: Double? = null,
    val amount: Double = 0.0
)

data class InvoiceResponse(
    val id: String = "",
    val propertyId: String? = null,
    val roomId: String? = null,
    val roomCode: String? = null,
    val tenantName: String? = null,
    val tenantPhone: String? = null,
    val period: String = "",
    val totalAmount: Double = 0.0,
    val paidAmount: Double = 0.0,
    val status: String = "ISSUED",
    val dueDate: String? = null,
    val items: List<InvoiceItemResponse> = emptyList()
)

data class InvoiceGenerationRequest(
    val period: String,            // "2026-11-01"
    val roomIds: List<String>? = null,
    val dueDate: String? = null    // "2026-11-15"
)

data class SkippedRoom(
    val roomId: String? = null,
    val roomCode: String? = null,
    val reason: String? = null,    // ALREADY_INVOICED | NO_ACTIVE_CONTRACT | MISSING_METER_READING
    val detail: String? = null
)

data class InvoiceGenerationResponse(
    val created: List<InvoiceSummaryResponse> = emptyList(),
    val skipped: List<SkippedRoom> = emptyList()
) {
    val generated: Int
        get() = created.size
    val skippedCount: Int
        get() = skipped.size
}

data class InvoiceItemRequest(
    val description: String,
    val quantity: Double? = 1.0,
    val unitPrice: Double = 0.0,
    val amount: Double? = null
)
