package com.rknandini.app.v2

import com.rknandini.app.BuildConfig

import org.json.JSONObject
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL

object AuthApi {

    private const val BASE_URL = "https://rknandini-api.duckdns.org"
    @Volatile
    var accessToken: String? = null
        private set

    data class LoginResult(
        val displayName: String,
        val mobileNumber: String,
        val role: String
    )

    fun login(
        mobileNumber: String,
        password: String,
        expectedRole: String
    ): LoginResult {
        val testMobile = BuildConfig.RK_TEST_MOBILE
        val testPassword = BuildConfig.RK_TEST_PASSWORD
        if (
            BuildConfig.DEBUG &&
            testMobile.isNotBlank() &&
            testPassword.isNotBlank() &&
            mobileNumber.trim() == testMobile.trim() &&
            password == testPassword
        ) {
            accessToken = null
            return LoginResult(
                displayName = "RK NANDINI TEST",
                mobileNumber = mobileNumber.trim(),
                role = expectedRole
            )
        }

        val connection = URL("$BASE_URL/api/v1/auth/login")
            .openConnection() as HttpURLConnection

        try {
            connection.requestMethod = "POST"
            connection.connectTimeout = 10000
            connection.readTimeout = 15000
            connection.doOutput = true
            connection.setRequestProperty(
                "Content-Type", "application/json"
            )
            connection.setRequestProperty(
                "Accept", "application/json"
            )

            val request = JSONObject().apply {
                put("mobileNumber", mobileNumber)
                put("password", password)
            }

            connection.outputStream.use {
                it.write(request.toString().toByteArray(Charsets.UTF_8))
            }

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
                        "Login failed. Please try again."
                    )
                )
            }

            val data = envelope.getJSONObject("data")
            val user = data.getJSONObject("user")
            val token = data.getString("accessToken")
            val actualRole = user.getString("role")

            if (token.isBlank()) {
                throw IOException("Invalid authentication token")
            }

            if (actualRole != expectedRole) {
                throw IOException(
                    "This account does not have $expectedRole access."
                )
            }

            accessToken = token

            return LoginResult(
                displayName = user.getString("displayName"),
                mobileNumber = user.getString("mobileNumber"),
                role = actualRole
            )
        } finally {
            connection.disconnect()
        }
    }

    fun clearSession() {
        accessToken = null
    }
}
