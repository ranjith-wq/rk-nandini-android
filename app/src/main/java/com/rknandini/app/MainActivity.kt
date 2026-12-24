







package com.rknandini.app

import com.rknandini.app.customers.CustomerMasterScreen
import com.rknandini.app.customers.Customer
import com.rknandini.app.customers.CustomerDatabase
import com.rknandini.app.delivery.DeliveryExecutiveManagementScreen
import com.rknandini.app.delivery.DeliveryAssignmentScreen
import com.rknandini.app.delivery.DeliveryExecutiveOrdersScreen
import com.rknandini.app.orders.Order
import com.rknandini.app.orders.OrderItem
import com.rknandini.app.orders.OrderStatus
import com.rknandini.app.orders.PaymentStatus
import com.rknandini.app.orders.WalletBalance
import com.rknandini.app.orders.ProductWalletBalance
import com.rknandini.app.orders.DailyConsumptionSchedule
import com.rknandini.app.orders.ConsumptionRequest
import com.rknandini.app.orders.ConsumptionRequestItem
import com.rknandini.app.orders.ConsumptionRequestStatus
import com.rknandini.app.orders.WalletTransaction
import java.util.UUID
import com.rknandini.app.orders.RechargeRequestItem
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

import android.os.Bundle
import android.content.ActivityNotFoundException
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

private val Navy = Color(0xFF073B78)
private val Green = Color(0xFF07964B)
private val PaleBlue = Color(0xFFEAF4FF)

private data class MilkProduct(
    val id: String,
    val name: String,
    val pack: String,
    val price: Int,
    val color: Color
)

private val products = listOf(
    MilkProduct("blue500", "Blue Milk", "500 ml", 27, Color(0xFF1689E8)),
    MilkProduct("blue1000", "Blue Milk", "1 L", 54, Color(0xFF1689E8)),
    MilkProduct("green500", "Green Milk", "500 ml", 32, Color(0xFF16A65B)),
    MilkProduct("orange500", "Orange Milk", "500 ml", 32, Color(0xFFFF8A19)),
    MilkProduct("orange1000", "Orange Milk", "1 L", 64, Color(0xFFFF8A19)),
    MilkProduct("purple500", "Purple Milk", "500 ml", 37, Color(0xFF8739C5)),
    MilkProduct("curd500", "Curd", "500 ml", 34, Color(0xFFB5C5D4)),
    MilkProduct("curd1000", "Curd", "1 L", 38, Color(0xFFB5C5D4)),
    MilkProduct("buttermilk200", "Buttermilk", "200 ml", 12, Color(0xFF42B9D8)),
    MilkProduct("milk180", "Small Milk", "180 ml", 10, Color(0xFF1689E8))
)

private fun isValidSubscribedCart(
    quantities: Map<String, Int>,
    allowedProductIds: Set<String>
): Boolean {
    val hasValidItem = quantities.any { (id, quantity) ->
        quantity > 0 &&
            id in allowedProductIds &&
            products.any { it.id == id }
    }
    val containsOnlyValidQuantities = quantities.all { (id, quantity) ->
        quantity >= 0 &&
            (quantity == 0 ||
                (id in allowedProductIds && products.any { it.id == id }))
    }
    return hasValidItem && containsOnlyValidQuantities
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            MaterialTheme {
                RKApp(onSignOut = {})
            }
        }
    }
}

