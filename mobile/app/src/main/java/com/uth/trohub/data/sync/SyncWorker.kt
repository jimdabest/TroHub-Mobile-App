package com.uth.trohub.data.sync

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.uth.trohub.data.local.TokenManager
import com.uth.trohub.data.repository.RepositoryProvider

class SyncWorker(
    appContext: Context,
    workerParams: WorkerParameters
) : CoroutineWorker(appContext, workerParams) {

    override suspend fun doWork(): Result {
        if (!TokenManager.isLoggedIn()) {
            return Result.success()
        }

        val propertyId = TokenManager.getActivePropertyId()
        if (propertyId.isNullOrBlank()) {
            return Result.success()
        }

        return try {
            // Đồng bộ ngầm các bảng dữ liệu
            RepositoryProvider.propertyRepository.refreshProperties()
            RepositoryProvider.roomRepository.refreshRooms(propertyId)
            RepositoryProvider.servicePriceRepository.refreshServices(propertyId)
            RepositoryProvider.tenantRepository.refreshTenants(propertyId)
            RepositoryProvider.contractRepository.refreshContracts(propertyId)
            RepositoryProvider.invoiceRepository.refreshInvoices(propertyId)

            Result.success()
        } catch (e: Exception) {
            Result.retry()
        }
    }
}
