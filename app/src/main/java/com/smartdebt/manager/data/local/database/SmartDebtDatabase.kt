package com.smartdebt.manager.data.local.database

import androidx.room.Database
import androidx.room.RoomDatabase
import androidx.room.TypeConverters
import com.smartdebt.manager.data.local.dao.CustomerDao
import com.smartdebt.manager.data.local.dao.TransactionDao
import com.smartdebt.manager.data.local.entities.CustomerEntity
import com.smartdebt.manager.data.local.entities.TransactionEntity

@Database(
    entities = [
        CustomerEntity::class,
        TransactionEntity::class
    ],
    version = 1,
    exportSchema = true
)
@TypeConverters(Converters::class)
abstract class SmartDebtDatabase : RoomDatabase() {
    
    abstract fun customerDao(): CustomerDao
    abstract fun transactionDao(): TransactionDao
    
    companion object {
        const val DATABASE_NAME = "smart_debt_database.db"
    }
}
