package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.BookmarkBorder
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.ui.theme.ChampagneGold
import com.example.ui.theme.CodeBackground
import com.example.ui.theme.CodeComment
import com.example.ui.theme.CodeFunction
import com.example.ui.theme.CodeKeyword
import com.example.ui.theme.CodeNumber
import com.example.ui.theme.CodeString
import com.example.ui.theme.CodeTextStyle
import com.example.ui.theme.ElectricCyan
import com.example.ui.theme.EmeraldMint
import com.example.ui.theme.ObsidianCardBorder
import com.example.ui.theme.ObsidianElevated
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import kotlinx.coroutines.delay

object LuaSyntaxHighlighter {
    private val luaKeywords = setOf(
        "local", "function", "end", "if", "then", "else", "elseif",
        "for", "while", "do", "repeat", "until", "return", "break",
        "in", "and", "or", "not", "true", "false", "nil"
    )

    private val luaBuiltins = setOf(
        "loadstring", "load", "game", "HttpGet", "HttpGetAsync",
        "GetService", "getgenv", "getrenv", "require", "spawn",
        "task", "wait", "print", "warn", "pcall", "xpcall"
    )

    // Pre-compiled single-pass tokenizer regex to ensure zero lag in LazyColumn
    private val tokenRegex = Regex(
        """(--[^\n]*)|("(?:\\.|[^"\\])*"|'(?:\\.|[^'\\])*'|\[\[[\s\S]*?\]\])|\b(\d+(?:\.\d+)?)\b|\b([A-Za-z_][A-Za-z0-9_]*)\b"""
    )

    fun highlight(code: String): AnnotatedString {
        if (code.length > 15_000) {
            return AnnotatedString(code, spanStyle = SpanStyle(color = TextPrimary))
        }
        return buildAnnotatedString {
            append(code)
            addStyle(SpanStyle(color = TextPrimary), 0, code.length)

            for (match in tokenRegex.findAll(code)) {
                val start = match.range.first
                val end = match.range.last + 1
                when {
                    match.groups[1] != null -> {
                        addStyle(SpanStyle(color = CodeComment), start, end)
                    }
                    match.groups[2] != null -> {
                        addStyle(SpanStyle(color = CodeString), start, end)
                    }
                    match.groups[3] != null -> {
                        addStyle(SpanStyle(color = CodeNumber), start, end)
                    }
                    match.groups[4] != null -> {
                        val word = match.groups[4]!!.value
                        when {
                            word in luaBuiltins -> {
                                addStyle(
                                    SpanStyle(color = CodeFunction, fontWeight = FontWeight.SemiBold),
                                    start,
                                    end
                                )
                            }
                            word in luaKeywords -> {
                                addStyle(
                                    SpanStyle(color = CodeKeyword, fontWeight = FontWeight.Medium),
                                    start,
                                    end
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun LuaCodeCard(
    code: String,
    modifier: Modifier = Modifier,
    isSaved: Boolean = false,
    onCopy: () -> Unit,
    onShare: () -> Unit,
    onToggleSave: (() -> Unit)? = null
) {
    val highlighted = remember(code) { LuaSyntaxHighlighter.highlight(code) }
    val lineCount = remember(code) { code.count { it == '\n' } + 1 }
    val lineNumbers = remember(lineCount) {
        (1..lineCount.coerceAtMost(200)).joinToString("\n")
    }
    var justCopied by remember { mutableStateOf(false) }

    LaunchedEffect(justCopied) {
        if (justCopied) {
            delay(1600)
            justCopied = false
        }
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(CodeBackground)
            .border(1.dp, ObsidianCardBorder.copy(alpha = 0.7f), RoundedCornerShape(14.dp))
    ) {
        // Code Header Bar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(ObsidianElevated.copy(alpha = 0.6f))
                .padding(horizontal = 12.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(8.dp)
                        .clip(RoundedCornerShape(4.dp))
                        .background(ChampagneGold)
                )
                Spacer(Modifier.width(6.dp))
                Text(
                    text = "LUA • $lineCount baris",
                    style = MaterialTheme.typography.labelSmall,
                    color = ElectricCyan
                )
            }

            Row(verticalAlignment = Alignment.CenterVertically) {
                if (onToggleSave != null) {
                    IconButton(
                        onClick = onToggleSave,
                        modifier = Modifier
                            .size(40.dp)
                            .testTag("save_script_button")
                    ) {
                        Icon(
                            imageVector = if (isSaved) Icons.Rounded.Bookmark else Icons.Rounded.BookmarkBorder,
                            contentDescription = "Simpan script",
                            tint = if (isSaved) ChampagneGold else TextMuted,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
                IconButton(
                    onClick = onShare,
                    modifier = Modifier
                        .size(40.dp)
                        .testTag("share_script_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Share,
                        contentDescription = "Bagikan script",
                        tint = TextMuted,
                        modifier = Modifier.size(18.dp)
                    )
                }
                IconButton(
                    onClick = {
                        justCopied = true
                        onCopy()
                    },
                    modifier = Modifier
                        .size(40.dp)
                        .testTag("copy_script_button")
                ) {
                    Icon(
                        imageVector = if (justCopied) Icons.Rounded.Check else Icons.Rounded.ContentCopy,
                        contentDescription = "Salin script",
                        tint = if (justCopied) EmeraldMint else ChampagneGold,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        }

        // Scrollable Code Content
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(12.dp)
        ) {
            Text(
                text = lineNumbers,
                style = CodeTextStyle,
                color = TextMuted.copy(alpha = 0.5f),
                modifier = Modifier.padding(end = 12.dp)
            )
            Text(
                text = highlighted,
                style = CodeTextStyle
            )
        }
    }
}
