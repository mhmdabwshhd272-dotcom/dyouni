package com.smartdebt.manager.domain.repository

import com.smartdebt.manager.data.local.entities.CustomerBalance
import com.smartdebt.manager.data.local.entities.PaymentMethod
import com.smartdebt.manager.domain.model.Customer
import com.smartdebt.manager.domain.model.Transaction
import kotlinx.coroutines.flow.Flow

interface DebtRepository {
    
    // Customer operations
    fun getAllCustomers(): Flow<List<Customer>>
    fun getCustomerById(customerId: Long): Flow<Customer?>
    fun getCustomersWithBalances(): Flow<List<CustomerBalance>>
    fun getCustomerBalance(customerId: Long): Flow<CustomerBalance?>
    fun searchCustomers(query: String): Flow<List<Customer>>
    suspend fun insertCustomer(customer: Customer): Long
    suspend fun updateCustomer(customer: Customer)
    suspend fun deleteCustomer(customerId: Long)
    
    // Transaction operations
    fun getCustomerTransactions(customerId: Long): Flow<List<Transaction>>
    fun getRecentTransactions(limit: Int = 20): Flow<List<Transaction>>
    suspend fun getTransaction(transactionId: Long): Transaction?
    suspend fun revertTransaction(transactionId: Long, reason: String = ""): Result<Transaction>
    suspend fun addDebt(
        customerId: Long,
        amount: Long,
        description: String,
        dueDate: Long? = null
    ): Result<Transaction>
    suspend fun addPayment(
        customerId: Long,
        amount: Long,
        paymentMethod: PaymentMethod,
        notes: String = "",
        allowOverpayment: Boolean = false
    ): Result<Transaction>
    
    // Statistics
    fun getTotalDebts(): Flow<Long>
    fun getTotalPayments(): Flow<Long>
    fun getTodayDebts(startOfDay: Long, endOfDay: Long): Flow<Long>
    fun getTodayPayments(startOfDay: Long, endOfDay: Long): Flow<Long>
    fun getTotalCustomersCount(): Flow<Int>
    fun getCustomersWithDebtsCount(): Flow<Int>
    fun getOverdueDebts(): Flow<List<Transaction>>
    fun getTransactionsInRange(start: Long, end: Long): Flow<List<Transaction>>
}
