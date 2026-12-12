package com.example.ui.screens

import android.content.Intent
import android.net.Uri
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Clear
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.ContentPaste
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Forum
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material.icons.rounded.PushPin
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Terminal
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.example.R
import com.example.data.model.CommentSnippet
import com.example.data.model.ExternalScriptLink
import com.example.data.model.ExtractedScript
import com.example.data.model.ScanReport
import com.example.data.model.ScanUiState
import com.example.ui.components.LuaCodeCard
import com.example.ui.components.LuxuryGlassCard
import com.example.ui.components.LuxuryGoldCyanGradient
import com.example.ui.components.LuxuryGradientButton
import com.example.ui.components.PlatformBadge
import com.example.ui.components.ScanningPulseBar
import com.example.ui.theme.ChampagneGold
import com.example.ui.theme.CrimsonAlert
import com.example.ui.theme.ElectricCyan
import com.example.ui.theme.EmeraldMint
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.ObsidianCardBorder
import com.example.ui.theme.ObsidianElevated
import com.example.ui.theme.ObsidianSurface
import com.example.ui.theme.ObsidianVoid
import com.example.ui.theme.OutfitFontFamily
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextSecondary
import com.example.ui.theme.VioletPulse

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ScannerScreen(
    urlInput: String,
    scanState: ScanUiState,
    savedCodes: Set<String>,
    fetchingLinkIds: Set<String>,
    onUrlChange: (String) -> Unit,
    onScan: () -> Unit,
    onParseManualText: (String) -> Unit,
    onFetchRawLink: (linkId: String, rawUrl: String, hostLabel: String) -> Unit,
    onToggleSaveScript: (ExtractedScript, ScanReport) -> Unit,
    onReplayIntro: () -> Unit,
    onCopyMessage: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val clipboard = LocalClipboardManager.current
    val context = LocalContext.current
    var showManualSheet by rememberSaveable { mutableStateOf(false) }

    fun copyText(text: String, label: String) {
        clipboard.setText(AnnotatedString(text))
        onCopyMessage("$label disalin ke clipboard")
    }

    fun shareText(text: String) {
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_TEXT, text)
        }
        context.startActivity(Intent.createChooser(intent, "Bagikan Script Lua"))
    }

    fun openExternalUrl(url: String) {
        runCatching {
            context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
        }.onFailure {
            onCopyMessage("Tidak dapat membuka link di browser")
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(ObsidianVoid)
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 720.dp)
                .align(Alignment.TopCenter),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // 1. Cyber-Luxury Header Banner
            item(key = "header_banner") {
                ScannerHeaderCard(
                    onReplayIntro = onReplayIntro
                )
            }

            // 2. Link Input & Action Card
            item(key = "input_card") {
                LuxuryGlassCard(
                    highlightBorder = true,
                    contentPadding = PaddingValues(16.dp)
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        OutlinedTextField(
                            value = urlInput,
                            onValueChange = onUrlChange,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("url_input_field"),
                            placeholder = {
                                Text(
                                    text = stringResource(R.string.url_input_hint),
                                    color = TextMuted
                                )
                            },
                            leadingIcon = {
                                Icon(
                                    imageVector = Icons.Rounded.Link,
                                    contentDescription = null,
                                    tint = ChampagneGold
                                )
                            },
                            trailingIcon = {
                                if (urlInput.isNotEmpty()) {
                                    IconButton(
                                        onClick = { onUrlChange("") },
                                        modifier = Modifier.testTag("clear_url_button")
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.Clear,
                                            contentDescription = "Hapus link",
                                            tint = TextMuted
                                        )
                                    }
                                }
                            },
                            singleLine = true,
                            shape = RoundedCornerShape(14.dp),
                            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                            keyboardActions = KeyboardActions(onSearch = { onScan() }),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = ChampagneGold,
                                unfocusedBorderColor = ObsidianCardBorder,
                                focusedContainerColor = ObsidianVoid.copy(alpha = 0.7f),
                                unfocusedContainerColor = ObsidianVoid.copy(alpha = 0.5f),
                                cursorColor = ElectricCyan,
                                focusedTextColor = MaterialTheme.colorScheme.onSurface,
                                unfocusedTextColor = MaterialTheme.colorScheme.onSurface
                            )
                        )

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            OutlinedButton(
                                onClick = {
                                    val clip = clipboard.getText()?.text
                                    if (!clip.isNullOrBlank()) {
                                        onUrlChange(clip.trim())
                                    } else {
                                        onCopyMessage("Clipboard kosong")
                                    }
                                },
                                shape = RoundedCornerShape(14.dp),
                                border = BorderStroke(1.dp, ObsidianCardBorder),
                                colors = ButtonDefaults.outlinedButtonColors(
                                    containerColor = ObsidianVoid.copy(alpha = 0.6f),
                                    contentColor = ElectricCyan
                                ),
                                modifier = Modifier
                                    .height(52.dp)
                                    .testTag("paste_url_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.ContentPaste,
                                    contentDescription = "Tempel",
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(Modifier.width(6.dp))
                                Text(stringResource(R.string.action_paste))
                            }

                            LuxuryGradientButton(
                                text = stringResource(R.string.action_scan),
                                onClick = onScan,
                                enabled = scanState !is ScanUiState.Scanning,
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("scan_button"),
                                leadingIcon = {
                                    Icon(
                                        imageVector = Icons.Rounded.Search,
                                        contentDescription = null,
                                        tint = ObsidianVoid,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            )
                        }

                        // Secondary Manual Text Parser Trigger
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Cek komentar, deskripsi & bio otomatis",
                                style = MaterialTheme.typography.bodyMedium,
                                color = TextMuted
                            )
                            TextButton(
                                onClick = { showManualSheet = true },
                                modifier = Modifier.testTag("manual_parse_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Terminal,
                                    contentDescription = null,
                                    tint = ChampagneGold,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(Modifier.width(6.dp))
                                Text(
                                    text = stringResource(R.string.action_paste_raw),
                                    color = ChampagneGold,
                                    style = MaterialTheme.typography.labelLarge
                                )
                            }
                        }
                    }
                }
            }

            // 3. State-driven Result Content
            when (scanState) {
                is ScanUiState.Idle -> {
                    item(key = "idle_guide") {
                        IdleCapabilitiesCard()
                    }
                }

                is ScanUiState.Scanning -> {
                    item(key = "scanning_card") {
                        ScanningStatusCard(
                            stepMessage = scanState.stepMessage,
                            progress = scanState.progress
                        )
                    }
                }

                is ScanUiState.Error -> {
                    item(key = "error_card") {
                        ErrorReportCard(
                            message = scanState.message,
                            suggestion = scanState.suggestion,
                            onOpenManual = { showManualSheet = true }
                        )
                    }
                }

                is ScanUiState.Success -> {
                    val report = scanState.report

                    item(key = "report_summary_${report.scannedAtMillis}") {
                        VideoReportSummaryCard(
                            report = report,
                            onOpenUrl = { openExternalUrl(report.normalizedUrl) }
                        )
                    }

                    if (report.scripts.isEmpty() && report.externalLinks.isEmpty()) {
                        item(key = "empty_findings") {
                            EmptyFindingsCard(
                                platformName = report.platform.displayName,
                                onOpenBrowser = { openExternalUrl(report.normalizedUrl) },
                                onOpenManual = { showManualSheet = true }
                            )
                        }
                    }

                    if (report.scripts.isNotEmpty()) {
                        item(key = "scripts_section_header") {
                            SectionHeader(
                                title = "Script Loadstring / Lua Ditemukan (${report.scripts.size})",
                                accentColor = ChampagneGold
                            )
                        }

                        items(
                            items = report.scripts,
                            key = { "script_${it.id}_${it.code.hashCode()}" }
                        ) { script ->
                            ExtractedScriptItem(
                                script = script,
                                isSaved = savedCodes.contains(script.code),
                                onCopy = { copyText(script.code, "Script Lua") },
                                onShare = { shareText(script.code) },
                                onToggleSave = { onToggleSaveScript(script, report) }
                            )
                        }
                    }

                    if (report.externalLinks.isNotEmpty()) {
                        item(key = "links_section_header") {
                            SectionHeader(
                                title = "Link Host Script (${report.externalLinks.size})",
                                accentColor = ElectricCyan
                            )
                        }

                        items(
                            items = report.externalLinks,
                            key = { "link_${it.id}_${it.url.hashCode()}" }
                        ) { link ->
                            ExternalScriptLinkCard(
                                link = link,
                                isFetching = fetchingLinkIds.contains(link.id),
                                onFetchRaw = {
                                    link.fetchableRawUrl?.let { raw ->
                                        onFetchRawLink(link.id, raw, link.hostLabel)
                                    }
                                },
                                onCopyUrl = { copyText(link.url, "Link script") },
                                onOpenUrl = { openExternalUrl(link.url) }
                            )
                        }
                    }

                    if (report.relevantComments.isNotEmpty()) {
                        item(key = "comments_section_header") {
                            SectionHeader(
                                title = "Komentar Relevan (${report.relevantComments.size})",
                                accentColor = VioletPulse
                            )
                        }

                        items(
                            items = report.relevantComments,
                            key = { "comment_${it.id}" }
                        ) { comment ->
                            CommentSnippetCard(
                                comment = comment,
                                onCopyComment = { copyText(comment.text, "Komentar") }
                            )
                        }
                    }
                }
            }
        }
    }

    if (showManualSheet) {
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        var manualText by rememberSaveable { mutableStateOf("") }

        ModalBottomSheet(
            onDismissRequest = { showManualSheet = false },
            sheetState = sheetState,
            containerColor = ObsidianSurface,
            contentColor = MaterialTheme.colorScheme.onSurface
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    text = "Parse Komentar / Deskripsi Manual",
                    style = MaterialTheme.typography.titleLarge,
                    color = ChampagneGold
                )
                Text(
                    text = "Jika komentar TikTok/YouTube terkunci login atau CAPTCHA, salin teks komentarnya dari aplikasi lalu tempel di sini.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = TextSecondary
                )
                OutlinedTextField(
                    value = manualText,
                    onValueChange = { manualText = it },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(170.dp)
                        .testTag("manual_text_input"),
                    placeholder = {
                        Text(
                            text = "Tempel teks komentar atau loadstring(game:HttpGet(...))() di sini...",
                            color = TextMuted
                        )
                    },
                    shape = RoundedCornerShape(14.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = ElectricCyan,
                        unfocusedBorderColor = ObsidianCardBorder,
                        focusedContainerColor = ObsidianVoid,
                        unfocusedContainerColor = ObsidianVoid
                    )
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedButton(
                        onClick = {
                            val clip = clipboard.getText()?.text
                            if (!clip.isNullOrBlank()) manualText = clip
                        },
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(1.dp, ObsidianCardBorder),
                        modifier = Modifier.height(50.dp)
                    ) {
                        Text("Tempel Clipboard", color = ElectricCyan)
                    }
                    LuxuryGradientButton(
                        text = "Ekstrak Script",
                        onClick = {
                            showManualSheet = false
                            onParseManualText(manualText)
                        },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("manual_extract_submit")
                    )
                }
                Spacer(Modifier.height(16.dp))
            }
        }
    }
}

