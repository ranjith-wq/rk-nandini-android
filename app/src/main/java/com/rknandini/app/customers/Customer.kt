package com.rknandini.app.customers

enum class CustomerType {
    APARTMENT,
    INDIVIDUAL
}

data class Customer(
    val customerId: Long = 0,
    val name: String,
    val mobile: String,
    val type: CustomerType,
    val apartmentName: String? = null,
    val flatNumber: String? = null,
    val address: String? = null,
    val isActive: Boolean = true
)
