package com.zumbido.app

import android.app.Activity
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.os.Process
import android.speech.RecognizerIntent
import android.view.WindowManager
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.ui.Alignment
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.zumbido.app.data.UpdateCheckStatus
import com.zumbido.app.model.HashtagTrend
import com.zumbido.app.model.SearchMode
import com.zumbido.app.model.SearchSuggestion
import com.zumbido.app.model.ThemeMode
import com.zumbido.app.model.ViralVideo
import com.zumbido.app.ui.ZumbidoViewModel
import com.zumbido.app.ui.components.AppUpdateDialog
import com.zumbido.app.ui.components.ExitConfirmDialog
import com.zumbido.app.ui.components.ImportUrlDialog
import com.zumbido.app.ui.components.SleepTimerReachedDialog
import com.zumbido.app.ui.components.ZumbidoLogoBadge
import com.zumbido.app.ui.player.ViralPlayerScreen
import com.zumbido.app.ui.screens.HomeScreen
import com.zumbido.app.ui.screens.SavedScreen
import com.zumbido.app.ui.screens.SearchScreen
import com.zumbido.app.ui.screens.SettingsScreen
import com.zumbido.app.ui.screens.ZappingScreen
import com.zumbido.app.ui.theme.LocalZumbidoColors
import com.zumbido.app.ui.theme.ZumbidoTheme
import com.zumbido.app.ui.theme.rememberAdaptiveUiInfo
import kotlin.system.exitProcess

private enum class MainTab(val label: String, val icon: ImageVector) {
    HOME("Inicio", Icons.Rounded.Home),
    ZAPPING("Zapping", Icons.Rounded.Bolt),
    SEARCH("Buscar", Icons.Rounded.Search),
    SAVED("Favoritos", Icons.Rounded.Bookmark),
    SETTINGS("Ajustes", Icons.Rounded.Settings)
}

class MainActivity : ComponentActivity() {

    private val viewModel: ZumbidoViewModel by viewModels()

    companion object {
        const val GITHUB_REPO_URL = "https://github.com/farrietap202/zumbido-android"
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        handleIncomingShareIntent(intent)

        setContent {
            val preferences by viewModel.preferences.collectAsStateWithLifecycle()

            ZumbidoTheme(preferences = preferences) {
                val ext = LocalZumbidoColors.current
                LaunchedEffect(ext.isDark) {
                    enableEdgeToEdge(
                        statusBarStyle = if (ext.isDark) {
                            SystemBarStyle.dark(android.graphics.Color.TRANSPARENT)
                        } else {
                            SystemBarStyle.light(
                                android.graphics.Color.TRANSPARENT,
                                android.graphics.Color.TRANSPARENT
                            )
                        },
                        navigationBarStyle = if (ext.isDark) {
                            SystemBarStyle.dark(android.graphics.Color.TRANSPARENT)
                        } else {
                            SystemBarStyle.light(
                                android.graphics.Color.TRANSPARENT,
                                android.graphics.Color.TRANSPARENT
                            )
                        }
                    )
                }

                ZumbidoAppRoot(
                    viewModel = viewModel,
                    onHardExit = { performCompleteExit() }
                )
            }
        }
    }

    override fun onResume() {
        super.onResume()
        // Automatic background OTA check on resume (throttled every 20 min)
        viewModel.checkForAppUpdate(manualRequest = false)
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        handleIncomingShareIntent(intent)
    }

    private fun handleIncomingShareIntent(intent: Intent?) {
        if (intent?.action == Intent.ACTION_SEND && intent.type == "text/plain") {
            val shared = intent.getStringExtra(Intent.EXTRA_TEXT)
            if (!shared.isNullOrBlank()) {
                viewModel.importAndOpenUrl(shared)
            }
        }
    }

    /**
     * Truly terminates Zumbido cleanly: finishes all activities, removes from Recents,
     * and kills the app process as explicitly requested by the user.
     */
    private fun performCompleteExit() {
        runCatching { finishAffinity() }
        runCatching { finishAndRemoveTask() }
        window?.decorView?.postDelayed({
            Process.killProcess(Process.myPid())
            exitProcess(0)
        }, 80L)
    }
}

