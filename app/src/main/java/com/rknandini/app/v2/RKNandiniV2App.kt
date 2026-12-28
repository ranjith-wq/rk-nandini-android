package com.rknandini.app.v2

import android.os.Handler
import android.os.Looper
import androidx.compose.foundation.background
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.ui.graphics.Brush
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.LocalShipping
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Phone
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

private val LoginBlue = Color(0xFF1877F2)
private val FireOrange = Color(0xFFFF6A00)
private val FireGold = Color(0xFFFFD54F)

private enum class LoginPage(
    val title: String
) {
    ADMIN("ADMIN LOGIN"),
    SUBSCRIBER("SUBSCRIBER LOGIN"),
    DELIVERY("DELIVERY EXECUTIVE LOGIN")
}

@Composable
fun RKNandiniV2App() {
    var selectedPage by remember {
        mutableStateOf<LoginPage?>(null)
    }
    var activeDashboard by remember {
        mutableStateOf<LoginPage?>(null)
    }
    var authenticatedSession by remember {
        mutableStateOf<AuthApi.LoginResult?>(null)
    }

    val currentPage = selectedPage
    val dashboardPage = activeDashboard
    val session = authenticatedSession

    if (dashboardPage != null && session != null) {
        when (dashboardPage) {
            LoginPage.ADMIN -> AdminDashboardScreen(
                displayName = session.displayName,
                onLogout = {
                    AuthApi.clearSession()
                    authenticatedSession = null
                    activeDashboard = null
                    selectedPage = null
                }
            )
            LoginPage.SUBSCRIBER -> SubscriberDashboardScreen(
                displayName = session.displayName,
                onLogout = {
                    AuthApi.clearSession()
                    authenticatedSession = null
                    activeDashboard = null
                    selectedPage = null
                }
            )
            LoginPage.DELIVERY -> DeliveryExecutiveDashboardScreen(
                displayName = session.displayName,
                onLogout = {
                    AuthApi.clearSession()
                    authenticatedSession = null
                    activeDashboard = null
                    selectedPage = null
                }
            )
        }
    } else if (currentPage == null) {
        HomeScreen(
            onAdminClick = { selectedPage = LoginPage.ADMIN },
            onSubscriberClick = { selectedPage = LoginPage.SUBSCRIBER },
            onDeliveryClick = { selectedPage = LoginPage.DELIVERY }
        )
    } else {
        RoleLoginScreen(
            page = currentPage,
            onBackToHome = { selectedPage = null },
            onLoginSuccess = {
                authenticatedSession = it
                activeDashboard = currentPage
                selectedPage = null
            }
        )
    }
}

@Composable
private fun AdminDashboardScreen(
    displayName: String,
    onLogout: () -> Unit
) {
    var selectedModule by remember { mutableStateOf<String?>(null) }

    when (selectedModule) {
        "Subscribers List" -> CustomerManagementScreen(
            onBack = { selectedModule = null }
        )
        "Wallet Requests" -> RechargeRequestsScreen(
            onBack = { selectedModule = null }
        )
        "Today's Orders" -> TodayOrdersScreen(
            onBack = { selectedModule = null }
        )
        "Delivery Assignment" -> AdminModulePreviewScreen(
            title = "DELIVERY ASSIGNMENT",
            description = "Assign today's subscriber deliveries to Delivery Executives.",
            onBack = { selectedModule = null }
        )
        "Delivery Routes" -> AdminModulePreviewScreen(
            title = "DELIVERY ROUTES",
            description = "Create, edit, reorder and assign flexible daily delivery routes.",
            onBack = { selectedModule = null }
        )
        else -> DashboardShell(
            title = "ADMIN DASHBOARD",
            displayName = displayName,
            modules = listOf(
                "Subscribers List",
                "Today's Orders",
                "Wallet Requests",
                "Delivery Assignment",
                "Delivery Routes"
            ),
            onLogout = onLogout,
            onModuleClick = { selectedModule = it }
        )
    }
}

@Composable
private fun AdminModulePreviewScreen(
    title: String,
    description: String,
    onBack: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    listOf(
                        Color(0xFF0754C8),
                        Color(0xFFEAF3FF),
                        Color(0xFFD8E9FF)
                    )
                )
            )
            .verticalScroll(rememberScrollState())
            .padding(20.dp)
    ) {
        Button(
            onClick = onBack,
            colors = ButtonDefaults.buttonColors(
                containerColor = Color.White
            )
        ) {
            Text("‹  BACK", color = Color(0xFF0754C8))
        }

        Text(
            "RK NANDINI 2.0",
            color = Color.White,
            fontSize = 15.sp,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.padding(top = 20.dp)
        )

        Text(
            title,
            color = Color.White,
            fontSize = 23.sp,
            fontWeight = FontWeight.ExtraBold,
            modifier = Modifier.padding(top = 18.dp)
        )

        Text(
            "●  TEST MODE  •  UI PREVIEW ONLY",
            color = Color.White,
            fontSize = 12.sp,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.padding(top = 10.dp, bottom = 20.dp)
        )

        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(20.dp),
            colors = CardDefaults.cardColors(
                containerColor = Color.White
            ),
            elevation = CardDefaults.cardElevation(defaultElevation = 6.dp)
        ) {
            Column(modifier = Modifier.padding(20.dp)) {
                Text(
                    title.replace("'", ""),
                    color = Color(0xFF071B49),
                    fontSize = 19.sp,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    description,
                    color = Color(0xFF526B91),
                    fontSize = 14.sp,
                    modifier = Modifier.padding(top = 12.dp)
                )
                Text(
                    "Backend integration pending. No live operation has been performed.",
                    color = Color(0xFFB45309),
                    fontSize = 12.sp,
                    modifier = Modifier.padding(top = 18.dp)
                )
            }
        }
    }
}

