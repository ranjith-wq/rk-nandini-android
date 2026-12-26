package com.rknandini.app.v2

import com.rknandini.app.BuildConfig
import java.io.IOException

object LoginProvider {
    fun login(
        mobileNumber: String,
        password: String,
        expectedRole: String
    ): AuthApi.LoginResult {
        val configuredMobile = BuildConfig.RK_TEST_MOBILE
        val configuredPassword = BuildConfig.RK_TEST_PASSWORD

        if (configuredMobile.isBlank() || configuredPassword.isBlank()) {
            throw IOException("Debug test credentials are not configured.")
        }

        if (mobileNumber != configuredMobile || password != configuredPassword) {
            throw IOException("Invalid test mobile number or password.")
        }

        val displayName = when (expectedRole) {
            "ADMIN" -> "Test Admin"
            "SUBSCRIBER" -> "Test Subscriber"
            "DELIVERY_EXECUTIVE" -> "Test Delivery Executive"
            else -> throw IOException("Unsupported dashboard role.")
        }

        return AuthApi.LoginResult(displayName, mobileNumber, expectedRole)
    }
}
