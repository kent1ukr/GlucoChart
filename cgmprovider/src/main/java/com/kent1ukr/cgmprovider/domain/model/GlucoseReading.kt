package com.kent1ukr.cgmprovider.domain.model

import java.util.Locale
import java.util.concurrent.TimeUnit

enum class GlucoseUnit(val label: String) {
    MMOL_L("mmol/L"),
    MG_DL("mg/dL"),
}

enum class Trend(val arrow: String, val description: String) {
    FALLING_FAST("↓", "falling fast"),
    FALLING("↘", "falling"),
    STABLE("→", "stable"),
    RISING("↗", "rising"),
    RISING_FAST("↑", "rising fast"),
    UNKNOWN("", "trend unknown");

    companion object {
        fun fromApi(value: Int?): Trend = when (value) {
            1 -> FALLING_FAST
            2 -> FALLING
            3 -> STABLE
            4 -> RISING
            5 -> RISING_FAST
            else -> UNKNOWN
        }
    }
}

data class GlucoseReading(
    val patientId: String,
    /** Measurement time, epoch milliseconds (UTC). */
    val timestampMillis: Long,
    val valueMgDl: Double,
    /** The value in [unit], as configured by the patient. */
    val value: Double,
    val unit: GlucoseUnit,
    val trend: Trend,
    val isHigh: Boolean,
    val isLow: Boolean,
) {
    /** "7.8" for mmol/L, "140" for mg/dL. */
    val formattedValue: String
        get() = when (unit) {
            GlucoseUnit.MMOL_L -> String.format(Locale.US, "%.1f", value)
            GlucoseUnit.MG_DL -> String.format(Locale.US, "%.0f", value)
        }

    fun ageMillis(nowMillis: Long): Long = (nowMillis - timestampMillis).coerceAtLeast(0)

    /** An old value must not look current: after this, the UI shows "--" instead. */
    fun isStale(nowMillis: Long): Boolean = ageMillis(nowMillis) > STALE_AFTER_MILLIS

    companion object {
        val STALE_AFTER_MILLIS: Long = TimeUnit.MINUTES.toMillis(15)
    }
}
