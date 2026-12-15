package com.rknandini.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

private val Navy = Color(0xFF073B78)
private val Green = Color(0xFF07964B)
private val PaleBlue = Color(0xFFEAF4FF)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            MaterialTheme {
                RKNandiniHome()
            }
        }
    }
}

@Composable
fun RKNandiniHome() {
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
                Text("●", color = Navy, fontSize = 28.sp)
            }

            Image(
                painter = painterResource(R.drawable.rk_nandini_hero),
                contentDescription = "RK NANDINI bull and family brand artwork",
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
                    modifier = Modifier.weight(1f).padding(start = 14.dp)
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
                onClick = {},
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
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(9.dp)
            ) {
                ProductTile("Blue", Color(0xFF1689E8))
                ProductTile("Green", Color(0xFF16A65B))
                ProductTile("Orange", Color(0xFFFF8A19))
                ProductTile("Purple", Color(0xFF8739C5))
                ProductTile("Curd", Color(0xFFB5C5D4))
                ProductTile("Buttermilk", Color(0xFF42B9D8))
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
            BottomItem("☰", "More")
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
        Text(
            name,
            color = Navy,
            fontWeight = FontWeight.Bold,
            textAlign = TextAlign.Center
        )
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
