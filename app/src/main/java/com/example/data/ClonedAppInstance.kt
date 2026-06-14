package com.example.data

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "cloned_instances")
data class ClonedAppInstance(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
    val appName: String,
    val webUrl: String,
    val iconColorHex: String, // e.g., "#FF6200EE"
    val iconSymbolName: String, // e.g., "chat", "email", "link", "forum", etc.
    val isLocked: Boolean = false,
    val securityMode: String = "NONE", // "NONE", "BIOMETRIC", "PIN_PASS"
    val pinOrPasscodeHash: String = "",
    val createdTimestamp: Long = System.currentTimeMillis(),
    val lastLaunchedTimestamp: Long = System.currentTimeMillis(),
    val syncEnabled: Boolean = true,
    val batteryOptimized: Boolean = true,
    val notificationBadgeEnabled: Boolean = true,
    val customUserAgent: String = "",
    val notes: String = ""
)
