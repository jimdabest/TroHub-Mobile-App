package com.uth.trohub.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import com.uth.trohub.data.local.dao.*
import com.uth.trohub.data.local.entity.*

@Database(
    entities = [
        RoomEntity::class,
        ServicePriceEntity::class,
        PropertyEntity::class,
        TenantEntity::class,
        ContractEntity::class,
        InvoiceSummaryEntity::class,
        SyncQueueEntity::class
    ],
    version = 1,
    exportSchema = false
)
abstract class TroHubDatabase : RoomDatabase() {
    abstract fun roomDao(): RoomDao
    abstract fun servicePriceDao(): ServicePriceDao
    abstract fun propertyDao(): PropertyDao
    abstract fun tenantDao(): TenantDao
    abstract fun contractDao(): ContractDao
    abstract fun invoiceDao(): InvoiceDao
    abstract fun syncQueueDao(): SyncQueueDao

    companion object {
        @Volatile
        private var INSTANCE: TroHubDatabase? = null

        fun getDatabase(context: Context): TroHubDatabase {
            return INSTANCE ?: synchronized(this) {
                val instance = Room.databaseBuilder(
                    context.applicationContext,
                    TroHubDatabase::class.java,
                    "trohub_database"
                )
                    .fallbackToDestructiveMigration()
                    .build()
                INSTANCE = instance
                instance
            }
        }
    }
}
