package com.example.data.local.entity

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "context_memory")
data class MemoryEntity(
    @PrimaryKey val key: String,
    val value: String
)