@Composable
private fun SubscriberDashboardScreen(
    displayName: String,
    onLogout: () -> Unit
) {
    var selectedModule by remember { mutableStateOf<String?>(null) }

    if (selectedModule == "Wallet & Recharge") {
        SubscriberWalletScreen(
            onBack = { selectedModule = null }
        )
    } else {
        DashboardShell(
            title = "SUBSCRIBER DASHBOARD",
            displayName = displayName,
            modules = listOf(
                "My Subscription",
                "Wallet & Recharge",
                "Daily Consumption",
                "Order History"
            ),
            onLogout = onLogout,
            onModuleClick = { selectedModule = it }
        )
    }
}

@Composable
private fun DeliveryExecutiveDashboardScreen(
    displayName: String,
    onLogout: () -> Unit
) {
    DashboardShell(
        title = "DELIVERY EXECUTIVE DASHBOARD",
        displayName = displayName,
        modules = listOf(
            "Assigned Deliveries",
            "Customer Details",
            "Delivery Status",
            "Delivery History"
        ),
        onLogout = onLogout
    )
}

@Composable
private fun DashboardShell(
    title: String,
    displayName: String,
    modules: List<String>,
    onLogout: () -> Unit,
    onModuleClick: (String) -> Unit = {}
) {
    val moduleIcons = if (title == "ADMIN DASHBOARD") {
        listOf("👥", "🥛", "💳", "🧑‍🔧", "🗺️")
    } else {
        listOf("👥", "💳", "🚚", "📊")
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    listOf(
                        Color(0xFF0754C8),
                        Color(0xFFEAF3FF),
                        Color(0xFFD8E9FF)
                    )
                )
            )
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 18.dp)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 28.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(48.dp)
                        .background(Color.White, RoundedCornerShape(12.dp)),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        "RN",
                        color = Color(0xFF0754C8),
                        fontSize = 22.sp,
                        fontWeight = FontWeight.ExtraBold
                    )
                }

                Text(
                    "R K   N A N D I N I   2.0",
                    color = Color.White,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(start = 14.dp)
                )
            }

            Text(
                text = title,
                color = Color.White,
                fontSize = 27.sp,
                fontWeight = FontWeight.ExtraBold
            )

            Text(
                text = "●  TEST MODE  •  UI PREVIEW ONLY   ◉",
                color = Color.White,
                fontSize = 13.sp,
                fontWeight = FontWeight.Bold,
                modifier = Modifier
                    .padding(top = 14.dp, bottom = 26.dp)
                    .background(
                        Color(0xFF1685F5),
                        RoundedCornerShape(30.dp)
                    )
                    .padding(horizontal = 14.dp, vertical = 9.dp)
            )

            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 22.dp)
                    .shadow(10.dp, RoundedCornerShape(22.dp)),
                shape = RoundedCornerShape(22.dp),
                colors = CardDefaults.cardColors(
                    containerColor = Color.White
                )
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(22.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            "Welcome,",
                            color = Color(0xFF64748B),
                            fontSize = 16.sp
                        )
                        Text(
                            text = "$displayName 👋",
                            color = Color(0xFF071B49),
                            fontSize = 23.sp,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(top = 6.dp)
                        )
                        Text(
                            "Here's what's happening today.",
                            color = Color(0xFF64748B),
                            fontSize = 13.sp,
                            modifier = Modifier.padding(top = 8.dp)
                        )
                    }
                    Text("👨‍💼", fontSize = 43.sp)
                }
            }

            modules.forEachIndexed { index, module ->
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 8.dp)
                        .shadow(7.dp, RoundedCornerShape(19.dp))
                        .clickable { onModuleClick(module) },
                    shape = RoundedCornerShape(19.dp),
                    colors = CardDefaults.cardColors(
                        containerColor = Color(0xFF0862D5)
                    )
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 19.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(54.dp)
                                .background(
                                    Color(0xFF1679F5),
                                    RoundedCornerShape(15.dp)
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                moduleIcons.getOrElse(index) { "📌" },
                                fontSize = 27.sp
                            )
                        }

                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .padding(horizontal = 14.dp)
                        ) {
                            Text(
                                module,
                                color = Color.White,
                                fontSize = 17.sp,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                if (title == "ADMIN DASHBOARD") {
                                    when (module) {
                                        "Subscribers List" -> "View approved subscribers and applications"
                                        "Today's Orders" -> "Review daily milk quantities and totals"
                                        "Wallet Requests" -> "Review subscriber recharge requests"
                                        "Delivery Assignment" -> "Assign daily deliveries to executives"
                                        else -> "Create and manage flexible delivery routes"
                                    }
                                } else {
                                    when (index) {
                                        0 -> "View and manage records"
                                        1 -> "Review and process details"
                                        2 -> "Track and manage activities"
                                        else -> "Insights and performance reports"
                                    }
                                },
                                color = Color(0xFFDCEBFF),
                                fontSize = 13.sp,
                                modifier = Modifier.padding(top = 5.dp)
                            )
                        }

                        Text(
                            "›",
                            color = Color.White,
                            fontSize = 32.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }

            Button(
                onClick = onLogout,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 18.dp, bottom = 18.dp)
                    .height(58.dp)
                    .shadow(7.dp, RoundedCornerShape(30.dp)),
                shape = RoundedCornerShape(30.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = Color(0xFF0754C8)
                )
            ) {
                Text(
                    "⇥  LOGOUT",
                    color = Color.White,
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold
                )
            }

            Text(
                text = "RK NANDINI 2.0  •  ${title.removeSuffix(" DASHBOARD").replace(" ", " ").lowercase().replaceFirstChar { it.uppercase() }} Panel",
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 24.dp),
                color = Color(0xFF526B91),
                textAlign = TextAlign.Center,
                fontSize = 13.sp
            )
        }
    }
}


