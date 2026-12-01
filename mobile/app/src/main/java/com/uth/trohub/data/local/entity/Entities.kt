package com.uth.trohub.data.local.entity

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import com.uth.trohub.data.model.*

@Entity(
    tableName = "rooms",
    indices = [Index(value = ["propertyId"]), Index(value = ["status"])]
)
data class RoomEntity(
    @PrimaryKey val id: String,
    val propertyId: String,
    val code: String,
    val block: String? = null,
    val floor: Int? = null,
    val areaM2: Double? = null,
    val price: Double,
    val status: String,
    val description: String? = null,
    val createdAt: String? = null,
    val updatedAt: String? = null
) {
    fun toResponse() = RoomResponse(
        id = id,
        propertyId = propertyId,
        code = code,
        block = block,
        floor = floor,
        areaM2 = areaM2,
        price = price,
        status = status,
        description = description,
        createdAt = createdAt,
        updatedAt = updatedAt
    )
}

fun RoomResponse.toEntity() = RoomEntity(
    id = id,
    propertyId = propertyId,
    code = code,
    block = block,
    floor = floor,
    areaM2 = areaM2,
    price = price,
    status = status,
    description = description,
    createdAt = createdAt,
    updatedAt = updatedAt
)

@Entity(
    tableName = "service_prices",
    indices = [Index(value = ["propertyId"])]
)
data class ServicePriceEntity(
    @PrimaryKey val id: String,
    val propertyId: String,
    val name: String,
    val type: String,
    val unit: String? = null,
    val unitPrice: Double,
    val active: Boolean
) {
    fun toResponse() = ServicePriceResponse(
        id = id,
        propertyId = propertyId,
        name = name,
        type = type,
        unit = unit,
        unitPrice = unitPrice,
        active = active
    )
}

fun ServicePriceResponse.toEntity() = ServicePriceEntity(
    id = id,
    propertyId = propertyId,
    name = name,
    type = type,
    unit = unit,
    unitPrice = unitPrice,
    active = active
)

@Entity(tableName = "properties")
data class PropertyEntity(
    @PrimaryKey val id: String,
    val name: String,
    val address: String? = null,
    val description: String? = null,
    val myRole: String? = null,
    val bankName: String? = null,
    val bankAccountNumber: String? = null,
    val bankAccountHolder: String? = null,
    val createdAt: String? = null,
    val updatedAt: String? = null
) {
    fun toResponse() = PropertyResponse(
        id = id,
        name = name,
        address = address,
        description = description,
        myRole = myRole,
        bankName = bankName,
        bankAccountNumber = bankAccountNumber,
        bankAccountHolder = bankAccountHolder,
        createdAt = createdAt,
        updatedAt = updatedAt
    )
}

fun PropertyResponse.toEntity() = PropertyEntity(
    id = id,
    name = name,
    address = address,
    description = description,
    myRole = myRole,
    bankName = bankName,
    bankAccountNumber = bankAccountNumber,
    bankAccountHolder = bankAccountHolder,
    createdAt = createdAt,
    updatedAt = updatedAt
)

@Entity(
    tableName = "tenants",
    indices = [Index(value = ["propertyId"])]
)
data class TenantEntity(
    @PrimaryKey val id: String,
    val propertyId: String,
    val fullName: String,
    val phone: String? = null,
    val idNumber: String? = null,
    val note: String? = null,
    val createdAt: String? = null,
    val updatedAt: String? = null
) {
    fun toResponse() = TenantResponse(
        id = id,
        propertyId = propertyId,
        fullName = fullName,
        phone = phone,
        idNumber = idNumber,
        note = note,
        createdAt = createdAt,
        updatedAt = updatedAt
    )
}

fun TenantResponse.toEntity() = TenantEntity(
    id = id,
    propertyId = propertyId,
    fullName = fullName,
    phone = phone,
    idNumber = idNumber,
    note = note,
    createdAt = createdAt,
    updatedAt = updatedAt
)

@Entity(
    tableName = "contracts",
    indices = [Index(value = ["propertyId"]), Index(value = ["roomId"]), Index(value = ["tenantId"])]
)
data class ContractEntity(
    @PrimaryKey val id: String,
    val propertyId: String,
    val roomId: String,
    val roomCode: String? = null,
    val tenantId: String,
    val tenantName: String? = null,
    val startDate: String,
    val endDate: String? = null,
    val monthlyRent: Double? = null,
    val deposit: Double? = null,
    val status: String,
    val occupants: Int? = null,
    val note: String? = null,
    val createdAt: String? = null,
    val updatedAt: String? = null
) {
    fun toResponse() = ContractResponse(
        id = id,
        propertyId = propertyId,
        roomId = roomId,
        roomCode = roomCode,
        tenantId = tenantId,
        tenantName = tenantName,
        startDate = startDate,
        endDate = endDate,
        monthlyRent = monthlyRent,
        deposit = deposit,
        status = status,
        occupants = occupants,
        note = note,
        createdAt = createdAt,
        updatedAt = updatedAt
    )
}

fun ContractResponse.toEntity() = ContractEntity(
    id = id,
    propertyId = propertyId,
    roomId = roomId,
    roomCode = roomCode,
    tenantId = tenantId,
    tenantName = tenantName,
    startDate = startDate,
    endDate = endDate,
    monthlyRent = monthlyRent,
    deposit = deposit,
    status = status,
    occupants = occupants,
    note = note,
    createdAt = createdAt,
    updatedAt = updatedAt
)

@Entity(
    tableName = "invoices",
    indices = [Index(value = ["propertyId"]), Index(value = ["roomId"]), Index(value = ["status"])]
)
data class InvoiceSummaryEntity(
    @PrimaryKey val id: String,
    val propertyId: String?,
    val roomId: String?,
    val roomCode: String?,
    val tenantName: String?,
    val period: String,
    val totalAmount: Double,
    val paidAmount: Double,
    val status: String,
    val dueDate: String?,
    val createdAt: String?
) {
    fun toResponse() = InvoiceSummaryResponse(
        id = id,
        propertyId = propertyId,
        roomId = roomId,
        roomCode = roomCode,
        tenantName = tenantName,
        period = period,
        totalAmount = totalAmount,
        paidAmount = paidAmount,
        status = status,
        dueDate = dueDate,
        createdAt = createdAt
    )
}

fun InvoiceSummaryResponse.toEntity() = InvoiceSummaryEntity(
    id = id,
    propertyId = propertyId,
    roomId = roomId,
    roomCode = roomCode,
    tenantName = tenantName,
    period = period,
    totalAmount = totalAmount,
    paidAmount = paidAmount,
    status = status,
    dueDate = dueDate,
    createdAt = createdAt
)

@Entity(tableName = "sync_queue")
data class SyncQueueEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val endpoint: String,
    val method: String, // POST, PUT, DELETE
    val payloadJson: String,
    val createdAt: Long = System.currentTimeMillis(),
    val retryCount: Int = 0,
    val status: String = "PENDING", // PENDING, PROCESSING, FAILED
    val lastError: String? = null
)
