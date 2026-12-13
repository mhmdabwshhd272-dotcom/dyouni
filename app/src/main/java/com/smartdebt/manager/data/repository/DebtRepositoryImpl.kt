package com.smartdebt.manager.data.repository

import androidx.room.withTransaction
import com.smartdebt.manager.data.local.dao.CustomerDao
import com.smartdebt.manager.data.local.dao.TransactionDao
import com.smartdebt.manager.data.local.database.SmartDebtDatabase
import com.smartdebt.manager.data.local.entities.*
import com.smartdebt.manager.domain.model.Customer
import com.smartdebt.manager.domain.model.Transaction
import com.smartdebt.manager.domain.repository.DebtRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import javax.inject.Inject
import javax.inject.Singleton

class OverpaymentException(val remaining: Long) :
    Exception("Payment exceeds remaining balance")

@Singleton
class DebtRepositoryImpl @Inject constructor(
    private val database: SmartDebtDatabase,
    private val customerDao: CustomerDao,
    private val transactionDao: TransactionDao
) : DebtRepository {

    override fun getAllCustomers(): Flow<List<Customer>> =
        customerDao.getAllCustomers().map { list -> list.map { it.toCustomer() } }

    override fun getCustomerById(customerId: Long): Flow<Customer?> =
        customerDao.getCustomerById(customerId).map { it?.toCustomer() }

    override fun getCustomersWithBalances(): Flow<List<CustomerBalance>> =
        customerDao.getCustomersWithBalances()

    override fun getCustomerBalance(customerId: Long): Flow<CustomerBalance?> =
        customerDao.getCustomerBalance(customerId)

    override fun searchCustomers(query: String): Flow<List<Customer>> =
        customerDao.searchCustomers(query).map { list -> list.map { it.toCustomer() } }

    override suspend fun insertCustomer(customer: Customer): Long {
        require(customer.name.isNotBlank()) { "Customer name is required" }
        require(customer.phoneNumber.isNotBlank()) { "Phone number is required" }
        return customerDao.insertCustomer(customer.toEntity())
    }

    override suspend fun updateCustomer(customer: Customer) {
        require(customer.name.isNotBlank()) { "Customer name is required" }
        customerDao.updateCustomer(customer.toEntity())
    }

    override suspend fun deleteCustomer(customerId: Long) {
        customerDao.softDeleteCustomer(customerId)
    }

    override fun getCustomerTransactions(customerId: Long): Flow<List<Transaction>> =
        transactionDao.getCustomerTransactions(customerId).map { list -> list.map { it.toTransaction() } }

    override fun getRecentTransactions(limit: Int): Flow<List<Transaction>> =
        transactionDao.getRecentTransactions(limit).map { list -> list.map { it.toTransaction() } }

    override suspend fun getTransaction(transactionId: Long): Transaction? =
        transactionDao.getTransactionById(transactionId)?.toTransaction()

    override suspend fun revertTransaction(
        transactionId: Long,
        reason: String
    ): Result<Transaction> = runCatching {
        database.withTransaction {
            val original = transactionDao.getTransactionById(transactionId)
                ?: error("Transaction not found")
            require(
                original.transactionType == TransactionType.DEBT ||
                    original.transactionType == TransactionType.PAYMENT
            ) { "Only debt or payment transactions can be reverted" }
            require(!original.isReversed) { "Transaction is already reversed" }

            val previousBalance = transactionDao.getCustomerBalanceSync(original.customerId)
            val delta = if (original.transactionType == TransactionType.DEBT) {
                -original.amount
            } else {
                original.amount
            }
            val reversal = TransactionEntity(
                customerId = original.customerId,
                transactionType = TransactionType.REVERSAL,
                amount = original.amount,
                previousBalance = previousBalance,
                newBalance = previousBalance + delta,
                description = buildString {
                    append("عكس الإيصال ${original.receiptNumber}")
                    if (reason.isNotBlank()) append(": $reason")
                },
                receiptNumber = nextReceiptNumber(),
                notes = "reversal_of=$transactionId"
            )
            val reversalId = transactionDao.insertTransaction(reversal)
            transactionDao.markReversed(transactionId, reversalId)
            reversal.copy(id = reversalId).toTransaction()
        }
    }

    override suspend fun addDebt(
        customerId: Long,
        amount: Long,
        description: String,
        dueDate: Long?
    ): Result<Transaction> = runCatching {
        require(amount > 0) { "Amount must be positive" }
        database.withTransaction {
            requireNotNull(customerDao.getCustomerByIdSync(customerId)) { "Customer not found" }
            val previousBalance = transactionDao.getCustomerBalanceSync(customerId)
            val entity = TransactionEntity(
                customerId = customerId,
                transactionType = TransactionType.DEBT,
                amount = amount,
                previousBalance = previousBalance,
                newBalance = previousBalance + amount,
                dueDate = dueDate,
                description = description,
                receiptNumber = nextReceiptNumber()
            )
            entity.copy(id = transactionDao.insertTransaction(entity)).toTransaction()
        }
    }

    override suspend fun addPayment(
        customerId: Long,
        amount: Long,
        paymentMethod: PaymentMethod,
        notes: String,
        allowOverpayment: Boolean
    ): Result<Transaction> = runCatching {
        require(amount > 0) { "Amount must be positive" }
        database.withTransaction {
            requireNotNull(customerDao.getCustomerByIdSync(customerId)) { "Customer not found" }
            val previousBalance = transactionDao.getCustomerBalanceSync(customerId)
            if (amount > previousBalance && !allowOverpayment) {
                throw OverpaymentException(previousBalance)
            }
            val entity = TransactionEntity(
                customerId = customerId,
                transactionType = TransactionType.PAYMENT,
                amount = amount,
                previousBalance = previousBalance,
                newBalance = previousBalance - amount,
                paymentMethod = paymentMethod,
                notes = notes,
                receiptNumber = nextReceiptNumber()
            )
            entity.copy(id = transactionDao.insertTransaction(entity)).toTransaction()
        }
    }

    override fun getTotalDebts(): Flow<Long> = transactionDao.getTotalDebts()

    override fun getTotalPayments(): Flow<Long> = transactionDao.getTotalPayments()

    override fun getTodayDebts(startOfDay: Long, endOfDay: Long): Flow<Long> =
        transactionDao.getTodayDebts(startOfDay, endOfDay)

    override fun getTodayPayments(startOfDay: Long, endOfDay: Long): Flow<Long> =
        transactionDao.getTodayPayments(startOfDay, endOfDay)

    override fun getTotalCustomersCount(): Flow<Int> = customerDao.getTotalCustomersCount()

    override fun getCustomersWithDebtsCount(): Flow<Int> = customerDao.getCustomersWithDebtsCount()

    override fun getOverdueDebts(): Flow<List<Transaction>> =
        transactionDao.getOverdueDebts(System.currentTimeMillis()).map { list -> list.map { it.toTransaction() } }

    override fun getTransactionsInRange(start: Long, end: Long): Flow<List<Transaction>> =
        transactionDao.getTransactionsByDateRange(start, end).map { list -> list.map { it.toTransaction() } }

    private suspend fun nextReceiptNumber(): String {
        val last = transactionDao.getLastReceiptNumber() ?: 0
        return "R" + (last + 1).toString().padStart(8, '0')
    }
}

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
