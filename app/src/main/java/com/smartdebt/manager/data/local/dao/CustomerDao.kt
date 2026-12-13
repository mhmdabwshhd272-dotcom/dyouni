package com.smartdebt.manager.data.local.dao

import androidx.room.*
import com.smartdebt.manager.data.local.entities.CustomerEntity
import com.smartdebt.manager.data.local.entities.CustomerBalance
import com.smartdebt.manager.data.local.entities.CustomerWithTransactions
import kotlinx.coroutines.flow.Flow

@Dao
interface CustomerDao {
    
    @Query("SELECT * FROM customers WHERE isDeleted = 0 ORDER BY name ASC")
    fun getAllCustomers(): Flow<List<CustomerEntity>>
    
    @Query("SELECT * FROM customers WHERE id = :customerId AND isDeleted = 0")
    fun getCustomerById(customerId: Long): Flow<CustomerEntity?>
    
    @Query("SELECT * FROM customers WHERE id = :customerId AND isDeleted = 0")
    suspend fun getCustomerByIdSync(customerId: Long): CustomerEntity?
    
    @Transaction
    @Query("SELECT * FROM customers WHERE id = :customerId AND isDeleted = 0")
    fun getCustomerWithTransactions(customerId: Long): Flow<CustomerWithTransactions?>
    
    @Query("""
        SELECT * FROM customers 
        WHERE (name LIKE '%' || :query || '%' OR phoneNumber LIKE '%' || :query || '%') 
        AND isDeleted = 0 
        ORDER BY name ASC
    """)
    fun searchCustomers(query: String): Flow<List<CustomerEntity>>
    
    @Query("""
        SELECT 
            c.id as customerId,
            c.name as customerName,
            c.phoneNumber as phoneNumber,
            COALESCE(SUM(CASE WHEN t.transactionType = 'DEBT' AND t.isReversed = 0 THEN t.amount ELSE 0 END), 0) as totalDebt,
            COALESCE(SUM(CASE WHEN t.transactionType = 'PAYMENT' AND t.isReversed = 0 THEN t.amount ELSE 0 END), 0) as totalPaid,
            COALESCE(SUM(CASE WHEN t.transactionType = 'DEBT' AND t.isReversed = 0 THEN t.amount ELSE 0 END), 0) - 
            COALESCE(SUM(CASE WHEN t.transactionType = 'PAYMENT' AND t.isReversed = 0 THEN t.amount ELSE 0 END), 0) as remainingBalance,
            MAX(t.transactionDate) as lastTransactionDate
        FROM customers c
        LEFT JOIN transactions t ON c.id = t.customerId
        WHERE c.isDeleted = 0
        GROUP BY c.id
        ORDER BY remainingBalance DESC
    """)
    fun getCustomersWithBalances(): Flow<List<CustomerBalance>>
    
    @Query("""
        SELECT 
            c.id as customerId,
            c.name as customerName,
            c.phoneNumber as phoneNumber,
            COALESCE(SUM(CASE WHEN t.transactionType = 'DEBT' AND t.isReversed = 0 THEN t.amount ELSE 0 END), 0) as totalDebt,
            COALESCE(SUM(CASE WHEN t.transactionType = 'PAYMENT' AND t.isReversed = 0 THEN t.amount ELSE 0 END), 0) as totalPaid,
            COALESCE(SUM(CASE WHEN t.transactionType = 'DEBT' AND t.isReversed = 0 THEN t.amount ELSE 0 END), 0) - 
            COALESCE(SUM(CASE WHEN t.transactionType = 'PAYMENT' AND t.isReversed = 0 THEN t.amount ELSE 0 END), 0) as remainingBalance,
            MAX(t.transactionDate) as lastTransactionDate
        FROM customers c
        LEFT JOIN transactions t ON c.id = t.customerId
        WHERE c.id = :customerId AND c.isDeleted = 0
        GROUP BY c.id
    """)
    fun getCustomerBalance(customerId: Long): Flow<CustomerBalance?>
    
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertCustomer(customer: CustomerEntity): Long
    
    @Update
    suspend fun updateCustomer(customer: CustomerEntity)
    
    @Query("UPDATE customers SET isDeleted = 1, updatedAt = :timestamp WHERE id = :customerId")
    suspend fun softDeleteCustomer(customerId: Long, timestamp: Long = System.currentTimeMillis())
    
    @Query("SELECT COUNT(*) FROM customers WHERE isDeleted = 0")
    fun getTotalCustomersCount(): Flow<Int>
    
    @Query("""
        SELECT COUNT(*) FROM (
            SELECT c.id FROM customers c
            INNER JOIN transactions t ON c.id = t.customerId AND t.isReversed = 0
            WHERE c.isDeleted = 0
            GROUP BY c.id
            HAVING SUM(CASE WHEN t.transactionType = 'DEBT' THEN t.amount ELSE 0 END) >
                   SUM(CASE WHEN t.transactionType = 'PAYMENT' THEN t.amount ELSE 0 END)
        )
    """)
    fun getCustomersWithDebtsCount(): Flow<Int>
}
