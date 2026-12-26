package com.rknandini.app.v2

object LoginProvider {
    fun login(
        mobileNumber: String,
        password: String,
        expectedRole: String
    ): AuthApi.LoginResult {
        return AuthApi.login(mobileNumber, password, expectedRole)
    }
}
