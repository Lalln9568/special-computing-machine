package com.example.data.local.entity

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "paired_devices")
data class DeviceEntity(
    @PrimaryKey val id: String,
    val name: String,
    val ipAddress: String,
    val port: Int = 8080,
    val pairingCode: String,
    val isMain: Boolean = false,
    val lastSeen: Long = System.currentTimeMillis(),
    val battery: Int = -1,
    val networkStatus: String = "Offline",
    val osName: String = "Unknown"
)
