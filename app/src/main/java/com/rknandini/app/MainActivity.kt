







package com.rknandini.app

import com.rknandini.app.customers.CustomerMasterScreen
import com.rknandini.app.customers.Customer
import com.rknandini.app.customers.CustomerDatabase
import com.rknandini.app.orders.Order
import com.rknandini.app.orders.OrderItem
import com.rknandini.app.orders.OrderStatus
import com.rknandini.app.orders.PaymentStatus
import com.rknandini.app.orders.WalletBalance
import com.rknandini.app.orders.ProductWalletBalance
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
        enabled = showOrders || showCart || showCheckout || showAdminRecharge ||
            showCustomers || showCustomerSelection || showOrderHistory || showWallet
    ) {
        when {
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
        showAdminRecharge -> com.rknandini.app.orders.AdminRechargeScreen(
            database = database,
            onBack = { showAdminRecharge = false },
            onHome = goHome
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
            onAdminRechargeClick = { showAdminRecharge = true }
        )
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
    onAdminRechargeClick: () -> Unit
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
                FeatureTile("✦", "NANI AI Assistant", Modifier.weight(1f))
                FeatureTile("⚙", "Settings", Modifier.weight(1f))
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

        Text(
            // Customer recharge workflow
        CustomerRechargeSection(
            database = database,
            customerId = customerId
        )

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