@Composable
fun RKApp(onSignOut: () -> Unit) {
    val context = LocalContext.current
    val database = remember { CustomerDatabase(context) }
    val scope = rememberCoroutineScope()

    var showOrders by remember { mutableStateOf(false) }
    var showCart by remember { mutableStateOf(false) }
    var showCheckout by remember { mutableStateOf(false) }
    var placingOrder by remember { mutableStateOf(false) }
    var showCustomers by remember { mutableStateOf(false) }
    var showCustomerSelection by remember { mutableStateOf(false) }
    var showOrderHistory by remember { mutableStateOf(false) }
    var openingOrderHistoryAfterSelection by remember { mutableStateOf(false) }
    var showWallet by remember { mutableStateOf(false) }
    var openingWalletAfterSelection by remember { mutableStateOf(false) }
    var showAdminRecharge by remember { mutableStateOf(false) }
    var showDailyOrders by remember { mutableStateOf(false) }
    var showDeliveryManagement by remember { mutableStateOf(false) }
    var showDeliveryAssignment by remember { mutableStateOf(false) }
    var showDeliveryExecutiveOrders by remember { mutableStateOf(false) }
    var customerOrders by remember { mutableStateOf<List<Order>>(emptyList()) }
    var walletBalance by remember { mutableStateOf(WalletBalance(0L, 0L)) }
    var walletTransactions by remember { mutableStateOf<List<WalletTransaction>>(emptyList()) }
    var productWalletBalances by remember { mutableStateOf<List<ProductWalletBalance>>(emptyList()) }

    var customers by remember { mutableStateOf<List<Customer>>(emptyList()) }
    var loadingCustomers by remember { mutableStateOf(false) }
    var customerError by remember { mutableStateOf<String?>(null) }
    var selectedCustomer by remember { mutableStateOf<Customer?>(null) }
    var subscribedProductIds by remember { mutableStateOf<Set<String>>(emptySet()) }
    var loadingSubscriptions by remember { mutableStateOf(false) }

    val selectedQuantities = remember { mutableStateMapOf<String, Int>() }
    val cartQuantities = remember { mutableStateMapOf<String, Int>() }

    val goHome: () -> Unit = {
        showOrders = false
        showCart = false
        showCheckout = false
        showCustomers = false
        showCustomerSelection = false
        showOrderHistory = false
        openingOrderHistoryAfterSelection = false
        showWallet = false
        openingWalletAfterSelection = false
        showAdminRecharge = false
        showDailyOrders = false
        showDeliveryManagement = false
        showDeliveryAssignment = false
        showDeliveryExecutiveOrders = false
        customerOrders = emptyList()
        walletBalance = WalletBalance(0L, 0L)
        walletTransactions = emptyList()
                productWalletBalances = emptyList()
        selectedCustomer = null
        subscribedProductIds = emptySet()
        selectedQuantities.clear()
        cartQuantities.clear()
        customerError = null
    }

    LaunchedEffect(database, showCustomers, openingOrderHistoryAfterSelection, openingWalletAfterSelection) {
        if (!showCustomers) {
            loadingCustomers = true
            try {
                customers = withContext(Dispatchers.IO) {
                    val allCustomers = database.getAllCustomers()
                    if (openingOrderHistoryAfterSelection || openingWalletAfterSelection) allCustomers
                    else allCustomers.filter { it.isActive }
                }
                customerError = null
            } catch (exception: CancellationException) {
                throw exception
            } catch (exception: Exception) {
                customerError = "Unable to load customers."
            } finally {
                loadingCustomers = false
            }
        }
    }

    DisposableEffect(database) {
        onDispose { database.close() }
    }

    val returnToProducts: () -> Unit = {
        selectedQuantities.clear()
        cartQuantities.forEach { (id, quantity) ->
            selectedQuantities[id] = quantity
        }
        showCart = false
        showOrders = true
    }

    BackHandler(
        enabled = showOrders || showCart || showCheckout || showAdminRecharge || showDailyOrders || showDeliveryManagement || showDeliveryAssignment || showDeliveryExecutiveOrders ||
            showCustomers || showCustomerSelection || showOrderHistory || showWallet
    ) {
        when {
            showDailyOrders -> showDailyOrders = false
            showDeliveryManagement -> showDeliveryManagement = false
            showDeliveryAssignment -> showDeliveryAssignment = false
            showDeliveryExecutiveOrders -> showDeliveryExecutiveOrders = false
            showAdminRecharge -> showAdminRecharge = false
            showCustomers -> showCustomers = false
            showWallet -> {
                showWallet = false
                showCustomerSelection = true
                selectedCustomer = null
                walletBalance = WalletBalance(0L, 0L)
                walletTransactions = emptyList()
                productWalletBalances = emptyList()
            }
            showOrderHistory -> {
                showOrderHistory = false
                showCustomerSelection = true
                selectedCustomer = null
                customerOrders = emptyList()
            }
            showCheckout -> showCheckout = false
            showCart -> returnToProducts()
            showOrders -> showOrders = false
            showCustomerSelection -> {
                showCustomerSelection = false
                openingOrderHistoryAfterSelection = false
                openingWalletAfterSelection = false
            }
        }
    }

    when {
        showDailyOrders -> DailyOrdersScreen(
            database = database,
            onBack = { showDailyOrders = false },
            onHome = goHome
        )
        showAdminRecharge -> com.rknandini.app.orders.AdminRechargeScreen(
            database = database,
            onBack = { showAdminRecharge = false },
            onHome = goHome
        )

        showDeliveryManagement -> DeliveryExecutiveManagementScreen(
            database = database,
            onBack = { showDeliveryManagement = false }
        )

        showDeliveryAssignment -> DeliveryAssignmentScreen(
            database = database,
            onBack = { showDeliveryAssignment = false }
        )

          showDeliveryExecutiveOrders -> DeliveryExecutiveOrdersScreen(
              database = database,
              onBack = { showDeliveryExecutiveOrders = false }
          )

        showCustomers -> CustomerMasterScreen(
            onBack = { showCustomers = false },
            onHome = goHome
        )

        showCustomerSelection -> CustomerSelectionScreen(
            customers = customers,
            loading = loadingCustomers || loadingSubscriptions,
            error = customerError,
            onBack = {
                showCustomerSelection = false
                openingOrderHistoryAfterSelection = false
                openingWalletAfterSelection = false
                customerError = null
            },
            onHome = goHome,
            onSelect = { customer ->
                val historyMode = openingOrderHistoryAfterSelection
                val walletMode = openingWalletAfterSelection
                scope.launch {
                    loadingSubscriptions = true
                    customerError = null
                    try {
                        if (historyMode) {
                            val orders = withContext(Dispatchers.IO) {
                                database.getCustomerOrders(customer.customerId)
                            }
                            selectedCustomer = customer
                            customerOrders = orders
                            showCustomerSelection = false
                            showOrderHistory = true
                        } else if (walletMode) {
                            val result = withContext(Dispatchers.IO) {
                                Triple(
                                database.getWalletBalance(customer.customerId),
                                database.getWalletTransactions(customer.customerId),
                                database.getProductWalletBalances(customer.customerId)
                            )
                            }
                            selectedCustomer = customer
                            walletBalance = result.first
                            walletTransactions = result.second
                            productWalletBalances = result.third
                            showCustomerSelection = false
                            showWallet = true
                        } else {
                            val subscriptions = withContext(Dispatchers.IO) {
                                database.getCustomerSubscriptions(customer.customerId)
                            }

                            if (subscriptions.isEmpty()) {
                                customerError = "No products subscribed for this customer."
                            } else {
                                selectedCustomer = customer
                                subscribedProductIds = subscriptions
                                selectedQuantities.clear()
                                cartQuantities.clear()
                                showCustomerSelection = false
                                showOrders = true
                            }
                        }
                    } catch (exception: CancellationException) {
                        throw exception
                    } catch (exception: Exception) {
                        customerError = when {
                            historyMode -> "Unable to load this customer's order history."
                            walletMode -> "Unable to load this customer's wallet."
                            else -> "Unable to load customer subscriptions."
                        }
                    } finally {
                        loadingSubscriptions = false
                    }
                }
            }
        )

        showWallet -> WalletScreen(
            database = database,
            customerId = selectedCustomer?.customerId ?: 0L,
            customerName = selectedCustomer?.name.orEmpty(),
            balance = walletBalance,
            transactions = walletTransactions,
            productBalances = productWalletBalances,
            onBack = {
                showWallet = false
                showCustomerSelection = true
                selectedCustomer = null
                walletBalance = WalletBalance(0L, 0L)
                walletTransactions = emptyList()
                productWalletBalances = emptyList()
            },
            onHome = goHome
        )

        showOrderHistory -> OrderHistoryScreen(
            customerName = selectedCustomer?.name.orEmpty(),
            orders = customerOrders,
            onBack = {
                showOrderHistory = false
                showCustomerSelection = true
                selectedCustomer = null
                customerOrders = emptyList()
            },
            onHome = goHome
        )

        showCheckout -> CheckoutPreviewScreen(
            onBack = { showCheckout = false },
            onHome = goHome,
            quantities = cartQuantities,
            allowedProductIds = subscribedProductIds,
            customerName = selectedCustomer?.name.orEmpty(),
            onPlaceOrder = {
                val customer = selectedCustomer
                if (customer == null || !isValidSubscribedCart(
                        cartQuantities,
                        subscribedProductIds
                    )
                ) {
                    Toast.makeText(
                        context,
                        "Please select a valid customer and review your cart.",
                        Toast.LENGTH_LONG
                    ).show()
                } else if (!placingOrder) {
                    placingOrder = true
                    val orderItems = products
                        .filter {
                            it.id in subscribedProductIds &&
                                (cartQuantities[it.id] ?: 0) > 0
                        }
                        .map { product ->
                            val quantity = cartQuantities[product.id] ?: 0
                            val unitPrice = product.price.toLong()
                            OrderItem(
                                productId = product.id,
                                productName = product.name,
                                packSize = product.pack,
                                unitPrice = unitPrice,
                                quantity = quantity,
                                lineTotal = Math.multiplyExact(
                                    unitPrice,
                                    quantity.toLong()
                                )
                            )
                        }

                    val now = Date()
                    val order = Order(
                        customerId = customer.customerId,
                        orderDate = SimpleDateFormat(
                            "yyyy-MM-dd",
                            Locale.US
                        ).format(now),
                        status = OrderStatus.PENDING,
                        paymentStatus = PaymentStatus.UNCONFIRMED,
                        totalAmount = orderItems.sumOf { it.lineTotal },
                        createdAt = SimpleDateFormat(
                            "yyyy-MM-dd'T'HH:mm:ss.SSSZ",
                            Locale.US
                        ).format(now),
                        items = orderItems
                    )

                    scope.launch {
                        try {
                            val orderId = withContext(Dispatchers.IO) {
                                database.createOrder(order)
                            }
                            goHome()
                            Toast.makeText(
                                context,
                                "Order #$orderId placed successfully.",
                                Toast.LENGTH_LONG
                            ).show()
                        } catch (exception: CancellationException) {
                            throw exception
                        } catch (exception: Exception) {
                            Toast.makeText(
                                context,
                                "Unable to place order. Please try again.",
                                Toast.LENGTH_LONG
                            ).show()
                        } finally {
                            placingOrder = false
                        }
                    }
                }
            },
            isPlacingOrder = placingOrder
        )
        showCart -> CartReviewScreen(
            quantities = cartQuantities,
            allowedProductIds = subscribedProductIds,
            customerName = selectedCustomer?.name.orEmpty(),
            onBack = returnToProducts,
            onHome = goHome,
            onShopMore = returnToProducts,
            onFinalise = {
                if (isValidSubscribedCart(cartQuantities, subscribedProductIds)) {
                    showCheckout = true
                } else {
                    Toast.makeText(
                        context,
                        "Cart contains invalid or unsubscribed products. Review your cart.",
                        Toast.LENGTH_LONG
                    ).show()
                }
            }
        )
        showOrders -> MilkOrderScreen(
            quantities = selectedQuantities,
            allowedProductIds = subscribedProductIds,
            customerName = selectedCustomer?.name.orEmpty(),
            onBack = {
                showOrders = false
                showCustomerSelection = true
            },
            onHome = goHome,
            onContinue = {
                if (!isValidSubscribedCart(selectedQuantities, subscribedProductIds)) {
                    Toast.makeText(
                        context,
                        "Please select valid subscribed products and quantities.",
                        Toast.LENGTH_LONG
                    ).show()
                } else {
                    cartQuantities.clear()
                    selectedQuantities.toMap().forEach { (id, quantity) ->
                        if (id in subscribedProductIds && quantity > 0) {
                            cartQuantities[id] = quantity
                        }
                    }
                    selectedQuantities.clear()
                    showCart = true
                }
            }
        )
        else -> RKNandiniHome(
            onOrderClick = {
                customerError = null
                selectedCustomer = null
                openingOrderHistoryAfterSelection = false
                openingWalletAfterSelection = false
                subscribedProductIds = emptySet()
                selectedQuantities.clear()
                cartQuantities.clear()
                showCustomerSelection = true
            },
            onSignOut = onSignOut,
            onCustomerMasterClick = { showCustomers = true },
            onOrderHistoryClick = {
                customerError = null
                selectedCustomer = null
                customerOrders = emptyList()
                openingOrderHistoryAfterSelection = true
                openingWalletAfterSelection = false
                showCustomerSelection = true
            },
            onWalletClick = {
                customerError = null
                selectedCustomer = null
                walletBalance = WalletBalance(0L, 0L)
                walletTransactions = emptyList()
                productWalletBalances = emptyList()
                openingOrderHistoryAfterSelection = false
                openingWalletAfterSelection = true
                showCustomerSelection = true
            },
            onAdminRechargeClick = { showAdminRecharge = true },
            onDailyOrdersClick = { showDailyOrders = true },
            onDeliveryManagementClick = { showDeliveryManagement = true },
            onDeliveryAssignmentClick = { showDeliveryAssignment = true },
              onDeliveryExecutiveOrdersClick = { showDeliveryExecutiveOrders = true }
        )
    }
}


