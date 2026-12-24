package com.rknandini.app.delivery

data class DeliveryExecutive(
    val executiveId: Long = 0,
    val name: String,
    val mobile: String,
    val address: String? = null,
    val isActive: Boolean = true
)

enum class DeliveryAssignmentStatus {
    ASSIGNED,
    COMPLETED,
    REASSIGNED,
    CANCELLED
}

data class DeliveryAssignment(
    val assignmentId: Long = 0,
    val orderId: Long,
    val executiveId: Long,
    val assignedAt: String,
    val status: DeliveryAssignmentStatus = DeliveryAssignmentStatus.ASSIGNED
)