@Composable
private fun ScannerHeaderCard(onReplayIntro: () -> Unit) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(22.dp))
            .border(1.dp, ChampagneGold.copy(alpha = 0.28f), RoundedCornerShape(22.dp))
    ) {
        Image(
            painter = painterResource(id = R.drawable.img_scanner_banner),
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = Modifier
                .matchParentSize()
        )
        Box(
            modifier = Modifier
                .matchParentSize()
                .background(
                    Brush.horizontalGradient(
                        listOf(
                            ObsidianVoid.copy(alpha = 0.88f),
                            ObsidianVoid.copy(alpha = 0.65f)
                        )
                    )
                )
        )

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 18.dp, vertical = 16.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "LUAPULSE",
                    style = TextStyle(
                        fontFamily = OutfitFontFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 24.sp,
                        letterSpacing = 0.8.sp,
                        brush = LuxuryGoldCyanGradient
                    )
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    text = stringResource(R.string.scanner_subtitle),
                    style = MaterialTheme.typography.bodyMedium,
                    color = TextSecondary
                )
            }

            Spacer(Modifier.width(10.dp))

            Surface(
                onClick = onReplayIntro,
                shape = CircleShape,
                color = ObsidianElevated.copy(alpha = 0.85f),
                border = BorderStroke(1.dp, ChampagneGold.copy(alpha = 0.45f)),
                modifier = Modifier.testTag("replay_intro_button")
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Rounded.AutoAwesome,
                        contentDescription = stringResource(R.string.action_replay_intro),
                        tint = ChampagneGold,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(Modifier.width(5.dp))
                    Text(
                        text = "Intro",
                        style = MaterialTheme.typography.labelSmall,
                        color = ChampagneGold
                    )
                }
            }
        }
    }
}

