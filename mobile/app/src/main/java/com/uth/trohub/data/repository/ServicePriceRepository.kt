package com.uth.trohub.data.repository

import com.uth.trohub.data.local.dao.ServicePriceDao
import com.uth.trohub.data.local.entity.toEntity
import com.uth.trohub.data.model.ServicePriceRequest
import com.uth.trohub.data.model.ServicePriceResponse
import com.uth.trohub.data.network.ServicePriceApiService
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

class ServicePriceRepository(
    private val servicePriceDao: ServicePriceDao,
    private val servicePriceApiService: ServicePriceApiService
) {
    fun getServicesFlow(propertyId: String): Flow<List<ServicePriceResponse>> {
        return servicePriceDao.getServicesByPropertyFlow(propertyId).map { entities ->
            entities.map { it.toResponse() }
        }
    }

    suspend fun getCachedServices(propertyId: String): List<ServicePriceResponse> {
        return servicePriceDao.getServicesByProperty(propertyId).map { it.toResponse() }
    }

    suspend fun refreshServices(propertyId: String): Result<List<ServicePriceResponse>> {
        return try {
            val response = servicePriceApiService.list(propertyId)
            if (response.isSuccessful && response.body()?.code == 1000) {
                val remoteList = response.body()?.result ?: emptyList()
                servicePriceDao.upsertServices(remoteList.map { it.toEntity() })
                Result.success(remoteList)
            } else {
                Result.failure(Exception(response.body()?.message ?: "Không thể tải biểu giá"))
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun createService(propertyId: String, request: ServicePriceRequest): Result<ServicePriceResponse> {
        return try {
            val response = servicePriceApiService.create(propertyId, request)
            if (response.isSuccessful && response.body()?.code == 1000) {
                val newService = response.body()?.result!!
                servicePriceDao.upsertService(newService.toEntity())
                Result.success(newService)
            } else {
                Result.failure(Exception(response.body()?.message ?: "Lỗi thêm biểu phí"))
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun updateService(propertyId: String, serviceId: String, request: ServicePriceRequest): Result<ServicePriceResponse> {
        return try {
            val response = servicePriceApiService.update(propertyId, serviceId, request)
            if (response.isSuccessful && response.body()?.code == 1000) {
                val updated = response.body()?.result!!
                servicePriceDao.upsertService(updated.toEntity())
                Result.success(updated)
            } else {
                Result.failure(Exception(response.body()?.message ?: "Lỗi cập nhật biểu phí"))
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun deleteService(propertyId: String, serviceId: String): Result<Unit> {
        return try {
            val response = servicePriceApiService.delete(propertyId, serviceId)
            if (response.isSuccessful) {
                servicePriceDao.deleteServiceById(serviceId)
                Result.success(Unit)
            } else {
                Result.failure(Exception("Lỗi xóa biểu phí"))
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }
}
