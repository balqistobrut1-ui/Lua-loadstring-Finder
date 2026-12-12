package com.example.data.local

import com.example.data.model.ExtractedScript
import com.example.data.model.ScanReport
import com.example.data.network.SocialScriptExtractor
import kotlinx.coroutines.flow.Flow

class ScriptRepository(
    private val extractor: SocialScriptExtractor,
    private val vaultDao: VaultDao,
    private val prefs: UserPreferencesRepository
) {
    val savedScripts: Flow<List<SavedScriptEntity>> = vaultDao.observeSavedScripts()
    val scanHistory: Flow<List<ScanHistoryEntity>> = vaultDao.observeScanHistory()
    val hasSeenIntro: Flow<Boolean> = prefs.hasSeenIntro
    val youtubeApiKey: Flow<String> = prefs.youtubeApiKey
    val autoFetchRaw: Flow<Boolean> = prefs.autoFetchRaw

    suspend fun scanLink(
        url: String,
        youtubeApiKey: String,
        autoFetchRaw: Boolean,
        onProgress: (String, Float) -> Unit
    ): Result<ScanReport> {
        val result = extractor.scanUrl(
            rawInputUrl = url,
            youtubeApiKey = youtubeApiKey,
            autoFetchRawLinks = autoFetchRaw,
            onProgress = onProgress
        )
        result.onSuccess { report ->
            vaultDao.insertHistory(
                ScanHistoryEntity(
                    sourceUrl = report.normalizedUrl,
                    platform = report.platform.name,
                    title = report.title,
                    creator = report.creator,
                    thumbnailUrl = report.thumbnailUrl,
                    scriptCount = report.scripts.size,
                    linkCount = report.externalLinks.size
                )
            )
        }
        return result
    }

    fun parseManualText(rawText: String): ScanReport {
        return extractor.parseManualText(rawText)
    }

    suspend fun fetchRawCode(rawUrl: String): Result<String> {
        return extractor.fetchRawScriptFromUrl(rawUrl)
    }

    suspend fun toggleSaveScript(script: ExtractedScript, report: ScanReport): Boolean {
        val currentlySaved = vaultDao.isCodeSaved(script.code)
        return if (currentlySaved) {
            vaultDao.deleteSavedScriptByCode(script.code)
            false
        } else {
            vaultDao.insertSavedScript(
                SavedScriptEntity(
                    title = report.title,
                    code = script.code,
                    platform = report.platform.name,
                    originLabel = script.originLabel,
                    sourceUrl = report.normalizedUrl,
                    creator = report.creator
                )
            )
            true
        }
    }

    suspend fun deleteSavedScript(id: Long) = vaultDao.deleteSavedScript(id)

    suspend fun deleteHistoryItem(id: Long) = vaultDao.deleteHistoryItem(id)

    suspend fun clearHistory() = vaultDao.clearHistory()

    suspend fun setIntroSeen(seen: Boolean) = prefs.setIntroSeen(seen)

    suspend fun setYoutubeApiKey(key: String) = prefs.setYoutubeApiKey(key)

    suspend fun setAutoFetchRaw(enabled: Boolean) = prefs.setAutoFetchRaw(enabled)
}
