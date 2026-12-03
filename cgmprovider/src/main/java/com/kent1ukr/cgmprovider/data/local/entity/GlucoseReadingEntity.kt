package com.kent1ukr.cgmprovider.data.local.entity

import androidx.room3.Entity
import com.kent1ukr.cgmprovider.domain.model.GlucoseReading
import com.kent1ukr.cgmprovider.domain.model.GlucoseUnit
import com.kent1ukr.cgmprovider.domain.model.Trend

@Entity(tableName = "glucose_reading", primaryKeys = ["patientId", "timestampMillis"])
data class GlucoseReadingEntity(
    val patientId: String,
    val timestampMillis: Long,
    val valueMgDl: Double,
    val value: Double,
    /** [GlucoseUnit] name. Stored as text so renaming enum constants is an explicit migration. */
    val unit: String,
    /** [Trend] name. */
    val trend: String,
    val isHigh: Boolean,
    val isLow: Boolean,
)

fun GlucoseReadingEntity.toDomain() = GlucoseReading(
    patientId = patientId,
    timestampMillis = timestampMillis,
    valueMgDl = valueMgDl,
    value = value,
    unit = GlucoseUnit.entries.firstOrNull { it.name == unit } ?: GlucoseUnit.MG_DL,
    trend = Trend.entries.firstOrNull { it.name == trend } ?: Trend.UNKNOWN,
    isHigh = isHigh,
    isLow = isLow,
)

fun GlucoseReading.toEntity() = GlucoseReadingEntity(
    patientId = patientId,
    timestampMillis = timestampMillis,
    valueMgDl = valueMgDl,
    value = value,
    unit = unit.name,
    trend = trend.name,
    isHigh = isHigh,
    isLow = isLow,
)