@Composable
private fun CustomerManagementScreen(
    onBack: () -> Unit
) {
    var searchQuery by remember { mutableStateOf("") }
    var submittedSearch by remember { mutableStateOf("") }
    var selectedFilter by remember { mutableStateOf("All") }
    var customers by remember { mutableStateOf<List<CustomerApi.Customer>>(emptyList()) }
    var isLoading by remember { mutableStateOf(true) }
    var errorMessage by remember { mutableStateOf<String?>(null) }

    val filters = listOf("All", "Apartment", "Individual")
    val latestRequestId = remember { java.util.concurrent.atomic.AtomicInteger(0) }

    val loadCustomers: (String, String) -> Unit = { filter, query ->
        val requestId = latestRequestId.incrementAndGet()
        isLoading = true
        errorMessage = null

        Thread {
            try {
                val type = when (filter) {
                    "Apartment" -> "APARTMENT"
                    "Individual" -> "INDIVIDUAL"
                    else -> null
                }
                val result = CustomerApi.getCustomers(type, query)

                Handler(Looper.getMainLooper()).post {
                    if (latestRequestId.get() != requestId) return@post
                    customers = result
                    isLoading = false
                    errorMessage = null
                }
            } catch (error: Exception) {
                Handler(Looper.getMainLooper()).post {
                    if (latestRequestId.get() != requestId) return@post
                    isLoading = false
                    errorMessage = error.message ?: "Unable to load customer records."
                }
            }
        }.start()
    }

    androidx.compose.runtime.LaunchedEffect(Unit) {
        loadCustomers(selectedFilter, submittedSearch)
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    listOf(
                        Color(0xFF0754C8),
                        Color(0xFFEAF3FF),
                        Color(0xFFD8E9FF)
                    )
                )
            )
            .verticalScroll(rememberScrollState())
            .padding(20.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 20.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Button(
                onClick = onBack,
                colors = ButtonDefaults.buttonColors(
                    containerColor = Color.White
                )
            ) {
                Text("‹  BACK", color = Color(0xFF0754C8))
            }
            Text(
                "RK NANDINI 2.0",
                color = Color.White,
                fontSize = 15.sp,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.padding(start = 12.dp)
            )
        }

        Text(
            "SUBSCRIBERS LIST",
            color = Color.White,
            fontSize = 23.sp,
            fontWeight = FontWeight.ExtraBold
        )
        Text(
            "●  TEST MODE  •  LIVE BACKEND DATA",
            color = Color.White,
            fontSize = 12.sp,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.padding(top = 10.dp, bottom = 20.dp)
        )

        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(20.dp),
            colors = CardDefaults.cardColors(containerColor = Color.White),
            elevation = CardDefaults.cardElevation(defaultElevation = 6.dp)
        ) {
            Column(modifier = Modifier.padding(18.dp)) {
                Text(
                    "Subscribers Overview",
                    color = Color(0xFF071B49),
                    fontSize = 19.sp,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    if (isLoading) "Loading customer records..."
                    else "${customers.size} customer records loaded",
                    color = Color(0xFF64748B),
                    fontSize = 13.sp,
                    modifier = Modifier.padding(top = 6.dp)
                )
            }
        }

        OutlinedTextField(
            value = searchQuery,
            onValueChange = { searchQuery = it },
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 18.dp),
            singleLine = true,
            label = { Text("Search name or mobile number") }
        )

        Button(
            onClick = {
                submittedSearch = searchQuery.trim()
                loadCustomers(selectedFilter, submittedSearch)
            },
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 8.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = Color(0xFF0754C8)
            )
        ) {
            Text("SEARCH CUSTOMERS", color = Color.White)
        }

        Text(
            "CUSTOMER TYPE",
            color = Color(0xFF164477),
            fontSize = 13.sp,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.padding(top = 20.dp, bottom = 8.dp)
        )

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            filters.forEach { filter ->
                Button(
                    onClick = {
                        selectedFilter = filter
                        loadCustomers(filter, submittedSearch)
                    },
                    modifier = Modifier.weight(1f),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (selectedFilter == filter) {
                            Color(0xFF0754C8)
                        } else {
                            Color.White
                        }
                    ),
                    contentPadding = androidx.compose.foundation.layout.PaddingValues(
                        horizontal = 4.dp,
                        vertical = 8.dp
                    )
                ) {
                    Text(
                        filter,
                        color = if (selectedFilter == filter) {
                            Color.White
                        } else {
                            Color(0xFF0754C8)
                        },
                        fontSize = 11.sp
                    )
                }
            }
        }

        if (isLoading) {
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 20.dp),
                colors = CardDefaults.cardColors(containerColor = Color.White)
            ) {
                Text(
                    "Loading customers...",
                    color = Color(0xFF0754C8),
                    modifier = Modifier.padding(24.dp)
                )
            }
        } else if (errorMessage != null) {
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 20.dp),
                colors = CardDefaults.cardColors(containerColor = Color.White)
            ) {
                Column(modifier = Modifier.padding(20.dp)) {
                    Text(
                        "Customer Data Unavailable",
                        color = Color(0xFFB42318),
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        errorMessage ?: "Unable to load customers.",
                        color = Color(0xFF64748B),
                        modifier = Modifier.padding(top = 8.dp)
                    )
                    Button(
                        onClick = {
                            loadCustomers(selectedFilter, submittedSearch)
                        },
                        modifier = Modifier.padding(top = 12.dp)
                    ) {
                        Text("RETRY")
                    }
                }
            }
        } else if (customers.isEmpty()) {
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 20.dp),
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(containerColor = Color.White)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text("👥", fontSize = 42.sp)
                    Text(
                        "No Customers Found",
                        color = Color(0xFF071B49),
                        fontSize = 17.sp,
                        fontWeight = FontWeight.Bold,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.padding(top = 12.dp)
                    )
                    Text(
                        "No records match the selected filter or search.",
                        color = Color(0xFF64748B),
                        fontSize = 13.sp,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.padding(top = 8.dp)
                    )
                }
            }
        } else {
            customers.forEach { customer ->
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 12.dp),
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = Color.White),
                    elevation = CardDefaults.cardElevation(defaultElevation = 3.dp)
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Text(
                            customer.customerName,
                            color = Color(0xFF071B49),
                            fontSize = 17.sp,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            customer.mobileNumber,
                            color = Color(0xFF475569),
                            modifier = Modifier.padding(top = 4.dp)
                        )
                        Text(
                            customer.customerType,
                            color = Color(0xFF0754C8),
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.padding(top = 6.dp)
                        )
                        if (!customer.apartmentName.isNullOrBlank()) {
                            Text(
                                customer.apartmentName,
                                color = Color(0xFF64748B)
                            )
                        }
                        if (!customer.flatNumber.isNullOrBlank()) {
                            Text(
                                "Flat: ${customer.flatNumber}",
                                color = Color(0xFF64748B)
                            )
                        }
                        Text(
                            if (customer.isActive) "ACTIVE" else "INACTIVE",
                            color = if (customer.isActive) {
                                Color(0xFF16803C)
                            } else {
                                Color(0xFFB42318)
                            },
                            fontWeight = FontWeight.Bold,
                            fontSize = 12.sp,
                            modifier = Modifier.padding(top = 8.dp)
                        )
                    }
                }
            }
        }

        Text(
            "RK NANDINI 2.0  •  ADMIN PANEL",
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 24.dp, bottom = 18.dp),
            color = Color(0xFF526B91),
            textAlign = TextAlign.Center,
            fontSize = 12.sp
        )
    }
}

