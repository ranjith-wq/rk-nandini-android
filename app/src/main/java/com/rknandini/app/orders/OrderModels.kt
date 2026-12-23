package com.rknandini.app.orders

enum class OrderStatus {
    PENDING,
    CONFIRMED,
    PARTIALLY_DELIVERED,
    DELIVERED,
    CANCELLED
}

enum class PaymentStatus {
    UNCONFIRMED,
    PENDING,
    PAID,
    FAILED,
    REFUNDED
}

enum class WalletTransactionType {
    CREDIT,
    DEBIT
}

enum class WalletSourceType {
    OPENING,
    DELIVERY,
    ADJUSTMENT
}

data class Order(
    val orderId: Long = 0,
    val customerId: Long,
    val orderDate: String,
    val status: OrderStatus = OrderStatus.PENDING,
    val paymentStatus: PaymentStatus = PaymentStatus.UNCONFIRMED,
    val totalAmount: Long,
    val createdAt: String,
    val items: List<OrderItem> = emptyList()
)

data class OrderItem(
    val orderItemId: Long = 0,
    val orderId: Long = 0,
    val productId: String,
    val productName: String,
    val packSize: String,
    val unitPrice: Long,
    val quantity: Int,
    val deliveredQuantity: Int = 0,
    val lineTotal: Long
)

data class WalletTransaction(
    val transactionId: Long = 0,
    val customerId: Long,
    val type: WalletTransactionType,
    val tokens: Long,
    val sourceType: WalletSourceType,
    val sourceId: Long? = null,
    val idempotencyKey: String,
    val note: String? = null,
    val createdAt: String
)

data class WalletBalance(
    val creditTokens: Long,
    val debitTokens: Long
) {
    val availableTokens: Long
        get() = creditTokens - debitTokens
}
