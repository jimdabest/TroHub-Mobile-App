package com.uth.trohub.data.repository

import com.uth.trohub.data.local.dao.ContractDao
import com.uth.trohub.data.local.entity.toEntity
import com.uth.trohub.data.model.ContractCreationRequest
import com.uth.trohub.data.model.ContractResponse
import com.uth.trohub.data.network.ContractApiService
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

class ContractRepository(
    private val contractDao: ContractDao,
    private val contractApiService: ContractApiService
) {
    fun getContractsFlow(propertyId: String): Flow<List<ContractResponse>> {
        return contractDao.getContractsByPropertyFlow(propertyId).map { entities ->
            entities.map { it.toResponse() }
        }
    }

    suspend fun getCachedContracts(propertyId: String): List<ContractResponse> {
        return contractDao.getContractsByProperty(propertyId).map { it.toResponse() }
    }

    suspend fun refreshContracts(propertyId: String): Result<List<ContractResponse>> {
        return try {
            val response = contractApiService.list(propertyId, status = null, page = 0, size = 100)
            if (response.isSuccessful && response.body()?.code == 1000) {
                val list = response.body()?.result?.items ?: emptyList()
                val entities = list.map { it.toEntity() }
                contractDao.upsertContracts(entities)
                Result.success(list)
            } else {
                Result.failure(Exception(response.body()?.message ?: "Lỗi tải hợp đồng"))
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun createContract(propertyId: String, request: ContractCreationRequest): Result<ContractResponse> {
        return try {
            val response = contractApiService.create(propertyId, request)
            if (response.isSuccessful && response.body()?.code == 1000) {
                val created = response.body()?.result!!
                contractDao.upsertContract(created.toEntity())
                Result.success(created)
            } else {
                Result.failure(Exception(response.body()?.message ?: "Lỗi tạo hợp đồng"))
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }
}