@Composable
private fun HomeScreen(
    onAdminClick: () -> Unit,
    onSubscriberClick: () -> Unit,
    onDeliveryClick: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            text = "RK NANDINI 2.0",
            style = MaterialTheme.typography.headlineMedium
        )

        Text(
            text = "MILK BUSINESS MANAGEMENT",
            style = MaterialTheme.typography.bodyMedium
        )

        Spacer(modifier = Modifier.weight(1f))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            LoginBlock(
                modifier = Modifier.weight(1f),
                icon = Icons.Filled.AdminPanelSettings,
                description = "Admin",
                label = "ADMIN LOGIN",
                onClick = onAdminClick
            )

            LoginBlock(
                modifier = Modifier.weight(1f),
                icon = Icons.Filled.Person,
                description = "Subscriber",
                label = "LOGIN\nSUBSCRIBER",
                onClick = onSubscriberClick
            )

            LoginBlock(
                modifier = Modifier.weight(1f),
                icon = Icons.Filled.LocalShipping,
                description = "Delivery Executive",
                label = "DELIVERY EXECUTIVE LOGIN",
                onClick = onDeliveryClick
            )
        }

        Spacer(modifier = Modifier.height(12.dp))

        Text(
            text = "SHARED BUSINESS ENGINE",
            style = MaterialTheme.typography.titleMedium,
            textAlign = TextAlign.Center
        )

        Text(
            text = "Accounts • Roles • Payments • Delivery",
            style = MaterialTheme.typography.bodySmall,
            textAlign = TextAlign.Center
        )
    }
}

@Composable
private fun RoleLoginScreen(
    page: LoginPage,
    onBackToHome: () -> Unit,
    onLoginSuccess: (AuthApi.LoginResult) -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFFF3F7FD))
            .padding(16.dp)
    ) {
        BackToHomeButton(
            onClick = onBackToHome
        )

        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            contentAlignment = Alignment.Center
        ) {
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    text = page.title,
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold,
                    color = Color(0xFF17365D),
                    textAlign = TextAlign.Center
                )

                Text(
                    text = "Secure role-based access",
                    style = MaterialTheme.typography.bodyMedium,
                    color = Color(0xFF667085)
                )

                Spacer(modifier = Modifier.height(8.dp))

                RoleLoginForm(

                    onLoginSuccess = onLoginSuccess,
                    expectedRole = when (page) {

                        LoginPage.ADMIN -> "ADMIN"

                        LoginPage.SUBSCRIBER -> "SUBSCRIBER"

                        LoginPage.DELIVERY -> "DELIVERY_EXECUTIVE"

                    }

                )
            }
        }
    }
}

