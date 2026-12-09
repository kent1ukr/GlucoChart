package com.kent1ukr.glucochart.core.domain.model

/** "7.8↗": fits a short-text complication or a small widget. */
fun GlucoseReading.shortText(): String = formattedValue + trend.arrow

/** "7.8 ↗ mmol/L". */
fun GlucoseReading.longText(): String =
    listOf(formattedValue, trend.arrow, unit.label).filter { it.isNotEmpty() }.joinToString(" ")
