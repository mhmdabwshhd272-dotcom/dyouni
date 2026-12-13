package com.smartdebt.manager.data.local.database

import androidx.room.TypeConverter
import com.smartdebt.manager.data.local.entities.TransactionType
import com.smartdebt.manager.data.local.entities.PaymentMethod

class Converters {
    
    @TypeConverter
    fun fromTransactionType(value: TransactionType): String {
        return value.name
    }
    
    @TypeConverter
    fun toTransactionType(value: String): TransactionType {
        return TransactionType.valueOf(value)
    }
    
    @TypeConverter
    fun fromPaymentMethod(value: PaymentMethod?): String? {
        return value?.name
    }
    
    @TypeConverter
    fun toPaymentMethod(value: String?): PaymentMethod? {
        return value?.let { PaymentMethod.valueOf(it) }
    }
}
