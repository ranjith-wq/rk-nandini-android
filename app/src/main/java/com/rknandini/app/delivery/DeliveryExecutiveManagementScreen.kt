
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
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.rknandini.app.customers.CustomerDatabase

@Composable
fun DeliveryExecutiveManagementScreen(
    database: CustomerDatabase,
    onBack: () -> Unit
) {
    var executives by remember {
        mutableStateOf(emptyList<DeliveryExecutive>())
    }
    var showEditor by remember { mutableStateOf(false) }
    var editingExecutive by remember {
        mutableStateOf<DeliveryExecutive?>(null)
    }
    var errorMessage by remember { mutableStateOf<String?>(null) }

    fun refresh() {
        executives = database.getAllDeliveryExecutives()
    }

    LaunchedEffect(Unit) {
        refresh()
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
            Text("Delivery Executive Management")

            TextButton(onClick = onBack) {
                Text("Back")
            }
        }

        Spacer(modifier = Modifier.height(12.dp))

        Button(
            onClick = {
                editingExecutive = null
                errorMessage = null
                showEditor = true
            },
            modifier = Modifier.fillMaxWidth()
        ) {
            Text("Add Delivery Executive")
        }

        errorMessage?.let { message ->
            Spacer(modifier = Modifier.height(8.dp))
            Text(message)
        }

        Spacer(modifier = Modifier.height(12.dp))

        if (executives.isEmpty()) {
            Text("No delivery executives added yet.")
        } else {
            LazyColumn(
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                items(
                    items = executives,
                    key = { it.executiveId }
                ) { executive ->

                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        colors = CardDefaults.cardColors()
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp)
                        ) {
                            Text(executive.name)
                            Text("Mobile: ${executive.mobile}")
                            Text("Address: ${executive.address ?: "-"}")

                            Text(
                                if (executive.isActive) {
                                    "Status: Active"
                                } else {
                                    "Status: Inactive"
                                }
                            )

                            Spacer(modifier = Modifier.height(8.dp))

                            Row(
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                OutlinedButton(
                                    onClick = {
                                        editingExecutive = executive
                                        errorMessage = null
                                        showEditor = true
                                    }
                                ) {
                                    Text("Edit")
                                }

                                OutlinedButton(
                                    onClick = {
                                        try {
                                            val updated =
                                                database.updateDeliveryExecutive(
                                                    executive.copy(
                                                        isActive = !executive.isActive
                                                    )
                                                )

                                            if (!updated) {
                                                errorMessage =
                                                    "Executive status update failed."
                                            } else {
                                                errorMessage = null
                                            }

                                            refresh()
                                        } catch (e: Exception) {
                                            errorMessage = e.message
                                                ?: "Unable to update executive status."
                                        }
                                    }
                                ) {
                                    Text(
                                        if (executive.isActive) {
                                            "Deactivate"
                                        } else {
                                            "Activate"
                                        }
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showEditor) {
        ExecutiveEditorDialog(
            executive = editingExecutive,
            onDismiss = {
                showEditor = false
            },
            onSave = { name, mobile, address ->

                try {
                    if (name.isBlank() || mobile.isBlank()) {
                        errorMessage = "Name and mobile are required."
                    } else {
                        if (editingExecutive == null) {
                            database.insertDeliveryExecutive(
                                DeliveryExecutive(
                                    name = name.trim(),
                                    mobile = mobile.trim(),
                                    address = address.trim().ifBlank {
                                        null
                                    }
                                )
                            )
                        } else {
                            val updated =
                                database.updateDeliveryExecutive(
                                    editingExecutive!!.copy(
                                        name = name.trim(),
                                        mobile = mobile.trim(),
                                        address = address.trim().ifBlank {
                                            null
                                        }
                                    )
                                )

                            if (!updated) {
                                errorMessage = "Executive update failed."
                                return@ExecutiveEditorDialog
                            }
                        }

                        showEditor = false
                        editingExecutive = null
                        errorMessage = null
                        refresh()
                    }
                } catch (e: Exception) {
                    errorMessage = e.message
                        ?: "Unable to save executive."
                }
            }
        )
    }
}

@Composable
private fun ExecutiveEditorDialog(
    executive: DeliveryExecutive?,
    onDismiss: () -> Unit,
    onSave: (String, String, String) -> Unit
) {
    var name by remember(executive) {
        mutableStateOf(executive?.name ?: "")
    }

    var mobile by remember(executive) {
        mutableStateOf(executive?.mobile ?: "")
    }

    var address by remember(executive) {
        mutableStateOf(executive?.address ?: "")
    }

    AlertDialog(
        onDismissRequest = onDismiss,

        title = {
            Text(
                if (executive == null) {
                    "Add Executive"
                } else {
                    "Edit Executive"
                }
            )
        },

        text = {
            Column {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Name") },
                    modifier = Modifier.fillMaxWidth()
                )

                OutlinedTextField(
                    value = mobile,
                    onValueChange = { mobile = it },
                    label = { Text("Mobile") },
                    modifier = Modifier.fillMaxWidth()
                )

                OutlinedTextField(
                    value = address,
                    onValueChange = { address = it },
                    label = { Text("Address (Optional)") },
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },

        confirmButton = {
            Button(
                onClick = {
                    onSave(name, mobile, address)
                }
            ) {
                Text("Save")
            }
        },

        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        }
    )
}
