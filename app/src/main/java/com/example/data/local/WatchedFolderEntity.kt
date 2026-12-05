package com.example.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "watched_folders")
data class WatchedFolderEntity(
    @PrimaryKey val treeUri: String,
    val displayName: String,
    val isEnabled: Boolean = true,
    val lastScannedAtMs: Long = 0L,
    val discoveredCount: Int = 0,
    val addedAtMs: Long = System.currentTimeMillis()
)
