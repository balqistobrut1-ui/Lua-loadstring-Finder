package com.example.data.parser

import com.example.data.model.ExternalScriptLink
import com.example.data.model.ExtractedScript
import com.example.data.model.ScriptOrigin
import java.net.URLDecoder
import java.nio.charset.StandardCharsets

object LuaScriptParser {

    // Pre-compiled regexes for lag-free scanning
    private val youtubeRedirectRegex = Regex("""https?://(?:www\.)?youtube\.com/redirect\?[^\s"'<>]+""")
    private val urlRegex = Regex("""https?://[^\s"'<>)\]]+""")
    private val loadstringStartRegex = Regex(
        """(?:--[^\n]*\n\s*)*(?:(?:getgenv|getrenv)\s*\(\s*\)\s*\.[A-Za-z0-9_]+\s*=[^\n]+\n\s*)*(?:loadstring|load)\s*\(""",
        setOf(RegexOption.IGNORE_CASE)
    )
    private val httpGetLineRegex = Regex(
        """(?:game\s*:\s*HttpGet(?:Async)?|HttpGet(?:Async)?)\s*\(\s*["']([^"']+)["'][^)]*\)""",
        setOf(RegexOption.IGNORE_CASE)
    )
    private val luaBlockHintRegex = Regex(
        """(?m)^(?:\s*(?:local\s+[A-Za-z_][A-Za-z0-9_]*\s*=|getgenv\s*\(\)|game\s*:\s*GetService|require\s*\(\s*\d+\s*\)|repeat\s+task\.wait|if\s+game\.PlaceId))[^\n]*(?:\n[^\n]{1,220}){0,12}"""
    )

    private val scriptHostingDomains = listOf(
        "pastebin.com",
        "raw.githubusercontent.com",
        "gist.githubusercontent.com",
        "gist.github.com",
        "github.com",
        "pastefy.app",
        "scriptblox.com",
        "rscripts.net",
        "luarmor.net",
        "api.luarmor.net",
        "rentry.co",
        "rentry.org",
        "hastebin.com",
        "controlc.com",
        "dpaste.com",
        "ghostbin.com",
        "linkvertise.com",
        "work.ink",
        "loot-link.com",
        "bit.ly",
        "tinyurl.com",
        "rebrand.ly",
        "sub2unlock",
        "mboost.me",
        "pastebin.fun"
    )

    data class ParseBundle(
        val scripts: List<ExtractedScript>,
        val links: List<ExternalScriptLink>
    )

    fun decodeHtmlAndRedirects(rawText: String): String {
        var text = rawText
            .replace("&amp;", "&")
            .replace("&quot;", "\"")
            .replace("&#39;", "'")
            .replace("&lt;", "<")
            .replace("&gt;", ">")
            .replace("\\u0026", "&")
            .replace("\\/", "/")

        // Unwrap YouTube /redirect?q=... links
        text = youtubeRedirectRegex.replace(text) { match ->
            val url = match.value
            val qParam = url.substringAfter("q=", "")
                .substringBefore("&")
            if (qParam.isNotBlank()) {
                runCatching {
                    URLDecoder.decode(qParam, StandardCharsets.UTF_8.name())
                }.getOrDefault(url)
            } else {
                url
            }
        }
        return text
    }

    fun extractFromText(
        rawText: String,
        origin: ScriptOrigin,
        originLabel: String = origin.label,
        author: String? = null,
        likeCount: String? = null
    ): ParseBundle {
        if (rawText.isBlank()) return ParseBundle(emptyList(), emptyList())

        val cleaned = decodeHtmlAndRedirects(rawText)
        val scripts = mutableListOf<ExtractedScript>()
        val seenCodes = HashSet<String>()

        // 1. Balanced-parenthesis scan for loadstring(...)() or load(...)()
        for (match in loadstringStartRegex.findAll(cleaned)) {
            val extracted = captureBalancedLoadstring(cleaned, match.range.first, match.range.last)
            if (extracted != null && extracted.length >= 16) {
                val normalized = extracted.trim()
                if (seenCodes.add(normalized)) {
                    val embeddedUrl = urlRegex.find(normalized)?.value
                    scripts += ExtractedScript(
                        id = "${origin.name}_${normalized.hashCode()}",
                        code = normalized,
                        origin = origin,
                        originLabel = originLabel,
                        author = author,
                        likeCount = likeCount,
                        rawSourceUrl = embeddedUrl,
                        isLoadstring = true
                    )
                }
            }
        }

        // 2. Standalone game:HttpGet("...") calls not already inside a captured loadstring
        for (match in httpGetLineRegex.findAll(cleaned)) {
            val fullCall = match.value.trim()
            val alreadyCaptured = seenCodes.any { it.contains(fullCall) }
            if (!alreadyCaptured) {
                val wrapped = "loadstring($fullCall)()"
                if (seenCodes.add(wrapped)) {
                    scripts += ExtractedScript(
                        id = "${origin.name}_http_${wrapped.hashCode()}",
                        code = wrapped,
                        origin = origin,
                        originLabel = originLabel,
                        author = author,
                        likeCount = likeCount,
                        rawSourceUrl = match.groupValues.getOrNull(1),
                        isLoadstring = true
                    )
                }
            }
        }

        // 3. Multi-line or inline Lua snippets (local / getgenv / game:GetService / require)
        for (match in luaBlockHintRegex.findAll(cleaned)) {
            val snippet = match.value.trim()
            val alreadyCaptured = seenCodes.any { it.contains(snippet) || snippet.contains(it) }
            if (!alreadyCaptured && looksLikeGenuineLua(snippet)) {
                if (seenCodes.add(snippet)) {
                    scripts += ExtractedScript(
                        id = "${origin.name}_lua_${snippet.hashCode()}",
                        code = snippet,
                        origin = origin,
                        originLabel = originLabel,
                        author = author,
                        likeCount = likeCount,
                        rawSourceUrl = urlRegex.find(snippet)?.value,
                        isLoadstring = snippet.contains("loadstring", ignoreCase = true)
                    )
                }
            }
        }

        // 4. Extract script-hosting URLs
        val links = mutableListOf<ExternalScriptLink>()
        val seenUrls = HashSet<String>()
        for (match in urlRegex.findAll(cleaned)) {
            val candidate = match.value.trimEnd('.', ',', ';', ')', ']', '"', '\'')
            val lower = candidate.lowercase()
            val matchedHost = scriptHostingDomains.firstOrNull { lower.contains(it) }
            val isLuaFile = lower.endsWith(".lua") || lower.endsWith(".txt")
            if ((matchedHost != null || isLuaFile) && seenUrls.add(candidate)) {
                val rawFetchable = toDirectRawUrl(candidate)
                links += ExternalScriptLink(
                    id = "link_${candidate.hashCode()}",
                    url = candidate,
                    fetchableRawUrl = rawFetchable,
                    hostLabel = matchedHost ?: extractHost(candidate),
                    originLabel = originLabel
                )
            }
        }

        return ParseBundle(scripts = scripts, links = links)
    }

