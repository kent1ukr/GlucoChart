package com.kent1ukr.glucochart.core.data.remote.interceptor

import com.kent1ukr.glucochart.core.data.BuildConfig
import okhttp3.logging.HttpLoggingInterceptor

/** A JSON string value: everything up to the closing quote, escaped characters included. */
private const val JSON_STRING_VALUE = "((?:[^\"\\\\]|\\\\.)*)"

private val JSON_SECRET = Regex(
    "(\"(?:password|token|trustedDeviceToken)\"\\s*:\\s*\")$JSON_STRING_VALUE(\")"
)

/**
 * Personal data in login, connections and graph responses: names, contact details (the two-factor
 * phone number and email arrive as primaryValue/secondaryValue), the practice's address, the
 * sensor serial number and the IDs. This is a deny-list, so a field the API adds later is logged
 * until it's added here.
 */
private val PERSONAL_KEYS = listOf(
    "email", "firstName", "lastName", "primaryValue", "secondaryValue", "phoneNumber",
    "name", "address1", "address2", "city", "state", "zip", "sn",
    // IDs of the user, the patient and the sensor; they stay the same for years.
    "id", "patientId", "deviceId", "did",
)

private val JSON_PERSONAL_STRING = Regex(
    "(\"(?:${PERSONAL_KEYS.joinToString("|")})\"\\s*:\\s*\")$JSON_STRING_VALUE(\")"
)

/** The date of birth is sent as epoch seconds. */
private val JSON_PERSONAL_NUMBER = Regex("(\"dateOfBirth\"\\s*:\\s*)(-?\\d+)")

/** The practices and devices in the login response are maps keyed by their IDs. */
private val JSON_ID_KEY = Regex(
    "\"[0-9a-fA-F]{8}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{12}\"(\\s*:)"
)

/** The patient ID in request lines, e.g. /llu/connections/{patientId}/graph. */
private val URL_PATIENT_ID = Regex("(/connections/)([^/?#\\s]+)")

/**
 * Secrets are masked character by character (their length helps tell an empty value from a
 * missing one); personal values get a fixed mask, so not even their length is logged.
 */
internal fun maskSensitive(message: String): String =
    message
        .replace(JSON_SECRET) { match ->
            match.groupValues[1] + "*".repeat(match.groupValues[2].length) + match.groupValues[3]
        }
        .replace(JSON_PERSONAL_STRING) { match ->
            val value = match.groupValues[2]
            match.groupValues[1] + (if (value.isEmpty()) "" else MASK) + match.groupValues[3]
        }
        .replace(JSON_PERSONAL_NUMBER) { match -> match.groupValues[1] + "0" }
        .replace(URL_PATIENT_ID) { match -> match.groupValues[1] + MASK }
        .replace(JSON_ID_KEY) { match -> "\"$MASK\"" + match.groupValues[1] }

private const val MASK = "***"

// BODY is kept for debugging the unofficial API, so the password in the login request, the tokens
// in responses and the user's personal data and IDs must be masked before they reach Logcat.
val loggingInterceptor = httpLoggingInterceptor(
    level = if (BuildConfig.DEBUG) HttpLoggingInterceptor.Level.BODY else HttpLoggingInterceptor.Level.NONE,
)

internal fun httpLoggingInterceptor(
    level: HttpLoggingInterceptor.Level,
    log: (String) -> Unit = HttpLoggingInterceptor.Logger.DEFAULT::log,
) = HttpLoggingInterceptor { message -> log(maskSensitive(message)) }.apply {
    this.level = level
    redactHeader("Authorization")
    // A hash of the user ID, sent with every signed-in request.
    redactHeader("Account-Id")
}
