package com.example.data

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "saved_credentials")
data class SavedCredential(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
    val cloneId: Int, // references ClonedAppInstance.id (could add ForeignKey if desired, but simple ID is cleaner and robust)
    val label: String, // e.g., "Primary Login", "Work Account", "Test Profile"
    val username: String,
    val passwordDecryptedPlaceholder: String, // secure simulated or local autofill credential storage
    val localSettingsJson: String = "{}", // local settings key-values stored per clone
    val lastUpdatedTimestamp: Long = System.currentTimeMillis()
)