    fun toDirectRawUrl(url: String): String? {
        val trimmed = url.trim()
        val lower = trimmed.lowercase()
        return when {
            lower.contains("raw.githubusercontent.com/") -> trimmed
            lower.contains("gist.githubusercontent.com/") -> trimmed
            lower.contains("pastebin.com/raw/") -> trimmed
            Regex("""https?://(?:www\.)?pastebin\.com/([A-Za-z0-9]{5,12})$""").matches(trimmed) -> {
                val id = trimmed.substringAfterLast("/")
                "https://pastebin.com/raw/$id"
            }
            lower.contains("pastefy.app/") && !lower.endsWith("/raw") -> {
                val clean = trimmed.substringBefore("?").trimEnd('/')
                "$clean/raw"
            }
            lower.contains("pastefy.app/") && lower.endsWith("/raw") -> trimmed
            lower.contains("github.com/") && lower.contains("/blob/") -> {
                trimmed
                    .replace("://github.com/", "://raw.githubusercontent.com/")
                    .replace("/blob/", "/")
            }
            lower.contains("rentry.co/") && !lower.endsWith("/raw") -> {
                "${trimmed.trimEnd('/')}/raw"
            }
            lower.endsWith(".lua") || lower.endsWith(".txt") -> trimmed
            else -> null
        }
    }

    private fun captureBalancedLoadstring(text: String, startIndex: Int, openParenIdx: Int): String? {
        if (openParenIdx < 0 || openParenIdx >= text.length || text[openParenIdx] != '(') return null

        var depth = 0
        var inSingleQuote = false
        var inDoubleQuote = false
        var escaped = false
        var i = openParenIdx
        val limit = (startIndex + 4000).coerceAtMost(text.length)

        while (i < limit) {
            val c = text[i]
            if (escaped) {
                escaped = false
            } else if (c == '\\' && (inSingleQuote || inDoubleQuote)) {
                escaped = true
            } else if (c == '"' && !inSingleQuote) {
                inDoubleQuote = !inDoubleQuote
            } else if (c == '\'' && !inDoubleQuote) {
                inSingleQuote = !inSingleQuote
            } else if (!inSingleQuote && !inDoubleQuote) {
                if (c == '(') depth++
                else if (c == ')') {
                    depth--
                    if (depth == 0) {
                        // Also capture trailing () if present, e.g. loadstring(...)()
                        var endIdx = i + 1
                        while (endIdx < limit && text[endIdx].isWhitespace()) endIdx++
                        if (endIdx + 1 < limit && text[endIdx] == '(' && text[endIdx + 1] == ')') {
                            return text.substring(startIndex, endIdx + 2)
                        }
                        return text.substring(startIndex, i + 1)
                    }
                }
            }
            i++
        }
        return null
    }

    private fun looksLikeGenuineLua(snippet: String): Boolean {
        val indicators = listOf(
            "game:", "getgenv", "HttpGet", "GetService", "loadstring",
            "task.wait", "Workspace", "Players", "LocalPlayer", "require(",
            "RemoteEvent", "FireServer"
        )
        return indicators.any { snippet.contains(it, ignoreCase = true) }
    }

    private fun extractHost(url: String): String {
        return url.removePrefix("https://")
            .removePrefix("http://")
            .substringBefore("/")
            .removePrefix("www.")
    }
}
