
package com.rknandini.app.delivery

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.rknandini.app.customers.CustomerDatabase
import com.rknandini.app.orders.Order
import com.rknandini.app.orders.OrderStatus
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private data class AssignmentOrderRow(
    val order: Order,
    val customerName: String,
    val customerMobile: String
)

@Composable
fun DeliveryAssignmentScreen(
    database: CustomerDatabase,
    onBack: () -> Unit
) {
    var refreshKey by remember { mutableStateOf(0) }
    var errorMessage by remember { mutableStateOf<String?>(null) }

    val customers = remember(database, refreshKey) {
        database.getAllCustomers()
    }

    val executives = remember(database, refreshKey) {
        database.getAllDeliveryExecutives()
    }

    val activeExecutives = remember(executives) {
        executives.filter { it.isActive }
    }

    val rows = remember(customers, database, refreshKey) {
        customers.flatMap { customer ->
            database.getCustomerOrders(customer.customerId)
                .filter {
                    it.status != OrderStatus.DELIVERED &&
                    it.status != OrderStatus.CANCELLED
                }
                .map { order ->
                    AssignmentOrderRow(
                        order = order,
                        customerName = customer.name,
                        customerMobile = customer.mobile
                    )
                }
        }.sortedBy { it.order.orderDate }
    }

    val currentAssignments = remember(rows, database, refreshKey) {
        rows.associate { row ->
            row.order.orderId to
                database.getCurrentDeliveryAssignment(row.order.orderId)
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            OutlinedButton(onClick = onBack) {
                Text("Back")
            }

            Button(onClick = {
                errorMessage = null
                refreshKey++
            }) {
                Text("Refresh")
            }
        }

        Spacer(modifier = Modifier.height(12.dp))

        Text("Delivery Assignment")
        Text("Assignable Orders: ${rows.size}")

        if (activeExecutives.isEmpty()) {
            Text("No active Delivery Executives available.")
        }

        errorMessage?.let {
            Text("Error: $it")
        }

        if (rows.isEmpty()) {
            Text("No assignable orders available.")
        }

        LazyColumn(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            items(
                items = rows,
                key = { it.order.orderId }
            ) { row ->
                DeliveryAssignmentCard(
                    row = row,
                    executives = activeExecutives,
                    allExecutives = executives,
                    currentAssignment =
                        currentAssignments[row.order.orderId],
                    database = database,
                    onAssigned = {
                        errorMessage = null
                        refreshKey++
                    },
                    onError = {
                        errorMessage = it
                    }
                )
            }
        }
    }
}

@Composable
private fun DeliveryAssignmentCard(
    row: AssignmentOrderRow,
    executives: List<DeliveryExecutive>,
    allExecutives: List<DeliveryExecutive>,
    currentAssignment: DeliveryAssignment?,
    database: CustomerDatabase,
    onAssigned: () -> Unit,
    onError: (String) -> Unit
) {
    var expanded by remember { mutableStateOf(false) }
    var showHistory by remember { mutableStateOf(false) }

    var selectedExecutiveId by remember(
        row.order.orderId,
        currentAssignment?.assignmentId,
        executives
    ) {
        val currentId = currentAssignment?.executiveId
        val currentIsActive = executives.any {
            it.executiveId == currentId
        }

        mutableStateOf(
            if (currentIsActive) {
                currentId ?: 0L
            } else {
                executives.firstOrNull()?.executiveId ?: 0L
            }
        )
    }

    val selectedExecutive = executives.firstOrNull {
        it.executiveId == selectedExecutiveId
    }

    val currentExecutive = allExecutives.firstOrNull {
        it.executiveId == currentAssignment?.executiveId
    }

    Card(
        modifier = Modifier.fillMaxWidth(),
        elevation = CardDefaults.cardElevation(
            defaultElevation = 2.dp
        )
    ) {
        Column(
            modifier = Modifier.padding(14.dp)
        ) {
            Text("Order #${row.order.orderId}")
            Text("Date: ${row.order.orderDate}")
            Text("Customer: ${row.customerName}")
            Text("Mobile: ${row.customerMobile}")
            Text("Order Status: ${row.order.status.name}")

            Spacer(modifier = Modifier.height(8.dp))

            Text("Order Items")

            row.order.items.forEach { item ->
                Text(
                    "${item.productName} - ${item.packSize} " +
                    "× ${item.quantity} | Delivered: " +
                    "${item.deliveredQuantity}"
                )
            }

            Spacer(modifier = Modifier.height(8.dp))

            if (currentAssignment != null) {
                Text(
                    "Currently Assigned: " +
                    (currentExecutive?.name ?: "Unknown")
                )
                Text("Assignment ID: ${currentAssignment.assignmentId}")
            } else {
                Text("Assignment: Not Assigned")
            }

            Spacer(modifier = Modifier.height(8.dp))

            Box {
                OutlinedButton(
                    onClick = { expanded = true },
                    enabled = executives.isNotEmpty()
                ) {
                    Text(
                        selectedExecutive?.name
                            ?: "Select Executive"
                    )
                }

                DropdownMenu(
                    expanded = expanded,
                    onDismissRequest = { expanded = false }
                ) {
                    executives.forEach { executive ->
                        DropdownMenuItem(
                            text = {
                                Text(
                                    "${executive.name} - ${executive.mobile}"
                                )
                            },
                            onClick = {
                                selectedExecutiveId =
                                    executive.executiveId
                                expanded = false
                            }
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            Button(
                onClick = {
                    try {
                        check(selectedExecutiveId > 0L) {
                            "Select an active executive."
                        }

                        val timestamp =
                            SimpleDateFormat(
                                "yyyy-MM-dd HH:mm:ss",
                                Locale.getDefault()
                            ).format(Date())

                        database.assignOrderToExecutive(
                            orderId = row.order.orderId,
                            executiveId = selectedExecutiveId,
                            assignedAt = timestamp
                        )

                        onAssigned()
                    } catch (exception: Exception) {
                        onError(
                            exception.message
                                ?: "Assignment failed."
                        )
                    }
                },
                enabled = selectedExecutiveId > 0L
            ) {
                Text(
                    if (currentAssignment == null) {
                        "Assign Executive"
                    } else {
                        "Assign / Reassign"
                    }
                )
            }

            Spacer(modifier = Modifier.height(8.dp))

            OutlinedButton(
                onClick = { showHistory = !showHistory }
            ) {
                Text(
                    if (showHistory) {
                        "Hide Assignment History"
                    } else {
                        "View Assignment History"
                    }
                )
            }

            if (showHistory) {
                val history = remember(
                    row.order.orderId,
                    database,
                    currentAssignment?.assignmentId
                ) {
                    database.getDeliveryAssignmentHistory(
                        row.order.orderId
                    )
                }

                Spacer(modifier = Modifier.height(6.dp))

                if (history.isEmpty()) {
                    Text("No assignment history.")
                } else {
                    history.forEach { assignment ->
                        val executive = allExecutives.firstOrNull {
                            it.executiveId == assignment.executiveId
                        }

                        Text(
                            "Executive: ${executive?.name ?: "Unknown"}"
                        )
                        Text("Assigned: ${assignment.assignedAt}")
                        Text("Status: ${assignment.status.name}")
                        Spacer(modifier = Modifier.height(4.dp))
                    }
                }
            }
        }
    }
}