@Composable
private fun DailyOrdersScreen(
    database: CustomerDatabase,
    onBack: () -> Unit,
    onHome: () -> Unit
) {
    val scope = rememberCoroutineScope()
    var generating by remember { mutableStateOf(false) }
    var resultMessage by remember { mutableStateOf("") }
    var pendingConsumptionRequests by remember {
        mutableStateOf<List<ConsumptionRequest>>(emptyList())
    }
    var reviewingRequestId by remember { mutableStateOf<Long?>(null) }
    var requestReviewMessage by remember { mutableStateOf("") }

    suspend fun reloadPendingConsumptionRequests() {
        try {
            pendingConsumptionRequests = withContext(Dispatchers.IO) {
                database.getPendingConsumptionRequests()
            }
        } catch (error: Exception) {
            requestReviewMessage =
                error.message ?: "Unable to load pending requests."
        }
    }

    LaunchedEffect(Unit) {
        reloadPendingConsumptionRequests()
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFFF5F8FC))
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(Navy)
                .padding(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            TextButton(onClick = onBack, enabled = !generating) {
                Text("‹ Back", color = Color.White)
            }
            Text(
                "Daily Orders",
                color = Color.White,
                fontSize = 20.sp,
                fontWeight = FontWeight.Bold
            )
            Spacer(Modifier.weight(1f))
            TextButton(onClick = onHome, enabled = !generating) {
                Text("⌂ Home", color = Color.White)
            }
        }

        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(18.dp)
        ) {
            Text(
                "PENDING CONSUMPTION REQUESTS",
                color = Navy,
                fontSize = 19.sp,
                fontWeight = FontWeight.ExtraBold
            )

            Text(
                "Review customer schedules. Approved requests become active immediately.",
                color = Color.DarkGray,
                fontSize = 13.sp,
                modifier = Modifier.padding(top = 5.dp, bottom = 10.dp)
            )

            if (requestReviewMessage.isNotBlank()) {
                Text(
                    requestReviewMessage,
                    color = Color(0xFFCC3333),
                    fontSize = 12.sp,
                    modifier = Modifier.padding(vertical = 6.dp)
                )
            }

            if (pendingConsumptionRequests.isEmpty()) {
                Text(
                    "No pending consumption requests.",
                    color = Color(0xFF64748B),
                    fontSize = 13.sp,
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(Color.White, RoundedCornerShape(10.dp))
                        .padding(14.dp)
                )
            } else {
                pendingConsumptionRequests.forEach { request ->
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 6.dp)
                            .background(Color.White, RoundedCornerShape(12.dp))
                            .padding(14.dp)
                    ) {
                        Text(
                            "Request #${request.requestId} • Customer #${request.customerId}",
                            color = Navy,
                            fontWeight = FontWeight.Bold,
                            fontSize = 14.sp
                        )

                        Text(
                            "Submitted: ${request.createdAt}",
                            color = Color(0xFF64748B),
                            fontSize = 11.sp,
                            modifier = Modifier.padding(top = 3.dp)
                        )

                        request.items.forEach { item ->
                            val product = products.firstOrNull {
                                it.id == item.productId
                            }
                            Text(
                                "${product?.name ?: item.productId} • " +
                                    "${product?.pack ?: "Pack"} • " +
                                    "${item.dailyQuantity} packet(s)/day",
                                color = Color(0xFF334155),
                                fontSize = 12.sp,
                                modifier = Modifier.padding(top = 7.dp)
                            )
                            Text(
                                "Days: ${listOf("MON", "TUE", "WED", "THU", "FRI", "SAT", "SUN")
                                    .filter { it in item.selectedDays }
                                    .joinToString(", ")}",
                                color = Color(0xFF64748B),
                                fontSize = 11.sp
                            )
                        }

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 12.dp),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Button(
                                onClick = {
                                    if (reviewingRequestId == null) {
                                        reviewingRequestId = request.requestId
                                        requestReviewMessage = ""
                                        scope.launch {
                                            try {
                                                val reviewedAt =
                                                    SimpleDateFormat(
                                                        "yyyy-MM-dd HH:mm:ss",
                                                        Locale.US
                                                    ).format(Date())

                                                val approved = withContext(Dispatchers.IO) {
                                                    database.approveConsumptionRequest(
                                                        requestId = request.requestId,
                                                        reviewedAt = reviewedAt,
                                                        adminNote = null
                                                    )
                                                }

                                                if (!approved) {
                                                    throw IllegalStateException(
                                                        "Request could not be approved. Refresh and verify its status and wallet."
                                                    )
                                                }

                                                requestReviewMessage =
                                                    "Request #${request.requestId} approved."
                                                reloadPendingConsumptionRequests()
                                            } catch (error: Exception) {
                                                requestReviewMessage =
                                                    error.message ?: "Approval failed."
                                            } finally {
                                                reviewingRequestId = null
                                            }
                                        }
                                    }
                                },
                                enabled = reviewingRequestId == null,
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = Green
                                ),
                                modifier = Modifier.weight(1f)
                            ) {
                                Text(
                                    if (reviewingRequestId == request.requestId)
                                        "Please wait..." else "Approve"
                                )
                            }

                            OutlinedButton(
                                onClick = {
                                    if (reviewingRequestId == null) {
                                        reviewingRequestId = request.requestId
                                        requestReviewMessage = ""
                                        scope.launch {
                                            try {
                                                val reviewedAt =
                                                    SimpleDateFormat(
                                                        "yyyy-MM-dd HH:mm:ss",
                                                        Locale.US
                                                    ).format(Date())

                                                val rejected = withContext(Dispatchers.IO) {
                                                    database.rejectConsumptionRequest(
                                                        requestId = request.requestId,
                                                        reviewedAt = reviewedAt,
                                                        adminNote = "Rejected by Admin"
                                                    )
                                                }

                                                if (!rejected) {
                                                    throw IllegalStateException(
                                                        "Request could not be rejected. Refresh and verify its status."
                                                    )
                                                }

                                                requestReviewMessage =
                                                    "Request #${request.requestId} rejected."
                                                reloadPendingConsumptionRequests()
                                            } catch (error: Exception) {
                                                requestReviewMessage =
                                                    error.message ?: "Rejection failed."
                                            } finally {
                                                reviewingRequestId = null
                                            }
                                        }
                                    }
                                },
                                enabled = reviewingRequestId == null,
                                modifier = Modifier.weight(1f)
                            ) {
                                Text("Reject")
                            }
                        }
                    }
                }
            }

            OutlinedButton(
                onClick = { scope.launch { reloadPendingConsumptionRequests() } },
                enabled = reviewingRequestId == null,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("Refresh Pending Requests")
            }

            Spacer(Modifier.height(20.dp))

            Text(
                "GENERATE TODAY'S ORDERS",
                color = Navy,
                fontSize = 19.sp,
                fontWeight = FontWeight.ExtraBold
            )
            Text(
                "Creates orders from active customer schedules selected for today. " +
                    "Existing orders are not duplicated. Wallet tokens are deducted only " +
                    "after delivery is confirmed.",
                modifier = Modifier.padding(top = 10.dp),
                color = Color.DarkGray,
                fontSize = 14.sp
            )

            Button(
                onClick = {
                    if (!generating) {
                        generating = true
                        resultMessage = ""
                        scope.launch {
                            try {
                                resultMessage = withContext(Dispatchers.IO) {
                                    val now = Date()
                                    val orderDate = SimpleDateFormat(
                                        "yyyy-MM-dd", Locale.US
                                    ).format(now)
                                    val createdAt = SimpleDateFormat(
                                        "yyyy-MM-dd'T'HH:mm:ss.SSSZ", Locale.US
                                    ).format(now)
                                    val dayCode = SimpleDateFormat(
                                        "EEE", Locale.US
                                    ).format(now).uppercase(Locale.US)

                                    var created = 0
                                    var alreadyExists = 0
                                    var noSchedule = 0
                                    var skipped = 0

                                    val activeCustomers = database.getAllCustomers()
                                        .filter { it.isActive }

                                    for (customer in activeCustomers) {
                                        try {
                                            val todaysSchedules =
                                                database.getCustomerDailyConsumptionSchedules(
                                                    customer.customerId
                                                ).filter {
                                                    it.isActive && dayCode in it.selectedDays
                                                }

                                            if (todaysSchedules.isEmpty()) {
                                                noSchedule++
                                                continue
                                            }

                                            val matchingProducts = todaysSchedules.mapNotNull { schedule ->
                                                val product = products.firstOrNull {
                                                    it.id == schedule.productId
                                                } ?: return@mapNotNull null

                                                val quantity = schedule.dailyQuantity
                                                if (quantity <= 0) return@mapNotNull null

                                                val unitPrice = product.price.toLong()
                                                OrderItem(
                                                    productId = product.id,
                                                    productName = product.name,
                                                    packSize = product.pack,
                                                    unitPrice = unitPrice,
                                                    quantity = quantity,
                                                    lineTotal = Math.multiplyExact(
                                                        unitPrice, quantity.toLong()
                                                    )
                                                )
                                            }

                                            if (matchingProducts.size != todaysSchedules.size ||
                                                matchingProducts.isEmpty()
                                            ) {
                                                skipped++
                                                continue
                                            }

                                            val order = Order(
                                                customerId = customer.customerId,
                                                orderDate = orderDate,
                                                status = OrderStatus.PENDING,
                                                paymentStatus = PaymentStatus.UNCONFIRMED,
                                                totalAmount = matchingProducts.sumOf { it.lineTotal },
                                                createdAt = createdAt,
                                                items = matchingProducts
                                            )

                                            if (database.createDailyOrderIfNotExists(order) == null) {
                                                alreadyExists++
                                            } else {
                                                created++
                                            }
                                        } catch (exception: CancellationException) {
                                            throw exception
                                        } catch (exception: Exception) {
                                            skipped++
                                        }
                                    }

                                    "Date: $orderDate ($dayCode)\n" +
                                        "Created: $created\n" +
                                        "Already exists: $alreadyExists\n" +
                                        "No schedule today: $noSchedule\n" +
                                        "Skipped: $skipped"
                                }
                            } catch (exception: CancellationException) {
                                throw exception
                            } catch (exception: Exception) {
                                resultMessage = "Unable to generate daily orders. Please try again."
                            } finally {
                                generating = false
                            }
                        }
                    }
                },
                enabled = !generating,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 22.dp),
                colors = ButtonDefaults.buttonColors(containerColor = Green)
            ) {
                if (generating) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(20.dp),
                        color = Color.White,
                        strokeWidth = 2.dp
                    )
                    Spacer(Modifier.width(10.dp))
                    Text("Generating...")
                } else {
                    Text("Generate Today's Orders")
                }
            }

            if (resultMessage.isNotBlank()) {
                Text(
                    resultMessage,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 18.dp)
                        .background(Color.White, RoundedCornerShape(12.dp))
                        .padding(16.dp),
                    color = Navy,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.SemiBold
                )
            }
        }
    }
}

