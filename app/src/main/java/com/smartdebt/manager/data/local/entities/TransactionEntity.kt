package com.smartdebt.manager.data.local.entities

import androidx.room.Entity
import androidx.room.PrimaryKey
import androidx.room.ForeignKey
import androidx.room.Index

@Entity(
    tableName = "transactions",
    foreignKeys = [
        ForeignKey(
            entity = CustomerEntity::class,
            parentColumns = ["id"],
            childColumns = ["customerId"],
            onDelete = ForeignKey.RESTRICT
        )
    ],
    indices = [Index(value = ["customerId"]), Index(value = ["transactionDate"])]
)
data class TransactionEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    val customerId: Long,
    val transactionType: TransactionType,
    val amount: Long, // Amount in smallest currency unit (fils for IQD)
    val previousBalance: Long,
    val newBalance: Long,
    val transactionDate: Long = System.currentTimeMillis(),
    val dueDate: Long? = null,
    val description: String = "",
    val paymentMethod: PaymentMethod? = null,
    val receiptNumber: String,
    val isReversed: Boolean = false,
    val reversedBy: Long? = null, // ID of reversing transaction
    val notes: String = "",
    val createdAt: Long = System.currentTimeMillis()
)

enum class TransactionType {
    DEBT,
    PAYMENT,
    ADJUSTMENT,
    REVERSAL
}

enum class PaymentMethod {
    CASH,
    BANK_TRANSFER,
    CHECK,
    ONLINE,
    OTHER
}
