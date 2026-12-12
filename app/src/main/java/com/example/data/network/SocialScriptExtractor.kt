package com.example.data.network

import com.example.data.model.CommentSnippet
import com.example.data.model.ExternalScriptLink
import com.example.data.model.ExtractedScript
import com.example.data.model.ScanReport
import com.example.data.model.ScriptOrigin
import com.example.data.model.SourcePlatform
import com.example.data.parser.LuaScriptParser
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.net.URLEncoder
import java.nio.charset.StandardCharsets
import java.util.concurrent.TimeUnit

class SocialScriptExtractor(
    private val client: OkHttpClient = defaultOkHttpClient()
) {

    companion object {
        private const val DESKTOP_UA =
            "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0 Safari/537.36"
        private const val MOBILE_UA =
            "Mozilla/5.0 (Linux; Android 14; Pixel 8) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0 Mobile Safari/537.36"
        private val JSON_MEDIA = "application/json; charset=utf-8".toMediaType()

        fun defaultOkHttpClient(): OkHttpClient {
            return OkHttpClient.Builder()
                .connectTimeout(15, TimeUnit.SECONDS)
                .readTimeout(20, TimeUnit.SECONDS)
                .followRedirects(true)
                .followSslRedirects(true)
                .build()
        }
    }

    suspend fun scanUrl(
        rawInputUrl: String,
        youtubeApiKey: String = "",
        autoFetchRawLinks: Boolean = true,
        onProgress: (message: String, progress: Float) -> Unit
    ): Result<ScanReport> = withContext(Dispatchers.IO) {
        runCatching {
            val normalizedInput = normalizeInputUrl(rawInputUrl)
                ?: throw IllegalArgumentException("Format link tidak valid. Masukkan link YouTube atau TikTok yang benar.")

            val logs = mutableListOf<String>()
            when (detectPlatform(normalizedInput)) {
                SourcePlatform.YOUTUBE -> {
                    extractFromYouTube(
                        url = normalizedInput,
                        youtubeApiKey = youtubeApiKey.trim(),
                        autoFetchRawLinks = autoFetchRawLinks,
                        logs = logs,
                        onProgress = onProgress
                    )
                }
                SourcePlatform.TIKTOK -> {
                    extractFromTikTok(
                        url = normalizedInput,
                        autoFetchRawLinks = autoFetchRawLinks,
                        logs = logs,
                        onProgress = onProgress
                    )
                }
                SourcePlatform.MANUAL -> {
                    // Check if user pasted a direct raw URL (e.g. pastebin/github raw)
                    val directRaw = LuaScriptParser.toDirectRawUrl(normalizedInput)
                    if (directRaw != null) {
                        onProgress("Mengambil file raw Lua langsung...", 0.5f)
                        val body = fetchText(directRaw)
                            ?: throw IllegalStateException("Gagal mengunduh konten dari link raw tersebut.")
                        val parsed = LuaScriptParser.extractFromText(
                            rawText = body,
                            origin = ScriptOrigin.RAW_FETCH,
                            originLabel = "Direct Raw File"
                        )
                        val scripts = parsed.scripts.ifEmpty {
                            listOf(
                                ExtractedScript(
                                    id = "raw_${body.hashCode()}",
                                    code = body.take(12_000),
                                    origin = ScriptOrigin.RAW_FETCH,
                                    originLabel = "Direct Raw File",
                                    rawSourceUrl = directRaw,
                                    isLoadstring = body.contains("loadstring", ignoreCase = true)
                                )
                            )
                        }
                        logs += "Direct raw URL diambil (${body.length} karakter)"
                        onProgress("Selesai!", 1f)
                        ScanReport(
                            sourceUrl = rawInputUrl,
                            normalizedUrl = directRaw,
                            platform = SourcePlatform.MANUAL,
                            videoId = null,
                            title = "Direct Raw Script",
                            creator = directRaw.substringAfter("://").substringBefore("/"),
                            thumbnailUrl = null,
                            descriptionText = body.take(600),
                            scripts = scripts,
                            externalLinks = parsed.links,
                            relevantComments = emptyList(),
                            totalCommentsChecked = 0,
                            pipelineLogs = logs
                        )
                    } else {
                        throw IllegalArgumentException(
                            "Link tidak dikenali sebagai YouTube, TikTok, atau Raw Script URL."
                        )
                    }
                }
            }
        }
    }

    suspend fun fetchRawScriptFromUrl(rawUrl: String): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            val direct = LuaScriptParser.toDirectRawUrl(rawUrl) ?: rawUrl
            val text = fetchText(direct)
                ?: throw IllegalStateException("Tidak dapat mengunduh konten dari $direct")
            if (text.trimStart().startsWith("<!DOCTYPE html", ignoreCase = true) ||
                text.trimStart().startsWith("<html", ignoreCase = true)
            ) {
                throw IllegalStateException("Link mengembalikan halaman HTML, bukan raw Lua.")
            }
            text
        }
    }

    fun parseManualText(rawText: String): ScanReport {
        val bundle = LuaScriptParser.extractFromText(
            rawText = rawText,
            origin = ScriptOrigin.MANUAL_PASTE,
            originLabel = "Tempelan Teks / Komentar"
        )
        return ScanReport(
            sourceUrl = "manual://paste",
            normalizedUrl = "manual://paste",
            platform = SourcePlatform.MANUAL,
            videoId = null,
            title = "Hasil Parse Teks Manual",
            creator = "Local Parser",
            thumbnailUrl = null,
            descriptionText = rawText.take(800),
            scripts = bundle.scripts,
            externalLinks = bundle.links,
            relevantComments = emptyList(),
            totalCommentsChecked = 1,
            pipelineLogs = listOf("Teks manual dipindai (${rawText.length} karakter)")
        )
    }

    private fun extractFromYouTube(
        url: String,
        youtubeApiKey: String,
        autoFetchRawLinks: Boolean,
        logs: MutableList<String>,
        onProgress: (String, Float) -> Unit
    ): ScanReport {
        onProgress("Mengenali ID video YouTube...", 0.12f)
        val videoId = extractYouTubeVideoId(url)
            ?: throw IllegalArgumentException("Video ID YouTube tidak ditemukan dari link ini.")
        val canonicalUrl = "https://www.youtube.com/watch?v=$videoId"
        logs += "Video ID terdeteksi: $videoId"

        onProgress("Mengambil deskripsi & metadata video...", 0.30f)
        val watchHtml = fetchText(
            url = "$canonicalUrl&hl=en",
            headers = mapOf(
                "User-Agent" to DESKTOP_UA,
                "Accept-Language" to "en-US,en;q=0.9",
                "Cookie" to "CONSENT=YES+cb.20210328-17-p0.en+FX+678"
            )
        )

        var title = "YouTube Video ($videoId)"
        var creator = "YouTube Creator"
        var thumbnailUrl: String? = "https://i.ytimg.com/vi/$videoId/hqdefault.jpg"
        var descriptionText = ""
        var innertubeApiKey: String? = null
        var clientVersion = "2.20250101.00.00"
        var commentContinuation: String? = null

        if (!watchHtml.isNullOrBlank()) {
            val playerJson = extractEmbeddedJson(watchHtml, "var ytInitialPlayerResponse = ")
                ?: extractEmbeddedJson(watchHtml, "ytInitialPlayerResponse = ")
            if (playerJson != null) {
                val videoDetails = playerJson.optJSONObject("videoDetails")
                if (videoDetails != null) {
                    title = videoDetails.optString("title", title)
                    creator = videoDetails.optString("author", creator)
                    descriptionText = videoDetails.optString("shortDescription", "")
                }
            }

            innertubeApiKey = Regex(""""INNERTUBE_API_KEY":"([^"]+)"""")
                .find(watchHtml)?.groupValues?.getOrNull(1)
            clientVersion = Regex(""""INNERTUBE_CLIENT_VERSION":"([^"]+)"""")
                .find(watchHtml)?.groupValues?.getOrNull(1) ?: clientVersion

            val initialData = extractEmbeddedJson(watchHtml, "var ytInitialData = ")
                ?: extractEmbeddedJson(watchHtml, "ytInitialData = ")
            if (initialData != null) {
                commentContinuation = findYouTubeCommentContinuation(initialData)
                if (descriptionText.isBlank()) {
                    descriptionText = findDescriptionFallback(initialData)
                }
            }
            logs += if (descriptionText.isNotBlank()) {
                "Deskripsi video diambil (${descriptionText.length} karakter)"
            } else {
                "Deskripsi video kosong atau terproteksi"
            }
        } else {
            logs += "Halaman watch YouTube tidak merespons, mencoba oEmbed..."
        }

        // oEmbed fallback for clean title/author
        if (title.startsWith("YouTube Video")) {
            val oembedJson = fetchText(
                "https://www.youtube.com/oembed?url=${encodeUrl(canonicalUrl)}&format=json"
            )
            if (!oembedJson.isNullOrBlank()) {
                runCatching {
                    val obj = JSONObject(oembedJson)
                    title = obj.optString("title", title)
                    creator = obj.optString("author_name", creator)
                    thumbnailUrl = obj.optString("thumbnail_url", thumbnailUrl ?: "")
                        .ifBlank { thumbnailUrl }
                }
            }
        }

        val allScripts = mutableListOf<ExtractedScript>()
        val allLinks = mutableListOf<ExternalScriptLink>()
        val seenScriptCodes = HashSet<String>()
        val seenLinkUrls = HashSet<String>()

        fun addBundle(bundle: LuaScriptParser.ParseBundle) {
            bundle.scripts.forEach { s ->
                if (seenScriptCodes.add(s.code)) allScripts += s
            }
            bundle.links.forEach { l ->
                if (seenLinkUrls.add(l.url)) allLinks += l
            }
        }

        // Parse Description
        addBundle(
            LuaScriptParser.extractFromText(
                rawText = descriptionText,
                origin = ScriptOrigin.DESCRIPTION,
                originLabel = "Deskripsi Video",
                author = creator
            )
        )

        // Fetch YouTube Comments (Innertube + optional official API v3)
        onProgress("Memeriksa pinned comment & komentar teratas...", 0.58f)
        val comments = mutableListOf<CommentSnippet>()

        if (youtubeApiKey.isNotBlank()) {
            val apiComments = fetchYouTubeDataApiComments(videoId, youtubeApiKey, logs)
            comments += apiComments
        }

        if (comments.isEmpty() && !innertubeApiKey.isNullOrBlank() && !commentContinuation.isNullOrBlank()) {
            val innertubeComments = fetchYouTubeInnertubeComments(
                apiKey = innertubeApiKey,
                clientVersion = clientVersion,
                continuationToken = commentContinuation,
                logs = logs
            )
            comments += innertubeComments
        } else if (comments.isEmpty()) {
            logs += "Token komentar YouTube tidak tersedia pada response awal"
        }

        val relevantComments = mutableListOf<CommentSnippet>()
        for (comment in comments) {
            val origin = if (comment.isPinned) ScriptOrigin.PINNED_COMMENT else ScriptOrigin.COMMENT
            val label = if (comment.isPinned) "Pinned Comment" else "Komentar (${comment.author})"
            val bundle = LuaScriptParser.extractFromText(
                rawText = comment.text,
                origin = origin,
                originLabel = label,
                author = comment.author,
                likeCount = comment.likes
            )
            val hasFindings = bundle.scripts.isNotEmpty() || bundle.links.isNotEmpty()
            if (hasFindings || comment.isPinned) {
                relevantComments += comment.copy(hasLuaOrLink = hasFindings)
            }
            addBundle(bundle)
        }

        // Optionally auto-fetch direct raw links (pastebin/raw github/pastefy)
        if (autoFetchRawLinks && allLinks.isNotEmpty()) {
            onProgress("Mengambil kode raw dari link komentar/deskripsi...", 0.84f)
            autoFetchDirectLinks(allLinks, allScripts, seenScriptCodes, logs)
        }

        onProgress("Menyusun hasil ekstraksi...", 1f)
        return ScanReport(
            sourceUrl = url,
            normalizedUrl = canonicalUrl,
            platform = SourcePlatform.YOUTUBE,
            videoId = videoId,
            title = title,
            creator = creator,
            thumbnailUrl = thumbnailUrl,
            descriptionText = descriptionText,
            scripts = allScripts,
            externalLinks = allLinks,
            relevantComments = relevantComments,
            totalCommentsChecked = comments.size,
            pipelineLogs = logs
        )
    }

    private fun fetchYouTubeDataApiComments(
        videoId: String,
        apiKey: String,
        logs: MutableList<String>
    ): List<CommentSnippet> {
        val result = mutableListOf<CommentSnippet>()
        val endpoint =
            "https://www.googleapis.com/youtube/v3/commentThreads?part=snippet,replies&videoId=$videoId&maxResults=60&order=relevance&textFormat=plainText&key=$apiKey"
        val jsonText = fetchText(endpoint)
        if (jsonText.isNullOrBlank()) {
            logs += "YouTube Data API v3 tidak merespons, fallback ke Innertube..."
            return emptyList()
        }
        runCatching {
            val root = JSONObject(jsonText)
            val items = root.optJSONArray("items") ?: return emptyList()
            for (i in 0 until items.length()) {
                val item = items.optJSONObject(i) ?: continue
                val top = item.optJSONObject("snippet")?.optJSONObject("topLevelComment")?.optJSONObject("snippet")
                    ?: continue
                val text = top.optString("textOriginal", top.optString("textDisplay", ""))
                val author = top.optString("authorDisplayName", "User")
                val likes = top.optInt("likeCount", 0).let { if (it > 0) "$it likes" else null }
                result += CommentSnippet(
                    id = "yt_api_$i",
                    author = author,
                    text = text,
                    likes = likes,
                    isPinned = i == 0
                )

                val replies = item.optJSONObject("replies")?.optJSONArray("comments")
                if (replies != null) {
                    for (r in 0 until replies.length()) {
                        val rep = replies.optJSONObject(r)?.optJSONObject("snippet") ?: continue
                        result += CommentSnippet(
                            id = "yt_api_${i}_$r",
                            author = rep.optString("authorDisplayName", "Reply"),
                            text = rep.optString("textOriginal", ""),
                            likes = null,
                            isPinned = false
                        )
                    }
                }
            }
            logs += "YouTube Data API v3 mengambil ${result.size} komentar"
        }.onFailure {
            logs += "Gagal parsing YouTube Data API v3: ${it.message}"
        }
        return result
    }

    private fun fetchYouTubeInnertubeComments(
        apiKey: String,
        clientVersion: String,
        continuationToken: String,
        logs: MutableList<String>
    ): List<CommentSnippet> {
        val collected = mutableListOf<CommentSnippet>()
        var currentToken: String? = continuationToken
        var attempts = 0

        while (!currentToken.isNullOrBlank() && attempts < 2 && collected.size < 40) {
            attempts++
            val responseJson = postInnertubeNext(apiKey, clientVersion, currentToken) ?: break
            val parsedBatch = parseInnertubeCommentsResponse(responseJson)
            collected += parsedBatch.comments
            currentToken = if (parsedBatch.comments.isEmpty()) parsedBatch.nextToken else null
        }

        logs += "Innertube memeriksa ${collected.size} komentar YouTube"
        return collected
    }

    private fun postInnertubeNext(
        apiKey: String,
        clientVersion: String,
        continuation: String
    ): JSONObject? {
        val payload = JSONObject().apply {
            put("context", JSONObject().apply {
                put("client", JSONObject().apply {
                    put("clientName", "WEB")
                    put("clientVersion", clientVersion)
                    put("hl", "en")
                    put("gl", "US")
                })
            })
            put("continuation", continuation)
        }

        val request = Request.Builder()
            .url("https://www.youtube.com/youtubei/v1/next?key=$apiKey")
            .post(payload.toString().toRequestBody(JSON_MEDIA))
            .header("User-Agent", DESKTOP_UA)
            .header("Content-Type", "application/json")
            .header("Origin", "https://www.youtube.com")
            .build()

        return runCatching {
            client.newCall(request).execute().use { resp ->
                if (!resp.isSuccessful) return null
                val body = resp.body?.string() ?: return null
                JSONObject(body)
            }
        }.getOrNull()
    }

    private data class InnertubeBatch(
        val comments: List<CommentSnippet>,
        val nextToken: String?
    )

    private fun parseInnertubeCommentsResponse(root: JSONObject): InnertubeBatch {
        val comments = mutableListOf<CommentSnippet>()
        val seenTexts = HashSet<String>()
        var nextToken: String? = null

        // Modern YouTube schema: frameworkUpdates.entityBatchUpdate.mutations[].payload.commentEntityPayload
        val mutations = root.optJSONObject("frameworkUpdates")
            ?.optJSONObject("entityBatchUpdate")
            ?.optJSONArray("mutations")
        if (mutations != null) {
            for (i in 0 until mutations.length()) {
                val payload = mutations.optJSONObject(i)?.optJSONObject("payload") ?: continue
                val commentPayload = payload.optJSONObject("commentEntityPayload") ?: continue
                val properties = commentPayload.optJSONObject("properties") ?: continue
                val content = properties.optJSONObject("content")?.optString("content", "") ?: ""
                if (content.isNotBlank() && seenTexts.add(content)) {
                    val author = commentPayload.optJSONObject("author")
                        ?.optString("displayName", "YouTube User")
                        ?: "YouTube User"
                    val likes = commentPayload.optJSONObject("toolbar")
                        ?.optString("likeCountNotliked", "")
                        ?.ifBlank { null }
                    comments += CommentSnippet(
                        id = "yt_in_mod_$i",
                        author = author,
                        text = content,
                        likes = likes,
                        isPinned = i == 0
                    )
                }
            }
        }

        // Legacy & continuation token scan inside onResponseReceivedEndpoints
        val endpoints = root.optJSONArray("onResponseReceivedEndpoints")
        if (endpoints != null) {
            for (i in 0 until endpoints.length()) {
                val ep = endpoints.optJSONObject(i) ?: continue
                val items = ep.optJSONObject("reloadContinuationItemsCommand")?.optJSONArray("continuationItems")
                    ?: ep.optJSONObject("appendContinuationItemsAction")?.optJSONArray("continuationItems")
                    ?: continue

                for (j in 0 until items.length()) {
                    val item = items.optJSONObject(j) ?: continue
                    // Check continuationItemRenderer for sub-token
                    val contToken = item.optJSONObject("continuationItemRenderer")
                        ?.optJSONObject("continuationEndpoint")
                        ?.optJSONObject("continuationCommand")
                        ?.optString("token", "")
                    if (!contToken.isNullOrBlank() && nextToken == null) {
                        nextToken = contToken
                    }

                    // Legacy commentThreadRenderer
                    val thread = item.optJSONObject("commentThreadRenderer") ?: continue
                    val commentRenderer = thread.optJSONObject("comment")?.optJSONObject("commentRenderer")
                    if (commentRenderer != null) {
                        val content = readRunsText(commentRenderer.optJSONObject("contentText"))
                        if (content.isNotBlank() && seenTexts.add(content)) {
                            val author = readRunsText(commentRenderer.optJSONObject("authorText"))
                                .ifBlank { "YouTube User" }
                            val isPinned = commentRenderer.has("pinnedCommentBadge")
                            val likes = commentRenderer.optJSONObject("voteCount")
                                ?.optString("simpleText", "")
                                ?.ifBlank { null }
                            comments += CommentSnippet(
                                id = "yt_in_leg_${i}_$j",
                                author = author,
                                text = content,
                                likes = likes,
                                isPinned = isPinned
                            )
                        }
                    }

                    // Continuation inside commentThreadRenderer (sometimes holds sort menu or initial token)
                    val sortToken = thread.optJSONObject("commentViewModel")
                        ?.optJSONObject("commentViewModel")
                        ?.optString("pinnedText", "")
                    if (sortToken != null && sortToken.isNotBlank() && comments.isNotEmpty()) {
                        val first = comments.first()
                        if (!first.isPinned) {
                            comments[0] = first.copy(isPinned = true)
                        }
                    }
                }
            }
        }

        return InnertubeBatch(comments = comments, nextToken = nextToken)
    }

    private fun extractFromTikTok(
        url: String,
        autoFetchRawLinks: Boolean,
        logs: MutableList<String>,
        onProgress: (String, Float) -> Unit
    ): ScanReport {
        onProgress("Melacak link TikTok & redirect...", 0.15f)
        val resolvedUrl = resolveFinalUrl(url) ?: url
        val videoId = extractTikTokVideoId(resolvedUrl)
        logs += "URL TikTok teresolusi: $resolvedUrl"

        var title = "TikTok Script Video"
        var creator = extractTikTokCreator(resolvedUrl) ?: "TikTok Creator"
        var thumbnailUrl: String? = null
        var captionText = ""

        onProgress("Mengambil caption & metadata TikTok...", 0.35f)
        // 1. Official TikTok oEmbed endpoint (reliable, no key needed)
        val oembedRaw = fetchText(
            "https://www.tiktok.com/oembed?url=${encodeUrl(resolvedUrl)}"
        )
        if (!oembedRaw.isNullOrBlank()) {
            runCatching {
                val obj = JSONObject(oembedRaw)
                val oTitle = obj.optString("title", "")
                if (oTitle.isNotBlank()) {
                    captionText = oTitle
                    title = oTitle.take(80)
                }
                val oAuthor = obj.optString("author_name", "")
                if (oAuthor.isNotBlank()) creator = oAuthor
                val oThumb = obj.optString("thumbnail_url", "")
                if (oThumb.isNotBlank()) thumbnailUrl = oThumb
                logs += "TikTok oEmbed berhasil diambil"
            }
        }

        // 2. HTML Rehydration / OpenGraph inspection
        val html = fetchText(
            url = resolvedUrl,
            headers = mapOf(
                "User-Agent" to DESKTOP_UA,
                "Accept" to "text/html,application/xhtml+xml,application/xml;q=0.9,*/*;q=0.8",
                "Accept-Language" to "en-US,en;q=0.9"
            )
        )
        if (!html.isNullOrBlank()) {
            val ogDesc = Regex("""<meta\s+(?:property|name)="og:description"\s+content="([^"]*)"""")
                .find(html)?.groupValues?.getOrNull(1)
            if (!ogDesc.isNullOrBlank() && ogDesc.length > captionText.length) {
                captionText = LuaScriptParser.decodeHtmlAndRedirects(ogDesc)
            }
            val rehydration = extractScriptTagJson(html, "__UNIVERSAL_DATA_FOR_REHYDRATION__")
            if (rehydration != null) {
                val itemStruct = rehydration
                    .optJSONObject("__DEFAULT_SCOPE__")
                    ?.optJSONObject("webapp.video-detail")
                    ?.optJSONObject("itemInfo")
                    ?.optJSONObject("itemStruct")
                if (itemStruct != null) {
                    val desc = itemStruct.optString("desc", "")
                    if (desc.isNotBlank()) captionText = desc
                    val authorObj = itemStruct.optJSONObject("author")
                    if (authorObj != null) {
                        val uniqueId = authorObj.optString("uniqueId", "")
                        val signature = authorObj.optString("signature", "")
                        if (uniqueId.isNotBlank()) creator = "@$uniqueId"
                        if (signature.isNotBlank()) {
                            captionText = "$captionText\n\nBio: $signature"
                        }
                    }
                    logs += "Data rehydration TikTok berhasil diurai"
                }
            }
        }

        val allScripts = mutableListOf<ExtractedScript>()
        val allLinks = mutableListOf<ExternalScriptLink>()
        val seenScriptCodes = HashSet<String>()
        val seenLinkUrls = HashSet<String>()

        fun addBundle(bundle: LuaScriptParser.ParseBundle) {
            bundle.scripts.forEach { if (seenScriptCodes.add(it.code)) allScripts += it }
            bundle.links.forEach { if (seenLinkUrls.add(it.url)) allLinks += it }
        }

        addBundle(
            LuaScriptParser.extractFromText(
                rawText = captionText,
                origin = ScriptOrigin.CAPTION,
                originLabel = "Caption / Bio TikTok",
                author = creator
            )
        )

        // 3. TikTok public comment list endpoint (best-effort)
        onProgress("Memeriksa komentar publik TikTok...", 0.62f)
        val comments = mutableListOf<CommentSnippet>()
        if (!videoId.isNullOrBlank()) {
            val commentResp = fetchText(
                url = "https://www.tiktok.com/api/comment/list/?aweme_id=$videoId&count=40&cursor=0",
                headers = mapOf(
                    "User-Agent" to MOBILE_UA,
                    "Referer" to resolvedUrl,
                    "Accept" to "application/json"
                )
            )
            if (!commentResp.isNullOrBlank() && commentResp.trimStart().startsWith("{")) {
                runCatching {
                    val obj = JSONObject(commentResp)
                    val arr = obj.optJSONArray("comments")
                    if (arr != null && arr.length() > 0) {
                        for (i in 0 until arr.length()) {
                            val c = arr.optJSONObject(i) ?: continue
                            val text = c.optString("text", "")
                            if (text.isBlank()) continue
                            val user = c.optJSONObject("user")?.optString("nickname", "TikTok User")
                                ?: "TikTok User"
                            val digg = c.optInt("digg_count", 0).let { if (it > 0) "$it likes" else null }
                            val isPinned = c.optBoolean("stick_position", false) ||
                                c.optInt("stick_position", 0) == 1
                            comments += CommentSnippet(
                                id = "tt_c_$i",
                                author = user,
                                text = text,
                                likes = digg,
                                isPinned = isPinned
                            )
                        }
                        logs += "Berhasil membaca ${comments.size} komentar TikTok"
                    } else {
                        logs += "Endpoint komentar TikTok dibatasi anti-bot/login; caption & bio tetap dipindai"
                    }
                }
            } else {
                logs += "Komentar TikTok memerlukan sesi browser/CAPTCHA; gunakan Parse Teks Manual jika script ada di komentar"
            }
        }

        val relevantComments = mutableListOf<CommentSnippet>()
        for (comment in comments) {
            val origin = if (comment.isPinned) ScriptOrigin.PINNED_COMMENT else ScriptOrigin.COMMENT
            val label = if (comment.isPinned) "Pinned Comment" else "Komentar (${comment.author})"
            val bundle = LuaScriptParser.extractFromText(
                rawText = comment.text,
                origin = origin,
                originLabel = label,
                author = comment.author,
                likeCount = comment.likes
            )
            val hasFindings = bundle.scripts.isNotEmpty() || bundle.links.isNotEmpty()
            if (hasFindings || comment.isPinned) {
                relevantComments += comment.copy(hasLuaOrLink = hasFindings)
            }
            addBundle(bundle)
        }

        if (autoFetchRawLinks && allLinks.isNotEmpty()) {
            onProgress("Mengambil file raw dari tautan TikTok...", 0.85f)
            autoFetchDirectLinks(allLinks, allScripts, seenScriptCodes, logs)
        }

        onProgress("Selesai!", 1f)
        return ScanReport(
            sourceUrl = url,
            normalizedUrl = resolvedUrl,
            platform = SourcePlatform.TIKTOK,
            videoId = videoId,
            title = title.ifBlank { "TikTok Video" },
            creator = creator,
            thumbnailUrl = thumbnailUrl,
            descriptionText = captionText,
            scripts = allScripts,
            externalLinks = allLinks,
            relevantComments = relevantComments,
            totalCommentsChecked = comments.size,
            pipelineLogs = logs
        )
    }

    private fun autoFetchDirectLinks(
        links: List<ExternalScriptLink>,
        scripts: MutableList<ExtractedScript>,
        seenCodes: MutableSet<String>,
        logs: MutableList<String>
    ) {
        val fetchable = links.filter { it.fetchableRawUrl != null }.take(3)
        for (link in fetchable) {
            val rawUrl = link.fetchableRawUrl ?: continue
            val content = fetchText(rawUrl) ?: continue
            if (content.trimStart().startsWith("<")) continue
            val bundle = LuaScriptParser.extractFromText(
                rawText = content,
                origin = ScriptOrigin.RAW_FETCH,
                originLabel = "Raw Fetch (${link.hostLabel})",
                author = link.hostLabel
            )
            if (bundle.scripts.isNotEmpty()) {
                bundle.scripts.forEach { s ->
                    if (seenCodes.add(s.code)) scripts += s.copy(rawSourceUrl = rawUrl)
                }
                logs += "Raw Lua diambil dari ${link.hostLabel}"
            } else if (content.length in 16..15_000 && seenCodes.add(content.trim())) {
                scripts += ExtractedScript(
                    id = "raw_${rawUrl.hashCode()}",
                    code = content.trim(),
                    origin = ScriptOrigin.RAW_FETCH,
                    originLabel = "Raw File (${link.hostLabel})",
                    rawSourceUrl = rawUrl,
                    isLoadstring = content.contains("loadstring", ignoreCase = true)
                )
                logs += "File Lua penuh diambil dari ${link.hostLabel}"
            }
        }
    }

    private fun normalizeInputUrl(raw: String): String? {
        val urlMatch = Regex("""https?://[^\s]+""").find(raw.trim())?.value ?: raw.trim()
        if (urlMatch.isBlank()) return null
        return if (urlMatch.startsWith("http://") || urlMatch.startsWith("https://")) {
            urlMatch
        } else if (urlMatch.contains("youtube.com") || urlMatch.contains("youtu.be") || urlMatch.contains("tiktok.com")) {
            "https://$urlMatch"
        } else {
            null
        }
    }

    private fun detectPlatform(url: String): SourcePlatform {
        val lower = url.lowercase()
        return when {
            lower.contains("youtube.com") || lower.contains("youtu.be") -> SourcePlatform.YOUTUBE
            lower.contains("tiktok.com") -> SourcePlatform.TIKTOK
            else -> SourcePlatform.MANUAL
        }
    }

    private fun extractYouTubeVideoId(url: String): String? {
        val patterns = listOf(
            Regex("""(?:youtube\.com/watch\?(?:.*&)?v=|youtu\.be/|youtube\.com/shorts/|youtube\.com/live/|youtube\.com/embed/)([A-Za-z0-9_-]{11})""")
        )
        for (regex in patterns) {
            val match = regex.find(url)
            if (match != null) return match.groupValues[1]
        }
        return null
    }

    private fun extractTikTokVideoId(url: String): String? {
        return Regex("""/video/(\d+)""").find(url)?.groupValues?.getOrNull(1)
    }

    private fun extractTikTokCreator(url: String): String? {
        return Regex("""tiktok\.com/(@[^/?]+)""").find(url)?.groupValues?.getOrNull(1)
    }

    private fun resolveFinalUrl(url: String): String? {
        val request = Request.Builder()
            .url(url)
            .header("User-Agent", DESKTOP_UA)
            .build()
        return runCatching {
            client.newCall(request).execute().use { resp ->
                resp.request.url.toString()
            }
        }.getOrNull()
    }

    private fun fetchText(
        url: String,
        headers: Map<String, String> = mapOf("User-Agent" to DESKTOP_UA)
    ): String? {
        val builder = Request.Builder().url(url)
        headers.forEach { (k, v) -> builder.header(k, v) }
        return runCatching {
            client.newCall(builder.build()).execute().use { resp ->
                if (!resp.isSuccessful) return null
                resp.body?.string()
            }
        }.getOrNull()
    }

    private fun extractEmbeddedJson(html: String, marker: String): JSONObject? {
        val idx = html.indexOf(marker)
        if (idx == -1) return null
        val start = html.indexOf('{', idx + marker.length)
        if (start == -1) return null

        var depth = 0
        var inString = false
        var escaped = false
        var i = start
        val maxEnd = (start + 2_000_000).coerceAtMost(html.length)
        while (i < maxEnd) {
            val c = html[i]
            if (escaped) {
                escaped = false
            } else if (c == '\\' && inString) {
                escaped = true
            } else if (c == '"') {
                inString = !inString
            } else if (!inString) {
                if (c == '{') depth++
                else if (c == '}') {
                    depth--
                    if (depth == 0) {
                        val jsonSlice = html.substring(start, i + 1)
                        return runCatching { JSONObject(jsonSlice) }.getOrNull()
                    }
                }
            }
            i++
        }
        return null
    }

    private fun extractScriptTagJson(html: String, scriptId: String): JSONObject? {
        val marker = "id=\"$scriptId\""
        val idx = html.indexOf(marker)
        if (idx == -1) return null
        val gtIdx = html.indexOf('>', idx)
        if (gtIdx == -1) return null
        val endIdx = html.indexOf("</script>", gtIdx)
        if (endIdx == -1) return null
        val raw = html.substring(gtIdx + 1, endIdx).trim()
        return runCatching { JSONObject(raw) }.getOrNull()
    }

    private fun findYouTubeCommentContinuation(initialData: JSONObject): String? {
        // Recursive bounded BFS over JSONObject/JSONArray to locate comment continuation token
        val queue = ArrayDeque<Any>()
        queue.add(initialData)
        var visited = 0
        while (queue.isNotEmpty() && visited < 8000) {
            visited++
            when (val current = queue.removeFirst()) {
                is JSONObject -> {
                    val targetId = current.optString("targetId", "")
                    val panelId = current.optString("panelIdentifier", "")
                    if (targetId.contains("comments", ignoreCase = true) ||
                        panelId.contains("comments", ignoreCase = true)
                    ) {
                        val token = findFirstContinuationToken(current)
                        if (!token.isNullOrBlank()) return token
                    }
                    val sectionId = current.optString("sectionIdentifier", "")
                    if (sectionId.contains("comment", ignoreCase = true)) {
                        val token = findFirstContinuationToken(current)
                        if (!token.isNullOrBlank()) return token
                    }
                    val keys = current.keys()
                    while (keys.hasNext()) {
                        val key = keys.next()
                        if (key == "continuationCommand") {
                            val token = current.optJSONObject(key)?.optString("token", "")
                            if (!token.isNullOrBlank() && token.length > 30) {
                                // Only return generic continuation if it's inside comments
                                val raw = current.toString()
                                if (raw.contains("comment", ignoreCase = true)) return token
                            }
                        }
                        val child = current.opt(key)
                        if (child is JSONObject || child is JSONArray) queue.add(child)
                    }
                }
                is JSONArray -> {
                    for (i in 0 until current.length()) {
                        val child = current.opt(i)
                        if (child is JSONObject || child is JSONArray) queue.add(child)
                    }
                }
            }
        }
        return null
    }

    private fun findFirstContinuationToken(node: Any): String? {
        val queue = ArrayDeque<Any>()
        queue.add(node)
        var steps = 0
        while (queue.isNotEmpty() && steps < 600) {
            steps++
            when (val current = queue.removeFirst()) {
                is JSONObject -> {
                    val cmd = current.optJSONObject("continuationCommand")
                    if (cmd != null) {
                        val token = cmd.optString("token", "")
                        if (token.isNotBlank()) return token
                    }
                    val keys = current.keys()
                    while (keys.hasNext()) {
                        val child = current.opt(keys.next())
                        if (child is JSONObject || child is JSONArray) queue.add(child)
                    }
                }
                is JSONArray -> {
                    for (i in 0 until current.length()) {
                        val child = current.opt(i)
                        if (child is JSONObject || child is JSONArray) queue.add(child)
                    }
                }
            }
        }
        return null
    }

    private fun findDescriptionFallback(initialData: JSONObject): String {
        val raw = initialData.toString()
        val match = Regex(""""attributedDescriptionBodyText":\{"content":"((?:\\.|[^"\\])*)"""").find(raw)
        return match?.groupValues?.getOrNull(1)
            ?.replace("\\n", "\n")
            ?.replace("\\\"", "\"")
            ?: ""
    }

    private fun readRunsText(obj: JSONObject?): String {
        if (obj == null) return ""
        val simple = obj.optString("simpleText", "")
        if (simple.isNotBlank()) return simple
        val runs = obj.optJSONArray("runs") ?: return ""
        val sb = StringBuilder()
        for (i in 0 until runs.length()) {
            sb.append(runs.optJSONObject(i)?.optString("text", "") ?: "")
        }
        return sb.toString()
    }

    private fun encodeUrl(url: String): String {
        return URLEncoder.encode(url, StandardCharsets.UTF_8.name())
    }
}
