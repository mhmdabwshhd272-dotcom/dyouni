package com.smartdebt.manager.utils.pdf

import com.smartdebt.manager.domain.repository.DebtRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import java.io.File
import javax.inject.Inject
import javax.inject.Singleton

data class GeneratedReceipt(
    val receiptNumber: String,
    val files: Map<ReceiptFormat, File>
)

@Singleton
class ReceiptService @Inject constructor(
    private val generator: ReceiptPdfGenerator,
    private val repository: DebtRepository
) {

    suspend fun generateAll(transactionId: Long): GeneratedReceipt = withContext(Dispatchers.IO) {
        val tx = repository.getTransaction(transactionId) ?: error("Transaction not found")
        val customer = repository.getCustomerById(tx.customerId).first() ?: error("Customer not found")
        val data = ReceiptData(
            businessName = BUSINESS_NAME,
            receiptNumber = tx.receiptNumber,
            customerName = customer.name,
            customerPhone = customer.phoneNumber,
            type = tx.transactionType,
            amountIqd = tx.amount,
            previousBalance = tx.previousBalance,
            newBalance = tx.newBalance,
            date = tx.transactionDate,
            paymentMethod = tx.paymentMethod,
            description = tx.description.ifBlank { tx.notes }
        )
        GeneratedReceipt(
            receiptNumber = tx.receiptNumber,
            files = ReceiptFormat.values().associateWith { generator.generate(data, it) }
        )
    }

    companion object {
        const val BUSINESS_NAME = "مدير الديون الذكي"
    }
}
