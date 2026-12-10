package com.kent1ukr.glucochart.core.data.repository

import android.util.Log
import com.kent1ukr.glucochart.core.data.BuildConfig
import kotlinx.serialization.SerializationException

/**
 * A response the app couldn't parse. The exception's message quotes the JSON, which can hold names
 * and glucose values, so release builds log only the exception's type.
 */
internal fun logUnexpectedResponse(tag: String, what: String, e: SerializationException) {
    if (BuildConfig.DEBUG) {
        Log.w(tag, what, e)
    } else {
        Log.w(tag, "$what (${e.javaClass.simpleName})")
    }
}