@Composable
private fun ZumbidoAppRoot(
    viewModel: ZumbidoViewModel,
    onHardExit: () -> Unit
) {
    val context = LocalContext.current
    val activity = context as? Activity

    val preferences by viewModel.preferences.collectAsStateWithLifecycle()
    val homeState by viewModel.homeState.collectAsStateWithLifecycle()
    val filteredHome by viewModel.filteredHomeVideos.collectAsStateWithLifecycle()
    val topTrending by viewModel.topTrendingVideos.collectAsStateWithLifecycle()
    val trendingHashtags by viewModel.trendingHashtags.collectAsStateWithLifecycle()
    val autocompleteSuggestions by viewModel.autocompleteSuggestions.collectAsStateWithLifecycle()
    val searchState by viewModel.searchState.collectAsStateWithLifecycle()
    val searchResults by viewModel.searchResults.collectAsStateWithLifecycle()
    val favorites by viewModel.favorites.collectAsStateWithLifecycle()
    val downloads by viewModel.downloads.collectAsStateWithLifecycle()
    val downloadProgress by viewModel.downloadProgress.collectAsStateWithLifecycle()
    val history by viewModel.history.collectAsStateWithLifecycle()
    val searchHistory by viewModel.searchHistory.collectAsStateWithLifecycle()
    val activeVideo by viewModel.activeVideo.collectAsStateWithLifecycle()
    val isResolvingPlayback by viewModel.isResolvingPlayback.collectAsStateWithLifecycle()
    val cacheSizeBytes by viewModel.cacheSizeBytes.collectAsStateWithLifecycle()
    val toastMessage by viewModel.toastMessage.collectAsStateWithLifecycle()
    val sleepTimerExpired by viewModel.sleepTimerExpired.collectAsStateWithLifecycle()
    val updateStatus by viewModel.updateStatus.collectAsStateWithLifecycle()
    val showUpdateDialog by viewModel.showUpdateDialog.collectAsStateWithLifecycle()

    val favoriteIds = remember(favorites) { favorites.map { it.id }.toSet() }
    val downloadedIds = remember(downloads) { downloads.map { it.video.id }.toSet() }
    val adaptive = rememberAdaptiveUiInfo(tvOverscanSafe = preferences.tvOverscanSafe)
    val ext = LocalZumbidoColors.current

    var currentTab by rememberSaveable { mutableStateOf(MainTab.HOME) }
    var showExitDialog by remember { mutableStateOf(false) }
    var showImportDialog by remember { mutableStateOf(false) }

    fun navigateToHashtagSearch(rawTag: String) {
        viewModel.closePlayer()
        currentTab = MainTab.SEARCH
        viewModel.searchByHashtag(rawTag)
    }

    fun openSearchTab(hashtagMode: Boolean) {
        currentTab = MainTab.SEARCH
        viewModel.setSearchMode(if (hashtagMode) SearchMode.HASHTAG else SearchMode.ALL)
    }

    // Keep screen on when player is active if enabled in settings
    DisposableEffect(activeVideo, preferences.keepScreenOn) {
        if (activeVideo != null && preferences.keepScreenOn) {
            activity?.window?.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        } else {
            activity?.window?.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        }
        onDispose {
            activity?.window?.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        }
    }

    // Toast feedback
    LaunchedEffect(toastMessage) {
        toastMessage?.let { msg ->
            Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
            viewModel.consumeToast()
        }
    }

    // Voice Search Launcher (Spanish)
    val voiceLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            val spoken = result.data?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)?.firstOrNull()
            if (!spoken.isNullOrBlank()) {
                currentTab = MainTab.SEARCH
                viewModel.submitSearch(spoken)
            }
        }
    }

    fun launchVoiceSearch() {
        runCatching {
            val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                putExtra(RecognizerIntent.EXTRA_LANGUAGE, "es-ES")
                putExtra(RecognizerIntent.EXTRA_PROMPT, "Di el video viral o creador que buscas...")
            }
            voiceLauncher.launch(intent)
        }.onFailure {
            viewModel.showToast("Búsqueda por voz no disponible en este dispositivo")
        }
    }

    fun shareVideo(video: ViralVideo) {
        runCatching {
            val shareIntent = Intent(Intent.ACTION_SEND).apply {
                type = "text/plain"
                putExtra(
                    Intent.EXTRA_TEXT,
                    "🔥 Mira este video viral de ${video.platform.displayName} en Zumbido:\n${video.title}\n${video.videoUrl}"
                )
            }
            context.startActivity(Intent.createChooser(shareIntent, "Compartir video viral"))
        }
    }

    fun openExternalUrl(url: String) {
        runCatching {
            context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
        }.onFailure {
            viewModel.showToast("No se pudo abrir el enlace externo")
        }
    }

    fun installApkFile(apkFile: java.io.File) {
        runCatching {
            if (viewModel.appUpdater.needsInstallPermission()) {
                viewModel.showToast("Activa 'Permitir desde esta fuente' para Zumbido y vuelve a tocar Instalar")
                context.startActivity(viewModel.appUpdater.buildInstallPermissionIntent())
            } else {
                context.startActivity(viewModel.appUpdater.buildInstallApkIntent(apkFile))
            }
        }.onFailure {
            viewModel.showToast("No se pudo abrir el instalador: ${it.localizedMessage ?: "error"}")
        }
    }

    // Back button behavior:
    // - If modal/player open -> handled by their own BackHandlers
    // - If on non-Home tab -> go back to Home
    // - If on Home -> open Exit confirmation dialog with Cancelar & Salir
    BackHandler(enabled = activeVideo == null) {
        if (currentTab != MainTab.HOME) {
            currentTab = MainTab.HOME
        } else {
            showExitDialog = true
        }
    }

    Surface(
        color = MaterialTheme.colorScheme.background,
        modifier = Modifier.fillMaxSize()
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            if (adaptive.useNavigationRail) {
                // Tablet, Landscape & Android TV Layout with Left NavigationRail
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .statusBarsPadding()
                        .navigationBarsPadding()
                ) {
                    NavigationRail(
                        containerColor = MaterialTheme.colorScheme.surface,
                        header = {
                            Box(modifier = Modifier.padding(top = 12.dp, bottom = 10.dp)) {
                                ZumbidoLogoBadge(size = 38.dp, showWordmark = false)
                            }
                        }
                    ) {
                        MainTab.entries.forEach { tab ->
                            val selected = currentTab == tab
                            NavigationRailItem(
                                selected = selected,
                                onClick = { currentTab = tab },
                                icon = { Icon(tab.icon, contentDescription = tab.label) },
                                label = { Text(tab.label) },
                                colors = NavigationRailItemDefaults.colors(
                                    selectedIconColor = Color.White,
                                    selectedTextColor = ext.accentPrimary,
                                    indicatorColor = ext.accentPrimary
                                )
                            )
                        }
                    }

                    Box(
                        modifier = Modifier
                            .width(1.dp)
                            .fillMaxHeight()
                            .background(ext.cardBorder.copy(alpha = 0.7f))
                    )
                    Box(modifier = Modifier.weight(1f).fillMaxSize()) {
                        TabContentHost(
                            currentTab = currentTab,
                            viewModel = viewModel,
                            homeState = homeState,
                            filteredHome = filteredHome,
                            topTrending = topTrending,
                            trendingHashtags = trendingHashtags,
                            autocompleteSuggestions = autocompleteSuggestions,
                            searchState = searchState,
                            searchResults = searchResults,
                            favorites = favorites,
                            downloads = downloads,
                            favoriteIds = favoriteIds,
                            downloadedIds = downloadedIds,
                            history = history,
                            searchHistory = searchHistory,
                            preferences = preferences,
                            cacheSizeBytes = cacheSizeBytes,
                            updateStatus = updateStatus,
                            adaptive = adaptive,
                            onCheckAppUpdate = { viewModel.checkForAppUpdate(manualRequest = true) },
                            onLaunchVoiceSearch = ::launchVoiceSearch,
                            onOpenImportDialog = { showImportDialog = true },
                            onOpenSearch = ::openSearchTab,
                            onHashtagClick = ::navigateToHashtagSearch,
                            onShareVideo = ::shareVideo,
                            onOpenGitHub = { openExternalUrl(MainActivity.GITHUB_REPO_URL) },
                            onRequestExit = { showExitDialog = true }
                        )
                    }
                }
            } else {
                // Phone Portrait Layout with Bottom NavigationBar
                Scaffold(
                    containerColor = MaterialTheme.colorScheme.background,
                    bottomBar = {
                        Surface(
                            color = ext.glassSurface,
                            tonalElevation = 6.dp
                        ) {
                            Column {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(1.dp)
                                        .background(ext.cardBorder.copy(alpha = 0.7f))
                                )
                                NavigationBar(
                                    containerColor = Color.Transparent,
                                    tonalElevation = 0.dp
                                ) {
                                    MainTab.entries.forEach { tab ->
                                        val selected = currentTab == tab
                                        NavigationBarItem(
                                            selected = selected,
                                            onClick = { currentTab = tab },
                                            icon = { Icon(tab.icon, contentDescription = tab.label) },
                                            label = {
                                                Text(
                                                    text = tab.label,
                                                    style = MaterialTheme.typography.labelSmall,
                                                    maxLines = 1,
                                                    softWrap = false
                                                )
                                            },
                                            colors = NavigationBarItemDefaults.colors(
                                                selectedIconColor = Color.White,
                                                selectedTextColor = ext.accentPrimary,
                                                indicatorColor = ext.accentPrimary
                                            )
                                        )
                                    }
                                }
                            }
                        }
                    }
                ) { innerPadding ->
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(innerPadding)
                    ) {
                        TabContentHost(
                            currentTab = currentTab,
                            viewModel = viewModel,
                            homeState = homeState,
                            filteredHome = filteredHome,
                            topTrending = topTrending,
                            trendingHashtags = trendingHashtags,
                            autocompleteSuggestions = autocompleteSuggestions,
                            searchState = searchState,
                            searchResults = searchResults,
                            favorites = favorites,
                            downloads = downloads,
                            favoriteIds = favoriteIds,
                            downloadedIds = downloadedIds,
                            history = history,
                            searchHistory = searchHistory,
                            preferences = preferences,
                            cacheSizeBytes = cacheSizeBytes,
                            updateStatus = updateStatus,
                            adaptive = adaptive,
                            onCheckAppUpdate = { viewModel.checkForAppUpdate(manualRequest = true) },
                            onLaunchVoiceSearch = ::launchVoiceSearch,
                            onOpenImportDialog = { showImportDialog = true },
                            onOpenSearch = ::openSearchTab,
                            onHashtagClick = ::navigateToHashtagSearch,
                            onShareVideo = ::shareVideo,
                            onOpenGitHub = { openExternalUrl(MainActivity.GITHUB_REPO_URL) },
                            onRequestExit = { showExitDialog = true }
                        )
                    }
                }
            }

            // Full In-App Video Player Overlay
            activeVideo?.let { playing ->
                val related = remember(playing.id, homeState.allVideos) {
                    homeState.allVideos
                        .filterNot { it.id == playing.id }
                        .sortedByDescending {
                            (if (it.platform == playing.platform) 20 else 0) +
                                (if (it.category == playing.category) 30 else 0) +
                                (it.viralScore / 3)
                        }
                }
                ViralPlayerScreen(
                    video = playing,
                    isResolvingStream = isResolvingPlayback,
                    isDownloaded = downloadedIds.contains(playing.id),
                    relatedVideos = related,
                    isFavorite = favoriteIds.contains(playing.id),
                    preferences = preferences,
                    adaptive = adaptive,
                    onBack = { viewModel.closePlayer() },
                    onSelectRelated = { viewModel.openVideo(it) },
                    onPlayNextRandom = { viewModel.playNextFromPool(playing, random = true) },
                    onToggleFavorite = { viewModel.toggleFavorite(playing) },
                    onDownload = { viewModel.downloadVideo(playing) },
                    onCapturedMediaUrl = viewModel::registerCapturedMediaUrl,
                    onHashtagClick = ::navigateToHashtagSearch,
                    onShare = { shareVideo(playing) },
                    onOpenExternal = { openExternalUrl(playing.videoUrl) }
                )
            }

            // Floating Live Video Download Progress Pill (visible across Home, Search & Player)
            downloadProgress?.let { dl ->
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = ext.cardElevated,
                    border = BorderStroke(1.2.dp, ext.accentSecondary),
                    tonalElevation = 8.dp,
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .navigationBarsPadding()
                        .padding(horizontal = 16.dp, vertical = 72.dp)
                        .fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(14.dp)) {
                        Text(
                            text = dl.statusText,
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1
                        )
                        Spacer(Modifier.height(6.dp))
                        if (dl.progress < 0f) {
                            LinearProgressIndicator(
                                color = ext.accentSecondary,
                                trackColor = ext.subtleSurface,
                                modifier = Modifier.fillMaxWidth().height(5.dp)
                            )
                        } else {
                            LinearProgressIndicator(
                                progress = { dl.progress },
                                color = ext.accentSecondary,
                                trackColor = ext.subtleSurface,
                                modifier = Modifier.fillMaxWidth().height(5.dp)
                            )
                        }
                    }
                }
            }

            // Exit Confirmation Dialog (Back button on Home or Settings exit button)
            if (showExitDialog) {
                ExitConfirmDialog(
                    onCancel = { showExitDialog = false },
                    onConfirmExit = {
                        showExitDialog = false
                        viewModel.closePlayer()
                        onHardExit()
                    }
                )
            }

            if (showImportDialog) {
                ImportUrlDialog(
                    onDismiss = { showImportDialog = false },
                    onImportUrl = { viewModel.importAndOpenUrl(it) }
                )
            }

            if (sleepTimerExpired) {
                SleepTimerReachedDialog(
                    onContinue = { viewModel.dismissSleepTimerAlert() },
                    onExitApp = {
                        viewModel.dismissSleepTimerAlert()
                        onHardExit()
                    }
                )
            }

            if (showUpdateDialog) {
                AppUpdateDialog(
                    status = updateStatus,
                    onDismiss = { viewModel.dismissUpdateDialog() },
                    onCheckAgain = { viewModel.checkForAppUpdate(manualRequest = true) },
                    onStartDownload = { rel ->
                        viewModel.downloadUpdate(rel) { apkFile ->
                            installApkFile(apkFile)
                        }
                    },
                    onInstallApk = { apkFile -> installApkFile(apkFile) }
                )
            }
        }
    }
}

