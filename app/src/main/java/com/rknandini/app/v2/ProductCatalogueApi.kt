package com.rknandini.app.v2

import org.json.JSONObject
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL

object ProductCatalogueApi {
    private const val BASE_URL = "https://rknandini-api.duckdns.org"

    data class Product(
        val id: Long,
        val productCode: String,
        val productType: String,
        val variant: String,
        val packSize: Int,
        val packUnit: String,
        val pricePerPacket: String,
        val isActive: Boolean
    )

    fun getProducts(): List<Product> {
        val connection = URL(
            "$BASE_URL/api/v1/products?limit=100&offset=0"
        ).openConnection() as HttpURLConnection

        try {
            connection.requestMethod = "GET"
            connection.connectTimeout = 10000
            connection.readTimeout = 15000
            connection.setRequestProperty("Accept", "application/json")

            val status = connection.responseCode
            val stream = if (status in 200..299) {
                connection.inputStream
            } else {
                connection.errorStream
            }

            val responseText = stream?.bufferedReader()?.use { it.readText() }
                ?: throw IOException("Empty product catalogue response")

            val envelope = JSONObject(responseText)
            if (status !in 200..299 || !envelope.optBoolean("success", false)) {
                throw IOException(
                    envelope.optString("message", "Unable to load product catalogue.")
                )
            }

            val products = envelope.getJSONObject("data").getJSONArray("products")

            return buildList {
                for (index in 0 until products.length()) {
                    val item = products.getJSONObject(index)
                    if (item.optBoolean("isActive", false)) {
                        add(
                            Product(
                                id = item.getLong("id"),
                                productCode = item.getString("productCode"),
                                productType = item.getString("productType"),
                                variant = item.getString("variant"),
                                packSize = item.getInt("packSize"),
                                packUnit = item.getString("packUnit"),
                                pricePerPacket = item.getString("pricePerPacket"),
                                isActive = item.getBoolean("isActive")
                            )
                        )
                    }
                }
            }
        } finally {
            connection.disconnect()
        }
    }
}