@Composable
fun CustomerSelectionScreen(
    customers: List<Customer>,
    loading: Boolean,
    error: String?,
    onBack: () -> Unit,
    onHome: () -> Unit,
    onSelect: (Customer) -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFFF5F8FC))
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(Navy)
                .padding(18.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            TextButton(
                onClick = onBack,
                enabled = !loading
            ) {
                Text("‹ Back", color = Color.White, fontSize = 17.sp)
            }
            TextButton(onClick = onHome, enabled = !loading) {
                Text("⌂ Home", color = Color.White, fontSize = 16.sp)
            }
            Text(
                "Select Customer",
                color = Color.White,
                fontSize = 20.sp,
                fontWeight = FontWeight.Bold
            )
        }

        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(14.dp)
        ) {
            Text(
                "ACTIVE CUSTOMERS",
                color = Navy,
                fontSize = 19.sp,
                fontWeight = FontWeight.ExtraBold
            )

            if (loading) {
                CircularProgressIndicator(
                    modifier = Modifier.padding(20.dp)
                )
            } else if (customers.isEmpty()) {
                Text(
                    "No active customers available.",
                    modifier = Modifier.padding(top = 18.dp),
                    color = Color.Gray
                )
            }

            customers.forEach { customer ->
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 10.dp),
                    shape = RoundedCornerShape(14.dp),
                    colors = CardDefaults.cardColors(
                        containerColor = Color.White
                    )
                ) {
                    Column(modifier = Modifier.padding(14.dp)) {
                        Text(
                            customer.name,
                            color = Navy,
                            fontWeight = FontWeight.Bold,
                            fontSize = 17.sp
                        )
                        Text(
                            customer.mobile,
                            color = Color.DarkGray
                        )

                        val location = if (
                            customer.type.name == "APARTMENT"
                        ) {
                            listOfNotNull(
                                customer.apartmentName,
                                customer.flatNumber
                            ).joinToString(" • ")
                        } else {
                            customer.address.orEmpty()
                        }

                        if (location.isNotBlank()) {
                            Text(
                                location,
                                color = Color.Gray,
                                fontSize = 13.sp
                            )
                        }

                        Button(
                            onClick = { onSelect(customer) },
                            enabled = !loading,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 8.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = Green
                            )
                        ) {
                            Text("Select Customer")
                        }
                    }
                }
            }

            if (error != null) {
                Text(
                    error,
                    color = Color.Red,
                    modifier = Modifier.padding(top = 14.dp)
                )
            }
        }
    }
}

@Composable
fun RKNandiniHome(
    onOrderClick: () -> Unit,
    onSignOut: () -> Unit,
    onCustomerMasterClick: () -> Unit,
    onOrderHistoryClick: () -> Unit,
    onWalletClick: () -> Unit,
    onAdminRechargeClick: () -> Unit,
    onDailyOrdersClick: () -> Unit,
    onDeliveryManagementClick: () -> Unit,
    onDeliveryAssignmentClick: () -> Unit,
    onDeliveryExecutiveOrdersClick: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.White)
    ) {
        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 18.dp, vertical = 12.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("☰", color = Navy, fontSize = 30.sp)
                Text(
                    "RK NANDINI",
                    color = Navy,
                    fontSize = 25.sp,
                    fontWeight = FontWeight.ExtraBold
                )
                TextButton(onClick = onSignOut) {
                    Text("Sign out", color = Navy)
                }
            }

            Image(
                painter = painterResource(R.drawable.rk_nandini_hero),
                contentDescription = "RK NANDINI brand artwork",
                modifier = Modifier
                    .fillMaxWidth()
                    .height(260.dp),
                contentScale = ContentScale.Fit
            )

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(onClick = onWalletClick)
                    .padding(horizontal = 16.dp, vertical = 10.dp)
                    .background(Navy, RoundedCornerShape(20.dp))
                    .padding(16.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("Your Wallet", color = Color.White, fontSize = 17.sp)
                    Text(
                        "View Tokens",
                        color = Color(0xFFFFD735),
                        fontSize = 21.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
                Box(
                    modifier = Modifier
                        .width(1.dp)
                        .height(55.dp)
                        .background(Color.White)
                )
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .padding(start = 14.dp)
                ) {
                    Text("Next Delivery", color = Color.White, fontSize = 17.sp)
                    Text(
                        "5:00 – 7:00 AM",
                        color = Color(0xFF69E58A),
                        fontSize = 17.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }

            Button(
                onClick = onOrderClick,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 24.dp, vertical = 8.dp)
                    .height(66.dp),
                colors = ButtonDefaults.buttonColors(containerColor = Green),
                shape = RoundedCornerShape(40.dp)
            ) {
                Text(
                    "🛒  Order Milk Now  ›",
                    fontSize = 22.sp,
                    fontWeight = FontWeight.Bold
                )
            }

            Text(
                "OUR PRODUCTS",
                modifier = Modifier.padding(start = 18.dp, top = 18.dp, bottom = 10.dp),
                color = Navy,
                fontSize = 17.sp,
                fontWeight = FontWeight.Bold
            )

            Row(
                modifier = Modifier.padding(horizontal = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(9.dp)
            ) {
                listOf(
                    "Blue" to Color(0xFF1689E8),
                    "Green" to Color(0xFF16A65B),
                    "Orange" to Color(0xFFFF8A19),
                    "Purple" to Color(0xFF8739C5),
                    "Curd" to Color(0xFFB5C5D4)
                ).forEach { (name, color) ->
                    ProductTile(name, color)
                }
            }

            Text(
                "QUICK ACCESS",
                modifier = Modifier.padding(start = 18.dp, top = 20.dp, bottom = 10.dp),
                color = Navy,
                fontSize = 17.sp,
                fontWeight = FontWeight.Bold
            )

            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(9.dp)
            ) {
                FeatureTile("◷", "Order History", Modifier.weight(1f), onOrderHistoryClick)
                FeatureTile("₹", "Admin Recharge", Modifier.weight(1f), onAdminRechargeClick)
            }

            Row(
                modifier = Modifier.fillMaxWidth().padding(12.dp),
                horizontalArrangement = Arrangement.spacedBy(9.dp)
            ) {
                FeatureTile("▦", "Daily Orders", Modifier.weight(1f), onDailyOrdersClick)
                FeatureTile("✦", "NANI AI Assistant", Modifier.weight(1f))
            }
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(9.dp)
            ) {
                FeatureTile("⚙", "Settings", Modifier.weight(1f))
                FeatureTile("🚚", "Delivery Management", Modifier.weight(1f), onDeliveryManagementClick)
            }
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(9.dp)
            ) {
                FeatureTile("📋", "Delivery Assignment", Modifier.weight(1f), onDeliveryAssignmentClick)
                FeatureTile("🧾", "Executive Orders", Modifier.weight(1f), onDeliveryExecutiveOrdersClick)
                Spacer(modifier = Modifier.weight(1f))
            }

            Text(
                "✓  Freshness Guaranteed  |  Trusted by Families",
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 12.dp)
                    .background(Color(0xFFE4F8E8), RoundedCornerShape(16.dp))
                    .padding(16.dp),
                color = Navy,
                fontWeight = FontWeight.Bold,
                textAlign = TextAlign.Center
            )
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(Navy)
                .navigationBarsPadding()
                .padding(vertical = 12.dp),
            horizontalArrangement = Arrangement.SpaceEvenly
        ) {
            BottomItem("⌂", "Home")
            BottomItem("🛒", "Orders")
            TextButton(
                onClick = onWalletClick,
                contentPadding = PaddingValues(0.dp)
            ) {
                BottomItem("▣", "Wallet")
            }
            TextButton(onClick = onCustomerMasterClick, contentPadding = PaddingValues(0.dp)) {
                BottomItem("☰", "More")
            }
        }
    }
}


