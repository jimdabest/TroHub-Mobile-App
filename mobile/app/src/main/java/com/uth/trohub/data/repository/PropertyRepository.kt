package com.uth.trohub.data.repository

import com.uth.trohub.data.local.dao.PropertyDao
import com.uth.trohub.data.local.entity.toEntity
import com.uth.trohub.data.model.PropertyRequest
import com.uth.trohub.data.model.PropertyResponse
import com.uth.trohub.data.network.PropertyApiService
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

class PropertyRepository(
    private val propertyDao: PropertyDao,
    private val propertyApiService: PropertyApiService
) {
    fun getPropertiesFlow(): Flow<List<PropertyResponse>> {
        return propertyDao.getAllPropertiesFlow().map { entities ->
            entities.map { it.toResponse() }
        }
    }

    suspend fun getCachedProperties(): List<PropertyResponse> {
        return propertyDao.getAllProperties().map { it.toResponse() }
    }

    suspend fun refreshProperties(): Result<List<PropertyResponse>> {
        return try {
            val response = propertyApiService.listMine()
            if (response.isSuccessful && response.body()?.code == 1000) {
                val list = response.body()?.result ?: emptyList()
                propertyDao.upsertProperties(list.map { it.toEntity() })
                Result.success(list)
            } else {
                Result.failure(Exception(response.body()?.message ?: "Lỗi tải nhà trọ"))
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun createProperty(request: PropertyRequest): Result<PropertyResponse> {
        return try {
            val response = propertyApiService.create(request)
            if (response.isSuccessful && response.body()?.code == 1000) {
                val created = response.body()?.result!!
                propertyDao.upsertProperty(created.toEntity())
                Result.success(created)
            } else {
                Result.failure(Exception(response.body()?.message ?: "Lỗi tạo nhà trọ"))
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }
}
