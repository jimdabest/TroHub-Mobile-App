package com.uth.trohub.data.repository

import android.content.Context
import com.uth.trohub.data.local.TroHubDatabase
import com.uth.trohub.data.network.RetrofitClient

object RepositoryProvider {
    private lateinit var database: TroHubDatabase

    fun init(context: Context) {
        database = TroHubDatabase.getDatabase(context)
    }

    val roomRepository: RoomRepository by lazy {
        RoomRepository(database.roomDao(), RetrofitClient.roomApi)
    }

    val servicePriceRepository: ServicePriceRepository by lazy {
        ServicePriceRepository(database.servicePriceDao(), RetrofitClient.servicePriceApi)
    }

    val propertyRepository: PropertyRepository by lazy {
        PropertyRepository(database.propertyDao(), RetrofitClient.propertyApi)
    }

    val tenantRepository: TenantRepository by lazy {
        TenantRepository(database.tenantDao(), RetrofitClient.tenantApi)
    }

    val contractRepository: ContractRepository by lazy {
        ContractRepository(database.contractDao(), RetrofitClient.contractApi)
    }

    val invoiceRepository: InvoiceRepository by lazy {
        InvoiceRepository(database.invoiceDao(), RetrofitClient.invoiceApi)
    }

    val syncQueueDao by lazy {
        database.syncQueueDao()
    }
}