@Composable
private fun DailyConsumptionScheduleSection(
    database: CustomerDatabase,
    customerId: Long,
    productBalances: List<ProductWalletBalance>
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val dayOrder = listOf("MON", "TUE", "WED", "THU", "FRI", "SAT", "SUN")

    var schedules by remember(customerId) {
        mutableStateOf<List<DailyConsumptionSchedule>>(emptyList())
    }
    var requests by remember(customerId) {
        mutableStateOf<List<ConsumptionRequest>>(emptyList())
    }
    val selectedProducts = remember(customerId) {
        mutableStateMapOf<String, Boolean>()
    }
    val quantities = remember(customerId) {
        mutableStateMapOf<String, String>()
    }
    var selectedDays by remember(customerId) {
        mutableStateOf(dayOrder.toSet())
    }
    var loading by remember { mutableStateOf(false) }
    var saving by remember { mutableStateOf(false) }

    fun reloadData() {
        scope.launch {
            loading = true
            try {
                val result = withContext(Dispatchers.IO) {
                    Pair(
                        database.getCustomerDailyConsumptionSchedules(customerId),
                        database.getCustomerConsumptionRequests(customerId)
                    )
                }
                schedules = result.first
                requests = result.second
            } catch (error: Exception) {
                Toast.makeText(
                    context,
                    error.message ?: "Unable to load consumption details.",
                    Toast.LENGTH_LONG
                ).show()
            } finally {
                loading = false
            }
        }
    }

    LaunchedEffect(customerId) {
        reloadData()
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 12.dp)
            .background(Color.White, RoundedCornerShape(16.dp))
            .padding(16.dp)
    ) {
        Text(
            "DAILY CONSUMPTION REQUEST",
            color = Navy,
            fontSize = 15.sp,
            fontWeight = FontWeight.Bold
        )
        Text(
            "Select the products you want and enter packets per selected day. Your schedule starts only after Admin approval.",
            color = Color(0xFF64748B),
            fontSize = 12.sp,
            modifier = Modifier.padding(top = 4.dp, bottom = 12.dp)
        )

        val eligibleProducts = productBalances.filter { it.availableTokens > 0 }

        if (eligibleProducts.isEmpty()) {
            Text(
                "No available product tokens. Recharge your wallet first.",
                color = Color(0xFF64748B),
                fontSize = 13.sp
            )
        } else {
            eligibleProducts.forEach { item ->
                val product = products.firstOrNull { it.id == item.productId }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 5.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Checkbox(
                        checked = selectedProducts[item.productId] == true,
                        onCheckedChange = { checked ->
                            selectedProducts[item.productId] = checked
                            if (quantities[item.productId].isNullOrBlank()) {
                                quantities[item.productId] = "1"
                            }
                        }
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            "${product?.name ?: item.productId} • ${product?.pack ?: "Pack"}",
                            color = Navy,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            "${item.availableTokens} tokens available",
                            color = Color(0xFF64748B),
                            fontSize = 11.sp
                        )
                    }
                    OutlinedTextField(
                        value = quantities[item.productId] ?: "1",
                        onValueChange = { value ->
                            if (value.isEmpty() || value.all { it.isDigit() }) {
                                quantities[item.productId] = value
                            }
                        },
                        label = { Text("Daily qty") },
                        singleLine = true,
                        enabled = selectedProducts[item.productId] == true,
                        modifier = Modifier.width(105.dp)
                    )
                }
            }

            Text(
                "SELECT CONSUMPTION DAYS",
                color = Navy,
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.padding(top = 14.dp, bottom = 6.dp)
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                dayOrder.forEach { day ->
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(day.take(1), color = Navy, fontSize = 11.sp)
                        Checkbox(
                            checked = day in selectedDays,
                            onCheckedChange = { checked ->
                                selectedDays = if (checked) {
                                    selectedDays + day
                                } else {
                                    selectedDays - day
                                }
                            }
                        )
                    }
                }
            }

            Button(
                onClick = {
                    val chosenIds = selectedProducts.filterValues { it }.keys
                    val chosenItems = chosenIds.mapNotNull { productId ->
                        val quantity = quantities[productId]?.toIntOrNull()
                        if (quantity == null || quantity <= 0) {
                            null
                        } else {
                            ConsumptionRequestItem(
                                productId = productId,
                                dailyQuantity = quantity,
                                selectedDays = selectedDays
                            )
                        }
                    }

                    when {
                        chosenIds.isEmpty() -> {
                            Toast.makeText(
                                context,
                                "Select at least one product.",
                                Toast.LENGTH_SHORT
                            ).show()
                        }
                        chosenItems.size != chosenIds.size -> {
                            Toast.makeText(
                                context,
                                "Enter a valid daily quantity for every selected product.",
                                Toast.LENGTH_LONG
                            ).show()
                        }
                        selectedDays.isEmpty() -> {
                            Toast.makeText(
                                context,
                                "Select at least one consumption day.",
                                Toast.LENGTH_SHORT
                            ).show()
                        }
                        else -> {
                            saving = true
                            scope.launch {
                                try {
                                    val now = SimpleDateFormat(
                                        "yyyy-MM-dd HH:mm:ss",
                                        Locale.US
                                    ).format(Date())

                                    withContext(Dispatchers.IO) {
                                        database.submitCustomerConsumptionRequest(
                                            customerId = customerId,
                                            items = chosenItems,
                                            createdAt = now
                                        )
                                    }

                                    selectedProducts.clear()
                                    quantities.clear()
                                    selectedDays = dayOrder.toSet()

                                    Toast.makeText(
                                        context,
                                        "Request submitted. Waiting for Admin approval.",
                                        Toast.LENGTH_LONG
                                    ).show()
                                    reloadData()
                                } catch (error: Exception) {
                                    Toast.makeText(
                                        context,
                                        error.message ?: "Unable to submit request.",
                                        Toast.LENGTH_LONG
                                    ).show()
                                } finally {
                                    saving = false
                                }
                            }
                        }
                    }
                },
                enabled = !saving && !loading && eligibleProducts.isNotEmpty(),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(if (saving) "Submitting..." else "SUBMIT FOR ADMIN APPROVAL")
            }
        }

        Text(
            "YOUR CONSUMPTION REQUESTS",
            color = Navy,
            fontSize = 13.sp,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.padding(top = 20.dp, bottom = 8.dp)
        )

        if (requests.isEmpty()) {
            Text(
                "No consumption requests yet.",
                color = Color(0xFF64748B),
                fontSize = 12.sp
            )
        } else {
            requests.forEach { request ->
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 5.dp)
                        .background(Color(0xFFF5F8FC), RoundedCornerShape(10.dp))
                        .padding(12.dp)
                ) {
                    Text(
                        "Request #${request.requestId} • ${request.status.name}",
                        color = when (request.status) {
                            ConsumptionRequestStatus.APPROVED -> Green
                            ConsumptionRequestStatus.REJECTED -> Color(0xFFCC3333)
                            ConsumptionRequestStatus.PENDING -> Color(0xFFCC6A24)
                            ConsumptionRequestStatus.CANCELLED -> Color.Gray
                        },
                        fontWeight = FontWeight.Bold,
                        fontSize = 13.sp
                    )
                    request.items.forEach { item ->
                        val product = products.firstOrNull { it.id == item.productId }
                        Text(
                            "${product?.name ?: item.productId} • ${product?.pack ?: "Pack"}: ${item.dailyQuantity}/day • ${dayOrder.filter { it in item.selectedDays }.joinToString(", ")}",
                            color = Navy,
                            fontSize = 11.sp,
                            modifier = Modifier.padding(top = 4.dp)
                        )
                    }
                    if (!request.adminNote.isNullOrBlank()) {
                        Text(
                            "Admin note: ${request.adminNote}",
                            color = Color(0xFF64748B),
                            fontSize = 11.sp,
                            modifier = Modifier.padding(top = 5.dp)
                        )
                    }
                    Text(
                        "Created: ${request.createdAt}",
                        color = Color(0xFF64748B),
                        fontSize = 10.sp,
                        modifier = Modifier.padding(top = 4.dp)
                    )
                }
            }
        }

        Text(
            "APPROVED / ACTIVE SCHEDULES",
            color = Navy,
            fontSize = 13.sp,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.padding(top = 20.dp, bottom = 8.dp)
        )

        if (loading) {
            CircularProgressIndicator(
                modifier = Modifier.align(Alignment.CenterHorizontally)
            )
        } else if (schedules.isEmpty()) {
            Text(
                "No approved schedules yet.",
                color = Color(0xFF64748B),
                fontSize = 12.sp
            )
        } else {
            schedules.forEach { schedule ->
                val product = products.firstOrNull { it.id == schedule.productId }
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 5.dp)
                        .background(Color(0xFFF5F8FC), RoundedCornerShape(10.dp))
                        .padding(12.dp)
                ) {
                    Text(
                        "${product?.name ?: schedule.productId} • ${product?.pack ?: "Pack"}",
                        color = Navy,
                        fontWeight = FontWeight.Bold,
                        fontSize = 13.sp
                    )
                    Text(
                        "${schedule.dailyQuantity} packet(s) • ${dayOrder.filter { it in schedule.selectedDays }.joinToString(", ")}",
                        color = Color(0xFF64748B),
                        fontSize = 11.sp
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            if (schedule.isActive) "Active" else "Paused",
                            color = if (schedule.isActive) Green else Color(0xFFCC6A24),
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold
                        )
                        if (schedule.isActive) {
                            TextButton(
                                onClick = {
                                    scope.launch {
                                        try {
                                            withContext(Dispatchers.IO) {
                                                database.pauseCustomerDailyConsumptionSchedule(
                                                    customerId,
                                                    schedule.productId,
                                                    SimpleDateFormat(
                                                        "yyyy-MM-dd HH:mm:ss",
                                                        Locale.US
                                                    ).format(Date())
                                                )
                                            }
                                            Toast.makeText(
                                                context,
                                                "Schedule paused.",
                                                Toast.LENGTH_SHORT
                                            ).show()
                                            reloadData()
                                        } catch (error: Exception) {
                                            Toast.makeText(
                                                context,
                                                error.message ?: "Unable to pause.",
                                                Toast.LENGTH_LONG
                                            ).show()
                                        }
                                    }
                                }
                            ) {
                                Text("Pause")
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun WalletScreen(
    database: CustomerDatabase,
    customerId: Long,
    customerName: String,
    balance: WalletBalance,
    transactions: List<WalletTransaction>,
    productBalances: List<ProductWalletBalance>,
    onBack: () -> Unit,
    onHome: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFFF5F8FC))
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(Navy)
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            TextButton(onClick = onBack) {
                Text("‹ Back", color = Color.White, fontSize = 16.sp)
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    "Wallet",
                    color = Color.White,
                    fontSize = 20.sp,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    customerName,
                    color = Color(0xFFDCE6F2),
                    fontSize = 12.sp
                )
            }
            TextButton(onClick = onHome) {
                Text("Home", color = Color.White)
            }
        }

        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
        ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp)
                .background(Navy, RoundedCornerShape(20.dp))
                .padding(20.dp)
        ) {
            Text("PRODUCT TOKENS AVAILABLE", color = Color(0xFFDCE6F2), fontSize = 13.sp)
            Text(
                productBalances.sumOf { it.availableTokens }.toString(),
                color = Color.White,
                fontSize = 36.sp,
                fontWeight = FontWeight.Bold
            )
            Text("1 token = 1 packet", color = Color(0xFFFFD735), fontSize = 14.sp)
            Text("Legacy / unallocated tokens are excluded.", color = Color(0xFFDCE6F2), fontSize = 11.sp)
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Column(
                modifier = Modifier
                    .weight(1f)
                    .background(Color.White, RoundedCornerShape(14.dp))
                    .padding(14.dp)
            ) {
                Text("Credited (all)", color = Color(0xFF64748B), fontSize = 12.sp)
                Text(
                    balance.creditTokens.toString(),
                    color = Color(0xFF168A4A),
                    fontSize = 22.sp,
                    fontWeight = FontWeight.Bold
                )
            }
            Column(
                modifier = Modifier
                    .weight(1f)
                    .background(Color.White, RoundedCornerShape(14.dp))
                    .padding(14.dp)
            ) {
                Text("Debited (all)", color = Color(0xFF64748B), fontSize = 12.sp)
                Text(
                    balance.debitTokens.toString(),
                    color = Color(0xFFCC6A24),
                    fontSize = 22.sp,
                    fontWeight = FontWeight.Bold
                )
            }
        }

        Text(
            "PRODUCT-WISE TOKEN BALANCE",
            modifier = Modifier.padding(start = 18.dp, top = 22.dp, bottom = 10.dp),
            color = Navy,
            fontSize = 15.sp,
            fontWeight = FontWeight.Bold
        )
        if (productBalances.isEmpty()) {
            Text(
                "No product-specific tokens allocated yet.",
                modifier = Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 10.dp),
                color = Color(0xFF64748B),
                fontSize = 13.sp
            )
        } else {
            productBalances.forEach { item ->
                val product = products.find { it.id == item.productId }
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 5.dp)
                        .background(Color.White, RoundedCornerShape(12.dp))
                        .padding(14.dp)
                ) {
                    Text(
                        "${product?.name ?: item.productId} • ${product?.pack ?: "Pack not found"}",
                        color = Navy,
                        fontWeight = FontWeight.Bold,
                        fontSize = 14.sp
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(top = 10.dp),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column {
                            Text("Credited", color = Color(0xFF64748B), fontSize = 11.sp)
                            Text(item.creditTokens.toString(), color = Color(0xFF168A4A), fontWeight = FontWeight.Bold)
                        }
                        Column {
                            Text("Debited", color = Color(0xFF64748B), fontSize = 11.sp)
                            Text(item.debitTokens.toString(), color = Color(0xFFCC6A24), fontWeight = FontWeight.Bold)
                        }
                        Column {
                            Text("Available", color = Color(0xFF64748B), fontSize = 11.sp)
                            Text(item.availableTokens.toString(), color = Navy, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }

        DailyConsumptionScheduleSection(
            database = database,
            customerId = customerId,
            productBalances = productBalances
        )

        CustomerRechargeSection(
                database = database,
                customerId = customerId
            )
            Text(
                "TRANSACTION HISTORY",
            modifier = Modifier.padding(start = 18.dp, top = 22.dp, bottom = 10.dp),
            color = Navy,
            fontSize = 15.sp,
            fontWeight = FontWeight.Bold
        )

        if (transactions.isEmpty()) {
            Text(
                "No wallet transactions yet.",
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(20.dp),
                color = Color(0xFF64748B),
                textAlign = TextAlign.Center
            )
        } else {
            transactions.forEach { transaction ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 5.dp)
                        .background(Color.White, RoundedCornerShape(12.dp))
                        .padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            transaction.sourceType.name,
                            color = Navy,
                            fontWeight = FontWeight.Bold,
                            fontSize = 14.sp
                        )
                        Text(
                            transaction.createdAt,
                            color = Color(0xFF64748B),
                            fontSize = 11.sp
                        )
                        val transactionProduct = products.find { it.id == transaction.productId }
                        Text(
                            if (transaction.productId == null) {
                                "Legacy / Unallocated tokens"
                            } else {
                                "${transactionProduct?.name ?: transaction.productId} • ${transactionProduct?.pack ?: "Unknown pack"}"
                            },
                            color = Color(0xFF64748B),
                            fontSize = 11.sp
                        )
                        transaction.note?.takeIf { it.isNotBlank() }?.let { note ->
                            Text(
                                note,
                                color = Color(0xFF64748B),
                                fontSize = 12.sp
                            )
                        }
                    }
                    Text(
                        (if (transaction.type == com.rknandini.app.orders.WalletTransactionType.CREDIT) "+" else "-") +
                            transaction.tokens,
                        color = if (transaction.type == com.rknandini.app.orders.WalletTransactionType.CREDIT) {
                            Color(0xFF168A4A)
                        } else {
                            Color(0xFFCC6A24)
                        },
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }
        }
    }
}

