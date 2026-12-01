package com.uth.trohub.data.repository

import com.uth.trohub.data.local.dao.InvoiceDao
import com.uth.trohub.data.local.entity.toEntity
import com.uth.trohub.data.model.InvoiceSummaryResponse
import com.uth.trohub.data.network.InvoiceApiService
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

class InvoiceRepository(
    private val invoiceDao: InvoiceDao,
    private val invoiceApiService: InvoiceApiService
) {
    fun getInvoicesFlow(propertyId: String): Flow<List<InvoiceSummaryResponse>> {
        return invoiceDao.getInvoicesByPropertyFlow(propertyId).map { entities ->
            entities.map { it.toResponse() }
        }
    }

    suspend fun getCachedInvoices(propertyId: String): List<InvoiceSummaryResponse> {
        return invoiceDao.getInvoicesByProperty(propertyId).map { it.toResponse() }
    }

    suspend fun refreshInvoices(propertyId: String, period: String? = null): Result<List<InvoiceSummaryResponse>> {
        return try {
            val response = invoiceApiService.list(propertyId, period = period)
            if (response.isSuccessful && response.body()?.code == 1000) {
                val list = response.body()?.result ?: emptyList()
                invoiceDao.upsertInvoices(list.map { it.toEntity() })
                Result.success(list)
            } else {
                Result.failure(Exception(response.body()?.message ?: "Lỗi tải hóa đơn"))
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }
}
