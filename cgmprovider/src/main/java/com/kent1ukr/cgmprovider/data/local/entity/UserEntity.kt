package com.kent1ukr.cgmprovider.data.local.entity

import androidx.room3.ColumnInfo
import androidx.room3.Entity
import androidx.room3.PrimaryKey

@Entity(tableName = "user")
data class UserEntity(
    @PrimaryKey val uid: Int,
    // TODO encode both
    @ColumnInfo(name = "email") val email: String,
    @ColumnInfo(name = "password") val password: String
)