package com.uth.trohub.data.model

import com.google.gson.annotations.SerializedName

data class MonthlyRevenueSummary(
    val period: String,            // "2026-11-01"
    @SerializedName(value = "billed", alternate = ["totalRevenue"])
    val totalRevenue: Double = 0.0,
    @SerializedName(value = "collected", alternate = ["totalPaid"])
    val totalPaid: Double = 0.0,
    @SerializedName(value = "outstanding", alternate = ["totalUnpaid"])
    val totalUnpaid: Double = 0.0,
    val invoiceCount: Int = 0
)

data class RevenueReportApiResponse(
    val propertyId: String? = null,
    val from: String? = null,
    val to: String? = null,
    val months: List<MonthlyRevenueSummary> = emptyList(),
    @SerializedName(value = "totalBilled", alternate = ["grandTotal"])
    val grandTotal: Double = 0.0,
    @SerializedName(value = "totalCollected", alternate = ["grandPaid"])
    val grandPaid: Double = 0.0,
    @SerializedName(value = "totalOutstanding", alternate = ["grandUnpaid"])
    val grandUnpaid: Double = 0.0,
    val occupiedRooms: Long = 0,
    val totalRooms: Long = 0,
    val occupancyRate: Double = 0.0
)
