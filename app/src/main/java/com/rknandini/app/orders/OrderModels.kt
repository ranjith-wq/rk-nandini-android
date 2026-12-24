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
    ADJUSTMENT,
    RECHARGE
}

enum class RechargeRequestStatus {
    SUBMITTED,
    APPROVED,
    PAYMENT_PENDING,
    PAID,
    ALLOCATED,
    REJECTED,
    CANCELLED
}

enum class RechargePaymentStatus {
    PENDING,
    CONFIRMED,
    FAILED,
    REFUNDED
}

enum class ConsumptionRequestStatus {
    PENDING,
    APPROVED,
    REJECTED,
    CANCELLED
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
    val productId: String? = null,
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

data class ProductWalletBalance(
    val productId: String,
    val creditTokens: Long,
    val debitTokens: Long
) {
    val availableTokens: Long
        get() = creditTokens - debitTokens
}

data class RechargeRequestItem(
    val requestItemId: Long = 0,
    val requestId: Long = 0,
    val productId: String,
    val productName: String,
    val packSize: String,
    val unitPrice: Long,
    val requestedTokens: Long,
    val allocatedTokens: Long = 0
)

data class RechargeRequest(
    val requestId: Long,
    val customerId: Long,
    val status: RechargeRequestStatus,
    val paymentStatus: RechargePaymentStatus,
    val idempotencyKey: String,
    val createdAt: String,
    val paymentConfirmedAt: String? = null,
    val allocatedAt: String? = null,
    val items: List<RechargeRequestItem> = emptyList()
)

data class DailyConsumptionSchedule(
    val customerId: Long,
    val productId: String,
    val dailyQuantity: Int,
    val selectedDays: Set<String>,
    val isActive: Boolean,
    val updatedAt: String
)

data class ConsumptionRequestItem(
    val requestItemId: Long = 0,
    val requestId: Long = 0,
    val productId: String,
    val dailyQuantity: Int,
    val selectedDays: Set<String>
)

data class ConsumptionRequest(
    val requestId: Long,
    val customerId: Long,
    val status: ConsumptionRequestStatus,
    val adminNote: String? = null,
    val createdAt: String,
    val updatedAt: String,
    val reviewedAt: String? = null,
    val items: List<ConsumptionRequestItem> = emptyList()
)
