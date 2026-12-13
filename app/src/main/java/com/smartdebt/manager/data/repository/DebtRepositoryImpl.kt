package com.smartdebt.manager.data.repository

import com.smartdebt.manager.data.local.dao.CustomerDao
import com.smartdebt.manager.data.local.dao.TransactionDao
import com.smartdebt.manager.data.local.entities.*
import com.smartdebt.manager.domain.model.Customer
import com.smartdebt.manager.domain.model.Transaction
import com.smartdebt.manager.domain.repository.DebtRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class DebtRepositoryImpl @Inject constructor(
    private val customerDao: CustomerDao,
    private val transactionDao: TransactionDao
) : DebtRepository {
    
    override fun getAllCustomers(): Flow<List<Customer>> {
        return customerDao.getAllCustomers().map { entities ->
            entities.map { it.toCustomer() }
        }
    }
    
    override fun getCustomerById(customerId: Long): Flow<Customer?> {
        return customerDao.getCustomerById(customerId).map { it?.toCustomer() }
    }
    
    override fun getCustomersWithBalances(): Flow<List<CustomerBalance>> {
        return customerDao.getCustomersWithBalances()
    }
    
    override fun getCustomerBalance(customerId: Long): Flow<CustomerBalance?> {
        return customerDao.getCustomerBalance(customerId)
    }
    
    override fun searchCustomers(query: String): Flow<List<Customer>> {
        return customerDao.searchCustomers(query).map { entities ->
            entities.map { it.toCustomer() }
        }
    }
    
    override suspend fun insertCustomer(customer: Customer): Long {
        return customerDao.insertCustomer(customer.toEntity())
    }
    
    override suspend fun updateCustomer(customer: Customer) {
        customerDao.updateCustomer(customer.toEntity())
    }
    
    override suspend fun deleteCustomer(customerId: Long) {
        customerDao.softDeleteCustomer(customerId)
    }
    
    override fun getCustomerTransactions(customerId: Long): Flow<List<Transaction>> {
        return transactionDao.getCustomerTransactions(customerId).map { entities ->
            entities.map { it.toTransaction() }
        }
    }
    
    override fun getRecentTransactions(limit: Int): Flow<List<Transaction>> {
        return transactionDao.getRecentTransactions(limit).map { entities ->
            entities.map { it.toTransaction() }
        }
    }
    
    override suspend fun addDebt(
        customerId: Long,
        amount: Long,
        description: String,
        dueDate: Long?
    ): Result<Transaction> {
        return try {
            val customer = customerDao.getCustomerByIdSync(customerId)
                ?: return Result.failure(Exception("Customer not found"))
            
            if (amount <= 0) return Result.failure(Exception("Invalid amount"))
            val previousBalance = transactionDao.getCustomerBalanceSync(customerId)
            val newBalance = previousBalance + amount
            
            val receiptNumber = transactionDao.generateReceiptNumber()
            
            val transaction = TransactionEntity(
                customerId = customerId,
                transactionType = TransactionType.DEBT,
                amount = amount,
                previousBalance = previousBalance,
                newBalance = newBalance,
                dueDate = dueDate,
                description = description,
                receiptNumber = receiptNumber
            )
            
            val id = transactionDao.insertTransaction(transaction)
            Result.success(transaction.copy(id = id).toTransaction())
        } catch (e: Exception) {
            Result.failure(e)
        }
    }
    
    override suspend fun addPayment(
        customerId: Long,
        amount: Long,
        paymentMethod: PaymentMethod,
        notes: String,
        allowOverpayment: Boolean
    ): Result<Transaction> {
        return try {
            val customer = customerDao.getCustomerByIdSync(customerId)
                ?: return Result.failure(Exception("Customer not found"))
            if (amount <= 0) return Result.failure(Exception("Invalid amount"))

            val previousBalance = transactionDao.getCustomerBalanceSync(customerId)
            if (amount > previousBalance && !allowOverpayment) {
                return Result.failure(Exception("Payment exceeds debt"))
            }
            val newBalance = previousBalance - amount
            
            val receiptNumber = transactionDao.generateReceiptNumber()
            
            val transaction = TransactionEntity(
                customerId = customerId,
                transactionType = TransactionType.PAYMENT,
                amount = amount,
                previousBalance = previousBalance,
                newBalance = newBalance,
                paymentMethod = paymentMethod,
                notes = notes,
                receiptNumber = receiptNumber
            )
            
            val id = transactionDao.insertTransaction(transaction)
            Result.success(transaction.copy(id = id).toTransaction())
        } catch (e: Exception) {
            Result.failure(e)
        }
    }
    
    override fun getTotalDebts(): Flow<Long> {
        return transactionDao.getTotalDebts()
    }
    
    override fun getTotalPayments(): Flow<Long> {
        return transactionDao.getTotalPayments()
    }
    
    override fun getTodayDebts(startOfDay: Long, endOfDay: Long): Flow<Long> {
        return transactionDao.getTodayDebts(startOfDay, endOfDay)
    }
    
    override fun getTodayPayments(startOfDay: Long, endOfDay: Long): Flow<Long> {
        return transactionDao.getTodayPayments(startOfDay, endOfDay)
    }
    
    override fun getTotalCustomersCount(): Flow<Int> {
        return customerDao.getTotalCustomersCount()
    }
    
    override fun getCustomersWithDebtsCount(): Flow<Int> {
        return customerDao.getCustomersWithDebtsCount()
    }
    
    override fun getOverdueDebts(): Flow<List<Transaction>> {
        return transactionDao.getOverdueDebts().map { entities ->
            entities.map { it.toTransaction() }
        }
    }
}

// Extension functions for mapping
private fun CustomerEntity.toCustomer() = Customer(
    id = id,
    name = name,
    phoneNumber = phoneNumber,
    address = address,
    notes = notes,
    createdAt = createdAt,
    updatedAt = updatedAt
)

private fun Customer.toEntity() = CustomerEntity(
    id = id,
    name = name,
    phoneNumber = phoneNumber,
    address = address,
    notes = notes,
    createdAt = createdAt,
    updatedAt = updatedAt
)

private fun TransactionEntity.toTransaction() = Transaction(
    id = id,
    customerId = customerId,
    transactionType = transactionType,
    amount = amount,
    previousBalance = previousBalance,
    newBalance = newBalance,
    transactionDate = transactionDate,
    dueDate = dueDate,
    description = description,
    paymentMethod = paymentMethod,
    receiptNumber = receiptNumber,
    isReversed = isReversed,
    notes = notes
)
