package com.rknandini.app.v2

import org.json.JSONObject
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL

object WalletApi {
    private const val BASE_URL = "https://rknandini-api.duckdns.org"

    data class WalletBalance(
        val walletAccountId: Long,
        val productId: Long,
        val productCode: String,
        val productType: String,
        val variant: String,
        val packSize: Int,
        val packUnit: String,
        val pricePerPacket: String,
        val balanceTokens: Int
    )

    fun getBalances(): List<WalletBalance> {
        val token = AuthApi.accessToken?.takeIf { it.isNotBlank() }
            ?: throw IOException("Subscriber session expired. Please login again.")

        val connection = URL(
            "$BASE_URL/api/v1/subscriber/wallet/balances"
        ).openConnection() as HttpURLConnection

        try {
            connection.requestMethod = "GET"
            connection.connectTimeout = 10000
            connection.readTimeout = 15000
            connection.setRequestProperty("Accept", "application/json")
            connection.setRequestProperty("Authorization", "Bearer $token")

            val status = connection.responseCode
            val stream = if (status in 200..299) {
                connection.inputStream
            } else {
                connection.errorStream
            }

            val responseText = stream?.bufferedReader()?.use { it.readText() }
                ?: throw IOException("Empty server response")

            val envelope = JSONObject(responseText)
            if (status !in 200..299 || !envelope.optBoolean("success", false)) {
                throw IOException(
                    envelope.optString("message", "Unable to load wallet balances.")
                )
            }

            val items = envelope.getJSONObject("data").getJSONArray("items")
            return buildList {
                for (index in 0 until items.length()) {
                    val item = items.getJSONObject(index)
                    add(
                        WalletBalance(
                            walletAccountId = item.getLong("walletAccountId"),
                            productId = item.getLong("productId"),
                            productCode = item.getString("productCode"),
                            productType = item.getString("productType"),
                            variant = item.getString("variant"),
                            packSize = item.getInt("packSize"),
                            packUnit = item.getString("packUnit"),
                            pricePerPacket = item.getString("pricePerPacket"),
                            balanceTokens = item.getInt("balanceTokens")
                        )
                    )
                }
            }
        } finally {
            connection.disconnect()
        }
    }
}
