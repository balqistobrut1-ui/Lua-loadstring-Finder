package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface VaultDao {
    @Query("SELECT * FROM saved_scripts ORDER BY savedAtMillis DESC")
    fun observeSavedScripts(): Flow<List<SavedScriptEntity>>

    @Query("SELECT EXISTS(SELECT 1 FROM saved_scripts WHERE code = :code)")
    suspend fun isCodeSaved(code: String): Boolean

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertSavedScript(entity: SavedScriptEntity)

    @Query("DELETE FROM saved_scripts WHERE id = :id")
    suspend fun deleteSavedScript(id: Long)

    @Query("DELETE FROM saved_scripts WHERE code = :code")
    suspend fun deleteSavedScriptByCode(code: String)

    @Query("SELECT * FROM scan_history ORDER BY scannedAtMillis DESC LIMIT 40")
    fun observeScanHistory(): Flow<List<ScanHistoryEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertHistory(entity: ScanHistoryEntity)

    @Query("DELETE FROM scan_history WHERE id = :id")
    suspend fun deleteHistoryItem(id: Long)

    @Query("DELETE FROM scan_history")
    suspend fun clearHistory()
}
