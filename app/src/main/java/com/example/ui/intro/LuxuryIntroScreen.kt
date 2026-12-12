package com.example.ui.intro

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.slideInVertically
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.Forum
import androidx.compose.material.icons.rounded.RocketLaunch
import androidx.compose.material.icons.rounded.Terminal
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.ui.components.LuxuryGlassCard
import com.example.ui.components.LuxuryGoldCyanGradient
import com.example.ui.components.LuxuryGradientButton
import com.example.ui.components.PlatformBadge
import com.example.ui.components.ScanningPulseBar
import com.example.ui.theme.ChampagneGold
import com.example.ui.theme.CodeString
import com.example.ui.theme.ElectricCyan
import com.example.ui.theme.EmeraldMint
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.ObsidianElevated
import com.example.ui.theme.ObsidianVoid
import com.example.ui.theme.OutfitFontFamily
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextSecondary
import com.example.ui.theme.VioletPulse
import kotlinx.coroutines.launch

private data class IntroSlide(
    val badge: String,
    val title: String,
    val subtitle: String,
    val icon: ImageVector
)

@Composable
fun LuxuryIntroScreen(
    onFinishIntro: () -> Unit,
    modifier: Modifier = Modifier
) {
    val slides = remember {
        listOf(
            IntroSlide(
                badge = "CYBER-LUXURY ENGINE",
                title = "Ekstrak Script Lua\nTanpa Ribet",
                subtitle = "Deteksi otomatis loadstring, HttpGet, dan tautan raw script langsung dari link YouTube & TikTok dalam hitungan detik.",
                icon = Icons.Rounded.AutoAwesome
            ),
            IntroSlide(
                badge = "DEEP THREAD CRAWLER",
                title = "Pindai Komentar,\nBio & Deskripsi",
                subtitle = "Menelusuri pinned comment, balasan komentar, deskripsi video, serta caption TikTok secara paralel dan super ringan.",
                icon = Icons.Rounded.Forum
            ),
            IntroSlide(
                badge = "VAULT & GITHUB CI/CD",
                title = "Syntax Highlight &\nAuto Build APK",
                subtitle = "Simpan koleksi script ke Vault offline, salin instan dengan pewarnaan Lua, dan build APK otomatis via GitHub Actions.",
                icon = Icons.Rounded.Terminal
            )
        )
    }

    val pagerState = rememberPagerState(pageCount = { slides.size })
    val scope = rememberCoroutineScope()
    var revealed by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        revealed = true
    }

    val infiniteTransition = rememberInfiniteTransition(label = "intro_ambient")
    val ringRotation by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 18000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "orbital_ring"
    )
    val glowScale by infiniteTransition.animateFloat(
        initialValue = 0.96f,
        targetValue = 1.04f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 2800, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "glow_scale"
    )

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(
                Brush.radialGradient(
                    colors = listOf(
                        Color(0xFF131D33),
                        ObsidianVoid
                    ),
                    radius = 1200f
                )
            )
            .statusBarsPadding()
            .navigationBarsPadding()
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 560.dp)
                .align(Alignment.Center)
                .padding(horizontal = 24.dp, vertical = 16.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // Top bar with Brand pill & Skip
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(ObsidianElevated.copy(alpha = 0.8f))
                        .border(1.dp, ChampagneGold.copy(alpha = 0.35f), CircleShape)
                        .padding(horizontal = 12.dp, vertical = 6.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(8.dp)
                            .clip(CircleShape)
                            .background(ChampagneGold)
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = "LUAPULSE",
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 1.6.sp
                        ),
                        color = ChampagneGold
                    )
                }

                TextButton(
                    onClick = onFinishIntro,
                    modifier = Modifier.testTag("intro_skip_button")
                ) {
                    Text(
                        text = stringResource(R.string.intro_skip),
                        color = TextSecondary,
                        style = MaterialTheme.typography.labelLarge
                    )
                }
            }

            Spacer(Modifier.height(12.dp))

            // Pager Content
            HorizontalPager(
                state = pagerState,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
            ) { page ->
                val slide = slides[page]
                AnimatedVisibility(
                    visible = revealed,
                    enter = fadeIn(tween(450)) + slideInVertically(
                        animationSpec = spring(dampingRatio = 0.85f),
                        initialOffsetY = { it / 10 }
                    )
                ) {
                    Column(
                        modifier = Modifier.fillMaxSize(),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center
                    ) {
                        // Hero Visual Showcase per Page
                        when (page) {
                            0 -> IntroHeroEmblem(
                                ringRotation = ringRotation,
                                glowScale = glowScale
                            )
                            1 -> IntroCrawlerVisual()
                            else -> IntroCodePreviewVisual()
                        }

                        Spacer(Modifier.height(28.dp))

                        // Luxury Badge
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .clip(RoundedCornerShape(50))
                                .background(ElectricCyan.copy(alpha = 0.1f))
                                .border(1.dp, ElectricCyan.copy(alpha = 0.35f), RoundedCornerShape(50))
                                .padding(horizontal = 14.dp, vertical = 6.dp)
                        ) {
                            Icon(
                                imageVector = slide.icon,
                                contentDescription = null,
                                tint = ElectricCyan,
                                modifier = Modifier.size(15.dp)
                            )
                            Spacer(Modifier.width(6.dp))
                            Text(
                                text = slide.badge,
                                style = MaterialTheme.typography.labelSmall.copy(letterSpacing = 1.2.sp),
                                color = ElectricCyan
                            )
                        }

                        Spacer(Modifier.height(16.dp))

                        // Metallic Gradient Title
                        Text(
                            text = slide.title,
                            style = TextStyle(
                                fontFamily = OutfitFontFamily,
                                fontWeight = FontWeight.Bold,
                                fontSize = 31.sp,
                                lineHeight = 37.sp,
                                brush = LuxuryGoldCyanGradient
                            ),
                            textAlign = TextAlign.Center
                        )

                        Spacer(Modifier.height(14.dp))

                        Text(
                            text = slide.subtitle,
                            style = MaterialTheme.typography.bodyLarge,
                            color = TextSecondary,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.padding(horizontal = 8.dp)
                        )
                    }
                }
            }

            // Pager Indicator + Next / Launch Button
            Row(
                modifier = Modifier.padding(vertical = 20.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                repeat(slides.size) { index ->
                    val isSelected = pagerState.currentPage == index
                    val width by animateDpAsState(
                        targetValue = if (isSelected) 28.dp else 8.dp,
                        animationSpec = spring(dampingRatio = 0.8f),
                        label = "dot_width"
                    )
                    Box(
                        modifier = Modifier
                            .height(8.dp)
                            .width(width)
                            .clip(CircleShape)
                            .background(
                                if (isSelected) ChampagneGold else TextMuted.copy(alpha = 0.35f)
                            )
                    )
                }
            }

            val isLastPage = pagerState.currentPage == slides.lastIndex
            LuxuryGradientButton(
                text = if (isLastPage) {
                    stringResource(R.string.intro_launch)
                } else {
                    stringResource(R.string.intro_next)
                },
                onClick = {
                    if (isLastPage) {
                        onFinishIntro()
                    } else {
                        scope.launch {
                            pagerState.animateScrollToPage(pagerState.currentPage + 1)
                        }
                    }
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag(if (isLastPage) "intro_launch_button" else "intro_next_button"),
                leadingIcon = {
                    Icon(
                        imageVector = if (isLastPage) {
                            Icons.Rounded.RocketLaunch
                        } else {
                            Icons.AutoMirrored.Rounded.ArrowForward
                        },
                        contentDescription = null,
                        tint = ObsidianVoid,
                        modifier = Modifier.size(18.dp)
                    )
                }
            )

            Spacer(Modifier.height(10.dp))
        }
    }
}

