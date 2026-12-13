package com.smartdebt.manager.utils

import java.text.NumberFormat
import java.util.*

fun formatCurrency(amount: Long): String {
    val format = NumberFormat.getCurrencyInstance(Locale("ar", "IQ"))
    format.maximumFractionDigits = 0
    val formatted = format.format(amount)
    return "$formatted د.ع"
}

fun formatCurrency(amount: Double): String {
    return formatCurrency(amount.toLong())
}

fun parseCurrency(amount: String): Long {
    return try {
        amount.replace("[^0-9]".toRegex(), "").toLong()
    } catch (e: Exception) {
        0L
    }
}