@Composable
private fun IdleCapabilitiesCard() {
    LuxuryGlassCard(contentPadding = PaddingValues(18.dp)) {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Rounded.Bolt,
                    contentDescription = null,
                    tint = ElectricCyan,
                    modifier = Modifier.size(20.dp)
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    text = "Cara Kerja Multi-Layer Scanner",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }

            CapabilityRow(
                badge = "YOUTUBE",
                detail = "Memeriksa deskripsi video, pinned comment, komentar teratas (Innertube + API v3), serta unwrap link redirect YouTube."
            )
            CapabilityRow(
                badge = "TIKTOK",
                detail = "Melacak shortlink vt.tiktok.com, mengekstrak caption, bio kreator, oEmbed, dan komentar publik."
            )
            CapabilityRow(
                badge = "RAW",
                detail = "Otomatis mengubah Pastebin, Pastefy, & GitHub blob menjadi link raw lalu mengambil kode Lua lengkap."
            )
        }
    }
}

@Composable
private fun CapabilityRow(badge: String, detail: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.Top,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        PlatformBadge(badge)
        Text(
            text = detail,
            style = MaterialTheme.typography.bodyMedium,
            color = TextSecondary,
            modifier = Modifier.weight(1f)
        )
    }
}

@Composable
private fun ScanningStatusCard(stepMessage: String, progress: Float) {
    LuxuryGlassCard(highlightBorder = true, contentPadding = PaddingValues(18.dp)) {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = stepMessage,
                    style = MaterialTheme.typography.titleMedium,
                    color = ChampagneGold
                )
                Text(
                    text = "${(progress * 100).toInt()}%",
                    style = MaterialTheme.typography.labelSmall,
                    color = ElectricCyan
                )
            }
            ScanningPulseBar()
        }
    }
}

