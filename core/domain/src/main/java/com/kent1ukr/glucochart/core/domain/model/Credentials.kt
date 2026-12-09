package com.kent1ukr.glucochart.core.domain.model

import kotlinx.serialization.Serializable

@Serializable
data class Credentials(
    val email: String,
    val password: String,
) {
    // Never print the password, e.g. when the object ends up in a log or crash report.
    override fun toString(): String = "Credentials(email=$email, password=${"*".repeat(password.length)})"
}
