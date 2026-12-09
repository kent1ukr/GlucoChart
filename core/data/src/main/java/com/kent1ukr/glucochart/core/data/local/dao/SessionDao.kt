package com.kent1ukr.glucochart.core.data.local.dao

import androidx.room3.Dao
import androidx.room3.Query
import androidx.room3.Transaction
import androidx.room3.Upsert
import com.kent1ukr.glucochart.core.data.local.entity.SessionEntity
import com.kent1ukr.glucochart.core.data.local.entity.UserEntity

@Dao
abstract class SessionDao {

    @Query("SELECT * FROM session LIMIT 1")
    abstract suspend fun getSession(): SessionEntity?

    @Query("SELECT * FROM user WHERE id = :id")
    abstract suspend fun getUser(id: String): UserEntity?

    @Upsert
    abstract suspend fun upsertUser(user: UserEntity)

    @Upsert
    abstract suspend fun upsertSession(session: SessionEntity)

    @Query("DELETE FROM session")
    abstract suspend fun deleteSessions()

    @Query("DELETE FROM user")
    abstract suspend fun deleteUsers()

    @Query("DELETE FROM glucose_reading")
    abstract suspend fun deleteReadings()

    @Query("DELETE FROM patient")
    abstract suspend fun deletePatients()

    // A column update rather than an upsert of the whole row, so a patient switch made meanwhile
    // isn't overwritten.
    @Query("UPDATE session SET encryptedToken = :encryptedToken, expiresAtEpochSeconds = :expiresAtEpochSeconds")
    abstract suspend fun updateToken(encryptedToken: String, expiresAtEpochSeconds: Long?)

    @Transaction
    open suspend fun replaceSession(user: UserEntity, session: SessionEntity) {
        deleteReadings() // they may belong to the previous account
        deletePatients()
        deleteSessions()
        deleteUsers()
        upsertUser(user)
        upsertSession(session)
    }

    /** A silent sign-in of the same user: new token and profile, everything else kept. */
    @Transaction
    open suspend fun renewSession(user: UserEntity, encryptedToken: String, expiresAtEpochSeconds: Long?, region: String?) {
        upsertUser(user)
        updateToken(encryptedToken, expiresAtEpochSeconds)
        updateRegion(region)
    }

    @Query("UPDATE session SET region = :region")
    abstract suspend fun updateRegion(region: String?)

    @Transaction
    open suspend fun clearAll() {
        deleteReadings()
        deletePatients()
        deleteSessions()
        deleteUsers()
    }
}
