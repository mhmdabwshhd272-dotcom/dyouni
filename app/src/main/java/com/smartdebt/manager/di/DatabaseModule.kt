package com.smartdebt.manager.di

import android.content.Context
import androidx.room.Room
import com.smartdebt.manager.data.local.dao.CustomerDao
import com.smartdebt.manager.data.local.dao.TransactionDao
import com.smartdebt.manager.data.local.database.SmartDebtDatabase
import com.smartdebt.manager.data.repository.DebtRepositoryImpl
import com.smartdebt.manager.domain.repository.DebtRepository
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object DatabaseModule {
    
    @Provides
    @Singleton
    fun provideSmartDebtDatabase(
        @ApplicationContext context: Context
    ): SmartDebtDatabase {
        return Room.databaseBuilder(
            context,
            SmartDebtDatabase::class.java,
            SmartDebtDatabase.DATABASE_NAME
        )
            .fallbackToDestructiveMigration()
            .build()
    }
    
    @Provides
    @Singleton
    fun provideCustomerDao(database: SmartDebtDatabase): CustomerDao {
        return database.customerDao()
    }
    
    @Provides
    @Singleton
    fun provideTransactionDao(database: SmartDebtDatabase): TransactionDao {
        return database.transactionDao()
    }
    
    @Provides
    @Singleton
    fun provideDebtRepository(
        database: SmartDebtDatabase,
        customerDao: CustomerDao,
        transactionDao: TransactionDao
    ): DebtRepository {
        return DebtRepositoryImpl(database, customerDao, transactionDao)
    }
}
