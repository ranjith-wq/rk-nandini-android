package com.rknandini.app.customers

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
fun CustomerMasterScreen(onBack: () -> Unit, onHome: () -> Unit) {
    val context = LocalContext.current
    val database = remember { CustomerDatabase(context) }
    val scope = rememberCoroutineScope()

    var customers by remember { mutableStateOf<List<Customer>>(emptyList()) }
    var loading by remember { mutableStateOf(true) }
    var showForm by remember { mutableStateOf(false) }
    var editingCustomer by remember { mutableStateOf<Customer?>(null) }
    var message by remember { mutableStateOf<String?>(null) }
    var updatingCustomerIds by remember { mutableStateOf<Set<Long>>(emptySet()) }
    var subscriptionCustomer by remember { mutableStateOf<Customer?>(null) }
    var subscriptionProductIds by remember { mutableStateOf<Set<String>>(emptySet()) }
    var loadingSubscriptions by remember { mutableStateOf(false) }
    var subscriptionLoadFailed by remember { mutableStateOf(false) }

    suspend fun refreshCustomers() {
        customers = withContext(Dispatchers.IO) {
            database.getAllCustomers()
        }
    }

    LaunchedEffect(Unit) {
        try {
            refreshCustomers()
        } catch (exception: CancellationException) {
            throw exception
        } catch (exception: Exception) {
            message = "Unable to load customers."
        } finally {
            loading = false
        }
    }

    DisposableEffect(database) {
        onDispose { database.close() }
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
            TextButton(onClick = onBack) {
                Text("Back")
            }
            TextButton(onClick = onHome) {
                Text("⌂ Home")
            }
            Text(
                text = "CUSTOMER MASTER",
                style = MaterialTheme.typography.titleLarge
            )
        }

        Spacer(modifier = Modifier.height(12.dp))

        Button(
            onClick = {
                editingCustomer = null
                showForm = true
            },
            modifier = Modifier.fillMaxWidth()
        ) {
            Text("Add Customer")
        }

        Spacer(modifier = Modifier.height(12.dp))

        message?.let {
            Text(
                text = it,
                color = MaterialTheme.colorScheme.error
            )
        }

        when {
            loading -> CircularProgressIndicator()

            customers.isEmpty() -> {
                Text("No customers added yet.")
            }

            else -> {
                Text("Total Customers: ${customers.size}")

                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(
                        items = customers,
                        key = { it.customerId }
                    ) { customer ->
                        CustomerListItem(
                            customer = customer,
                            onEdit = {
                                editingCustomer = customer
                                showForm = true
                            },
                            onActiveChange = { active ->
                                if (customer.customerId !in updatingCustomerIds) {
                                    updatingCustomerIds =
                                        updatingCustomerIds + customer.customerId

                                    scope.launch {
                                        try {
                                            val updated = withContext(Dispatchers.IO) {
                                                database.setCustomerActive(
                                                    customer.customerId,
                                                    active
                                                )
                                            }
                                            if (updated) {
                                                refreshCustomers()
                                            } else {
                                                message = "Customer status update failed."
                                            }
                                        } catch (exception: CancellationException) {
            throw exception
        } catch (exception: Exception) {
                                            message = "Unable to update customer status."
                                        } finally {
                                            updatingCustomerIds =
                                                updatingCustomerIds - customer.customerId
                                        }
                                    }
                                }
                            },
                            onSubscriptions = {
                                subscriptionCustomer = customer
                                subscriptionProductIds = emptySet()
                                subscriptionLoadFailed = false
                                loadingSubscriptions = true
                                scope.launch {
                                    try {
                                        subscriptionProductIds = withContext(Dispatchers.IO) {
                                            database.getCustomerSubscriptions(customer.customerId)
                                        }
                                    } catch (exception: CancellationException) {
                                        throw exception
                                    } catch (exception: Exception) {
                                        subscriptionLoadFailed = true
                                        message = "Unable to load subscriptions."
                                    } finally {
                                        loadingSubscriptions = false
                                    }
                                }
                            },
                            enabled = customer.customerId !in updatingCustomerIds
                        )
                    }
                }
            }
        }
    }

    subscriptionCustomer?.let { customer ->
        SubscriptionDialog(
            customer = customer,
            initialProductIds = subscriptionProductIds,
            loading = loadingSubscriptions,
            loadFailed = subscriptionLoadFailed,
            onDismiss = { subscriptionCustomer = null },
            onSave = { productIds ->
                if (loadingSubscriptions || subscriptionLoadFailed) {
                    false
                } else {
                    try {
                        withContext(Dispatchers.IO) {
                            database.setCustomerSubscriptions(customer.customerId, productIds)
                        }
                        subscriptionCustomer = null
                        message = "Subscriptions saved."
                        true
                    } catch (exception: CancellationException) {
                        throw exception
                    } catch (exception: Exception) {
                        message = "Unable to save subscriptions."
                        false
                    }
                }
            }
        )
    }

    if (showForm) {
        CustomerFormDialog(
            customer = editingCustomer,
            onDismiss = { showForm = false },
            onSave = { customer ->
                try {
                    val saved = withContext(Dispatchers.IO) {
                        if (customer.customerId == 0L) {
                            database.insertCustomer(customer) > 0L
                        } else {
                            database.updateCustomer(customer)
                        }
                    }

                    if (saved) {
                        refreshCustomers()
                        showForm = false
                        message = null
                    } else {
                        message = "Customer could not be saved."
                    }
                } catch (exception: CancellationException) {
            throw exception
        } catch (exception: Exception) {
                    message = "Unable to save customer."
                }
            }
        )
    }
}