@Composable
private fun TabContentHost(
    currentTab: MainTab,
    viewModel: ZumbidoViewModel,
    homeState: com.zumbido.app.ui.HomeUiState,
    filteredHome: List<ViralVideo>,
    topTrending: List<ViralVideo>,
    trendingHashtags: List<HashtagTrend>,
    autocompleteSuggestions: List<SearchSuggestion>,
    searchState: com.zumbido.app.ui.SearchUiState,
    searchResults: List<ViralVideo>,
    favorites: List<ViralVideo>,
    downloads: List<com.zumbido.app.model.DownloadedVideo>,
    favoriteIds: Set<String>,
    downloadedIds: Set<String>,
    history: List<ViralVideo>,
    searchHistory: List<String>,
    preferences: com.zumbido.app.model.UserPreferences,
    cacheSizeBytes: Long,
    updateStatus: UpdateCheckStatus,
    adaptive: com.zumbido.app.ui.theme.AdaptiveUiInfo,
    onCheckAppUpdate: () -> Unit,
    onLaunchVoiceSearch: () -> Unit,
    onOpenImportDialog: () -> Unit,
    onOpenSearch: (Boolean) -> Unit,
    onHashtagClick: (String) -> Unit,
    onShareVideo: (ViralVideo) -> Unit,
    onOpenGitHub: () -> Unit,
    onRequestExit: () -> Unit
) {
    when (currentTab) {
        MainTab.HOME -> HomeScreen(
            homeState = homeState,
            filteredVideos = filteredHome,
            topTrending = topTrending,
            trendingHashtags = trendingHashtags,
            favoriteIds = favoriteIds,
            downloadedIds = downloadedIds,
            updateStatus = updateStatus,
            preferences = preferences,
            adaptive = adaptive,
            onSelectPlatform = viewModel::selectPlatform,
            onSelectCategory = viewModel::selectCategory,
            onSelectSort = viewModel::selectSortMode,
            onSelectRegion = { reg -> viewModel.updatePreferences { it.copy(region = reg) } },
            onReshuffle = viewModel::reshuffleNow,
            onSurpriseMe = viewModel::openSurpriseVideo,
            onRefresh = { viewModel.refreshFeed() },
            onLoadMore = viewModel::loadMoreHomeVideos,
            onCheckAppUpdate = onCheckAppUpdate,
            onQuickToggleTheme = {
                viewModel.updatePreferences { prefs ->
                    val next = if (prefs.themeMode == ThemeMode.LIGHT) ThemeMode.DARK else ThemeMode.LIGHT
                    prefs.copy(themeMode = next)
                }
            },
            onOpenImportUrl = onOpenImportDialog,
            onOpenSearch = onOpenSearch,
            onHashtagClick = onHashtagClick,
            onOpenVideo = viewModel::openVideo,
            onToggleFavorite = viewModel::toggleFavorite,
            onDownloadVideo = viewModel::downloadVideo,
            onShareVideo = onShareVideo
        )
        MainTab.ZAPPING -> ZappingScreen(
            videos = homeState.allVideos,
            favoriteIds = favoriteIds,
            preferences = preferences,
            adaptive = adaptive,
            onResolveInlineVideo = viewModel::resolveForInlineZapping,
            onCapturedMediaUrl = viewModel::registerCapturedMediaUrl,
            onLoadMore = viewModel::loadMoreHomeVideos,
            onOpenFullDetails = viewModel::openVideo,
            onToggleFavorite = viewModel::toggleFavorite,
            onDownloadVideo = viewModel::downloadVideo,
            onHashtagClick = onHashtagClick,
            onShareVideo = onShareVideo
        )
        MainTab.SEARCH -> SearchScreen(
            searchState = searchState,
            results = searchResults,
            trendingHashtags = trendingHashtags,
            autocompleteSuggestions = autocompleteSuggestions,
            searchHistory = searchHistory,
            favoriteIds = favoriteIds,
            downloadedIds = downloadedIds,
            preferences = preferences,
            adaptive = adaptive,
            onQueryChange = viewModel::updateSearchQuery,
            onSubmitQuery = { q, mode -> viewModel.submitSearch(q, mode) },
            onSelectSearchMode = viewModel::setSearchMode,
            onHashtagClick = onHashtagClick,
            onVoiceSearch = onLaunchVoiceSearch,
            onSelectPlatform = viewModel::setSearchPlatform,
            onSelectCategory = viewModel::setSearchCategory,
            onSelectDuration = viewModel::setSearchDuration,
            onSelectSort = viewModel::setSearchSort,
            onClearFilters = viewModel::clearSearchFilters,
            onRemoveHistory = viewModel::removeSearchHistoryItem,
            onClearHistory = viewModel::clearSearchHistory,
            onLoadMoreSearch = viewModel::loadMoreSearchResults,
            onOpenVideo = viewModel::openVideo,
            onToggleFavorite = viewModel::toggleFavorite,
            onDownloadVideo = viewModel::downloadVideo,
            onShareVideo = onShareVideo
        )
        MainTab.SAVED -> SavedScreen(
            favorites = favorites,
            downloads = downloads,
            history = history,
            preferences = preferences,
            adaptive = adaptive,
            onOpenVideo = viewModel::openVideo,
            onToggleFavorite = viewModel::toggleFavorite,
            onDownloadVideo = viewModel::downloadVideo,
            onDeleteDownload = viewModel::deleteDownloadedVideo,
            onHashtagClick = onHashtagClick,
            onShareVideo = onShareVideo,
            onClearHistory = viewModel::clearWatchHistory
        )
        MainTab.SETTINGS -> SettingsScreen(
            preferences = preferences,
            cacheSizeBytes = cacheSizeBytes,
            updateStatus = updateStatus,
            adaptive = adaptive,
            onUpdatePreferences = viewModel::updatePreferences,
            onCheckAppUpdate = onCheckAppUpdate,
            onClearCaches = viewModel::clearAllCaches,
            onClearHistory = {
                viewModel.clearWatchHistory()
                viewModel.clearSearchHistory()
            },
            onOpenGitHub = onOpenGitHub,
            onRequestExit = onRequestExit
        )
    }
}