@Composable
fun OrderHistoryScreen(
    customerName: String,
    orders: List<Order>,
    onBack: () -> Unit,
    onHome: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFFF5F8FC))
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(Navy)
                .padding(16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            TextButton(onClick = onBack) {
                Text("‹ Back", color = Color.White, fontSize = 16.sp)
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    "Order History",
                    color = Color.White,
                    fontSize = 20.sp,
                    fontWeight = FontWeight.Bold
                )
                Text(customerName, color = Color(0xFFDCE6F2), fontSize = 12.sp)
            }
            TextButton(onClick = onHome) {
                Text("⌂ Home", color = Color.White, fontSize = 16.sp)
            }
        }

        if (orders.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(24.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    "No orders found for this customer yet.",
                    color = Color.DarkGray,
                    textAlign = TextAlign.Center,
                    fontSize = 16.sp
                )
            }
        } else {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(14.dp)
            ) {
                orders.forEach { order ->
                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(bottom = 12.dp),
                        shape = RoundedCornerShape(16.dp)
                    ) {
                        Column(modifier = Modifier.padding(16.dp)) {
                            Text(
                                "Order #${order.orderId}",
                                color = Navy,
                                fontSize = 17.sp,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                "Date: ${order.orderDate}",
                                color = Color.DarkGray,
                                modifier = Modifier.padding(top = 4.dp)
                            )
                            Text(
                                "Order Status: ${order.status.name.replace("_", " ")}",
                                color = Navy,
                                modifier = Modifier.padding(top = 6.dp)
                            )
                            Text(
                                "Payment: ${order.paymentStatus.name.replace("_", " ")}",
                                color = Color.DarkGray,
                                modifier = Modifier.padding(top = 3.dp)
                            )

                            HorizontalDivider(modifier = Modifier.padding(vertical = 10.dp))

                            order.items.forEach { item ->
                                Text(
                                    "${item.productName} (${item.packSize})",
                                    color = Navy,
                                    fontWeight = FontWeight.SemiBold
                                )
                                Text(
                                    "Qty: ${item.quantity}  |  Delivered: ${item.deliveredQuantity}",
                                    color = Color.DarkGray,
                                    fontSize = 13.sp,
                                    modifier = Modifier.padding(bottom = 8.dp)
                                )
                            }

                            Text(
                                "Total: ₹${order.totalAmount}",
                                color = Navy,
                                fontSize = 17.sp,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(top = 4.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun MilkOrderScreen(
    quantities: MutableMap<String, Int>,
    allowedProductIds: Set<String>,
    customerName: String,
    onBack: () -> Unit,
    onHome: () -> Unit,
    onContinue: () -> Unit
) {
    val availableProducts = products.filter { it.id in allowedProductIds }
    val total = availableProducts.sumOf {
        it.price * (quantities[it.id] ?: 0)
    }
    val itemCount = availableProducts.sumOf {
        quantities[it.id] ?: 0
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFFF5F8FC))
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(Navy)
                .padding(18.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            TextButton(onClick = onBack) {
                Text("‹ Back", color = Color.White, fontSize = 17.sp)
            }
            TextButton(onClick = onHome) {
                Text("⌂ Home", color = Color.White, fontSize = 16.sp)
            }
            Spacer(Modifier.width(12.dp))
            Column {
                Text(
                    "Select Your Products",
                    color = Color.White,
                    fontSize = 20.sp,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    "Customer: $customerName",
                    color = Color(0xFFDCE6F2),
                    fontSize = 12.sp
                )
            }
        }

        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(14.dp)
        ) {
            Text(
                "FRESH PRODUCTS",
                color = Navy,
                fontSize = 19.sp,
                fontWeight = FontWeight.ExtraBold
            )

            Text(
                "Choose your pack and quantity.",
                color = Color.DarkGray,
                modifier = Modifier.padding(top = 5.dp, bottom = 14.dp)
            )

            availableProducts.forEach { product ->
                val quantity = quantities[product.id] ?: 0

                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 10.dp),
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = Color.White)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(46.dp)
                                .background(product.color, RoundedCornerShape(12.dp))
                        )

                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .padding(horizontal = 12.dp)
                        ) {
                            Text(
                                product.name,
                                color = Navy,
                                fontWeight = FontWeight.Bold,
                                fontSize = 16.sp
                            )
                            Text(product.pack, color = Color.Gray, fontSize = 13.sp)
                            Text(
                                "₹${product.price}",
                                color = Green,
                                fontWeight = FontWeight.Bold,
                                fontSize = 17.sp
                            )
                        }

                        Row(verticalAlignment = Alignment.CenterVertically) {
                            OutlinedButton(
                                onClick = {
                                    quantities[product.id] = (quantity - 1).coerceAtLeast(0)
                                },
                                enabled = quantity > 0,
                                contentPadding = PaddingValues(0.dp),
                                modifier = Modifier.size(36.dp)
                            ) {
                                Text("−", fontSize = 20.sp)
                            }

                            Text(
                                "$quantity",
                                modifier = Modifier.width(30.dp),
                                textAlign = TextAlign.Center,
                                fontWeight = FontWeight.Bold
                            )

                            Button(
                                onClick = {
                                    quantities[product.id] = quantity + 1
                                },
                                contentPadding = PaddingValues(0.dp),
                                modifier = Modifier.size(36.dp),
                                colors = ButtonDefaults.buttonColors(containerColor = Green)
                            ) {
                                Text("+", fontSize = 20.sp)
                            }
                        }
                    }
                }
            }
        }

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(Color.White)
                .padding(16.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text("$itemCount packs selected", color = Navy)
                Text(
                    "Total: ₹$total",
                    color = Green,
                    fontSize = 21.sp,
                    fontWeight = FontWeight.ExtraBold
                )
            }

            Spacer(Modifier.height(10.dp))

            Button(
                onClick = onContinue,
                enabled = itemCount > 0,
                modifier = Modifier.fillMaxWidth().height(54.dp),
                colors = ButtonDefaults.buttonColors(containerColor = Green),
                shape = RoundedCornerShape(30.dp)
            ) {
                Text("Add to Cart", fontSize = 18.sp, fontWeight = FontWeight.Bold)
            }

            Text(
                "Demo selection only. Orders and wallet deductions are not connected yet.",
                modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
                color = Color.Gray,
                fontSize = 11.sp,
                textAlign = TextAlign.Center
            )
        }
    }
}


