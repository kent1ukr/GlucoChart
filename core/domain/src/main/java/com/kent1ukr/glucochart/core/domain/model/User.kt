package com.kent1ukr.glucochart.core.domain.model

data class User(
    val id: String,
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
) {
    val displayName: String
        get() = firstName?.takeIf { it.isNotBlank() } ?: email.orEmpty()
}
