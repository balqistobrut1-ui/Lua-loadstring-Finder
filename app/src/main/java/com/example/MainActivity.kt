package com.example

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Bookmarks
import androidx.compose.material.icons.outlined.Build
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.Terminal
import androidx.compose.material.icons.rounded.Bookmarks
import androidx.compose.material.icons.rounded.Build
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Terminal
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.example.ui.LuaPulseViewModel
import com.example.ui.intro.LuxuryIntroScreen
import com.example.ui.screens.GitHubCiSettingsScreen
import com.example.ui.screens.HistoryScreen
import com.example.ui.screens.ScannerScreen
import com.example.ui.screens.VaultScreen
import com.example.ui.theme.ChampagneGold
import com.example.ui.theme.ObsidianElevated
import com.example.ui.theme.ObsidianSurface
import com.example.ui.theme.ObsidianVoid
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.LuaPulseTheme

const val ROUTE_SCANNER = "scanner"
const val ROUTE_VAULT = "vault"
const val ROUTE_HISTORY = "history"
const val ROUTE_GITHUB_CI = "github_ci"

private data class NavTab(
    val route: String,
    val labelRes: Int,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val testTag: String
)

private val navTabs = listOf(
    NavTab(ROUTE_SCANNER, R.string.nav_scanner, Icons.Rounded.Terminal, Icons.Outlined.Terminal, "tab_scanner"),
    NavTab(ROUTE_VAULT, R.string.nav_vault, Icons.Rounded.Bookmarks, Icons.Outlined.Bookmarks, "tab_vault"),
    NavTab(ROUTE_HISTORY, R.string.nav_history, Icons.Rounded.History, Icons.Outlined.History, "tab_history"),
    NavTab(ROUTE_GITHUB_CI, R.string.nav_github_ci, Icons.Rounded.Build, Icons.Outlined.Build, "tab_github_ci")
)

class MainActivity : ComponentActivity() {

    private val viewModel: LuaPulseViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        handleIncomingShareIntent(intent)

        setContent {
            LuaPulseTheme {
                LuaPulseAppRoot(viewModel = viewModel)
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        handleIncomingShareIntent(intent)
    }

    private fun handleIncomingShareIntent(intent: Intent?) {
        if (intent?.action == Intent.ACTION_SEND && intent.type == "text/plain") {
            val sharedText = intent.getStringExtra(Intent.EXTRA_TEXT)
            if (!sharedText.isNullOrBlank()) {
                viewModel.finishIntro()
                viewModel.startScan(sharedText)
            }
        }
    }
}

@Composable
fun LuaPulseAppRoot(viewModel: LuaPulseViewModel) {
    val hasSeenIntro by viewModel.hasSeenIntro.collectAsStateWithLifecycle()
    val introOverride by viewModel.showIntroOverride.collectAsStateWithLifecycle()

    // Wait briefly until DataStore emits initial value to avoid intro flash
    if (hasSeenIntro == null) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(ObsidianVoid)
        )
        return
    }

    val shouldShowIntro = introOverride ?: (hasSeenIntro == false)

    Crossfade(
        targetState = shouldShowIntro,
        animationSpec = tween(durationMillis = 320),
        label = "intro_to_main"
    ) { showIntro ->
        if (showIntro) {
            LuxuryIntroScreen(
                onFinishIntro = { viewModel.finishIntro() }
            )
        } else {
            LuaPulseWorkspace(viewModel = viewModel)
        }
    }
}

