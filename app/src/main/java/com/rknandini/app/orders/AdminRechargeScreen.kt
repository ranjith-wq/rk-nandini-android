package com.rknandini.app.orders

import com.rknandini.app.customers.CustomerDatabase
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

private val AdminNavy = Color(0xFF073B78)

@Composable
fun AdminRechargeScreen(
    database: CustomerDatabase,
    onBack: () -> Unit,
    onHome: () -> Unit
) {
    val scope = rememberCoroutineScope()

    var requests by remember { mutableStateOf<List<RechargeRequest>>(emptyList()) }
    var customerNames by remember { mutableStateOf<Map<Long, String>>(emptyMap()) }
    var loading by remember { mutableStateOf(true) }
    var busyRequestId by remember { mutableStateOf<Long?>(null) }
    var error by remember { mutableStateOf<String?>(null) }
    var message by remember { mutableStateOf<String?>(null) }
    var refreshKey by remember { mutableIntStateOf(0) }

    LaunchedEffect(database, refreshKey) {
        loading = true
        error = null

        try {
            val result = withContext(Dispatchers.IO) {
                val allRequests = database.getAllRechargeRequests()
                val names = database.getAllCustomers().associate {
                    it.customerId to it.name
                }
                allRequests to names
            }

            requests = result.first
            customerNames = result.second
        } catch (exception: CancellationException) {
            throw exception
        } catch (exception: Exception) {
            error = exception.message ?: "Unable to load recharge requests."
        } finally {
            loading = false
        }
    }

    fun performAction(request: RechargeRequest) {
        if (busyRequestId != null) return

        scope.launch {
            busyRequestId = request.requestId
            error = null
            message = null

            try {
                withContext(Dispatchers.IO) {
                    when (request.status) {
                        RechargeRequestStatus.SUBMITTED -> {
                            database.approveRechargeRequest(request.requestId)
                        }

                        RechargeRequestStatus.APPROVED,
                        RechargeRequestStatus.PAYMENT_PENDING -> {
                            val timestamp = SimpleDateFormat(
                                "yyyy-MM-dd'T'HH:mm:ss.SSSZ",
                                Locale.US
                            ).format(Date())

                            database.confirmRechargePayment(
                                request.requestId,
                                timestamp
                            )
                        }

                        RechargeRequestStatus.PAID -> {
                            val allocations = request.items.associate {
                                it.productId to it.requestedTokens
                            }

                            val timestamp = SimpleDateFormat(
                                "yyyy-MM-dd'T'HH:mm:ss.SSSZ",
                                Locale.US
                            ).format(Date())

                            database.allocateRechargeTokens(
                                request.requestId,
                                allocations,
                                timestamp
                            )
                        }

                        else -> Unit
                    }
                }

                message = "Recharge request #${request.requestId} updated successfully."
                refreshKey++
            } catch (exception: CancellationException) {
                throw exception
            } catch (exception: Exception) {
                error = exception.message ?: "Recharge action failed."
            } finally {
                busyRequestId = null
            }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFFF5F8FC))
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(AdminNavy)
                .padding(horizontal = 12.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            TextButton(onClick = onBack) {
                Text("Back", color = Color.White)
            }

            Text(
                "ADMIN RECHARGES",
                color = Color.White,
                fontWeight = FontWeight.Bold,
                fontSize = 17.sp
            )

            TextButton(onClick = onHome) {
                Text("Home", color = Color.White)
            }
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                "Recharge Requests",
                color = AdminNavy,
                fontSize = 20.sp,
                fontWeight = FontWeight.Bold
            )

            TextButton(onClick = { refreshKey++ }) {
                Text("Refresh")
            }
        }

        message?.let {
            Text(
                it,
                modifier = Modifier.padding(horizontal = 16.dp),
                color = Color(0xFF168044)
            )
        }

        error?.let {
            Text(
                it,
                modifier = Modifier.padding(16.dp),
                color = Color.Red
            )
        }

        when {
            loading -> {
                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center
                ) {
                    CircularProgressIndicator()
                }
            }

            requests.isEmpty() -> {
                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center
                ) {
                    Text("No recharge requests found.")
                }
            }

            else -> {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 12.dp, vertical = 4.dp)
                ) {
                    requests.forEach { request ->
                        Card(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(bottom = 12.dp),
                            elevation = CardDefaults.cardElevation(
                                defaultElevation = 2.dp
                            )
                        ) {
                            Column(
                                modifier = Modifier.padding(14.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Text(
                                    "Request #${request.requestId}",
                                    color = AdminNavy,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 18.sp
                                )

                                Text(
                                    "Customer: ${
                                        customerNames[request.customerId]
                                            ?: "Customer #${request.customerId}"
                                    }"
                                )

                                Text("Request Date: ${request.createdAt}")
                                Text("Status: ${request.status}")
                                Text("Payment: ${request.paymentStatus}")

                                HorizontalDivider()

                                request.items.forEach { item ->
                                    Column(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalArrangement = Arrangement.spacedBy(2.dp)
                                    ) {
                                        Text(
                                            "${item.productName} - ${item.packSize}",
                                            fontWeight = FontWeight.SemiBold
                                        )
                                        Text("Requested Tokens: ${item.requestedTokens}")
                                        Text("Allocated Tokens: ${item.allocatedTokens}")
                                        Text(
                                            "Amount: ₹${item.unitPrice * item.requestedTokens}"
                                        )
                                    }
                                }

                                val totalAmount = request.items.sumOf {
                                    it.unitPrice * it.requestedTokens
                                }

                                Text(
                                    "Total: ₹$totalAmount",
                                    fontWeight = FontWeight.Bold,
                                    color = AdminNavy
                                )

                                when (request.status) {
                                    RechargeRequestStatus.SUBMITTED -> {
                                        Button(
                                            onClick = { performAction(request) },
                                            enabled = busyRequestId == null,
                                            modifier = Modifier.fillMaxWidth()
                                        ) {
                                            Text("Approve Request")
                                        }
                                    }

                                    RechargeRequestStatus.APPROVED,
                                    RechargeRequestStatus.PAYMENT_PENDING -> {
                                        Button(
                                            onClick = { performAction(request) },
                                            enabled = busyRequestId == null,
                                            modifier = Modifier.fillMaxWidth()
                                        ) {
                                            Text("Confirm Payment")
                                        }
                                    }

                                    RechargeRequestStatus.PAID -> {
                                        Button(
                                            onClick = { performAction(request) },
                                            enabled = busyRequestId == null &&
                                                request.items.isNotEmpty(),
                                            modifier = Modifier.fillMaxWidth()
                                        ) {
                                            Text("Allocate Tokens")
                                        }
                                    }

                                    RechargeRequestStatus.ALLOCATED -> {
                                        Text(
                                            "Tokens successfully allocated",
                                            color = Color(0xFF168044),
                                            fontWeight = FontWeight.Bold
                                        )
                                    }

                                    else -> {
                                        Text("No action available for this status.")
                                    }
                                }

                                if (busyRequestId == request.requestId) {
                                    LinearProgressIndicator(
                                        modifier = Modifier.fillMaxWidth()
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