@Composable
private fun RoleLoginForm(
    expectedRole: String,
    onLoginSuccess: (AuthApi.LoginResult) -> Unit
) {
    var mobileNumber by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var passwordVisible by remember { mutableStateOf(false) }
    val focusManager = LocalFocusManager.current
    var passwordTouched by remember { mutableStateOf(false) }
    var loginLoading by remember { mutableStateOf(false) }
    var loginMessage by remember { mutableStateOf<String?>(null) }
    var loginError by remember { mutableStateOf(false) }
    val mobileInvalid = mobileNumber.isNotEmpty() && mobileNumber.length != 10
    val passwordInvalid = passwordTouched && password.isBlank()

    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(24.dp),
        colors = CardDefaults.cardColors(
            containerColor = Color.White
        ),
        elevation = CardDefaults.cardElevation(
            defaultElevation = 8.dp
        )
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(24.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            OutlinedTextField(
                value = mobileNumber,
                onValueChange = {
                    mobileNumber = it.filter { char -> char.isDigit() }.take(10)
                },
                modifier = Modifier.fillMaxWidth(),
                label = { Text("Mobile Number") },
                isError = mobileInvalid,
                supportingText = {
                    if (mobileInvalid) Text("Enter a valid 10-digit mobile number")
                },
                leadingIcon = {
                    Icon(Icons.Filled.Phone, contentDescription = "Mobile number")
                },
                keyboardOptions = KeyboardOptions(
                    keyboardType = KeyboardType.Phone,
                    imeAction = ImeAction.Next
                ),
                keyboardActions = KeyboardActions(
                    onNext = { focusManager.moveFocus(FocusDirection.Down) }
                ),
                shape = RoundedCornerShape(14.dp),
                singleLine = true
            )

            OutlinedTextField(
                value = password,
                onValueChange = {
                    password = it
                    passwordTouched = true
                },
                modifier = Modifier.fillMaxWidth(),
                label = { Text("Password") },
                keyboardOptions = KeyboardOptions(
                    keyboardType = KeyboardType.Password,
                    imeAction = ImeAction.Done
                ),
                keyboardActions = KeyboardActions(
                    onDone = { focusManager.clearFocus() }
                ),
                isError = passwordInvalid,
                supportingText = {
                    if (passwordInvalid) Text("Password is required")
                },
                leadingIcon = {
                    Icon(Icons.Filled.Lock, contentDescription = "Password")
                },
                shape = RoundedCornerShape(14.dp),
                singleLine = true,
                visualTransformation = if (passwordVisible) {
                    VisualTransformation.None
                } else {
                    PasswordVisualTransformation()
                },
                trailingIcon = {
                    IconButton(
                        onClick = { passwordVisible = !passwordVisible }
                    ) {
                        Icon(
                            imageVector = if (passwordVisible) {
                                Icons.Filled.VisibilityOff
                            } else {
                                Icons.Filled.Visibility
                            },
                            contentDescription = if (passwordVisible) {
                                "Hide password"
                            } else {
                                "Show password"
                            }
                        )
                    }
                }
            )

            Button(
                onClick = {
                    val mobileForLogin = mobileNumber
                    val passwordForLogin = password
                    loginLoading = true
                    loginMessage = null

                    Thread {
                        try {
                            val result = AuthApi.login(
                                mobileNumber = mobileForLogin,
                                password = passwordForLogin,
                                expectedRole = expectedRole
                            )
                            Handler(Looper.getMainLooper()).post {
                                loginLoading = false
                                onLoginSuccess(result)
                                loginError = false
                                loginMessage = "Welcome, ${result.displayName}. Login successful."
                            }
                        } catch (error: Exception) {
                            Handler(Looper.getMainLooper()).post {
                                loginLoading = false
                                loginError = true
                                loginMessage = error.message ?: "Unable to connect to the server."
                            }
                        }
                    }.start()
                },
                enabled = mobileNumber.length == 10 &&
                    password.isNotBlank() && !loginLoading,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp),
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = LoginBlue,
                    disabledContainerColor = LoginBlue,
                    disabledContentColor = Color.White
                )
            ) {
                Text(
                    text = if (loginLoading) "PLEASE WAIT..." else "LOGIN",
                    fontWeight = FontWeight.Bold
                )
            }

            loginMessage?.let { message ->
                Text(
                    text = message,
                    style = MaterialTheme.typography.bodySmall,
                    color = if (loginError) Color(0xFFB42318) else Color(0xFF16803C),
                    textAlign = TextAlign.Center
                )
            }
        }
    }
}

@Composable
private fun BackToHomeButton(
    onClick: () -> Unit
) {
    Box(
        modifier = Modifier
            .size(48.dp)
            .background(
                color = LoginBlue,
                shape = CircleShape
            )
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = Icons.Filled.Home,
            contentDescription = "Back to Home",
            tint = Color.White,
            modifier = Modifier.size(24.dp)
        )
    }
}

@Composable
private fun LoginBlock(
    modifier: Modifier = Modifier,
    icon: ImageVector,
    description: String,
    label: String,
    onClick: () -> Unit
) {
    Card(
        modifier = modifier
            .height(108.dp)
            .clickable(onClick = onClick),
        colors = CardDefaults.cardColors(
            containerColor = LoginBlue
        )
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(4.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .shadow(
                        elevation = 14.dp,
                        shape = CircleShape,
                        ambientColor = FireOrange,
                        spotColor = FireGold
                    )
                    .background(
                        color = Color(0xFF174B91),
                        shape = CircleShape
                    ),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = description,
                    tint = FireOrange,
                    modifier = Modifier.size(29.dp)
                )
            }

            Spacer(modifier = Modifier.height(6.dp))

            Text(
                text = label,
                color = Color.White,
                fontSize = 10.sp,
                lineHeight = 12.sp,
                fontWeight = FontWeight.SemiBold,
                textAlign = TextAlign.Center
            )
        }
    }
}


