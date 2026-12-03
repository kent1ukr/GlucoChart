package com.kent1ukr.cgmprovider.data.local.entity

import androidx.room3.Entity
import androidx.room3.PrimaryKey

/**
 * The signed-in session. There is at most one row ([SINGLE_ROW_ID]).
 *
 * The auth token is a long-lived bearer credential, so it is stored encrypted (Tink, Base64);
 * the Room file itself is not encrypted.
 */
@Entity(tableName = "session")
data class SessionEntity(
    @PrimaryKey val id: Int = SINGLE_ROW_ID,
    val userId: String,
    val encryptedToken: String,
    val expiresAtEpochSeconds: Long?,
    /** true: "Remember me" was ticked, keep the session across app runs. */
    val persistent: Boolean,
) {
    companion object {
        const val SINGLE_ROW_ID = 0
    }
}