@Composable
private fun CustomerListItem(
    customer: Customer,
    onEdit: () -> Unit,
    onActiveChange: (Boolean) -> Unit,
    onSubscriptions: () -> Unit,
    enabled: Boolean
) {
    Card(
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Text(
                text = customer.name,
                style = MaterialTheme.typography.titleMedium
            )
            Text("Mobile: ${customer.mobile}")
            Text("Type: ${customer.type.name}")

            when (customer.type) {
                CustomerType.APARTMENT -> {
                    Text("Apartment: ${customer.apartmentName.orEmpty()}")
                    Text("Flat: ${customer.flatNumber.orEmpty()}")
                }

                CustomerType.INDIVIDUAL -> {
                    Text("Address: ${customer.address.orEmpty()}")
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row {
                    TextButton(onClick = onEdit) {
                        Text("Edit")
                    }
                    TextButton(
                        onClick = onSubscriptions,
                        enabled = enabled
                    ) {
                        Text("Subscriptions")
                    }
                }

                Row {
                    Text(
                        if (customer.isActive) "Active" else "Inactive"
                    )
                    Switch(
                        checked = customer.isActive,
                        onCheckedChange = onActiveChange,
                        enabled = enabled
                    )
                }
            }
        }
    }
}

@Composable
private fun CustomerFormDialog(
    customer: Customer?,
    onDismiss: () -> Unit,
    onSave: suspend (Customer) -> Unit
) {
    var name by remember(customer) {
        mutableStateOf(customer?.name.orEmpty())
    }
    var mobile by remember(customer) {
        mutableStateOf(customer?.mobile.orEmpty())
    }
    var type by remember(customer) {
        mutableStateOf(customer?.type ?: CustomerType.INDIVIDUAL)
    }
    var apartmentName by remember(customer) {
        mutableStateOf(customer?.apartmentName.orEmpty())
    }
    var flatNumber by remember(customer) {
        mutableStateOf(customer?.flatNumber.orEmpty())
    }
    var address by remember(customer) {
        mutableStateOf(customer?.address.orEmpty())
    }
    var validationError by remember(customer) {
        mutableStateOf<String?>(null)
    }
    var isSaving by remember(customer) {
        mutableStateOf(false)
    }
    val formScope = rememberCoroutineScope()

    AlertDialog(
        onDismissRequest = {
            if (!isSaving) onDismiss()
        },
        title = {
            Text(if (customer == null) "Add Customer" else "Edit Customer")
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 480.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Customer Name *") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                OutlinedTextField(
                    value = mobile,
                    onValueChange = { mobile = it },
                    label = { Text("Mobile Number *") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                Text("Customer Type")

                Row {
                    Row(
                        modifier = Modifier.weight(1f)
                    ) {
                        RadioButton(
                            selected = type == CustomerType.APARTMENT,
                            onClick = { type = CustomerType.APARTMENT }
                        )
                        Text("Apartment")
                    }

                    Row(
                        modifier = Modifier.weight(1f)
                    ) {
                        RadioButton(
                            selected = type == CustomerType.INDIVIDUAL,
                            onClick = { type = CustomerType.INDIVIDUAL }
                        )
                        Text("Individual")
                    }
                }

                if (type == CustomerType.APARTMENT) {
                    OutlinedTextField(
                        value = apartmentName,
                        onValueChange = { apartmentName = it },
                        label = { Text("Apartment Name *") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )

                    OutlinedTextField(
                        value = flatNumber,
                        onValueChange = { flatNumber = it },
                        label = { Text("Flat Number *") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                } else {
                    OutlinedTextField(
                        value = address,
                        onValueChange = { address = it },
                        label = { Text("Full Address *") },
                        modifier = Modifier.fillMaxWidth()
                    )
                }

                validationError?.let {
                    Text(
                        text = it,
                        color = MaterialTheme.colorScheme.error
                    )
                }
            }
        },
        confirmButton = {
            Button(
                enabled = !isSaving,
                onClick = {
                    if (isSaving) return@Button

                    val cleanName = name.trim()
                    val enteredMobile = mobile.trim()
                    val cleanMobile = enteredMobile
                        .replace(Regex("[ -]"), "")
                        .removePrefix("+91")

                    val currentError = when {
                        cleanName.isBlank() ->
                            "Customer name is required."

                        !cleanMobile.matches(
                            Regex("^[6-9][0-9]{9}$")
                        ) ->
                            "Enter a valid Indian 10-digit mobile number."

                        type == CustomerType.APARTMENT &&
                            apartmentName.isBlank() ->
                            "Apartment name is required."

                        type == CustomerType.APARTMENT &&
                            flatNumber.isBlank() ->
                            "Flat number is required."

                        type == CustomerType.INDIVIDUAL &&
                            address.isBlank() ->
                            "Address is required."

                        else -> null
                    }

                    validationError = currentError

                    if (currentError == null) {
                        isSaving = true
                        formScope.launch {
                            try {
                                onSave(
                                    Customer(
                                customerId = customer?.customerId ?: 0L,
                                name = cleanName,
                                mobile = cleanMobile,
                                type = type,
                                apartmentName = if (
                                    type == CustomerType.APARTMENT
                                ) apartmentName.trim() else null,
                                flatNumber = if (
                                    type == CustomerType.APARTMENT
                                ) flatNumber.trim() else null,
                                address = if (
                                    type == CustomerType.INDIVIDUAL
                                ) address.trim() else null,
                                isActive = customer?.isActive ?: true
                                    )
                                )
                            } finally {
                                isSaving = false
                            }
                        }
                    }
                }
            ) {
                Text(if (isSaving) "Saving..." else "Save")
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                enabled = !isSaving
            ) {
                Text("Cancel")
            }
        }
    )
}


@Composable
private fun SubscriptionDialog(
    customer: Customer,
    initialProductIds: Set<String>,
    loading: Boolean,
    loadFailed: Boolean,
    onDismiss: () -> Unit,
    onSave: suspend (Set<String>) -> Boolean
) {
    val groups = listOf(
        "Blue Milk" to listOf("blue500" to "500 ml", "blue1000" to "1 L"),
        "Green Milk" to listOf("green500" to "500 ml"),
        "Orange Milk" to listOf("orange500" to "500 ml", "orange1000" to "1 L"),
        "Purple Milk" to listOf("purple500" to "500 ml"),
        "Curd" to listOf("curd500" to "500 ml", "curd1000" to "1 L"),
        "Buttermilk" to listOf("buttermilk200" to "200 ml"),
        "Small Milk" to listOf("milk180" to "180 ml")
    )
    var selected by remember(customer.customerId, initialProductIds) {
        mutableStateOf(initialProductIds)
    }
    var saving by remember { mutableStateOf(false) }
    val dialogScope = rememberCoroutineScope()

    AlertDialog(
        onDismissRequest = {
            if (!loading && !saving) onDismiss()
        },
        title = {
            Text("Subscriptions - ${customer.name}")
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 420.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                if (loading) {
                    CircularProgressIndicator()
                } else if (loadFailed) {
                    Text("Unable to load subscriptions. Close and reopen this dialog to retry.")
                } else {
                    groups.forEach { (family, packs) ->
                        Text(
                            text = family,
                            style = MaterialTheme.typography.titleSmall
                        )
                        packs.forEach { (productId, packSize) ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = androidx.compose.ui.Alignment.CenterVertically
                            ) {
                                Checkbox(
                                    checked = productId in selected,
                                    onCheckedChange = { checked ->
                                        selected = if (checked) {
                                            selected + productId
                                        } else {
                                            selected - productId
                                        }
                                    },
                                    enabled = !saving
                                )
                                Text(packSize)
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(
                enabled = !loading && !loadFailed && !saving,
                onClick = {
                    dialogScope.launch {
                        saving = true
                        try {
                            if (!onSave(selected)) saving = false
                        } catch (exception: CancellationException) {
                            saving = false
                            throw exception
                        }
                    }
                }
            ) {
                Text(if (saving) "Saving..." else "Save")
            }
        },
        dismissButton = {
            TextButton(
                enabled = !loading && !saving,
                onClick = onDismiss
            ) {
                Text("Cancel")
            }
        }
    )
}