@Composable
fun CartReviewScreen(
    quantities: Map<String, Int>,
    allowedProductIds: Set<String>,
    customerName: String,
    onBack: () -> Unit,
    onHome: () -> Unit,
    onShopMore: () -> Unit,
    onFinalise: () -> Unit
) {
    val selectedProducts = products.filter { it.id in allowedProductIds && (quantities[it.id] ?: 0) > 0 }
    val total = selectedProducts.sumOf { it.price * (quantities[it.id] ?: 0) }
    val itemCount = selectedProducts.sumOf { quantities[it.id] ?: 0 }
    val cartIsValid = isValidSubscribedCart(quantities, allowedProductIds)

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFFF5F8FC))
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(Navy)
                .padding(18.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            TextButton(onClick = onBack) {
                Text("‹ Back", color = Color.White, fontSize = 17.sp)
            }
            TextButton(onClick = onHome) {
                Text("⌂ Home", color = Color.White, fontSize = 16.sp)
            }
            Spacer(Modifier.width(12.dp))
            Column {
                Text("Shopping Cart", color = Color.White, fontSize = 20.sp,
                    fontWeight = FontWeight.Bold)
                Text("Customer: $customerName", color = Color(0xFFDCE6F2),
                    fontSize = 12.sp)
            }
        }

        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(14.dp)
        ) {
            Text("YOUR SELECTED ITEMS", color = Navy, fontSize = 19.sp,
                fontWeight = FontWeight.ExtraBold)
            Text("$itemCount packs", color = Color.DarkGray,
                modifier = Modifier.padding(top = 5.dp, bottom = 14.dp))

            if (selectedProducts.isEmpty()) {
                Text("Your cart is empty.", color = Color.Gray)
            }

            selectedProducts.forEach { product ->
                val quantity = quantities[product.id] ?: 0
                val lineTotal = product.price * quantity

                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 10.dp),
                    shape = RoundedCornerShape(14.dp),
                    colors = CardDefaults.cardColors(containerColor = Color.White)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(42.dp)
                                .background(product.color, RoundedCornerShape(10.dp))
                        )
                        Column(
                            modifier = Modifier.weight(1f).padding(horizontal = 12.dp)
                        ) {
                            Text(product.name, color = Navy, fontWeight = FontWeight.Bold)
                            Text(product.pack, color = Color.Gray, fontSize = 13.sp)
                            Text("₹${product.price} × $quantity",
                                color = Color.DarkGray, fontSize = 13.sp)
                        }
                        Text("₹$lineTotal", color = Green,
                            fontWeight = FontWeight.Bold, fontSize = 17.sp)
                    }
                }
            }
        }

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(Color.White)
                .padding(16.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text("Grand Total", color = Navy, fontSize = 18.sp,
                    fontWeight = FontWeight.Bold)
                Text("₹$total", color = Green, fontSize = 23.sp,
                    fontWeight = FontWeight.ExtraBold)
            }

            Spacer(Modifier.height(12.dp))

            OutlinedButton(
                onClick = onShopMore,
                modifier = Modifier.fillMaxWidth().height(50.dp),
                enabled = true
            ) {
                Text("Shop More")
            }

            Spacer(Modifier.height(8.dp))

            Button(
                onClick = onFinalise,
                enabled = itemCount > 0 && cartIsValid,
                modifier = Modifier.fillMaxWidth().height(54.dp),
                colors = ButtonDefaults.buttonColors(containerColor = Green),
                shape = RoundedCornerShape(30.dp)
            ) {
                Text("Finalise", fontSize = 18.sp, fontWeight = FontWeight.Bold)
            }

            Text(
                "Demo cart only. No payment or order has been completed.",
                modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
                color = Color.Gray, fontSize = 11.sp, textAlign = TextAlign.Center
            )
        }
    }
}

