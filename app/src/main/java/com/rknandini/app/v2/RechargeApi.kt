package com.rknandini.app.v2

import org.json.JSONObject
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL

object RechargeApi {
    private const val BASE_URL = "https://rknandini-api.duckdns.org"

    data class RechargeRequest(
        val requestId: Long,
        val customerId: Long,
        val status: String,
        val paymentStatus: String,
        val paymentReference: String?,
        val createdAt: String,
        val updatedAt: String
    )

    fun getPendingRequests(): List<RechargeRequest> {
        val token = AuthApi.accessToken?.takeIf { it.isNotBlank() }
            ?: throw IOException("Admin session expired. Please login again.")

        val connection = URL(
            "$BASE_URL/api/v1/admin/recharge/requests/pending?limit=100&offset=0"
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
                    envelope.optString("message", "Unable to load recharge requests.")
                )
            }

            val items = envelope.getJSONObject("data").getJSONArray("items")
            return buildList {
                for (index in 0 until items.length()) {
                    val item = items.getJSONObject(index)
                    add(
                        RechargeRequest(
                            requestId = item.getLong("requestId"),
                            customerId = item.getLong("customerId"),
                            status = item.getString("status"),
                            paymentStatus = item.getString("paymentStatus"),
                            paymentReference = item.optString("paymentReference")
                                .takeUnless { it.isBlank() || it == "null" },
                            createdAt = item.getString("createdAt"),
                            updatedAt = item.getString("updatedAt")
                        )
                    )
                }
            }
        } finally {
            connection.disconnect()
        }
    }
}
