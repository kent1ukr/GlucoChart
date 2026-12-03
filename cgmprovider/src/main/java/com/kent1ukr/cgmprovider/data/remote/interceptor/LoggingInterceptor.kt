package com.kent1ukr.cgmprovider.data.remote.interceptor

import com.kent1ukr.cgmprovider.BuildConfig
import okhttp3.logging.HttpLoggingInterceptor

private val JSON_SECRET = Regex(
    "(\"(?:password|token|trustedDeviceToken)\"\\s*:\\s*\")((?:[^\"\\\\]|\\\\.)*)(\")"
)

internal fun maskSecrets(message: String): String =
    message.replace(JSON_SECRET) { match ->
        match.groupValues[1] + "*".repeat(match.groupValues[2].length) + match.groupValues[3]
    }

// BODY is kept for debugging the unofficial API, so the password in the login request and the
// tokens in responses must be masked before they reach Logcat.
val loggingInterceptor = HttpLoggingInterceptor { message ->
    HttpLoggingInterceptor.Logger.DEFAULT.log(maskSecrets(message))
}.apply {
    level = if (BuildConfig.DEBUG) {
        HttpLoggingInterceptor.Level.BODY
    } else {
        HttpLoggingInterceptor.Level.NONE
    }
    redactHeader("Authorization")
}
