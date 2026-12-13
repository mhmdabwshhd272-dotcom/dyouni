package com.smartdebt.manager.domain.model

import com.smartdebt.manager.data.local.entities.PaymentMethod
import com.smartdebt.manager.data.local.entities.TransactionType

data class Transaction(
    val id: Long = 0,
    val customerId: Long,
    val transactionType: TransactionType,
    val amount: Long,
    val previousBalance: Long,
    val newBalance: Long,
    val transactionDate: Long = System.currentTimeMillis(),
    val dueDate: Long? = null,
    val description: String = "",
    val paymentMethod: PaymentMethod? = null,
    val receiptNumber: String,
    val isReversed: Boolean = false,
    val notes: String = ""
)
