package com.uth.trohub.data.local.dao

import androidx.room.*
import com.uth.trohub.data.local.entity.*
import kotlinx.coroutines.flow.Flow

@Dao
interface RoomDao {
    @Query("SELECT * FROM rooms WHERE propertyId = :propertyId ORDER BY code ASC")
    fun getRoomsByPropertyFlow(propertyId: String): Flow<List<RoomEntity>>

    @Query("SELECT * FROM rooms WHERE propertyId = :propertyId ORDER BY code ASC")
    suspend fun getRoomsByProperty(propertyId: String): List<RoomEntity>

    @Query("SELECT * FROM rooms WHERE id = :id")
    fun getRoomByIdFlow(id: String): Flow<RoomEntity?>

    @Query("SELECT * FROM rooms WHERE id = :id")
    suspend fun getRoomById(id: String): RoomEntity?

    @Upsert
    suspend fun upsertRooms(rooms: List<RoomEntity>)

    @Upsert
    suspend fun upsertRoom(room: RoomEntity)

    @Query("DELETE FROM rooms WHERE id = :id")
    suspend fun deleteRoomById(id: String)

    @Query("DELETE FROM rooms WHERE propertyId = :propertyId")
    suspend fun deleteRoomsByProperty(propertyId: String)
}

@Dao
interface ServicePriceDao {
    @Query("SELECT * FROM service_prices WHERE propertyId = :propertyId ORDER BY name ASC")
    fun getServicesByPropertyFlow(propertyId: String): Flow<List<ServicePriceEntity>>

    @Query("SELECT * FROM service_prices WHERE propertyId = :propertyId ORDER BY name ASC")
    suspend fun getServicesByProperty(propertyId: String): List<ServicePriceEntity>

    @Upsert
    suspend fun upsertServices(services: List<ServicePriceEntity>)

    @Upsert
    suspend fun upsertService(service: ServicePriceEntity)

    @Query("DELETE FROM service_prices WHERE id = :id")
    suspend fun deleteServiceById(id: String)

    @Query("DELETE FROM service_prices WHERE propertyId = :propertyId")
    suspend fun deleteServicesByProperty(propertyId: String)
}

@Dao
interface PropertyDao {
    @Query("SELECT * FROM properties ORDER BY name ASC")
    fun getAllPropertiesFlow(): Flow<List<PropertyEntity>>

    @Query("SELECT * FROM properties ORDER BY name ASC")
    suspend fun getAllProperties(): List<PropertyEntity>

    @Query("SELECT * FROM properties WHERE id = :id")
    suspend fun getPropertyById(id: String): PropertyEntity?

    @Upsert
    suspend fun upsertProperties(properties: List<PropertyEntity>)

    @Upsert
    suspend fun upsertProperty(property: PropertyEntity)

    @Query("DELETE FROM properties WHERE id = :id")
    suspend fun deletePropertyById(id: String)
}

@Dao
interface TenantDao {
    @Query("SELECT * FROM tenants WHERE propertyId = :propertyId ORDER BY fullName ASC")
    fun getTenantsByPropertyFlow(propertyId: String): Flow<List<TenantEntity>>

    @Query("SELECT * FROM tenants WHERE propertyId = :propertyId ORDER BY fullName ASC")
    suspend fun getTenantsByProperty(propertyId: String): List<TenantEntity>

    @Query("SELECT * FROM tenants WHERE id = :id")
    suspend fun getTenantById(id: String): TenantEntity?

    @Upsert
    suspend fun upsertTenants(tenants: List<TenantEntity>)

    @Upsert
    suspend fun upsertTenant(tenant: TenantEntity)

    @Query("DELETE FROM tenants WHERE id = :id")
    suspend fun deleteTenantById(id: String)
}

@Dao
interface ContractDao {
    @Query("SELECT * FROM contracts WHERE propertyId = :propertyId ORDER BY createdAt DESC")
    fun getContractsByPropertyFlow(propertyId: String): Flow<List<ContractEntity>>

    @Query("SELECT * FROM contracts WHERE propertyId = :propertyId ORDER BY createdAt DESC")
    suspend fun getContractsByProperty(propertyId: String): List<ContractEntity>

    @Query("SELECT * FROM contracts WHERE id = :id")
    suspend fun getContractById(id: String): ContractEntity?

    @Upsert
    suspend fun upsertContracts(contracts: List<ContractEntity>)

    @Upsert
    suspend fun upsertContract(contract: ContractEntity)

    @Query("DELETE FROM contracts WHERE id = :id")
    suspend fun deleteContractById(id: String)
}

@Dao
interface InvoiceDao {
    @Query("SELECT * FROM invoices WHERE propertyId = :propertyId ORDER BY period DESC")
    fun getInvoicesByPropertyFlow(propertyId: String): Flow<List<InvoiceSummaryEntity>>

    @Query("SELECT * FROM invoices WHERE propertyId = :propertyId ORDER BY period DESC")
    suspend fun getInvoicesByProperty(propertyId: String): List<InvoiceSummaryEntity>

    @Upsert
    suspend fun upsertInvoices(invoices: List<InvoiceSummaryEntity>)

    @Upsert
    suspend fun upsertInvoice(invoice: InvoiceSummaryEntity)

    @Query("DELETE FROM invoices WHERE id = :id")
    suspend fun deleteInvoiceById(id: String)
}

@Dao
interface SyncQueueDao {
    @Query("SELECT * FROM sync_queue WHERE status = 'PENDING' ORDER BY createdAt ASC")
    suspend fun getPendingTasks(): List<SyncQueueEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun enqueue(task: SyncQueueEntity): Long

    @Update
    suspend fun updateTask(task: SyncQueueEntity)

    @Query("DELETE FROM sync_queue WHERE id = :id")
    suspend fun deleteTask(id: Long)

    @Query("SELECT COUNT(*) FROM sync_queue WHERE status = 'PENDING'")
    fun getPendingCountFlow(): Flow<Int>
}
