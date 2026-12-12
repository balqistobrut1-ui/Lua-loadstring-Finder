package com.example.data.model

enum class SourcePlatform(val displayName: String) {
    YOUTUBE("YouTube"),
    TIKTOK("TikTok"),
    MANUAL("Manual")
}

enum class ScriptOrigin(val label: String) {
    PINNED_COMMENT("Pinned Comment"),
    COMMENT("Komentar"),
    DESCRIPTION("Deskripsi Video"),
    CAPTION("Caption TikTok"),
    BIO_LINK("Bio / Link"),
    RAW_FETCH("Raw Link Fetch"),
    MANUAL_PASTE("Teks Manual")
}

data class ExtractedScript(
    val id: String,
    val code: String,
    val origin: ScriptOrigin,
    val originLabel: String,
    val author: String? = null,
    val likeCount: String? = null,
    val rawSourceUrl: String? = null,
    val isLoadstring: Boolean = true
)

data class ExternalScriptLink(
    val id: String,
    val url: String,
    val fetchableRawUrl: String?,
    val hostLabel: String,
    val originLabel: String
)

data class CommentSnippet(
    val id: String,
    val author: String,
    val text: String,
    val likes: String? = null,
    val isPinned: Boolean = false,
    val hasLuaOrLink: Boolean = false
)

data class ScanReport(
    val sourceUrl: String,
    val normalizedUrl: String,
    val platform: SourcePlatform,
    val videoId: String?,
    val title: String,
    val creator: String,
    val thumbnailUrl: String?,
    val descriptionText: String,
    val scripts: List<ExtractedScript>,
    val externalLinks: List<ExternalScriptLink>,
    val relevantComments: List<CommentSnippet>,
    val totalCommentsChecked: Int,
    val pipelineLogs: List<String>,
    val scannedAtMillis: Long = System.currentTimeMillis()
)

sealed interface ScanUiState {
    data object Idle : ScanUiState
    data class Scanning(
        val stepMessage: String,
        val progress: Float
    ) : ScanUiState
    data class Success(val report: ScanReport) : ScanUiState
    data class Error(
        val message: String,
        val suggestion: String
    ) : ScanUiState
}