@Composable
fun CheckoutPreviewScreen(
    onBack: () -> Unit,
    onHome: () -> Unit,
    quantities: Map<String, Int>,
    allowedProductIds: Set<String>,
    customerName: String,
    onPlaceOrder: () -> Unit,
    isPlacingOrder: Boolean
) {
    val context = LocalContext.current
    val cartIsValid = isValidSubscribedCart(quantities, allowedProductIds)
    val total = products
        .filter { it.id in allowedProductIds }
        .sumOf { it.price * (quantities[it.id] ?: 0) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFFF5F8FC))
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().background(Navy).padding(18.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            TextButton(onClick = onBack) {
                Text("‹ Back", color = Color.White, fontSize = 17.sp)
            }
            TextButton(onClick = onHome) {
                Text("⌂ Home", color = Color.White, fontSize = 16.sp)
            }
            Column {
                Text(
                    "Checkout",
                    color = Color.White,
                    fontSize = 20.sp,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    "Customer: $customerName",
                    color = Color(0xFFDCE6F2),
                    fontSize = 12.sp
                )
            }
        }

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(20.dp)
        ) {
            Text(
                "Payment options",
                color = Navy,
                fontSize = 20.sp,
                fontWeight = FontWeight.Bold
            )

            Text(
                "Total amount",
                modifier = Modifier.padding(top = 24.dp),
                color = Color.DarkGray
            )
            Text(
                "₹$total",
                modifier = Modifier.padding(top = 6.dp),
                color = Green,
                fontSize = 30.sp,
                fontWeight = FontWeight.Bold
            )

            if (!cartIsValid) {
                Text(
                    "Your cart contains invalid or unsubscribed products. Return to cart and review your selection.",
                    modifier = Modifier.padding(top = 12.dp),
                    color = Color.Red,
                    fontSize = 13.sp
                )
            }

            Button(
                onClick = onPlaceOrder,
                enabled = total > 0 && cartIsValid && !isPlacingOrder,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 24.dp)
            ) {
                Text(
                    if (isPlacingOrder) "Placing Order..." else "Place Order",
                    fontSize = 18.sp
                )
            }

            Button(
                onClick = {
                    val paymentUri = Uri.Builder()
                        .scheme("upi")
                        .authority("pay")
                        .appendQueryParameter("pa", "nutsandnoble2025@indianbk")
                        .appendQueryParameter("pn", "RK NANDINI")
                        .appendQueryParameter("am", total.toString())
                        .appendQueryParameter("cu", "INR")
                        .appendQueryParameter("tn", "RK NANDINI milk order")
                        .build()

                    val paymentIntent = Intent(Intent.ACTION_VIEW, paymentUri)

                    try {
                        context.startActivity(
                            Intent.createChooser(paymentIntent, "Pay with UPI")
                        )
                    } catch (e: ActivityNotFoundException) {
                        Toast.makeText(
                            context,
                            "No UPI payment app found on this phone.",
                            Toast.LENGTH_LONG
                        ).show()
                    }
                },
                enabled = total > 0 && cartIsValid,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 28.dp)
            ) {
                Text("Pay Now", fontSize = 18.sp)
            }

            Text(
                "Your UPI app will open with the recipient and amount filled in. Review the details and authorise payment in your UPI app.",
                modifier = Modifier.padding(top = 14.dp),
                color = Color.DarkGray,
                fontSize = 13.sp
            )

            Text(
                "Payment is not confirmed in RK NANDINI yet. Do not treat the order as paid until the bank confirms the credit.",
                modifier = Modifier.padding(top = 14.dp),
                color = Color.Gray,
                fontSize = 12.sp
            )
        }
    }
}
@Composable
fun ProductTile(name: String, accent: Color) {
    Column(
        modifier = Modifier
            .width(105.dp)
            .background(Color(0xFFF5F8FC), RoundedCornerShape(15.dp))
            .padding(vertical = 17.dp, horizontal = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(
            modifier = Modifier
                .size(48.dp)
                .background(accent, RoundedCornerShape(12.dp))
        )
        Spacer(modifier = Modifier.height(10.dp))
        Text(name, color = Navy, fontWeight = FontWeight.Bold)
    }
}

@Composable
fun FeatureTile(
    icon: String,
    label: String,
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null
) {
    Column(
        modifier = modifier
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
            .height(105.dp)
            .background(PaleBlue, RoundedCornerShape(16.dp))
            .padding(10.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Text(icon, fontSize = 27.sp, color = Navy)
        Text(
            label,
            fontSize = 13.sp,
            color = Navy,
            fontWeight = FontWeight.Bold,
            textAlign = TextAlign.Center
        )
    }
}

@Composable
fun BottomItem(icon: String, label: String) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(icon, color = Color.White, fontSize = 24.sp)
        Text(label, color = Color.White, fontSize = 12.sp)
    }
}


@Composable
private fun CustomerRechargeSection(
    database: CustomerDatabase,
    customerId: Long
) {
    val scope = rememberCoroutineScope()
    val quantities = remember { mutableStateMapOf<String, Int>() }

    var requests by remember {
        mutableStateOf<List<com.rknandini.app.orders.RechargeRequest>>(emptyList())
    }
    var busy by remember { mutableStateOf(false) }
    var message by remember { mutableStateOf("") }

    LaunchedEffect(database, customerId) {
        if (customerId > 0L) {
            requests = withContext(Dispatchers.IO) {
                database.getCustomerRechargeRequests(customerId)
            }
        }
    }

    val selectedProducts = products.filter {
        (quantities[it.id] ?: 0) > 0
    }

    val total = selectedProducts.sumOf {
        it.price.toLong() * (quantities[it.id] ?: 0)
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(16.dp)
            .background(Color.White, RoundedCornerShape(16.dp))
            .padding(16.dp)
    ) {
        Text(
            "WALLET RECHARGE",
            color = Navy,
            fontSize = 17.sp,
            fontWeight = FontWeight.Bold
        )

        Text(
            "Select products and packet quantities",
            color = Color(0xFF64748B),
            fontSize = 12.sp
        )

        Spacer(Modifier.height(12.dp))

        products.forEach { product ->
            val quantity = quantities[product.id] ?: 0

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 7.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(Modifier.weight(1f)) {
                    Text(
                        product.name,
                        color = Navy,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        "${product.pack} • ₹${product.price}/packet",
                        color = Color(0xFF64748B),
                        fontSize = 12.sp
                    )
                }

                OutlinedButton(
                    onClick = {
                        if (quantity > 0) {
                            quantities[product.id] = quantity - 1
                        }
                    },
                    enabled = quantity > 0
                ) {
                    Text("−")
                }

                Text(
                    quantity.toString(),
                    modifier = Modifier.padding(horizontal = 10.dp),
                    color = Navy,
                    fontWeight = FontWeight.Bold
                )

                OutlinedButton(
                    onClick = {
                        quantities[product.id] = quantity + 1
                    }
                ) {
                    Text("+")
                }
            }
            HorizontalDivider(color = Color(0xFFE2E8F0))
        }

        Spacer(Modifier.height(12.dp))

        Text(
            "TOTAL AMOUNT: ₹$total",
            color = Navy,
            fontSize = 20.sp,
            fontWeight = FontWeight.Bold
        )

        Button(
            onClick = {
                if (customerId <= 0L || selectedProducts.isEmpty() || busy) {
                    return@Button
                }

                busy = true
                message = ""

                scope.launch {
                    try {
                        val requestItems = selectedProducts.map { product ->
                            RechargeRequestItem(
                                productId = product.id,
                                productName = product.name,
                                packSize = product.pack,
                                unitPrice = product.price.toLong(),
                                requestedTokens =
                                    (quantities[product.id] ?: 0).toLong()
                            )
                        }

                        val timestamp = SimpleDateFormat(
                            "yyyy-MM-dd'T'HH:mm:ss.SSSZ",
                            Locale.getDefault()
                        ).format(Date())

                        withContext(Dispatchers.IO) {
                            database.submitRechargeRequest(
                                customerId = customerId,
                                items = requestItems,
                                idempotencyKey = UUID.randomUUID().toString(),
                                createdAt = timestamp
                            )
                        }

                        requests = withContext(Dispatchers.IO) {
                            database.getCustomerRechargeRequests(customerId)
                        }

                        quantities.clear()
                        message = "Recharge request submitted successfully."
                    } catch (e: Exception) {
                        message = e.message ?: "Unable to submit recharge request."
                    } finally {
                        busy = false
                    }
                }
            },
            enabled = !busy && customerId > 0L &&
                selectedProducts.isNotEmpty(),
            modifier = Modifier.fillMaxWidth()
        ) {
            Text(if (busy) "Submitting..." else "SUBMIT RECHARGE REQUEST")
        }

        if (message.isNotBlank()) {
            Text(
                message,
                color = if (message.contains("successfully")) {
                    Color(0xFF168A4A)
                } else {
                    Color(0xFFCC3333)
                },
                fontSize = 13.sp
            )
        }

        Spacer(Modifier.height(18.dp))

        Text(
            "MY RECHARGE REQUESTS",
            color = Navy,
            fontWeight = FontWeight.Bold
        )

        if (requests.isEmpty()) {
            Text(
                "No recharge requests yet.",
                color = Color(0xFF64748B),
                modifier = Modifier.padding(vertical = 10.dp)
            )
        } else {
            requests.forEach { request ->
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 6.dp)
                        .background(
                            Color(0xFFF5F8FC),
                            RoundedCornerShape(10.dp)
                        )
                        .padding(12.dp)
                ) {
                    Text(
                        "Request #${request.requestId}",
                        color = Navy,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        "Status: ${request.status}",
                        color = Color(0xFF168A4A),
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        "Payment: ${request.paymentStatus}",
                        color = Color(0xFF64748B),
                        fontSize = 12.sp
                    )

                    request.items.forEach { item ->
                        Text(
                            "${item.productName} ${item.packSize} • " +
                                "${item.requestedTokens} packets",
                            color = Color(0xFF334155),
                            fontSize = 12.sp
                        )
                    }
                }
            }
        }
    }
}
