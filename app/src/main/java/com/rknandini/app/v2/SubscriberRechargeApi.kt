package com.rknandini.app.v2

import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL

object SubscriberRechargeApi {
    private const val BASE_URL = "https://rknandini-api.duckdns.org"

    data class RechargeItemInput(
        val productId: Long,
        val requestedTokens: Int
    )

    data class RechargeSubmission(
        val requestId: Long,
        val status: String,
        val paymentStatus: String
    )

    data class RechargeHistoryItem(
        val requestId: Long,
        val customerId: Long,
        val status: String,
        val paymentStatus: String,
        val paymentReference: String?,
        val paymentConfirmedAt: String?,
        val approvedBy: Long?,
        val createdAt: String,
        val updatedAt: String
    )

    data class RechargeHistoryPage(
        val items: List<RechargeHistoryItem>,
        val limit: Int,
        val offset: Int
    )

    fun getRechargeHistory(
        limit: Int = 50,
        offset: Int = 0
    ): RechargeHistoryPage {
        require(limit in 1..100) { "History limit must be between 1 and 100." }
        require(offset >= 0) { "History offset cannot be negative." }

        val token = AuthApi.accessToken?.takeIf { it.isNotBlank() }
            ?: throw IOException("Subscriber session expired. Please login again.")

        val connection = URL(
            "$BASE_URL/api/v1/recharge/requests?limit=$limit&offset=$offset"
        ).openConnection() as HttpURLConnection

        try {
            connection.requestMethod = "GET"
            connection.connectTimeout = 10000
            connection.readTimeout = 15000
            connection.setRequestProperty("Accept", "application/json")
            connection.setRequestProperty("Authorization", "Bearer $token")

            val statusCode = connection.responseCode
            val stream = if (statusCode in 200..299) {
                connection.inputStream
            } else {
                connection.errorStream
            }

            val responseText = stream?.bufferedReader()?.use { it.readText() }
                ?: throw IOException("Empty recharge history response")

            val envelope = JSONObject(responseText)
            if (statusCode !in 200..299 || !envelope.optBoolean("success", false)) {
                throw IOException(
                    envelope.optString("message", "Unable to load recharge history.")
                )
            }

            val data = envelope.getJSONObject("data")
            val history = data.getJSONArray("items")

            val items = buildList {
                for (index in 0 until history.length()) {
                    val item = history.getJSONObject(index)

                    add(
                        RechargeHistoryItem(
                            requestId = item.getLong("requestId"),
                            customerId = item.getLong("customerId"),
                            status = item.getString("status"),
                            paymentStatus = item.getString("paymentStatus"),
                            paymentReference = if (item.isNull("paymentReference")) {
                                null
                            } else {
                                item.getString("paymentReference")
                            },
                            paymentConfirmedAt = if (item.isNull("paymentConfirmedAt")) {
                                null
                            } else {
                                item.getString("paymentConfirmedAt")
                            },
                            approvedBy = if (item.isNull("approvedBy")) {
                                null
                            } else {
                                item.getLong("approvedBy")
                            },
                            createdAt = item.getString("createdAt"),
                            updatedAt = item.getString("updatedAt")
                        )
                    )
                }
            }

            return RechargeHistoryPage(
                items = items,
                limit = data.getInt("limit"),
                offset = data.getInt("offset")
            )
        } finally {
            connection.disconnect()
        }
    }

    fun submitRecharge(items: List<RechargeItemInput>): RechargeSubmission {
        require(items.isNotEmpty()) { "Select at least one product to recharge." }
        require(items.all { it.productId > 0 && it.requestedTokens > 0 }) {
            "Invalid product or recharge quantity."
        }
        require(items.map { it.productId }.distinct().size == items.size) {
            "Duplicate products are not allowed."
        }

        val token = AuthApi.accessToken?.takeIf { it.isNotBlank() }
            ?: throw IOException("Subscriber session expired. Please login again.")

        val requestBody = JSONObject().put(
            "items",
            JSONArray().apply {
                items.forEach { item ->
                    put(
                        JSONObject()
                            .put("productId", item.productId)
                            .put("requestedTokens", item.requestedTokens)
                    )
                }
            }
        )

        val connection = URL(
            "$BASE_URL/api/v1/recharge/requests"
        ).openConnection() as HttpURLConnection

        try {
            connection.requestMethod = "POST"
            connection.connectTimeout = 10000
            connection.readTimeout = 15000
            connection.doOutput = true
            connection.setRequestProperty("Accept", "application/json")
            connection.setRequestProperty("Content-Type", "application/json; charset=utf-8")
            connection.setRequestProperty("Authorization", "Bearer $token")

            connection.outputStream.bufferedWriter(Charsets.UTF_8).use {
                it.write(requestBody.toString())
            }

            val statusCode = connection.responseCode
            val stream = if (statusCode in 200..299) {
                connection.inputStream
            } else {
                connection.errorStream
            }

            val responseText = stream?.bufferedReader()?.use { it.readText() }
                ?: throw IOException("Empty server response")

            val envelope = JSONObject(responseText)
            if (statusCode !in 200..299 || !envelope.optBoolean("success", false)) {
                throw IOException(
                    envelope.optString("message", "Unable to submit recharge request.")
                )
            }

            val data = envelope.getJSONObject("data")
            return RechargeSubmission(
                requestId = data.getLong("requestId"),
                status = data.getString("status"),
                paymentStatus = data.getString("paymentStatus")
            )
        } finally {
            connection.disconnect()
        }
    }
}