@Composable
private fun ErrorReportCard(
    message: String,
    suggestion: String,
    onOpenManual: () -> Unit
) {
    LuxuryGlassCard(contentPadding = PaddingValues(18.dp)) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Rounded.ErrorOutline,
                    contentDescription = null,
                    tint = CrimsonAlert,
                    modifier = Modifier.size(22.dp)
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    text = "Pemindaian Terkendala",
                    style = MaterialTheme.typography.titleMedium,
                    color = CrimsonAlert
                )
            }
            Text(text = message, style = MaterialTheme.typography.bodyLarge)
            Text(text = suggestion, style = MaterialTheme.typography.bodyMedium, color = TextSecondary)
            OutlinedButton(
                onClick = onOpenManual,
                shape = RoundedCornerShape(12.dp),
                border = BorderStroke(1.dp, ChampagneGold.copy(alpha = 0.5f))
            ) {
                Text("Buka Parse Teks Manual", color = ChampagneGold)
            }
        }
    }
}

@Composable
private fun VideoReportSummaryCard(
    report: ScanReport,
    onOpenUrl: () -> Unit
) {
    var showLogs by remember { mutableStateOf(false) }

    LuxuryGlassCard(highlightBorder = true, contentPadding = PaddingValues(14.dp)) {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (!report.thumbnailUrl.isNullOrBlank()) {
                    AsyncImage(
                        model = report.thumbnailUrl,
                        contentDescription = report.title,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .size(width = 96.dp, height = 64.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(ObsidianElevated)
                    )
                }
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        PlatformBadge(report.platform.name)
                        Text(
                            text = report.creator,
                            style = MaterialTheme.typography.labelSmall,
                            color = TextSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Text(
                        text = report.title,
                        style = MaterialTheme.typography.titleMedium,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                IconButton(onClick = onOpenUrl) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.OpenInNew,
                        contentDescription = stringResource(R.string.action_open_browser),
                        tint = ElectricCyan
                    )
                }
            }

            // Metrics Chips Row
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                StatChip("${report.scripts.size} Script", ChampagneGold, Modifier.weight(1f))
                StatChip("${report.externalLinks.size} Link", ElectricCyan, Modifier.weight(1f))
                StatChip("${report.totalCommentsChecked} Komen", VioletPulse, Modifier.weight(1f))
            }

            // Pipeline Logs Toggle
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(10.dp))
                    .clickable { showLogs = !showLogs }
                    .padding(horizontal = 4.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Detail Pipeline Ekstraksi (${report.pipelineLogs.size} log)",
                    style = MaterialTheme.typography.labelSmall,
                    color = TextMuted
                )
                Icon(
                    imageVector = if (showLogs) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                    contentDescription = null,
                    tint = TextMuted,
                    modifier = Modifier.size(18.dp)
                )
            }

            AnimatedVisibility(visible = showLogs) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .background(ObsidianVoid.copy(alpha = 0.7f))
                        .padding(10.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    report.pipelineLogs.forEach { log ->
                        Text(
                            text = "• $log",
                            style = TextStyle(
                                fontFamily = JetBrainsMonoFontFamily,
                                fontSize = 11.sp,
                                color = TextSecondary
                            )
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun StatChip(label: String, accent: Color, modifier: Modifier = Modifier) {
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(10.dp))
            .background(ObsidianVoid.copy(alpha = 0.65f))
            .border(1.dp, accent.copy(alpha = 0.35f), RoundedCornerShape(10.dp))
            .padding(vertical = 7.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
            color = accent
        )
    }
}

@Composable
private fun SectionHeader(title: String, accentColor: Color) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.padding(top = 4.dp)
    ) {
        Box(
            modifier = Modifier
                .size(width = 4.dp, height = 16.dp)
                .clip(RoundedCornerShape(2.dp))
                .background(accentColor)
        )
        Spacer(Modifier.width(8.dp))
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onSurface
        )
    }
}

