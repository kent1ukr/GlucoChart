package com.kent1ukr.glucochart.core.domain.model

data class Patient(
    val id: String,
    val firstName: String?,
    val lastName: String?,
) {
    val displayName: String
        get() = listOfNotNull(firstName, lastName).filter { it.isNotBlank() }.joinToString(" ").ifEmpty { id }
}
