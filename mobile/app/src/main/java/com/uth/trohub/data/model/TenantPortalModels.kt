package com.uth.trohub.data.model

data class LinkTenantRequest(
    val code: String
)

data class LinkedTenantResponse(
    val tenantId: String,
    val fullName: String,
    val propertyId: String,
    val propertyName: String
)

data class TenantContractResponse(
    val contractId: String,
    val status: String, // ACTIVE, ENDED
    val startDate: String,
    val endDate: String? = null,
    val monthlyRent: Double? = null,
    val deposit: Double? = null,
    val roomId: String,
    val roomCode: String? = null,
    val propertyId: String,
    val propertyName: String? = null,
    val propertyAddress: String? = null,
    val bankName: String? = null,
    val bankAccountNumber: String? = null,
    val bankAccountHolder: String? = null
)