@Composable
private fun ExtractedScriptItem(
    script: ExtractedScript,
    isSaved: Boolean,
    onCopy: () -> Unit,
    onShare: () -> Unit,
    onToggleSave: () -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.Code,
                    contentDescription = null,
                    tint = ChampagneGold,
                    modifier = Modifier.size(16.dp)
                )
                Text(
                    text = script.originLabel,
                    style = MaterialTheme.typography.labelLarge,
                    color = ChampagneGold
                )
            }
            if (!script.likeCount.isNullOrBlank()) {
                Text(
                    text = script.likeCount,
                    style = MaterialTheme.typography.labelSmall,
                    color = EmeraldMint
                )
            }
        }

        LuaCodeCard(
            code = script.code,
            isSaved = isSaved,
            onCopy = onCopy,
            onShare = onShare,
            onToggleSave = onToggleSave
        )
    }
}

@Composable
private fun ExternalScriptLinkCard(
    link: ExternalScriptLink,
    isFetching: Boolean,
    onFetchRaw: () -> Unit,
    onCopyUrl: () -> Unit,
    onOpenUrl: () -> Unit
) {
    LuxuryGlassCard(contentPadding = PaddingValues(14.dp)) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                PlatformBadge("RAW")
                Text(
                    text = "${link.hostLabel} • ${link.originLabel}",
                    style = MaterialTheme.typography.labelSmall,
                    color = TextSecondary
                )
            }

            Text(
                text = link.url,
                style = TextStyle(
                    fontFamily = JetBrainsMonoFontFamily,
                    fontSize = 12.sp,
                    color = ElectricCyan
                ),
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (link.fetchableRawUrl != null) {
                    OutlinedButton(
                        onClick = onFetchRaw,
                        enabled = !isFetching,
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, EmeraldMint.copy(alpha = 0.55f)),
                        modifier = Modifier.weight(1f)
                    ) {
                        if (isFetching) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(16.dp),
                                strokeWidth = 2.dp,
                                color = EmeraldMint
                            )
                        } else {
                            Icon(
                                imageVector = Icons.Rounded.Download,
                                contentDescription = null,
                                tint = EmeraldMint,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = stringResource(R.string.action_fetch_raw),
                            color = EmeraldMint
                        )
                    }
                }
                OutlinedButton(
                    onClick = onCopyUrl,
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, ObsidianCardBorder)
                ) {
                    Text("Salin URL", color = TextSecondary)
                }
                OutlinedButton(
                    onClick = onOpenUrl,
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, ElectricCyan.copy(alpha = 0.45f))
                ) {
                    Text("Buka", color = ElectricCyan)
                }
            }
        }
    }
}