@Composable
private fun LuaPulseWorkspace(viewModel: LuaPulseViewModel) {
    val navController = rememberNavController()
    val navBackStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = navBackStackEntry?.destination?.route ?: ROUTE_SCANNER
    val snackbarHostState = remember { SnackbarHostState() }

    val urlInput by viewModel.urlInput.collectAsStateWithLifecycle()
    val scanState by viewModel.scanState.collectAsStateWithLifecycle()
    val savedScripts by viewModel.savedScripts.collectAsStateWithLifecycle()
    val savedCodes by viewModel.savedCodesSet.collectAsStateWithLifecycle()
    val fetchingLinkIds by viewModel.fetchingLinkIds.collectAsStateWithLifecycle()
    val scanHistory by viewModel.scanHistory.collectAsStateWithLifecycle()
    val youtubeApiKey by viewModel.youtubeApiKey.collectAsStateWithLifecycle()
    val autoFetchRaw by viewModel.autoFetchRaw.collectAsStateWithLifecycle()

    LaunchedEffect(Unit) {
        viewModel.snackbarEvents.collect { msg ->
            snackbarHostState.currentSnackbarData?.dismiss()
            snackbarHostState.showSnackbar(msg)
        }
    }

    fun navigateToTab(route: String) {
        navController.navigate(route) {
            popUpTo(navController.graph.findStartDestination().id) {
                saveState = true
            }
            launchSingleTop = true
            restoreState = true
        }
    }

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(ObsidianVoid)
    ) {
        val useNavigationRail = maxWidth >= 600.dp

        Scaffold(
            modifier = Modifier.fillMaxSize(),
            containerColor = ObsidianVoid,
            contentWindowInsets = WindowInsets.safeDrawing,
            snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
            bottomBar = {
                if (!useNavigationRail) {
                    NavigationBar(
                        containerColor = ObsidianSurface,
                        tonalElevation = 0.dp,
                        modifier = Modifier.navigationBarsPadding()
                    ) {
                        navTabs.forEach { tab ->
                            val selected = currentRoute == tab.route
                            NavigationBarItem(
                                selected = selected,
                                onClick = { navigateToTab(tab.route) },
                                modifier = Modifier.testTag(tab.testTag),
                                icon = {
                                    Icon(
                                        imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                        contentDescription = stringResource(tab.labelRes)
                                    )
                                },
                                label = { Text(stringResource(tab.labelRes)) },
                                colors = NavigationBarItemDefaults.colors(
                                    selectedIconColor = ChampagneGold,
                                    selectedTextColor = ChampagneGold,
                                    indicatorColor = ObsidianElevated,
                                    unselectedIconColor = TextMuted,
                                    unselectedTextColor = TextMuted
                                )
                            )
                        }
                    }
                }
            }
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                if (useNavigationRail) {
                    NavigationRail(
                        containerColor = ObsidianSurface,
                        modifier = Modifier.statusBarsPadding()
                    ) {
                        navTabs.forEach { tab ->
                            val selected = currentRoute == tab.route
                            NavigationRailItem(
                                selected = selected,
                                onClick = { navigateToTab(tab.route) },
                                modifier = Modifier.testTag(tab.testTag),
                                icon = {
                                    Icon(
                                        imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                        contentDescription = stringResource(tab.labelRes)
                                    )
                                },
                                label = { Text(stringResource(tab.labelRes)) },
                                colors = NavigationRailItemDefaults.colors(
                                    selectedIconColor = ChampagneGold,
                                    selectedTextColor = ChampagneGold,
                                    indicatorColor = ObsidianElevated,
                                    unselectedIconColor = TextMuted,
                                    unselectedTextColor = TextMuted
                                )
                            )
                        }
                    }
                }

                NavHost(
                    navController = navController,
                    startDestination = ROUTE_SCANNER,
                    modifier = Modifier.weight(1f)
                ) {
                    composable(ROUTE_SCANNER) {
                        ScannerScreen(
                            urlInput = urlInput,
                            scanState = scanState,
                            savedCodes = savedCodes,
                            fetchingLinkIds = fetchingLinkIds,
                            onUrlChange = viewModel::onUrlInputChange,
                            onScan = { viewModel.startScan() },
                            onParseManualText = viewModel::parseManualText,
                            onFetchRawLink = viewModel::fetchRawLinkIntoReport,
                            onToggleSaveScript = viewModel::toggleSaveScript,
                            onReplayIntro = viewModel::replayIntro,
                            onCopyMessage = viewModel::notifyMessage
                        )
                    }

                    composable(ROUTE_VAULT) {
                        VaultScreen(
                            savedScripts = savedScripts,
                            onDeleteScript = viewModel::deleteSavedScript,
                            onCopyMessage = viewModel::notifyMessage
                        )
                    }

                    composable(ROUTE_HISTORY) {
                        HistoryScreen(
                            history = scanHistory,
                            onRescanUrl = { url ->
                                navigateToTab(ROUTE_SCANNER)
                                viewModel.startScan(url)
                            },
                            onDeleteItem = viewModel::deleteHistoryItem,
                            onClearAll = viewModel::clearHistory
                        )
                    }

                    composable(ROUTE_GITHUB_CI) {
                        GitHubCiSettingsScreen(
                            youtubeApiKey = youtubeApiKey,
                            autoFetchRaw = autoFetchRaw,
                            onSaveApiKey = viewModel::saveYoutubeApiKey,
                            onToggleAutoFetch = viewModel::setAutoFetchRaw,
                            onReplayIntro = viewModel::replayIntro,
                            onCopyMessage = viewModel::notifyMessage
                        )
                    }
                }
            }
        }
    }
}
