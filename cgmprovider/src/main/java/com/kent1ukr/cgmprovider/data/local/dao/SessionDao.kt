package com.kent1ukr.cgmprovider.data.local.dao

import androidx.room3.Dao
import androidx.room3.Query
import androidx.room3.Transaction
import androidx.room3.Upsert
import com.kent1ukr.cgmprovider.data.local.entity.SessionEntity
import com.kent1ukr.cgmprovider.data.local.entity.UserEntity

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

    /** Replaces whatever was stored with the newly signed-in user, atomically. */
    @Transaction
    open suspend fun replaceSession(user: UserEntity, session: SessionEntity) {
        deleteReadings() // they may belong to the previous account
        deleteSessions()
        deleteUsers()
        upsertUser(user)
        upsertSession(session)
    }

    /** Everything that belongs to the signed-in account: session, profile and glucose readings. */
    @Transaction
    open suspend fun clearAll() {
        deleteReadings()
        deleteSessions()
        deleteUsers()
    }
}