@Composable
private fun IntroHeroEmblem(
    ringRotation: Float,
    glowScale: Float
) {
    Box(
        modifier = Modifier.size(224.dp),
        contentAlignment = Alignment.Center
    ) {
        // Outer orbital metallic ring (GPU graphicsLayer only)
        Box(
            modifier = Modifier
                .size(216.dp)
                .graphicsLayer {
                    rotationZ = ringRotation
                    scaleX = glowScale
                    scaleY = glowScale
                }
                .border(
                    width = 1.5.dp,
                    brush = Brush.sweepGradient(
                        listOf(
                            ChampagneGold.copy(alpha = 0.85f),
                            Color.Transparent,
                            ElectricCyan.copy(alpha = 0.85f),
                            Color.Transparent
                        )
                    ),
                    shape = CircleShape
                )
        )

        // Inner hero artwork
        Image(
            painter = painterResource(id = R.drawable.img_intro_hero),
            contentDescription = "LuaPulse cyber luxury emblem",
            contentScale = ContentScale.Crop,
            modifier = Modifier
                .size(184.dp)
                .clip(CircleShape)
                .border(2.dp, ChampagneGold.copy(alpha = 0.55f), CircleShape)
        )
    }
}

@Composable
private fun IntroCrawlerVisual() {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 8.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        LuxuryGlassCard(
            highlightBorder = true,
            contentPadding = PaddingValues(14.dp)
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    PlatformBadge("YOUTUBE")
                    Text(
                        text = "Pinned Comment • 2.4K likes",
                        style = MaterialTheme.typography.labelSmall,
                        color = ChampagneGold
                    )
                }
                Text(
                    text = "loadstring(game:HttpGet(\"https://raw.../hub.lua\"))()",
                    style = TextStyle(
                        fontFamily = JetBrainsMonoFontFamily,
                        fontSize = 11.5.sp,
                        color = CodeString
                    )
                )
                ScanningPulseBar()
            }
        }

        LuxuryGlassCard(
            highlightBorder = false,
            contentPadding = PaddingValues(14.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                PlatformBadge("TIKTOK")
                Text(
                    text = "Caption + Komentar Terdeteksi",
                    style = MaterialTheme.typography.labelSmall,
                    color = EmeraldMint
                )
            }
        }
    }
}

@Composable
private fun IntroCodePreviewVisual() {
    LuxuryGlassCard(
        highlightBorder = true,
        modifier = Modifier.padding(horizontal = 8.dp),
        contentPadding = PaddingValues(16.dp)
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Rounded.Code,
                        contentDescription = null,
                        tint = ChampagneGold,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = "Vault & GitHub Actions",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
                Text(
                    text = "APK AUTO",
                    style = MaterialTheme.typography.labelSmall,
                    color = VioletPulse
                )
            }

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(ObsidianVoid)
                    .padding(12.dp)
            ) {
                Text(
                    text = "getgenv().AutoFarm = true\nloadstring(game:HttpGet(\n  \"https://pastebin.com/raw/x9K2m\"\n))()",
                    style = TextStyle(
                        fontFamily = JetBrainsMonoFontFamily,
                        fontSize = 12.sp,
                        lineHeight = 18.sp,
                        color = ElectricCyan
                    )
                )
            }
        }
    }
}