@Composable
private fun RechargeRequestsScreen(onBack: () -> Unit) {
    var requests by remember {
        mutableStateOf<List<RechargeApi.RechargeRequest>>(emptyList())
    }
    var isLoading by remember { mutableStateOf(true) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var refreshKey by remember { mutableStateOf(0) }

    androidx.compose.runtime.LaunchedEffect(refreshKey) {
        isLoading = true
        errorMessage = null

        Thread {
            val result = runCatching { RechargeApi.getPendingRequests() }
            Handler(Looper.getMainLooper()).post {
                result.onSuccess {
                    requests = it
                }.onFailure {
                    errorMessage = it.message ?: "Unable to load recharge requests."
                }
                isLoading = false
            }
        }.start()
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp)
    ) {
        Button(onClick = onBack) {
            Text("Back to Admin Dashboard")
        }

        Text(
            text = "RECHARGE REQUESTS",
            fontWeight = FontWeight.Bold,
            modifier = Modifier.padding(vertical = 16.dp)
        )

        Button(onClick = { refreshKey++ }, enabled = !isLoading) {
            Text("Refresh")
        }

        if (isLoading) {
            Text("Loading pending requests...")
        } else if (errorMessage != null) {
            Text("Error: $errorMessage")
            Button(onClick = { refreshKey++ }) {
                Text("Retry")
            }
        } else if (requests.isEmpty()) {
            Text("No pending recharge requests.")
        } else {
            Text("Pending requests: ${requests.size}")

            requests.forEach { request ->
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 10.dp)
                ) {
                    Text("Request ID: ${request.requestId}", fontWeight = FontWeight.Bold)
                    Text("Customer ID: ${request.customerId}")
                    Text("Status: ${request.status}")
                    Text("Payment Status: ${request.paymentStatus}")
                    Text("Payment Reference: ${request.paymentReference ?: "Not provided"}")
                    Text("Created: ${request.createdAt}")
                    Text("Updated: ${request.updatedAt}")
                }
                HorizontalDivider()
            }
        }
    }
}

@Composable
private fun SubscriberWalletScreen(onBack: () -> Unit) {
    var products by remember {
        mutableStateOf<List<ProductCatalogueApi.Product>>(emptyList())
    }
    var balances by remember {
        mutableStateOf<List<WalletApi.WalletBalance>>(emptyList())
    }
    var isLoading by remember { mutableStateOf(true) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var walletError by remember { mutableStateOf<String?>(null) }
    var refreshKey by remember { mutableStateOf(0) }
    var rechargeQuantities by remember {
        mutableStateOf<Map<Long, Int>>(emptyMap())
    }
    var isSubmitting by remember { mutableStateOf(false) }
    var submissionMessage by remember { mutableStateOf<String?>(null) }
    var rechargeHistory by remember { mutableStateOf<List<SubscriberRechargeApi.RechargeHistoryItem>>(emptyList()) }
    var historyError by remember { mutableStateOf<String?>(null) }

    androidx.compose.runtime.LaunchedEffect(refreshKey) {
        isLoading = true
        errorMessage = null
        walletError = null

        Thread {
            val catalogueResult = runCatching {
                ProductCatalogueApi.getProducts()
            }
            val walletResult = runCatching {
                WalletApi.getBalances()
            }

            val historyResult = runCatching {
                SubscriberRechargeApi.getRechargeHistory(limit = 20, offset = 0)
            }
            Handler(Looper.getMainLooper()).post {
                catalogueResult.onSuccess {
                    products = it
                }.onFailure {
                    errorMessage = it.message ?: "Unable to load product catalogue."
                }

                walletResult.onSuccess {
                    balances = it
                }.onFailure {
                    balances = emptyList()
                    walletError = it.message ?: "Wallet balances unavailable."
                }

                historyResult.onSuccess {
                    rechargeHistory = it.items
                    historyError = null
                }.onFailure {
                    rechargeHistory = emptyList()
                    historyError = it.message ?: "Unable to load recharge history."
                }
                isLoading = false
            }
        }.start()
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp)
    ) {
        Button(onClick = onBack) {
            Text("Back to Subscriber Dashboard")
        }

        Text(
            text = "MY WALLET & RECHARGE",
            fontWeight = FontWeight.Bold,
            modifier = Modifier.padding(vertical = 16.dp)
        )

        Button(
            onClick = { refreshKey++ },
            enabled = !isLoading && !isSubmitting
        ) {
            Text("Refresh Catalogue & Wallet")
        }

        if (isLoading) {
            Text("Loading products and wallet...")
        } else if (errorMessage != null) {
            Text("Catalogue Error: $errorMessage")
            Button(onClick = { refreshKey++ }) {
                Text("Retry")
            }
        } else {
            walletError?.let {
                Text("Wallet information unavailable: $it")
            }

            Text(
                text = "Available products: ${products.size}",
                fontWeight = FontWeight.Bold
            )

            if (products.isEmpty()) {
                Text("No active products found in catalogue.")
            }

            products.forEach { product ->
                val quantity = rechargeQuantities[product.id] ?: 1
                val walletBalance = balances.firstOrNull {
                    it.productId == product.id
                }

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 12.dp)
                ) {
                    Text(
                        text = "${product.productCode} - ${product.variant}",
                        fontWeight = FontWeight.Bold
                    )
                    Text("Product: ${product.productType}")
                    Text("Pack: ${product.packSize} ${product.packUnit}")
                    Text("Price per packet: ₹${product.pricePerPacket}")
                    Text(
                        text = walletBalance?.let {
                            "Available tokens: ${it.balanceTokens}"
                        } ?: "Wallet balance: Not yet available",
                        fontWeight = FontWeight.Bold
                    )

                    Text("Recharge quantity: $quantity token(s)")

                    androidx.compose.foundation.layout.Row(
                        verticalAlignment = androidx.compose.ui.Alignment.CenterVertically
                    ) {
                        Button(
                            onClick = {
                                rechargeQuantities = rechargeQuantities +
                                    (product.id to (quantity - 1))
                            },
                            enabled = quantity > 1 && !isSubmitting
                        ) {
                            Text("−")
                        }

                        Button(
                            onClick = {
                                rechargeQuantities = rechargeQuantities +
                                    (product.id to (quantity + 1))
                            },
                            enabled = quantity < 1000 && !isSubmitting
                        ) {
                            Text("+")
                        }
                    }

                    Button(
                        onClick = {
                            isSubmitting = true
                            submissionMessage = null

                            Thread {
                                val result = runCatching {
                                    SubscriberRechargeApi.submitRecharge(
                                        listOf(
                                            SubscriberRechargeApi.RechargeItemInput(
                                                productId = product.id,
                                                requestedTokens = quantity
                                            )
                                        )
                                    )
                                }

                                Handler(Looper.getMainLooper()).post {
                                    result.onSuccess { submission ->
                                        submissionMessage =
                                            "Recharge request #${submission.requestId} submitted. " +
                                            "Status: ${submission.status}, " +
                                            "Payment: ${submission.paymentStatus}."
                                    refreshKey++
                                    }.onFailure { error ->
                                        submissionMessage = error.message
                                            ?: "Unable to submit recharge request."
                                    }
                                    isSubmitting = false
                                }
                            }.start()
                        },
                        enabled = !isSubmitting
                    ) {
                        Text("Submit Recharge")
                    }
                }

                HorizontalDivider()
            }
        }

        if (isSubmitting) {
            Text("Submitting recharge request...")
        }

        submissionMessage?.let {
            Text(it)
        }

        HorizontalDivider()
        Text("RECHARGE HISTORY", fontWeight = FontWeight.Bold,
            modifier = Modifier.padding(vertical = 12.dp))
        historyError?.let {
            Text("History Error: $it")
            Button(onClick = { refreshKey++ }) { Text("Retry History") }
        }
        if (rechargeHistory.isEmpty() && historyError == null && !isLoading) {
            Text("No recharge requests found.")
        }
        rechargeHistory.forEach { item ->
            Column(modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp)) {
                Text("Request #${item.requestId}", fontWeight = FontWeight.Bold)
                Text("Status: ${item.status}")
                Text("Payment: ${item.paymentStatus}")
                Text("Payment reference: ${item.paymentReference ?: "Not available"}")
                Text("Payment confirmed: ${item.paymentConfirmedAt ?: "Not confirmed"}")
                Text("Approved by: ${item.approvedBy?.toString() ?: "Not available"}")
                Text("Created: ${item.createdAt}")
                Text("Updated: ${item.updatedAt}")
            }
            HorizontalDivider()
        }
    }
}


