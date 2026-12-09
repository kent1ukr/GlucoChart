package com.kent1ukr.glucochart.core.android.text

import android.content.Context
import com.kent1ukr.glucochart.core.android.R
import java.util.concurrent.TimeUnit

/** How old a reading is, phrased the same way on the tile and in the app. */
sealed interface ReadingAge {
    data object JustNow : ReadingAge
    data class Minutes(val minutes: Long) : ReadingAge
    data class Hours(val hours: Long) : ReadingAge

    companion object {
        fun of(ageMillis: Long): ReadingAge {
            val minutes = TimeUnit.MILLISECONDS.toMinutes(ageMillis)
            return when {
                minutes < 1 -> JustNow
                minutes < 60 -> Minutes(minutes)
                else -> Hours(minutes / 60)
            }
        }
    }
}

fun ReadingAge.text(context: Context): String = when (this) {
    ReadingAge.JustNow -> context.getString(R.string.reading_age_now)
    is ReadingAge.Minutes -> context.getString(R.string.reading_age_minutes, minutes)
    is ReadingAge.Hours -> context.getString(R.string.reading_age_hours, hours)
}
