package com.kent1ukr.cgmprovider.provider.database.dao

import androidx.room3.Dao
import androidx.room3.Delete
import androidx.room3.Insert
import androidx.room3.OnConflictStrategy
import androidx.room3.Query
import com.kent1ukr.cgmprovider.provider.model.api.request.UserLoginRequest

@Dao
interface UserDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(vararg users: UserLoginRequest)

    @Delete
    suspend fun delete(user: UserLoginRequest)

    @Query("SELECT * FROM user")
    suspend fun getAll(): List<UserLoginRequest>
}