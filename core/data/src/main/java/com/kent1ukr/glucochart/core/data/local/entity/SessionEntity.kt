package com.kent1ukr.glucochart.core.data.local.entity

import androidx.room3.ColumnInfo
import androidx.room3.Entity
import androidx.room3.PrimaryKey

/**
 * The auth token is a long-lived bearer credential, so it is stored encrypted; the Room file
 * itself is not encrypted.
 */
@Entity(tableName = "session")
data class SessionEntity(
    @PrimaryKey val id: Int = SINGLE_ROW_ID,
    val userId: String,
    val encryptedToken: String,
    val expiresAtEpochSeconds: Long?,
    val persistent: Boolean,
    /** Null until the first patient list arrives; then the first patient is chosen. */
    val selectedPatientId: String? = null,
    /** Newest logbook entry already announced; null until the first logbook check. */
    val logbookSeenUntilMillis: Long? = null,
    /** The account's regional server (e.g. "eu"), from a login redirect; null for the global one. */
    @ColumnInfo(defaultValue = "NULL")
    val region: String? = null,
) {
    companion object {
        const val SINGLE_ROW_ID = 0
    }
}