@Composable
private fun CommentSnippetCard(
    comment: CommentSnippet,
    onCopyComment: () -> Unit
) {
    LuxuryGlassCard(
        highlightBorder = comment.isPinned,
        contentPadding = PaddingValues(14.dp)
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = if (comment.isPinned) Icons.Rounded.PushPin else Icons.Rounded.Forum,
                        contentDescription = null,
                        tint = if (comment.isPinned) ChampagneGold else VioletPulse,
                        modifier = Modifier.size(15.dp)
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = comment.author,
                        style = MaterialTheme.typography.labelLarge,
                        color = if (comment.isPinned) ChampagneGold else MaterialTheme.colorScheme.onSurface
                    )
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (!comment.likes.isNullOrBlank()) {
                        Text(
                            text = comment.likes,
                            style = MaterialTheme.typography.labelSmall,
                            color = TextMuted
                        )
                    }
                    TextButton(onClick = onCopyComment) {
                        Text("Salin", color = ElectricCyan)
                    }
                }
            }
            Text(
                text = comment.text,
                style = MaterialTheme.typography.bodyMedium,
                color = TextSecondary
            )
        }
    }
}

@Composable
private fun EmptyFindingsCard(
    platformName: String,
    onOpenBrowser: () -> Unit,
    onOpenManual: () -> Unit
) {
    LuxuryGlassCard(contentPadding = PaddingValues(18.dp)) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(
                text = "Belum Ada Loadstring Langsung di $platformName",
                style = MaterialTheme.typography.titleMedium,
                color = ChampagneGold
            )
            Text(
                text = "Beberapa kreator menaruh script di balasan komentar tersembunyi, link shortener, atau komentar yang dilindungi sesi login/CAPTCHA.",
                style = MaterialTheme.typography.bodyMedium,
                color = TextSecondary
            )
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedButton(
                    onClick = onOpenBrowser,
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, ElectricCyan.copy(alpha = 0.5f))
                ) {
                    Text("Buka Video", color = ElectricCyan)
                }
                OutlinedButton(
                    onClick = onOpenManual,
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, ChampagneGold.copy(alpha = 0.5f))
                ) {
                    Text("Parse Komentar Manual", color = ChampagneGold)
                }
            }
        }
    }
}
