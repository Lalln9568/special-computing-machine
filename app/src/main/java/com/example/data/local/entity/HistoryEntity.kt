package com.example.data.local.entity

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "audit_logs")
data class HistoryEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val timestamp: Long = System.currentTimeMillis(),
    val device: String,
    val command: String,
    val tool: String,
    val result: String,
    val status: String // "SUCCESS", "FAILED", "RUNNING", "RECOVERED"
)
