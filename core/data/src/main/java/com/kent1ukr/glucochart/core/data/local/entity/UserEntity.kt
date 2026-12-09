package com.kent1ukr.glucochart.core.data.local.entity

import androidx.room3.Entity
import androidx.room3.PrimaryKey
import com.kent1ukr.glucochart.core.domain.model.User

@Entity(tableName = "user")
data class UserEntity(
    @PrimaryKey val id: String,
    val firstName: String?,
    val lastName: String?,
    val email: String?,
    val country: String?,
    val uiLanguage: String?,
    val uom: String?,
    val dateFormat: String?,
    val timeFormat: String?,
    val accountType: String?,
    val createdAt: Long?,
    val lastLoginAt: Long?,
)

fun UserEntity.toDomain() = User(
    id = id, firstName = firstName, lastName = lastName, email = email, country = country,
    uiLanguage = uiLanguage, uom = uom, dateFormat = dateFormat, timeFormat = timeFormat,
    accountType = accountType, createdAt = createdAt, lastLoginAt = lastLoginAt,
)

fun User.toEntity() = UserEntity(
    id = id, firstName = firstName, lastName = lastName, email = email, country = country,
    uiLanguage = uiLanguage, uom = uom, dateFormat = dateFormat, timeFormat = timeFormat,
    accountType = accountType, createdAt = createdAt, lastLoginAt = lastLoginAt,
)
