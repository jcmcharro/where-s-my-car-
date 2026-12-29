package com.juanca.wheremycar.data

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "marked_radios",
    indices = [Index("address", unique = true)],
)
data class MarkedRadio(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val address: String,
    val name: String,
)
