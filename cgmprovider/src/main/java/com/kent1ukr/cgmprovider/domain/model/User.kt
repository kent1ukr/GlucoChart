package com.kent1ukr.cgmprovider.domain.model

/** The LibreView account profile returned by the login call. */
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
    /** What to greet the user with: first name, else email. */
    val displayName: String
        get() = firstName?.takeIf { it.isNotBlank() } ?: email.orEmpty()
}
