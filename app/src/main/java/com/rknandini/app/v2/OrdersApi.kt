package com.rknandini.app.v2

import org.json.JSONObject
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL

object OrdersApi {
    private const val BASE_URL = "https://rknandini-api.duckdns.org"

    data class OrderItem(
        val productCode: String,
        val productType: String,
        val variant: String,
        val packSize: Int,
        val packUnit: String,
        val scheduledQuantity: Int,
        val deliveredQuantity: Int?
    )

    data class CustomerOrder(
        val scheduleId: Long,
        val scheduleStatus: String,
        val customerName: String,
        val mobileNumber: String,
        val customerType: String,
        val apartmentName: String?,
        val flatNumber: String?,
        val address: String?,
        val assignmentStatus: String?,
        val deliveryExecutiveName: String?,
        val items: List<OrderItem>
    )

    data class ConsolidatedTotal(
        val productCode: String,
        val productType: String,
        val variant: String,
        val packSize: Int,
        val packUnit: String,
        val totalQuantity: Int
    )

    data class TodayOrders(
        val date: String,
        val subscriberCount: Int,
        val scheduleCount: Int,
        val orders: List<CustomerOrder>,
        val consolidatedTotals: List<ConsolidatedTotal>
    )

    fun getTodayOrders(): TodayOrders {
        val token = AuthApi.accessToken
            ?.takeIf { it.isNotBlank() }
            ?: throw IOException("Admin session expired. Please login again.")

        val connection = URL("$BASE_URL/api/v1/admin/orders/today")
            .openConnection() as HttpURLConnection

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
                    envelope.optString("message", "Unable to load today's orders.")
                )
            }

            val data = envelope.getJSONObject("data")
            val ordersJson = data.getJSONArray("orders")
            val totalsJson = data.getJSONArray("consolidatedTotals")

            val orders = buildList {
                for (index in 0 until ordersJson.length()) {
                    val order = ordersJson.getJSONObject(index)
                    val itemsJson = order.getJSONArray("items")

                    val items = buildList {
                        for (itemIndex in 0 until itemsJson.length()) {
                            val item = itemsJson.getJSONObject(itemIndex)
                            add(
                                OrderItem(
                                    productCode = item.getString("productCode"),
                                    productType = item.getString("productType"),
                                    variant = item.getString("variant"),
                                    packSize = item.getInt("packSize"),
                                    packUnit = item.getString("packUnit"),
                                    scheduledQuantity = item.getInt("scheduledQuantity"),
                                    deliveredQuantity = if (item.isNull("deliveredQuantity")) {
                                        null
                                    } else {
                                        item.getInt("deliveredQuantity")
                                    }
                                )
                            )
                        }
                    }

                    add(
                        CustomerOrder(
                            scheduleId = order.getLong("scheduleId"),
                            scheduleStatus = order.getString("scheduleStatus"),
                            customerName = order.getString("customerName"),
                            mobileNumber = order.getString("mobileNumber"),
                            customerType = order.getString("customerType"),
                            apartmentName = order.optString("apartmentName")
                                .takeUnless { it.isBlank() || it == "null" },
                            flatNumber = order.optString("flatNumber")
                                .takeUnless { it.isBlank() || it == "null" },
                            address = order.optString("address")
                                .takeUnless { it.isBlank() || it == "null" },
                            assignmentStatus = order.optString("assignmentStatus")
                                .takeUnless { it.isBlank() || it == "null" },
                            deliveryExecutiveName = order.optString("deliveryExecutiveName")
                                .takeUnless { it.isBlank() || it == "null" },
                            items = items
                        )
                    )
                }
            }

            val totals = buildList {
                for (index in 0 until totalsJson.length()) {
                    val item = totalsJson.getJSONObject(index)
                    add(
                        ConsolidatedTotal(
                            productCode = item.getString("productCode"),
                            productType = item.getString("productType"),
                            variant = item.getString("variant"),
                            packSize = item.getInt("packSize"),
                            packUnit = item.getString("packUnit"),
                            totalQuantity = item.getInt("totalQuantity")
                        )
                    )
                }
            }

            return TodayOrders(
                date = data.getString("date"),
                subscriberCount = data.getInt("subscriberCount"),
                scheduleCount = data.getInt("scheduleCount"),
                orders = orders,
                consolidatedTotals = totals
            )
        } finally {
            connection.disconnect()
        }
    }
}
