package com.smartdebt.manager.data.local.dao

import androidx.room.*
import com.smartdebt.manager.data.local.entities.TransactionEntity
import com.smartdebt.manager.data.local.entities.TransactionType
import kotlinx.coroutines.flow.Flow

@Dao
interface TransactionDao {
    
    @Query("SELECT * FROM transactions WHERE customerId = :customerId ORDER BY transactionDate DESC")
    fun getCustomerTransactions(customerId: Long): Flow<List<TransactionEntity>>
    
    @Query("""
        SELECT COALESCE(SUM(CASE WHEN transactionType = 'DEBT' THEN amount ELSE -amount END), 0)
        FROM transactions
        WHERE customerId = :customerId AND isReversed = 0 AND transactionType IN ('DEBT', 'PAYMENT')
    """)
    suspend fun getCustomerBalanceSync(customerId: Long): Long

    @Query("SELECT * FROM transactions WHERE id = :transactionId")
    suspend fun getTransactionById(transactionId: Long): TransactionEntity?
    
    @Query("SELECT * FROM transactions ORDER BY transactionDate DESC LIMIT :limit")
    fun getRecentTransactions(limit: Int = 20): Flow<List<TransactionEntity>>
    
    @Query("""
        SELECT * FROM transactions 
        WHERE transactionDate >= :startDate AND transactionDate <= :endDate
        ORDER BY transactionDate DESC
    """)
    fun getTransactionsByDateRange(startDate: Long, endDate: Long): Flow<List<TransactionEntity>>
    
    @Query("""
        SELECT * FROM transactions 
        WHERE transactionType = :type AND isReversed = 0
        AND transactionDate >= :startDate AND transactionDate <= :endDate
        ORDER BY transactionDate DESC
    """)
    fun getTransactionsByType(
        type: TransactionType,
        startDate: Long,
        endDate: Long
    ): Flow<List<TransactionEntity>>
    
    @Query("""
        SELECT COALESCE(SUM(amount), 0) FROM transactions 
        WHERE transactionType = 'DEBT' AND isReversed = 0
    """)
    fun getTotalDebts(): Flow<Long>
    
    @Query("""
        SELECT COALESCE(SUM(amount), 0) FROM transactions 
        WHERE transactionType = 'PAYMENT' AND isReversed = 0
    """)
    fun getTotalPayments(): Flow<Long>
    
    @Query("""
        SELECT COALESCE(SUM(amount), 0) FROM transactions 
        WHERE transactionType = 'DEBT' AND isReversed = 0
        AND transactionDate >= :startOfDay AND transactionDate <= :endOfDay
    """)
    fun getTodayDebts(startOfDay: Long, endOfDay: Long): Flow<Long>
    
    @Query("""
        SELECT COALESCE(SUM(amount), 0) FROM transactions 
        WHERE transactionType = 'PAYMENT' AND isReversed = 0
        AND transactionDate >= :startOfDay AND transactionDate <= :endOfDay
    """)
    fun getTodayPayments(startOfDay: Long, endOfDay: Long): Flow<Long>
    
    @Query("""
        SELECT * FROM transactions 
        WHERE dueDate IS NOT NULL AND dueDate < :currentDate 
        AND transactionType = 'DEBT' AND isReversed = 0
        AND newBalance > 0
        ORDER BY dueDate ASC
    """)
    fun getOverdueDebts(currentDate: Long = System.currentTimeMillis()): Flow<List<TransactionEntity>>
    
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertTransaction(transaction: TransactionEntity): Long
    
    @Update
    suspend fun updateTransaction(transaction: TransactionEntity)
    
    @Query("UPDATE transactions SET isReversed = 1 WHERE id = :transactionId")
    suspend fun reverseTransaction(transactionId: Long)
    
    @Query("SELECT MAX(CAST(SUBSTR(receiptNumber, 2) AS INTEGER)) FROM transactions WHERE receiptNumber LIKE 'R%'")
    suspend fun getLastReceiptNumber(): Int?
    
    @Transaction
    suspend fun generateReceiptNumber(): String {
        val lastNumber = getLastReceiptNumber() ?: 0
        return "R${(lastNumber + 1).toString().padStart(8, '0')}"
    }
}
