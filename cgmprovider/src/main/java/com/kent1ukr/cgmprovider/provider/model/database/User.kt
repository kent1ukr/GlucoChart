package com.kent1ukr.cgmprovider.provider.model.database

import androidx.room3.ColumnInfo
import androidx.room3.Entity
import androidx.room3.PrimaryKey

@Entity
data class User(
    @PrimaryKey val uid: Int,
    // TODO encode both
    @ColumnInfo(name = "email") val email: String,
    @ColumnInfo(name = "password") val password: String
)