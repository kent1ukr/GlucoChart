package com.kent1ukr.cgmprovider.data.local.entity

import androidx.room3.Entity
import androidx.room3.PrimaryKey
import com.kent1ukr.cgmprovider.domain.model.Patient

/** A person sharing their glucose data with the signed-in account, in the API's list order. */
@Entity(tableName = "patient")
data class PatientEntity(
    @PrimaryKey val id: String,
    val firstName: String?,
    val lastName: String?,
    val position: Int,
)

fun PatientEntity.toDomain() = Patient(id = id, firstName = firstName, lastName = lastName)
