package com.rknandini.app.v2

import org.json.JSONObject
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder

object CustomerApi {

    private const val BASE_URL = "https://rknandini-api.duckdns.org"

    data class Customer(
        val id: Long,
        val mobileNumber: String,
        val customerName: String,
        val customerType: String,
        val apartmentName: String?,
        val flatNumber: String?,
        val address: String?,
        val isActive: Boolean
    )

    fun getCustomers(
        customerType: String?,
        search: String?
    ): List<Customer> {
        val token = AuthApi.accessToken
            ?.takeIf { it.isNotBlank() }
            ?: throw IOException("Admin session expired. Please login again.")

        val params = mutableListOf("limit=100", "offset=0")

        if (!customerType.isNullOrBlank()) {
            params += "customerType=" + URLEncoder.encode(customerType, "UTF-8")
        }

        if (!search.isNullOrBlank()) {
            params += "search=" + URLEncoder.encode(search.trim(), "UTF-8")
        }

        val url = URL(
            "$BASE_URL/api/v1/admin/customers?${params.joinToString("&")}"
        )

        val connection = url.openConnection() as HttpURLConnection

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

            val responseText = stream?.bufferedReader()?.use {
                it.readText()
            } ?: throw IOException("Empty server response")

            val envelope = JSONObject(responseText)

            if (status !in 200..299 ||
                !envelope.optBoolean("success", false)
            ) {
                throw IOException(
                    envelope.optString(
                        "message",
                        "Unable to load customers."
                    )
                )
            }

            val items = envelope
                .getJSONObject("data")
                .getJSONArray("items")

            return buildList {
                for (index in 0 until items.length()) {
                    val item = items.getJSONObject(index)

                    add(
                        Customer(
                            id = item.getLong("id"),
                            mobileNumber = item.getString("mobileNumber"),
                            customerName = item.getString("customerName"),
                            customerType = item.getString("customerType"),
                            apartmentName = item.optString("apartmentName")
                                .takeIf { it != "null" },
                            flatNumber = item.optString("flatNumber")
                                .takeIf { it != "null" },
                            address = item.optString("address")
                                .takeIf { it != "null" },
                            isActive = item.getBoolean("isActive")
                        )
                    )
                }
            }
        } finally {
            connection.disconnect()
        }
    }
}
