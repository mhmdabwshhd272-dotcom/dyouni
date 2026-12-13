package com.smartdebt.manager.utils

import java.util.Locale

/** Formats an IQD amount stored in whole dinars, e.g. 1234567 -> "1,234,567 د.ع" */
fun formatCurrency(amount: Long): String =
    String.format(Locale.US, "%,d", amount) + " د.ع"

fun formatCurrency(amount: Double): String = formatCurrency(amount.toLong())

fun parseCurrency(amount: String): Long =
    amount.filter { it.isDigit() }.toLongOrNull() ?: 0L
