package com.example.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "saved_scripts")
data class SavedScriptEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val title: String,
    val code: String,
    val platform: String,
    val originLabel: String,
    val sourceUrl: String,
    val creator: String,
    val savedAtMillis: Long = System.currentTimeMillis()
)

@Entity(tableName = "scan_history")
data class ScanHistoryEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val sourceUrl: String,
    val platform: String,
    val title: String,
    val creator: String,
    val thumbnailUrl: String?,
    val scriptCount: Int,
    val linkCount: Int,
    val scannedAtMillis: Long = System.currentTimeMillis()
)