@Composable
private fun TodayOrdersScreen(onBack: () -> Unit) {
    var todayOrders by remember {
        mutableStateOf<OrdersApi.TodayOrders?>(null)
    }
    var isLoading by remember { mutableStateOf(true) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var refreshKey by remember { mutableStateOf(0) }

    androidx.compose.runtime.LaunchedEffect(refreshKey) {
        isLoading = true
        errorMessage = null

        Thread {
            val result = runCatching { OrdersApi.getTodayOrders() }
            Handler(Looper.getMainLooper()).post {
                result.onSuccess {
                    todayOrders = it
                }.onFailure {
                    errorMessage = it.message ?: "Unable to load today's orders."
                }
                isLoading = false
            }
        }.start()
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    listOf(
                        Color(0xFF0754C8),
                        Color(0xFFEAF3FF),
                        Color(0xFFD8E9FF)
                    )
                )
            )
            .verticalScroll(rememberScrollState())
            .padding(16.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 18.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Button(
                onClick = onBack,
                colors = ButtonDefaults.buttonColors(
                    containerColor = Color.White
                )
            ) {
                Text("‹  BACK", color = Color(0xFF0754C8))
            }
            Text(
                "RK NANDINI 2.0",
                color = Color.White,
                fontSize = 15.sp,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.padding(start = 12.dp)
            )
        }

        Text(
            "TODAY'S ORDERS",
            color = Color.White,
            fontSize = 23.sp,
            fontWeight = FontWeight.ExtraBold
        )
        Text(
            "●  LIVE BACKEND DATA",
            color = Color.White,
            fontSize = 12.sp,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.padding(top = 8.dp, bottom = 16.dp)
        )

        Button(
            onClick = { refreshKey++ },
            enabled = !isLoading,
            modifier = Modifier.fillMaxWidth(),
            colors = ButtonDefaults.buttonColors(
                containerColor = Color(0xFF0754C8)
            )
        ) {
            Text("REFRESH TODAY'S ORDERS", color = Color.White)
        }

        if (isLoading) {
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 16.dp),
                colors = CardDefaults.cardColors(containerColor = Color.White)
            ) {
                Text(
                    "Loading today's orders...",
                    color = Color(0xFF0754C8),
                    modifier = Modifier.padding(22.dp)
                )
            }
        } else if (errorMessage != null) {
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 16.dp),
                colors = CardDefaults.cardColors(containerColor = Color.White)
            ) {
                Column(modifier = Modifier.padding(18.dp)) {
                    Text(
                        "Orders Unavailable",
                        color = Color(0xFFB42318),
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        errorMessage ?: "Unable to load orders.",
                        color = Color(0xFF64748B),
                        modifier = Modifier.padding(top = 8.dp)
                    )
                    Button(
                        onClick = { refreshKey++ },
                        modifier = Modifier.padding(top = 10.dp)
                    ) {
                        Text("RETRY")
                    }
                }
            }
        } else {
            val data = todayOrders

            if (data != null) {
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 14.dp),
                    shape = RoundedCornerShape(18.dp),
                    colors = CardDefaults.cardColors(
                        containerColor = Color.White
                    ),
                    elevation = CardDefaults.cardElevation(defaultElevation = 5.dp)
                ) {
                    Column(modifier = Modifier.padding(18.dp)) {
                        Text(
                            "ORDERS OVERVIEW",
                            color = Color(0xFF071B49),
                            fontSize = 18.sp,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            "Date: ${data.date}",
                            color = Color(0xFF64748B),
                            modifier = Modifier.padding(top = 8.dp)
                        )
                        Text(
                            "Subscribers: ${data.subscriberCount}",
                            color = Color(0xFF0754C8),
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.padding(top = 6.dp)
                        )
                        Text(
                            "Schedules: ${data.scheduleCount}",
                            color = Color(0xFF0754C8),
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.padding(top = 4.dp)
                        )
                    }
                }

                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 14.dp),
                    shape = RoundedCornerShape(18.dp),
                    colors = CardDefaults.cardColors(
                        containerColor = Color.White
                    )
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Text(
                            "CONSOLIDATED MILK TOTALS",
                            color = Color(0xFF071B49),
                            fontSize = 17.sp,
                            fontWeight = FontWeight.Bold
                        )

                        if (data.consolidatedTotals.isEmpty()) {
                            Text(
                                "No scheduled product quantities.",
                                color = Color(0xFF64748B),
                                modifier = Modifier.padding(top = 10.dp)
                            )
                        } else {
                            data.consolidatedTotals.forEach { total ->
                                HorizontalDivider(
                                    modifier = Modifier.padding(vertical = 8.dp),
                                    color = Color(0xFFE2E8F0)
                                )
                                Text(
                                    "${total.productType} ${total.variant} • ${total.packSize}${total.packUnit}",
                                    color = Color(0xFF334155),
                                    fontWeight = FontWeight.SemiBold
                                )
                                Text(
                                    "${total.totalQuantity} packets",
                                    color = Color(0xFF0754C8),
                                    fontSize = 18.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }
                }

                Text(
                    "SUBSCRIBER ORDERS",
                    color = Color(0xFF164477),
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(top = 20.dp, bottom = 4.dp)
                )

                if (data.orders.isEmpty()) {
                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 10.dp),
                        colors = CardDefaults.cardColors(
                            containerColor = Color.White
                        )
                    ) {
                        Text(
                            "No orders scheduled for today.",
                            color = Color(0xFF64748B),
                            modifier = Modifier.padding(20.dp)
                        )
                    }
                } else {
                    data.orders.forEach { order ->
                        Card(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 12.dp),
                            shape = RoundedCornerShape(16.dp),
                            colors = CardDefaults.cardColors(
                                containerColor = Color.White
                            ),
                            elevation = CardDefaults.cardElevation(defaultElevation = 3.dp)
                        ) {
                            Column(modifier = Modifier.padding(16.dp)) {
                                Text(
                                    order.customerName,
                                    color = Color(0xFF071B49),
                                    fontSize = 17.sp,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    order.mobileNumber,
                                    color = Color(0xFF475569),
                                    modifier = Modifier.padding(top = 4.dp)
                                )
                                Text(
                                    order.customerType,
                                    color = Color(0xFF0754C8),
                                    fontWeight = FontWeight.SemiBold,
                                    modifier = Modifier.padding(top = 5.dp)
                                )

                                order.apartmentName?.let {
                                    Text(it, color = Color(0xFF64748B))
                                }
                                order.flatNumber?.let {
                                    Text("Flat: $it", color = Color(0xFF64748B))
                                }
                                order.address?.let {
                                    Text(it, color = Color(0xFF64748B))
                                }

                                HorizontalDivider(
                                    modifier = Modifier.padding(vertical = 10.dp),
                                    color = Color(0xFFE2E8F0)
                                )

                                Text(
                                    "Assignment: ${order.assignmentStatus ?: "Not assigned"}",
                                    color = Color(0xFF0754C8),
                                    fontWeight = FontWeight.SemiBold
                                )
                                Text(
                                    "Delivery Executive: ${order.deliveryExecutiveName ?: "Not assigned"}",
                                    color = Color(0xFF475569),
                                    modifier = Modifier.padding(top = 4.dp)
                                )

                                order.items.forEach { item ->
                                    HorizontalDivider(
                                        modifier = Modifier.padding(vertical = 8.dp),
                                        color = Color(0xFFE2E8F0)
                                    )
                                    Text(
                                        "${item.productType} ${item.variant} • ${item.packSize}${item.packUnit}",
                                        color = Color(0xFF334155),
                                        fontWeight = FontWeight.SemiBold
                                    )
                                    Text(
                                        "Scheduled: ${item.scheduledQuantity} packets",
                                        color = Color(0xFF475569)
                                    )
                                    Text(
                                        "Delivered: ${item.deliveredQuantity?.let { "$it packets" } ?: "Pending"}",
                                        color = if (item.deliveredQuantity == null) {
                                            Color(0xFFB7791F)
                                        } else {
                                            Color(0xFF16803C)
                                        },
                                        fontWeight = FontWeight.SemiBold
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        Text(
            "RK NANDINI 2.0  •  ADMIN PANEL",
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 24.dp, bottom = 18.dp),
            color = Color(0xFF526B91),
            textAlign = TextAlign.Center,
            fontSize = 12.sp
        )
    }
}
