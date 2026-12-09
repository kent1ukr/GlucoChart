package com.kent1ukr.glucochart.core.data.local.entity

import androidx.room3.Entity
import androidx.room3.PrimaryKey
import com.kent1ukr.glucochart.core.domain.model.Patient

/** A person sharing their glucose data with the signed-in account, in the API's list order. */
@Entity(tableName = "patient")
data class PatientEntity(
    @PrimaryKey val id: String,
    val firstName: String?,
    val lastName: String?,
    val position: Int,
    /** The patient's target range in mg/dL, shown as bands on the chart. */
    val targetLowMgDl: Double? = null,
    val targetHighMgDl: Double? = null,
)

fun PatientEntity.toDomain() = Patient(id = id, firstName = firstName, lastName = lastName)
