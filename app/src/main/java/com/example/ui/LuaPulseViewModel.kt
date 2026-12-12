package com.example.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.local.AppDatabase
import com.example.data.local.SavedScriptEntity
import com.example.data.local.ScanHistoryEntity
import com.example.data.local.ScriptRepository
import com.example.data.local.UserPreferencesRepository
import com.example.data.model.ExtractedScript
import com.example.data.model.ScanReport
import com.example.data.model.ScanUiState
import com.example.data.model.ScriptOrigin
import com.example.data.network.SocialScriptExtractor
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class LuaPulseViewModel(application: Application) : AndroidViewModel(application) {

    private val repository: ScriptRepository

    init {
        val db = AppDatabase.getInstance(application)
        val prefs = UserPreferencesRepository(application)
        repository = ScriptRepository(
            extractor = SocialScriptExtractor(),
            vaultDao = db.vaultDao(),
            prefs = prefs
        )
    }

    private val _urlInput = MutableStateFlow("")
    val urlInput: StateFlow<String> = _urlInput.asStateFlow()

    private val _scanState = MutableStateFlow<ScanUiState>(ScanUiState.Idle)
    val scanState: StateFlow<ScanUiState> = _scanState.asStateFlow()

    private val _fetchingLinkIds = MutableStateFlow<Set<String>>(emptySet())
    val fetchingLinkIds: StateFlow<Set<String>> = _fetchingLinkIds.asStateFlow()

    private val _showIntroOverride = MutableStateFlow<Boolean?>(null)
    val showIntroOverride: StateFlow<Boolean?> = _showIntroOverride.asStateFlow()

    private val _snackbarEvents = MutableSharedFlow<String>(extraBufferCapacity = 4)
    val snackbarEvents = _snackbarEvents.asSharedFlow()

    val hasSeenIntro: StateFlow<Boolean?> = repository.hasSeenIntro
        .map<Boolean, Boolean?> { it }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    val youtubeApiKey: StateFlow<String> = repository.youtubeApiKey
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), "")

    val autoFetchRaw: StateFlow<Boolean> = repository.autoFetchRaw
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), true)

    val savedScripts: StateFlow<List<SavedScriptEntity>> = repository.savedScripts
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val savedCodesSet: StateFlow<Set<String>> = repository.savedScripts
        .map { list -> list.map { it.code }.toSet() }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptySet())

    val scanHistory: StateFlow<List<ScanHistoryEntity>> = repository.scanHistory
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private var scanJob: Job? = null

    fun onUrlInputChange(newValue: String) {
        _urlInput.value = newValue
    }

    fun startScan(customUrl: String? = null) {
        val target = (customUrl ?: _urlInput.value).trim()
        if (target.isBlank()) {
            _snackbarEvents.tryEmit("Masukkan atau tempel link YouTube / TikTok terlebih dahulu.")
            return
        }
        if (customUrl != null) {
            _urlInput.value = customUrl
        }

        scanJob?.cancel()
        scanJob = viewModelScope.launch {
            _scanState.value = ScanUiState.Scanning("Memulai analisis link...", 0.05f)
            val apiKey = repository.youtubeApiKey.first()
            val autoFetch = repository.autoFetchRaw.first()

            val result = repository.scanLink(
                url = target,
                youtubeApiKey = apiKey,
                autoFetchRaw = autoFetch
            ) { step, progress ->
                _scanState.value = ScanUiState.Scanning(step, progress)
            }

            result.fold(
                onSuccess = { report ->
                    _scanState.value = ScanUiState.Success(report)
                },
                onFailure = { err ->
                    _scanState.value = ScanUiState.Error(
                        message = err.message ?: "Gagal memindai link.",
                        suggestion = "Pastikan koneksi internet aktif, link valid (YouTube/TikTok), atau gunakan fitur Parse Teks Manual."
                    )
                }
            )
        }
    }

    fun parseManualText(rawText: String) {
        if (rawText.isBlank()) {
            _snackbarEvents.tryEmit("Teks kosong. Tempel komentar atau deskripsi yang berisi script.")
            return
        }
        val report = repository.parseManualText(rawText)
        _scanState.value = ScanUiState.Success(report)
    }

    fun fetchRawLinkIntoReport(linkId: String, rawUrl: String, hostLabel: String) {
        val current = _scanState.value as? ScanUiState.Success ?: return
        if (_fetchingLinkIds.value.contains(linkId)) return

        viewModelScope.launch {
            _fetchingLinkIds.value = _fetchingLinkIds.value + linkId
            val result = repository.fetchRawCode(rawUrl)
            _fetchingLinkIds.value = _fetchingLinkIds.value - linkId

            result.fold(
                onSuccess = { code ->
                    val newScript = ExtractedScript(
                        id = "fetched_${rawUrl.hashCode()}",
                        code = code.trim(),
                        origin = ScriptOrigin.RAW_FETCH,
                        originLabel = "Raw Fetch ($hostLabel)",
                        author = hostLabel,
                        rawSourceUrl = rawUrl,
                        isLoadstring = code.contains("loadstring", ignoreCase = true)
                    )
                    val updatedScripts = (current.report.scripts + newScript).distinctBy { it.code }
                    _scanState.value = ScanUiState.Success(
                        current.report.copy(scripts = updatedScripts)
                    )
                    _snackbarEvents.tryEmit("Raw script dari $hostLabel berhasil dimuat!")
                },
                onFailure = { err ->
                    _snackbarEvents.tryEmit(err.message ?: "Gagal mengambil raw script.")
                }
            )
        }
    }

    fun toggleSaveScript(script: ExtractedScript, report: ScanReport) {
        viewModelScope.launch {
            val saved = repository.toggleSaveScript(script, report)
            _snackbarEvents.tryEmit(
                if (saved) "Script disimpan ke Vault" else "Script dihapus dari Vault"
            )
        }
    }

    fun deleteSavedScript(id: Long) {
        viewModelScope.launch {
            repository.deleteSavedScript(id)
            _snackbarEvents.tryEmit("Dihapus dari Vault")
        }
    }

    fun deleteHistoryItem(id: Long) {
        viewModelScope.launch {
            repository.deleteHistoryItem(id)
        }
    }

    fun clearHistory() {
        viewModelScope.launch {
            repository.clearHistory()
            _snackbarEvents.tryEmit("Riwayat scan dibersihkan")
        }
    }

    fun finishIntro() {
        viewModelScope.launch {
            repository.setIntroSeen(true)
            _showIntroOverride.value = false
        }
    }

    fun replayIntro() {
        _showIntroOverride.value = true
    }

    fun saveYoutubeApiKey(key: String) {
        viewModelScope.launch {
            repository.setYoutubeApiKey(key)
            _snackbarEvents.tryEmit("API Key YouTube disimpan secara lokal")
        }
    }

    fun setAutoFetchRaw(enabled: Boolean) {
        viewModelScope.launch {
            repository.setAutoFetchRaw(enabled)
        }
    }

    fun notifyMessage(msg: String) {
        _snackbarEvents.tryEmit(msg)
    }
}
