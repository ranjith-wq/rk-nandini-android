







package com.rknandini.app

import com.rknandini.app.customers.CustomerMasterScreen

import android.os.Bundle
import android.content.ActivityNotFoundException
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Image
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
    var showOrders by remember { mutableStateOf(false) }
    var showCart by remember { mutableStateOf(false) }
    var showCheckout by remember { mutableStateOf(false) }
    var showCustomers by remember { mutableStateOf(false) }

    val selectedQuantities = remember { mutableStateMapOf<String, Int>() }
    val cartQuantities = remember { mutableStateMapOf<String, Int>() }

    val returnToProducts: () -> Unit = {
        selectedQuantities.clear()
        cartQuantities.forEach { (id, quantity) -> selectedQuantities[id] = quantity }
        showCart = false
        showOrders = true
    }

    BackHandler(enabled = showOrders || showCart || showCheckout || showCustomers) {
        when {
            showCustomers -> showCustomers = false
            showCheckout -> showCheckout = false
            showCart -> returnToProducts()
            showOrders -> showOrders = false
            else -> showOrders = false
        }
    }

    when {
        showCustomers -> CustomerMasterScreen(onBack = { showCustomers = false })
        showCheckout -> CheckoutPreviewScreen(
            onBack = { showCheckout = false },
            total = products.sumOf { it.price * (cartQuantities[it.id] ?: 0) }
        )
        showCart -> CartReviewScreen(
            quantities = cartQuantities,
            onBack = returnToProducts,
            onShopMore = returnToProducts,
            onFinalise = { showCheckout = true }
        )
        showOrders -> MilkOrderScreen(
            quantities = selectedQuantities,
            onBack = { showOrders = false },
            onContinue = {
                cartQuantities.clear()
                selectedQuantities.toMap().forEach { (id, quantity) ->
                    if (quantity > 0) cartQuantities[id] = quantity
                }
                selectedQuantities.clear()
                showCart = true
            }
        )
        else -> RKNandiniHome(
            onOrderClick = { showOrders = true },
            onSignOut = onSignOut,
            onCustomerMasterClick = { showCustomers = true }
        )
    }
}

@Composable
fun RKNandiniHome(
    onOrderClick: () -> Unit,
    onSignOut: () -> Unit,
    onCustomerMasterClick: () -> Unit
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
                FeatureTile("◷", "Order History", Modifier.weight(1f))
                FeatureTile("🚚", "Delivery Details", Modifier.weight(1f))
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
            BottomItem("▣", "Wallet")
            TextButton(onClick = onCustomerMasterClick, contentPadding = PaddingValues(0.dp)) {
                BottomItem("☰", "More")
            }
        }
    }
}

@Composable
fun MilkOrderScreen(
    quantities: MutableMap<String, Int>,
    onBack: () -> Unit,
    onContinue: () -> Unit
) {

    val total = products.sumOf {
        it.price * (quantities[it.id] ?: 0)
    }

    val itemCount = quantities.values.sum()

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
            Spacer(Modifier.width(12.dp))
            Text(
                "Select Your Products",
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

            products.forEach { product ->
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
    onBack: () -> Unit,
    onShopMore: () -> Unit,
    onFinalise: () -> Unit
) {
    val selectedProducts = products.filter { (quantities[it.id] ?: 0) > 0 }
    val total = selectedProducts.sumOf { it.price * (quantities[it.id] ?: 0) }
    val itemCount = selectedProducts.sumOf { quantities[it.id] ?: 0 }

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
            Spacer(Modifier.width(12.dp))
            Text("Shopping Cart", color = Color.White, fontSize = 20.sp,
                fontWeight = FontWeight.Bold)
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
                enabled = itemCount > 0,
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
fun CheckoutPreviewScreen(onBack: () -> Unit, total: Int) {
    val context = LocalContext.current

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
            Text(
                "Checkout",
                color = Color.White,
                fontSize = 20.sp,
                fontWeight = FontWeight.Bold
            )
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
                enabled = total > 0,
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
fun FeatureTile(icon: String, label: String, modifier: Modifier = Modifier) {
    Column(
        modifier = modifier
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
