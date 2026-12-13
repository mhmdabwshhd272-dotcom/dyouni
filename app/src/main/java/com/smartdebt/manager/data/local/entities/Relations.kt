package com.smartdebt.manager.data.local.entities

import androidx.room.Embedded
import androidx.room.Relation

data class CustomerWithTransactions(
    @Embedded val customer: CustomerEntity,
    @Relation(
        parentColumn = "id",
        entityColumn = "customerId"
    )
    val transactions: List<TransactionEntity>
)

data class CustomerBalance(
    val customerId: Long,
    val customerName: String,
    val phoneNumber: String,
    val totalDebt: Long,
    val totalPaid: Long,
    val remainingBalance: Long,
    val lastTransactionDate: Long?
)
