package com.uth.trohub.data.repository

import com.uth.trohub.data.local.dao.TenantDao
import com.uth.trohub.data.local.entity.toEntity
import com.uth.trohub.data.model.TenantRequest
import com.uth.trohub.data.model.TenantResponse
import com.uth.trohub.data.network.TenantApiService
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

class TenantRepository(
    private val tenantDao: TenantDao,
    private val tenantApiService: TenantApiService
) {
    fun getTenantsFlow(propertyId: String): Flow<List<TenantResponse>> {
        return tenantDao.getTenantsByPropertyFlow(propertyId).map { entities ->
            entities.map { it.toResponse() }
        }
    }

    suspend fun getCachedTenants(propertyId: String): List<TenantResponse> {
        return tenantDao.getTenantsByProperty(propertyId).map { it.toResponse() }
    }

    suspend fun refreshTenants(propertyId: String): Result<List<TenantResponse>> {
        return try {
            val response = tenantApiService.list(propertyId, page = 0, size = 100)
            if (response.isSuccessful && response.body()?.code == 1000) {
                val list = response.body()?.result?.items ?: emptyList()
                val entities = list.map { it.toEntity() }
                tenantDao.upsertTenants(entities)
                Result.success(list)
            } else {
                Result.failure(Exception(response.body()?.message ?: "Lỗi tải khách thuê"))
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun createTenant(propertyId: String, request: TenantRequest): Result<TenantResponse> {
        return try {
            val response = tenantApiService.create(propertyId, request)
            if (response.isSuccessful && response.body()?.code == 1000) {
                val created = response.body()?.result!!
                tenantDao.upsertTenant(created.toEntity())
                Result.success(created)
            } else {
                Result.failure(Exception(response.body()?.message ?: "Lỗi tạo khách thuê"))
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun updateTenant(propertyId: String, tenantId: String, request: TenantRequest): Result<TenantResponse> {
        return try {
            val response = tenantApiService.update(propertyId, tenantId, request)
            if (response.isSuccessful && response.body()?.code == 1000) {
                val updated = response.body()?.result!!
                tenantDao.upsertTenant(updated.toEntity())
                Result.success(updated)
            } else {
                Result.failure(Exception(response.body()?.message ?: "Lỗi cập nhật khách"))
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun deleteTenant(propertyId: String, tenantId: String): Result<Unit> {
        return try {
            val response = tenantApiService.delete(propertyId, tenantId)
            if (response.isSuccessful) {
                tenantDao.deleteTenantById(tenantId)
                Result.success(Unit)
            } else {
                Result.failure(Exception("Lỗi xóa khách thuê"))
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }
}
