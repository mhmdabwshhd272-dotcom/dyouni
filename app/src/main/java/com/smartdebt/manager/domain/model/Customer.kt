package com.smartdebt.manager.domain.model

data class Customer(
    val id: Long = 0,
    val name: String,
    val phoneNumber: String,
    val address: String = "",
    val notes: String = "",
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis()
)
