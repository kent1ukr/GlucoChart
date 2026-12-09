package com.kent1ukr.glucochart.core.presentation.login

import com.kent1ukr.glucochart.core.presentation.BuildConfig

/**
 * Initial field values when nothing is saved. Debug builds take them from local.properties
 * (debug.login.email / debug.login.password); release builds and missing keys give empty strings.
 */
data class LoginDefaults(val email: String, val password: String) {
    override fun toString(): String = "LoginDefaults(email=$email, password=${"*".repeat(password.length)})"
}

fun provideLoginDefaults(): LoginDefaults =
    LoginDefaults(email = BuildConfig.DEBUG_EMAIL, password = BuildConfig.DEBUG_PASSWORD)
