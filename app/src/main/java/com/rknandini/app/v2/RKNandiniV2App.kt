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
    DashboardShell(
        title = "ADMIN DASHBOARD",
        displayName = displayName,
        modules = listOf(
            "Customer Management",
            "Recharge Requests",
            "Delivery Management",
            "Reports"
        ),
        onLogout = onLogout
    )
}

@Composable
private fun SubscriberDashboardScreen(
    displayName: String,
    onLogout: () -> Unit
) {
    DashboardShell(
        title = "SUBSCRIBER DASHBOARD",
        displayName = displayName,
        modules = listOf(
            "My Subscription",
            "Wallet & Recharge",
            "Daily Consumption",
            "Order History"
        ),
        onLogout = onLogout
    )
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
    onLogout: () -> Unit
) {
    val moduleIcons = listOf("👥", "💳", "🚚", "📊")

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
                        .shadow(7.dp, RoundedCornerShape(19.dp)),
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
                                when (index) {
                                    0 -> "View and manage records"
                                    1 -> "Review and process details"
                                    2 -> "Track and manage activities"
                                    else -> "Insights and performance reports"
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
                            val result = LoginProvider.login(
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
