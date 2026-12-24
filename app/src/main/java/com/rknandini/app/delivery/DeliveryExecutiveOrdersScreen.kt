package com.rknandini.app.delivery

import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.rknandini.app.customers.CustomerDatabase
import com.rknandini.app.orders.Order
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private data class ExecutiveOrderRow(
    val order: Order,
    val customerName: String,
    val customerMobile: String
)

@Composable
fun DeliveryExecutiveOrdersScreen(
    database: CustomerDatabase,
    onBack: () -> Unit
) {
    var selectedExecutiveId by remember {
        mutableStateOf(0L)
    }

    var dropdownExpanded by remember {
        mutableStateOf(false)
    }

    var refreshKey by remember {
        mutableStateOf(0)
    }

    val executives = remember(database, refreshKey) {
        database.getActiveDeliveryExecutives()
    }

    val selectedExecutive = executives.firstOrNull {
        it.executiveId == selectedExecutiveId
    } ?: executives.firstOrNull()

    val rows = remember(
        database,
        selectedExecutive?.executiveId,
        refreshKey
    ) {
        selectedExecutive?.let { executive ->
            database.getAssignedOrdersForExecutive(
                executive.executiveId
            ).map { order ->
                val customer = database.getCustomerById(
                    order.customerId
                )

                ExecutiveOrderRow(
                    order = order,
                    customerName = customer?.name ?: "Customer unavailable",
                    customerMobile = customer?.mobile ?: "-"
                )
            }
        } ?: emptyList()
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
                refreshKey++
            }) {
                Text("Refresh")
            }
        }

        Spacer(modifier = Modifier.height(12.dp))

        Text("Delivery Executive Orders")

        Spacer(modifier = Modifier.height(12.dp))

        if (executives.isEmpty()) {
            Text("No active Delivery Executives available.")
        } else {
            OutlinedButton(
                onClick = {
                    dropdownExpanded = true
                },
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    selectedExecutive?.let {
                        "Executive: ${it.name}"
                    } ?: "Select Executive"
                )
            }

            DropdownMenu(
                expanded = dropdownExpanded,
                onDismissRequest = {
                    dropdownExpanded = false
                }
            ) {
                executives.forEach { executive ->
                    DropdownMenuItem(
                        text = {
                            Text("${executive.name} - ${executive.mobile}")
                        },
                        onClick = {
                            selectedExecutiveId = executive.executiveId
                            dropdownExpanded = false
                        }
                    )
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            Text("Assigned Orders: ${rows.size}")

            if (rows.isEmpty()) {
                Text("No active assigned orders for this Executive.")
            }

            LazyColumn(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                items(
                    items = rows,
                    key = { it.order.orderId }
                ) { row ->
                    selectedExecutive?.let { executive ->
                        ExecutiveOrderCard(
                            row = row,
                            executiveId = executive.executiveId,
                            database = database,
                            onConfirmed = { refreshKey++ }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ExecutiveOrderCard(
    row: ExecutiveOrderRow,
    executiveId: Long,
    database: CustomerDatabase,
    onConfirmed: () -> Unit
) {
    val order = row.order
    var showConfirmation by remember { mutableStateOf(false) }

    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors()
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Text("Order #${order.orderId}")
            Text("Date: ${order.orderDate}")
            Text("Customer: ${row.customerName}")
            Text("Mobile: ${row.customerMobile}")
            Text("Status: ${order.status.name}")
            Text("Payment: ${order.paymentStatus.name}")

            order.items.forEach { item ->
                Text(
                    "${item.productName} - ${item.packSize} | " +
                        "Qty: ${item.quantity} | " +
                        "Delivered: ${item.deliveredQuantity}"
                )
            }

            Text("Order Total: ₹${order.totalAmount}")

            Button(
                onClick = { showConfirmation = true },
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("Confirm Delivery")
            }
        }
    }

    if (showConfirmation) {
        DeliveryConfirmationDialog(
            row = row,
            executiveId = executiveId,
            database = database,
            onDismiss = { showConfirmation = false },
            onConfirmed = {
                showConfirmation = false
                onConfirmed()
            }
        )
    }
}

@Composable
private fun DeliveryConfirmationDialog(
    row: ExecutiveOrderRow,
    executiveId: Long,
    database: CustomerDatabase,
    onDismiss: () -> Unit,
    onConfirmed: () -> Unit
) {
    val order = row.order

    val quantities = remember(order.orderId) {
        mutableStateMapOf<Long, String>().apply {
            order.items.forEach { item ->
                put(item.orderItemId, item.deliveredQuantity.toString())
            }
        }
    }

    var errorMessage by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text("Confirm Delivery - Order #${order.orderId}")
        },
        text = {
            Column(
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text("Enter total delivered quantity for each item.")

                order.items.forEach { item ->
                    Column(
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text("${item.productName} - ${item.packSize}")
                        Text(
                            "Ordered: ${item.quantity} | " +
                                "Already Delivered: ${item.deliveredQuantity}"
                        )

                        OutlinedTextField(
                            value = quantities[item.orderItemId] ?: "",
                            onValueChange = { value ->
                                if (value.isEmpty() || value.all { it.isDigit() }) {
                                    quantities[item.orderItemId] = value
                                    errorMessage = ""
                                }
                            },
                            label = { Text("Total Delivered") },
                            keyboardOptions = KeyboardOptions(
                                keyboardType = KeyboardType.Number
                            ),
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }

                if (errorMessage.isNotBlank()) {
                    Text(errorMessage)
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    try {
                        val deliveredMap = order.items.associate { item ->
                            val value = quantities[item.orderItemId]
                                ?.toIntOrNull()
                                ?: error("Enter a valid quantity for ${item.productName}.")

                            require(value >= item.deliveredQuantity) {
                                "${item.productName}: delivered quantity cannot decrease."
                            }
                            require(value <= item.quantity) {
                                "${item.productName}: delivered quantity exceeds ordered quantity."
                            }

                            item.orderItemId to value
                        }

                        val timestamp = SimpleDateFormat(
                            "yyyy-MM-dd HH:mm:ss",
                            Locale.getDefault()
                        ).format(Date())

                        database.confirmOrderDelivery(
                            orderId = order.orderId,
                            customerId = order.customerId,
                            executiveId = executiveId,
                            deliveredQuantities = deliveredMap,
                            confirmedAt = timestamp
                        )

                        onConfirmed()
                    } catch (e: Exception) {
                        errorMessage = e.message ?: "Delivery confirmation failed."
                    }
                }
            ) {
                Text("Submit Delivery")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        }
    )
}
