package com.kent1ukr.glucochart.core.data.remote

import kotlinx.serialization.json.Json

/** Lenient on input because the LibreLinkUp API is unofficial and changes without notice. */
val apiJson = Json {
    ignoreUnknownKeys = true
    explicitNulls = false
    coerceInputValues = true
}
