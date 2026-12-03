package com.kent1ukr.cgmprovider.data.remote.interceptor

import com.kent1ukr.cgmprovider.BuildConfig
import okhttp3.logging.HttpLoggingInterceptor

// HEADERS, not BODY: the login request body contains the plain-text password.
val loggingInterceptor = HttpLoggingInterceptor().apply {
    level = if (BuildConfig.DEBUG) {
        HttpLoggingInterceptor.Level.HEADERS
    } else {
        HttpLoggingInterceptor.Level.NONE
    }

    // Optional: Hide sensitive headers in Logcat
    redactHeader("Authorization")
}