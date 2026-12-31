package com.zumbido.app.ui.player

import android.graphics.Color as AndroidColor
import android.view.KeyEvent
import android.view.View
import android.view.ViewGroup
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.FrameLayout
import androidx.activity.compose.BackHandler
import androidx.annotation.OptIn
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.VolumeOff
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.AspectRatio
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.BookmarkBorder
import androidx.compose.material.icons.rounded.ChatBubbleOutline
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.DownloadDone
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.Forward10
import androidx.compose.material.icons.rounded.Fullscreen
import androidx.compose.material.icons.rounded.FullscreenExit
import androidx.compose.material.icons.rounded.OpenInBrowser
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Replay10
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.media3.common.PlaybackException
import androidx.media3.common.PlaybackParameters
import androidx.media3.common.Player
import androidx.media3.common.VideoSize
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.PlayerView
import coil.compose.AsyncImage
import com.zumbido.app.model.BadgeStyle
import com.zumbido.app.model.Platform
import com.zumbido.app.model.PlaybackSource
import com.zumbido.app.model.UserPreferences
import com.zumbido.app.model.ViralVideo
import com.zumbido.app.ui.components.ActionCircleButton
import com.zumbido.app.ui.components.HashtagChip
import com.zumbido.app.ui.components.PlatformBadge
import com.zumbido.app.ui.components.ViralScorePill
import com.zumbido.app.ui.theme.AdaptiveUiInfo
import com.zumbido.app.ui.theme.LocalZumbidoColors
import com.zumbido.app.ui.theme.isAndroidTvDevice
import com.zumbido.app.ui.theme.tvFocusRing
import com.zumbido.app.util.Formatters

private enum class ActiveEngine {
    EXOPLAYER,
    SMART_EMBED,
    WEB_FALLBACK
}

@Composable
fun ViralPlayerScreen(
    video: ViralVideo,
    isResolvingStream: Boolean,
    isDownloaded: Boolean,
    relatedVideos: List<ViralVideo>,
    isFavorite: Boolean,
    preferences: UserPreferences,
    adaptive: AdaptiveUiInfo,
    onBack: () -> Unit,
    onSelectRelated: (ViralVideo) -> Unit,
    onPlayNextRandom: () -> Unit,
    onToggleFavorite: () -> Unit,
    onDownload: () -> Unit,
    onCapturedMediaUrl: (String, String) -> Unit,
    onHashtagClick: (String) -> Unit,
    onHashtagLongClick: (String) -> Unit,
    onShare: () -> Unit,
    onOpenExternal: () -> Unit
) {
    val ext = LocalZumbidoColors.current
    var isFullscreen by remember { mutableStateOf(false) }
    var reloadNonce by remember { mutableIntStateOf(0) }
    // Live video aspect ratio detected by ExoPlayer (null = infer from platform/metadata)
    var detectedRatio by remember(video.id) { mutableStateOf<Float?>(null) }
    var engine by remember(video.id, video.directStreamUrl) {
        mutableStateOf(
            if (!video.directStreamUrl.isNullOrBlank()) ActiveEngine.EXOPLAYER
            else ActiveEngine.SMART_EMBED
        )
    }

    BackHandler(enabled = true) {
        if (isFullscreen) {
            isFullscreen = false
        } else {
            onBack()
        }
    }

    val isWideLayout = (adaptive.isTv || adaptive.screenWidthDp >= 780) && !isFullscreen

    Surface(
        color = MaterialTheme.colorScheme.background,
        modifier = Modifier.fillMaxSize()
    ) {
        if (isFullscreen) {
            Box(modifier = Modifier.fillMaxSize().background(Color.Black)) {
                VideoStage(
                    video = video,
                    isResolvingStream = isResolvingStream,
                    engine = engine,
                    reloadNonce = reloadNonce,
                    autoplay = preferences.autoplayEnabled,
                    isFullscreen = true,
                    onToggleFullscreen = { isFullscreen = false },
                    onEngineFallback = { engine = ActiveEngine.SMART_EMBED },
                    onPlayNext = onPlayNextRandom,
                    onCapturedMediaUrl = onCapturedMediaUrl,
                    onVideoRatioDetected = { detectedRatio = it },
                    screenWidthDp = adaptive.screenWidthDp,
                    modifier = Modifier.fillMaxSize()
                )
            }
        } else if (isWideLayout) {
            // Tablet / Landscape / Android TV Split Player Layout
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .statusBarsPadding()
                    .padding(horizontal = adaptive.horizontalPadding, vertical = 14.dp),
                horizontalArrangement = Arrangement.spacedBy(18.dp)
            ) {
                Column(modifier = Modifier.weight(1.65f).fillMaxHeight()) {
                    PlayerTopBar(
                        video = video,
                        engine = engine,
                        onBack = onBack,
                        onCycleEngine = {
                            engine = when (engine) {
                                ActiveEngine.EXOPLAYER -> ActiveEngine.SMART_EMBED
                                ActiveEngine.SMART_EMBED -> ActiveEngine.WEB_FALLBACK
                                ActiveEngine.WEB_FALLBACK -> if (!video.directStreamUrl.isNullOrBlank()) ActiveEngine.EXOPLAYER else ActiveEngine.SMART_EMBED
                            }
                        },
                        onReload = { reloadNonce++ },
                        onToggleFullscreen = { isFullscreen = true }
                    )
                    Spacer(Modifier.height(10.dp))
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f)
                            .clip(RoundedCornerShape(18.dp))
                            .background(Color.Black)
                    ) {
                        VideoStage(
                            video = video,
                            isResolvingStream = isResolvingStream,
                            engine = engine,
                            reloadNonce = reloadNonce,
                            autoplay = preferences.autoplayEnabled,
                            isFullscreen = false,
                            onToggleFullscreen = { isFullscreen = true },
                            onEngineFallback = { engine = ActiveEngine.SMART_EMBED },
                            onPlayNext = onPlayNextRandom,
                            onCapturedMediaUrl = onCapturedMediaUrl,
                            onVideoRatioDetected = { detectedRatio = it },
                            screenWidthDp = adaptive.screenWidthDp,
                            modifier = Modifier.fillMaxSize()
                        )
                    }
                    Spacer(Modifier.height(12.dp))
                    PlayerMetaSummary(
                        video = video,
                        isFavorite = isFavorite,
                        isDownloaded = isDownloaded,
                        badgeStyle = preferences.badgeStyle,
                        onToggleFavorite = onToggleFavorite,
                        onDownload = onDownload,
                        onPlayNextRandom = onPlayNextRandom,
                        onHashtagClick = onHashtagClick,
                        onHashtagLongClick = onHashtagLongClick,
                        onShare = onShare,
                        onOpenExternal = onOpenExternal
                    )
                }

                // Right column: Related Virales
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = ext.cardElevated,
                    border = BorderStroke(1.dp, ext.cardBorder),
                    modifier = Modifier.weight(0.95f).fillMaxHeight()
                ) {
                    RelatedColumn(
                        relatedVideos = relatedVideos,
                        badgeStyle = preferences.badgeStyle,
                        animationsEnabled = preferences.animationsEnabled,
                        onSelectRelated = onSelectRelated
                    )
                }
            }
        } else {
            // Phone Portrait / Compact Layout
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .statusBarsPadding()
            ) {
                PlayerTopBar(
                    video = video,
                    engine = engine,
                    onBack = onBack,
                    onCycleEngine = {
                        engine = when (engine) {
                            ActiveEngine.EXOPLAYER -> ActiveEngine.SMART_EMBED
                            ActiveEngine.SMART_EMBED -> ActiveEngine.WEB_FALLBACK
                            ActiveEngine.WEB_FALLBACK -> if (!video.directStreamUrl.isNullOrBlank()) ActiveEngine.EXOPLAYER else ActiveEngine.SMART_EMBED
                        }
                    },
                    onReload = { reloadNonce++ },
                    onToggleFullscreen = { isFullscreen = true },
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                )

                // Adaptive viewport height tailored per platform & true video orientation:
                // Instagram Reels & TikTok & vertical Facebook Reels get a generous tall stage
                // so controls & video are NEVER squashed or cropped on phone screens!
                val isPortraitContent = when {
                    detectedRatio != null -> detectedRatio!! < 0.92f
                    video.platform == Platform.INSTAGRAM -> true
                    video.platform == Platform.TIKTOK -> true
                    else -> video.isVertical
                }
                val isSquareContent = detectedRatio != null && detectedRatio!! in 0.92f..1.18f

                val stageModifier = when {
                    video.platform == Platform.INSTAGRAM -> {
                        val h = (adaptive.screenHeightDp * 0.66f).coerceIn(430f, 600f).dp
                        Modifier.fillMaxWidth().height(h)
                    }
                    isPortraitContent -> {
                        val h = (adaptive.screenHeightDp * 0.62f).coerceIn(390f, 560f).dp
                        Modifier.fillMaxWidth().height(h)
                    }
                    isSquareContent -> {
                        Modifier.fillMaxWidth().aspectRatio(1f).heightIn(max = 460.dp)
                    }
                    video.platform == Platform.FACEBOOK && engine != ActiveEngine.EXOPLAYER -> {
                        // Facebook video plugin needs comfortable height to avoid clipping bottom scrubber
                        val h = (adaptive.screenHeightDp * 0.44f).coerceIn(280f, 420f).dp
                        Modifier.fillMaxWidth().height(h)
                    }
                    else -> {
                        Modifier.fillMaxWidth().aspectRatio(16f / 9f)
                    }
                }

                LazyColumn(
                    contentPadding = PaddingValues(bottom = 24.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    item(key = "video_stage_phone") {
                        Box(
                            modifier = stageModifier.background(Color.Black)
                        ) {
                            VideoStage(
                                video = video,
                                isResolvingStream = isResolvingStream,
                                engine = engine,
                                reloadNonce = reloadNonce,
                                autoplay = preferences.autoplayEnabled,
                                isFullscreen = false,
                                onToggleFullscreen = { isFullscreen = true },
                                onEngineFallback = { engine = ActiveEngine.SMART_EMBED },
                                onPlayNext = onPlayNextRandom,
                                onCapturedMediaUrl = onCapturedMediaUrl,
                                onVideoRatioDetected = { detectedRatio = it },
                                screenWidthDp = adaptive.screenWidthDp,
                                modifier = Modifier.fillMaxSize()
                            )
                        }
                    }
                    item(key = "meta_phone") {
                        Box(modifier = Modifier.padding(horizontal = 14.dp)) {
                            PlayerMetaSummary(
                                video = video,
                                isFavorite = isFavorite,
                                isDownloaded = isDownloaded,
                                badgeStyle = preferences.badgeStyle,
                                onToggleFavorite = onToggleFavorite,
                                onDownload = onDownload,
                                onPlayNextRandom = onPlayNextRandom,
                                onHashtagClick = onHashtagClick,
                                onHashtagLongClick = onHashtagLongClick,
                                onShare = onShare,
                                onOpenExternal = onOpenExternal
                            )
                        }
                    }
                    item(key = "related_header_phone") {
                        Column(modifier = Modifier.padding(horizontal = 14.dp)) {
                            HorizontalDivider(color = ext.cardBorder)
                            Spacer(Modifier.height(8.dp))
                            Text(
                                text = "Más videos virales recomendados",
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                    items(relatedVideos.take(15), key = { it.id }) { item ->
                        Box(modifier = Modifier.padding(horizontal = 14.dp)) {
                            RelatedVideoRow(
                                video = item,
                                badgeStyle = preferences.badgeStyle,
                                animationsEnabled = preferences.animationsEnabled,
                                onClick = { onSelectRelated(item) }
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun PlayerTopBar(
    video: ViralVideo,
    engine: ActiveEngine,
    onBack: () -> Unit,
    onCycleEngine: () -> Unit,
    onReload: () -> Unit,
    onToggleFullscreen: () -> Unit,
    modifier: Modifier = Modifier
) {
    val engineLabel = when (engine) {
        ActiveEngine.EXOPLAYER -> "Nativo HD"
        ActiveEngine.SMART_EMBED -> "Integrado"
        ActiveEngine.WEB_FALLBACK -> "Web Directa"
    }
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        modifier = modifier.fillMaxWidth()
    ) {
        ActionCircleButton(
            icon = Icons.AutoMirrored.Rounded.ArrowBack,
            contentDescription = "Volver",
            onClick = onBack,
            size = 40.dp
        )
        Surface(
            shape = RoundedCornerShape(99.dp),
            color = LocalZumbidoColors.current.subtleSurface,
            modifier = Modifier
                .clip(RoundedCornerShape(99.dp))
                .tvFocusRing(shape = RoundedCornerShape(99.dp))
                .clickable(onClick = onCycleEngine)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.SwapHoriz,
                    contentDescription = "Cambiar reproductor",
                    tint = LocalZumbidoColors.current.accentSecondary,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(Modifier.width(6.dp))
                Text(
                    text = engineLabel,
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1
                )
            }
        }
        Spacer(Modifier.weight(1f))
        ActionCircleButton(
            icon = Icons.Rounded.Refresh,
            contentDescription = "Recargar",
            onClick = onReload,
            size = 40.dp
        )
        ActionCircleButton(
            icon = Icons.Rounded.Fullscreen,
            contentDescription = "Pantalla completa",
            onClick = onToggleFullscreen,
            size = 40.dp
        )
    }
}

@Composable
private fun VideoStage(
    video: ViralVideo,
    isResolvingStream: Boolean,
    engine: ActiveEngine,
    reloadNonce: Int,
    autoplay: Boolean,
    isFullscreen: Boolean,
    onToggleFullscreen: () -> Unit,
    onEngineFallback: () -> Unit,
    onPlayNext: () -> Unit,
    onCapturedMediaUrl: (String, String) -> Unit,
    onVideoRatioDetected: (Float) -> Unit,
    screenWidthDp: Int,
    modifier: Modifier = Modifier
) {
    if (isResolvingStream) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = modifier.background(Color.Black)
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                CircularProgressIndicator(color = LocalZumbidoColors.current.accentPrimary)
                Spacer(Modifier.height(10.dp))
                Text(
                    text = "Conectando video HD de ${video.platform.displayName}...",
                    color = Color.White.copy(alpha = 0.85f),
                    style = MaterialTheme.typography.labelLarge
                )
            }
        }
        return
    }
    when (engine) {
        ActiveEngine.EXOPLAYER -> {
            val streamUrl = video.directStreamUrl
            if (!streamUrl.isNullOrBlank()) {
                NativeExoPlayerBox(
                    streamUrl = streamUrl,
                    autoplay = autoplay,
                    isFullscreen = isFullscreen,
                    onToggleFullscreen = onToggleFullscreen,
                    onErrorFallback = onEngineFallback,
                    onPlayNext = onPlayNext,
                    onVideoRatioDetected = onVideoRatioDetected,
                    modifier = modifier
                )
            } else {
                SmartEmbedWebView(
                    video = video,
                    forceWebPage = false,
                    reloadNonce = reloadNonce,
                    isFullscreen = isFullscreen,
                    screenWidthDp = screenWidthDp,
                    onExitFullscreen = onToggleFullscreen,
                    onCapturedMediaUrl = onCapturedMediaUrl,
                    modifier = modifier
                )
            }
        }
        ActiveEngine.SMART_EMBED -> {
            SmartEmbedWebView(
                video = video,
                forceWebPage = false,
                reloadNonce = reloadNonce,
                isFullscreen = isFullscreen,
                screenWidthDp = screenWidthDp,
                onExitFullscreen = onToggleFullscreen,
                onCapturedMediaUrl = onCapturedMediaUrl,
                modifier = modifier
            )
        }
        ActiveEngine.WEB_FALLBACK -> {
            SmartEmbedWebView(
                video = video,
                forceWebPage = true,
                reloadNonce = reloadNonce,
                isFullscreen = isFullscreen,
                screenWidthDp = screenWidthDp,
                onExitFullscreen = onToggleFullscreen,
                onCapturedMediaUrl = onCapturedMediaUrl,
                modifier = modifier
            )
        }
    }
}

@OptIn(UnstableApi::class)
@Composable
private fun NativeExoPlayerBox(
    streamUrl: String,
    autoplay: Boolean,
    isFullscreen: Boolean,
    onToggleFullscreen: () -> Unit,
    onErrorFallback: () -> Unit,
    onPlayNext: () -> Unit,
    onVideoRatioDetected: (Float) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    var isPlaying by remember { mutableStateOf(autoplay) }
    var isBuffering by remember { mutableStateOf(true) }
    var isMuted by remember { mutableStateOf(false) }
    var zoomFill by remember { mutableStateOf(false) }
    var speed by remember { mutableFloatStateOf(1f) }
    var showControls by remember { mutableStateOf(true) }

    val exoPlayer = remember(streamUrl) { createLoopingPlayer(context, streamUrl, autoplay) }
    PauseInBackground(exoPlayer)

    // Remote control: with the video focused, OK plays and left/right seek; down enters the buttons.
    val isTv = remember(context) { isAndroidTvDevice(context) }
    val stageFocus = remember { FocusRequester() }
    val controlsFocus = remember { FocusRequester() }
    var stageFocused by remember { mutableStateOf(false) }
    var controlFocused by remember { mutableStateOf(false) }
    var enterControls by remember { mutableStateOf(false) }

    LaunchedEffect(isTv) {
        if (isTv) runCatching { stageFocus.requestFocus() }
    }
    LaunchedEffect(enterControls, showControls) {
        if (enterControls && showControls) {
            runCatching { controlsFocus.requestFocus() }
            enterControls = false
        }
    }

    DisposableEffect(exoPlayer) {
        val listener = object : Player.Listener {
            override fun onPlaybackStateChanged(playbackState: Int) {
                isBuffering = playbackState == Player.STATE_BUFFERING
            }

            override fun onIsPlayingChanged(playing: Boolean) {
                isPlaying = playing
            }

            override fun onVideoSizeChanged(videoSize: VideoSize) {
                if (videoSize.width > 0 && videoSize.height > 0) {
                    val ratio = (videoSize.width.toFloat() / videoSize.height.toFloat()) * videoSize.pixelWidthHeightRatio
                    if (ratio in 0.35f..3.0f) {
                        onVideoRatioDetected(ratio)
                    }
                }
            }

            override fun onPlayerError(error: PlaybackException) {
                onErrorFallback()
            }
        }
        exoPlayer.addListener(listener)
        onDispose {
            exoPlayer.removeListener(listener)
            exoPlayer.release()
        }
    }

    LaunchedEffect(showControls, isPlaying, controlFocused) {
        if (showControls && isPlaying && !controlFocused) {
            kotlinx.coroutines.delay(4_000L)
            showControls = false
        }
    }

    Box(
        modifier = modifier
            .background(Color.Black)
            .onPreviewKeyEvent { keyEvent ->
                if (keyEvent.nativeKeyEvent.action != KeyEvent.ACTION_DOWN) return@onPreviewKeyEvent false
                val handled = when (keyEvent.nativeKeyEvent.keyCode) {
                    KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE -> {
                        if (exoPlayer.playWhenReady) exoPlayer.pause() else exoPlayer.play()
                        true
                    }
                    KeyEvent.KEYCODE_MEDIA_PLAY -> { exoPlayer.play(); true }
                    KeyEvent.KEYCODE_MEDIA_PAUSE -> { exoPlayer.pause(); true }
                    KeyEvent.KEYCODE_MEDIA_REWIND -> { exoPlayer.seekBy(-10_000L); true }
                    KeyEvent.KEYCODE_MEDIA_FAST_FORWARD -> { exoPlayer.seekBy(10_000L); true }
                    KeyEvent.KEYCODE_DPAD_CENTER, KeyEvent.KEYCODE_ENTER -> stageFocused.also {
                        if (it) { if (exoPlayer.playWhenReady) exoPlayer.pause() else exoPlayer.play() }
                    }
                    KeyEvent.KEYCODE_DPAD_LEFT -> stageFocused.also { if (it) exoPlayer.seekBy(-10_000L) }
                    KeyEvent.KEYCODE_DPAD_RIGHT -> stageFocused.also { if (it) exoPlayer.seekBy(10_000L) }
                    KeyEvent.KEYCODE_DPAD_DOWN -> stageFocused.also { if (it) enterControls = true }
                    else -> false
                }
                if (handled) showControls = true
                handled
            }
            .focusRequester(stageFocus)
            .onFocusChanged {
                stageFocused = it.isFocused
                controlFocused = it.hasFocus && !it.isFocused
            }
            .clickable { showControls = !showControls }
    ) {
        AndroidView(
            factory = { ctx ->
                PlayerView(ctx).apply {
                    player = exoPlayer
                    useController = false
                    resizeMode = AspectRatioFrameLayout.RESIZE_MODE_FIT
                    setBackgroundColor(AndroidColor.BLACK)
                }
            },
            update = { view ->
                view.player = exoPlayer
                view.resizeMode = if (zoomFill) AspectRatioFrameLayout.RESIZE_MODE_ZOOM else AspectRatioFrameLayout.RESIZE_MODE_FIT
            },
            modifier = Modifier.fillMaxSize()
        )

        if (isBuffering) {
            CircularProgressIndicator(
                color = LocalZumbidoColors.current.accentPrimary,
                modifier = Modifier.align(Alignment.Center)
            )
        }

        if (showControls) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.32f))
            ) {
                // Center transport controls
                Row(
                    horizontalArrangement = Arrangement.spacedBy(20.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.align(Alignment.Center)
                ) {
                    ActionCircleButton(
                        icon = Icons.Rounded.Replay10,
                        contentDescription = "Retroceder 10s",
                        onClick = { exoPlayer.seekBy(-10_000L) },
                        tint = Color.White,
                        containerColor = Color.Black.copy(alpha = 0.6f),
                        size = 46.dp
                    )
                    ActionCircleButton(
                        icon = if (isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                        contentDescription = if (isPlaying) "Pausar" else "Reproducir",
                        onClick = { if (exoPlayer.isPlaying) exoPlayer.pause() else exoPlayer.play() },
                        tint = Color.White,
                        containerColor = LocalZumbidoColors.current.accentPrimary,
                        size = 58.dp,
                        modifier = Modifier.focusRequester(controlsFocus)
                    )
                    ActionCircleButton(
                        icon = Icons.Rounded.Forward10,
                        contentDescription = "Adelantar 10s",
                        onClick = { exoPlayer.seekBy(10_000L) },
                        tint = Color.White,
                        containerColor = Color.Black.copy(alpha = 0.6f),
                        size = 46.dp
                    )
                }

                // Bottom quick bar
                Row(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(12.dp)
                ) {
                    Surface(
                        shape = RoundedCornerShape(99.dp),
                        color = Color.Black.copy(alpha = 0.65f),
                        modifier = Modifier
                            .clip(RoundedCornerShape(99.dp))
                            .clickable {
                                val speeds = listOf(0.75f, 1.0f, 1.25f, 1.5f, 2.0f)
                                val nextSpeed = speeds[(speeds.indexOf(speed) + 1) % speeds.size]
                                speed = nextSpeed
                                exoPlayer.playbackParameters = PlaybackParameters(nextSpeed)
                            }
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                        ) {
                            Icon(Icons.Rounded.Speed, null, tint = Color.White, modifier = Modifier.size(15.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("${speed}x", color = Color.White, style = MaterialTheme.typography.labelMedium)
                        }
                    }
                    ActionCircleButton(
                        icon = Icons.Rounded.AspectRatio,
                        contentDescription = if (zoomFill) "Ajustar video" else "Llenar pantalla",
                        onClick = { zoomFill = !zoomFill },
                        tint = if (zoomFill) LocalZumbidoColors.current.accentSecondary else Color.White,
                        containerColor = Color.Black.copy(alpha = 0.65f),
                        size = 38.dp
                    )
                    ActionCircleButton(
                        icon = if (isMuted) Icons.AutoMirrored.Rounded.VolumeOff else Icons.AutoMirrored.Rounded.VolumeUp,
                        contentDescription = "Silenciar",
                        onClick = {
                            isMuted = !isMuted
                            exoPlayer.volume = if (isMuted) 0f else 1f
                        },
                        tint = Color.White,
                        containerColor = Color.Black.copy(alpha = 0.65f),
                        size = 38.dp
                    )
                    ActionCircleButton(
                        icon = Icons.Rounded.Shuffle,
                        contentDescription = "Siguiente aleatorio",
                        onClick = onPlayNext,
                        tint = Color.White,
                        containerColor = Color.Black.copy(alpha = 0.65f),
                        size = 38.dp
                    )
                    ActionCircleButton(
                        icon = if (isFullscreen) Icons.Rounded.FullscreenExit else Icons.Rounded.Fullscreen,
                        contentDescription = "Pantalla completa",
                        onClick = onToggleFullscreen,
                        tint = Color.White,
                        containerColor = Color.Black.copy(alpha = 0.65f),
                        size = 38.dp
                    )
                }
            }
        }
    }
}

/** Relative seek kept inside the video: seeking past the end would restart the loop. */
private fun Player.seekBy(deltaMs: Long) {
    val end = duration.takeIf { it > 0L }?.minus(500L)?.coerceAtLeast(0L) ?: Long.MAX_VALUE
    seekTo((currentPosition + deltaMs).coerceIn(0L, end))
}

@Composable
private fun SmartEmbedWebView(
    video: ViralVideo,
    forceWebPage: Boolean,
    reloadNonce: Int,
    isFullscreen: Boolean,
    screenWidthDp: Int,
    onExitFullscreen: () -> Unit,
    onCapturedMediaUrl: (String, String) -> Unit,
    modifier: Modifier = Modifier
) {
    var isLoading by remember(video.id, forceWebPage, reloadNonce) { mutableStateOf(true) }
    var customFullscreenView by remember { mutableStateOf<View?>(null) }
    var customViewCallback by remember { mutableStateOf<WebChromeClient.CustomViewCallback?>(null) }
    var webViewRef by remember { mutableStateOf<WebView?>(null) }
    PauseInBackground(webViewRef)

    // Back leaves the embed's own fullscreen first; without telling the page, its button stays broken
    BackHandler(enabled = customFullscreenView != null) {
        customViewCallback?.onCustomViewHidden()
        customViewCallback = null
        customFullscreenView = null
    }

    Box(modifier = modifier.background(Color.Black)) {
        AndroidView(
            factory = { ctx ->
                WebView(ctx).apply {
                    layoutParams = ViewGroup.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT,
                        ViewGroup.LayoutParams.MATCH_PARENT
                    )
                    setBackgroundColor(AndroidColor.BLACK)
                    applyEmbedSettings()
                    webViewRef = this
                    webViewClient = object : WebViewClient() {
                        override fun shouldInterceptRequest(
                            view: WebView?,
                            request: WebResourceRequest?
                        ): WebResourceResponse? {
                            val reqUrl = request?.url?.toString().orEmpty()
                            val lower = reqUrl.lowercase()
                            if (reqUrl.startsWith("https://") &&
                                (lower.contains(".mp4") || lower.contains("videoplayback") || lower.contains("mime=video")) &&
                                !lower.endsWith(".js") && !lower.endsWith(".jpg") && !lower.endsWith(".webp")
                            ) {
                                onCapturedMediaUrl(video.id, reqUrl)
                            }
                            return super.shouldInterceptRequest(view, request)
                        }

                        override fun onPageFinished(view: WebView?, url: String?) {
                            isLoading = false
                            // Clean dark-mode & centered framing CSS for Instagram Reels and Facebook embeds
                            if (video.platform == Platform.INSTAGRAM) {
                                view?.evaluateJavascript(
                                    """
                                    (function(){
                                      var st = document.getElementById('zumbido-ig-css');
                                      if (!st) {
                                        st = document.createElement('style');
                                        st.id = 'zumbido-ig-css';
                                        st.innerHTML = 'html,body{background:#000!important;margin:0!important;padding:0!important;overflow-x:hidden!important;} .Embed{max-width:100%!important;width:100%!important;margin:0 auto!important;border:0!important;border-radius:0!important;background:#000!important;} .Header,.Footer,.SocialProof,.HoverCard,.Feedback{background:#0c0f18!important;color:#fff!important;border-color:#1f2433!important;} .Header a,.Header span,.Caption,.CaptionUsername,.UsernameText{color:#fff!important;} video{width:100%!important;height:auto!important;max-height:82vh!important;object-fit:contain!important;background:#000!important;}';
                                        document.head.appendChild(st);
                                      }
                                    })();
                                    """.trimIndent(),
                                    null
                                )
                            } else if (video.platform == Platform.FACEBOOK) {
                                view?.evaluateJavascript(
                                    """
                                    (function(){
                                      var st = document.getElementById('zumbido-fb-css');
                                      if (!st) {
                                        st = document.createElement('style');
                                        st.id = 'zumbido-fb-css';
                                        st.innerHTML = 'html,body{background:#000!important;margin:0!important;padding:0!important;width:100%!important;height:100%!important;overflow:hidden!important;} video{width:100%!important;height:100%!important;object-fit:contain!important;background:#000!important;}';
                                        document.head.appendChild(st);
                                      }
                                    })();
                                    """.trimIndent(),
                                    null
                                )
                            }
                        }

                        override fun shouldOverrideUrlLoading(
                            view: WebView?,
                            request: WebResourceRequest?
                        ): Boolean {
                            val target = request?.url?.toString().orEmpty()
                            // Keep playback strictly inside Zumbido WebView
                            return !(target.startsWith("http://") || target.startsWith("https://"))
                        }
                    }
                    webChromeClient = object : EmbedChromeClient() {
                        override fun onShowCustomView(view: View?, callback: CustomViewCallback?) {
                            customFullscreenView = view
                            customViewCallback = callback
                        }

                        override fun onHideCustomView() {
                            customViewCallback = null
                            customFullscreenView = null
                        }
                    }
                }
            },
            update = { webView ->
                val tagKey = "${video.id}_${forceWebPage}_$reloadNonce"
                if (webView.tag != tagKey) {
                    webView.tag = tagKey
                    isLoading = true
                    if (forceWebPage || video.embedUrl.isNullOrBlank()) {
                        webView.loadUrl(video.videoUrl)
                    } else if (video.platform == Platform.INSTAGRAM) {
                        // Load Instagram's official embed URL DIRECTLY (no double iframe) so the Reel
                        // scales smoothly and never clips controls or overflows horizontally!
                        webView.loadUrl(video.embedUrl)
                    } else if (video.platform == Platform.FACEBOOK) {
                        // Pass exact device width to Facebook's video plugin so it fits cleanly on screen!
                        val pluginWidth = screenWidthDp.coerceIn(320, 720)
                        val sizedFbUrl = if (video.embedUrl.contains("width=")) {
                            video.embedUrl
                        } else {
                            "${video.embedUrl}&width=$pluginWidth"
                        }
                        val iframeHtml = buildResponsiveEmbedHtml(sizedFbUrl, isFacebook = true)
                        webView.loadDataWithBaseURL("https://www.facebook.com", iframeHtml, "text/html", "UTF-8", null)
                    } else {
                        val baseOrigin = when (video.playbackSource) {
                            PlaybackSource.YOUTUBE_EMBED -> "https://www.youtube-nocookie.com"
                            PlaybackSource.TIKTOK_EMBED -> "https://www.tiktok.com"
                            else -> video.platform.baseUrl
                        }
                        val iframeHtml = buildResponsiveEmbedHtml(video.embedUrl, isFacebook = false)
                        webView.loadDataWithBaseURL(baseOrigin, iframeHtml, "text/html", "UTF-8", null)
                    }
                }
            },
            onRelease = { webView ->
                webView.stopLoading()
                webView.loadUrl("about:blank")
                webView.destroy()
            },
            modifier = Modifier.fillMaxSize()
        )

        // Custom fullscreen overlay if iframe requests native fullscreen
        customFullscreenView?.let { fsView ->
            AndroidView(
                factory = { ctx ->
                    FrameLayout(ctx).apply {
                        setBackgroundColor(AndroidColor.BLACK)
                        (fsView.parent as? ViewGroup)?.removeView(fsView)
                        addView(
                            fsView,
                            FrameLayout.LayoutParams(
                                ViewGroup.LayoutParams.MATCH_PARENT,
                                ViewGroup.LayoutParams.MATCH_PARENT
                            )
                        )
                    }
                },
                modifier = Modifier.fillMaxSize()
            )
        }

        if (isLoading) {
            CircularProgressIndicator(
                color = LocalZumbidoColors.current.accentPrimary,
                modifier = Modifier.align(Alignment.Center)
            )
        }

        if (isFullscreen) {
            ActionCircleButton(
                icon = Icons.Rounded.FullscreenExit,
                contentDescription = "Salir de pantalla completa",
                onClick = onExitFullscreen,
                tint = Color.White,
                containerColor = Color.Black.copy(alpha = 0.65f),
                size = 42.dp
            )
        }
    }
}

private fun buildResponsiveEmbedHtml(embedUrl: String, isFacebook: Boolean = false): String = """
    <!DOCTYPE html>
    <html lang="es">
    <head>
        <meta charset="utf-8" />
        <meta name="viewport" content="width=device-width, initial-scale=1.0, maximum-scale=1.0, user-scalable=no" />
        <style>
            * { box-sizing: border-box; }
            html, body {
                margin: 0; padding: 0; width: 100%; height: 100%;
                background: #000000; overflow: hidden;
                display: flex; align-items: center; justify-content: center;
            }
            iframe {
                width: 100%; height: 100%; max-width: 100vw; max-height: 100vh;
                border: 0; background: #000; display: block;
                ${if (isFacebook) "overflow: hidden;" else ""}
            }
        </style>
    </head>
    <body>
        <iframe
            src="$embedUrl"
            scrolling="no"
            allow="accelerometer; autoplay; clipboard-write; encrypted-media; gyroscope; picture-in-picture; web-share; fullscreen"
            allowfullscreen
            referrerpolicy="strict-origin-when-cross-origin">
        </iframe>
    </body>
    </html>
""".trimIndent()

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun PlayerMetaSummary(
    video: ViralVideo,
    isFavorite: Boolean,
    isDownloaded: Boolean,
    badgeStyle: BadgeStyle,
    onToggleFavorite: () -> Unit,
    onDownload: () -> Unit,
    onPlayNextRandom: () -> Unit,
    onHashtagClick: (String) -> Unit,
    onHashtagLongClick: (String) -> Unit,
    onShare: () -> Unit,
    onOpenExternal: () -> Unit
) {
    val ext = LocalZumbidoColors.current
    val playerHashtags = remember(video.id, video.title, video.tags) {
        Formatters.extractDisplayHashtags(
            title = video.title,
            description = video.description,
            tags = video.tags,
            creatorName = video.creatorName,
            limit = 6
        )
    }
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            PlatformBadge(platform = video.platform, badgeStyle = badgeStyle)
            ViralScorePill(score = video.viralScore)
            Text(
                text = "${video.category.emoji} ${video.category.displayName}",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        Text(
            text = video.title,
            style = MaterialTheme.typography.titleLarge,
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 3,
            overflow = TextOverflow.Ellipsis
        )

        Text(
            text = listOf(video.creatorName, video.creatorHandle, video.publishedLabel)
                .filter { it.isNotBlank() }.distinct().joinToString(" · "),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        if (playerHashtags.isNotEmpty()) {
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(7.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                playerHashtags.forEach { tag ->
                    HashtagChip(
                        tag = tag,
                        compact = false,
                        onClick = { onHashtagClick(tag) },
                        onLongClick = { onHashtagLongClick(tag) }
                    )
                }
            }
        }

        // Detailed exact metrics strip
        Surface(
            shape = RoundedCornerShape(14.dp),
            color = ext.subtleSurface,
            border = BorderStroke(1.dp, ext.cardBorder),
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                horizontalArrangement = Arrangement.SpaceEvenly,
                modifier = Modifier.padding(vertical = 10.dp, horizontal = 8.dp)
            ) {
                StatColumn(Icons.Rounded.Visibility, Formatters.metricLabel(video.views, video.viewsEstimated, exact = true), "Vistas", ext.accentSecondary)
                StatColumn(Icons.Rounded.FavoriteBorder, Formatters.metricLabel(video.likes, video.engagementEstimated, exact = true), "Likes", ext.accentPrimary)
                StatColumn(Icons.Rounded.ChatBubbleOutline, Formatters.metricLabel(video.comments, video.engagementEstimated, exact = true), "Comentarios", ext.accentTertiary)
            }
        }

        if (video.viewsEstimated || video.engagementEstimated) {
            Text(
                text = "~ cifra estimada: ${video.platform.displayName} no publica ese dato",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        // Action pills with Download button included
        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            PlayerActionButton(
                icon = if (isDownloaded) Icons.Rounded.DownloadDone else Icons.Rounded.Download,
                label = if (isDownloaded) "Bajado" else "Descargar",
                highlighted = isDownloaded,
                onClick = onDownload,
                modifier = Modifier.weight(1f)
            )
            PlayerActionButton(
                icon = if (isFavorite) Icons.Rounded.Bookmark else Icons.Rounded.BookmarkBorder,
                label = if (isFavorite) "Guardado" else "Guardar",
                highlighted = isFavorite,
                onClick = onToggleFavorite,
                modifier = Modifier.weight(1f)
            )
            PlayerActionButton(
                icon = Icons.Rounded.Shuffle,
                label = "Siguiente",
                highlighted = false,
                onClick = onPlayNextRandom,
                modifier = Modifier.weight(1f)
            )
            PlayerActionButton(
                icon = Icons.Rounded.Share,
                label = "Compartir",
                highlighted = false,
                onClick = onShare,
                modifier = Modifier.weight(1f)
            )
            PlayerActionButton(
                icon = Icons.Rounded.OpenInBrowser,
                label = "Original",
                highlighted = false,
                onClick = onOpenExternal,
                modifier = Modifier.weight(1f)
            )
        }
    }
}

@Composable
private fun StatColumn(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    value: String,
    label: String,
    tint: Color
) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Icon(icon, null, tint = tint, modifier = Modifier.size(18.dp))
        Spacer(Modifier.height(3.dp))
        Text(value, style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold), maxLines = 1)
        Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun PlayerActionButton(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    highlighted: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val ext = LocalZumbidoColors.current
    val shape = RoundedCornerShape(12.dp)
    Surface(
        shape = shape,
        color = if (highlighted) ext.accentPrimary.copy(alpha = 0.2f) else ext.subtleSurface,
        border = BorderStroke(1.dp, if (highlighted) ext.accentPrimary else ext.cardBorder),
        modifier = modifier
            .clip(shape)
            .tvFocusRing(shape = shape)
            .clickable(onClick = onClick)
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
            modifier = Modifier
                .height(58.dp)
                .padding(horizontal = 6.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = if (highlighted) ext.accentPrimary else MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.size(20.dp)
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = if (highlighted) ext.accentPrimary else MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun RelatedColumn(
    relatedVideos: List<ViralVideo>,
    badgeStyle: BadgeStyle,
    animationsEnabled: Boolean,
    onSelectRelated: (ViralVideo) -> Unit
) {
    Column(modifier = Modifier.fillMaxSize().padding(12.dp)) {
        Text(
            text = "Siguientes virales",
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onSurface
        )
        Spacer(Modifier.height(10.dp))
        LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            items(relatedVideos.take(20), key = { it.id }) { item ->
                RelatedVideoRow(
                    video = item,
                    badgeStyle = badgeStyle,
                    animationsEnabled = animationsEnabled,
                    onClick = { onSelectRelated(item) }
                )
            }
        }
    }
}

@Composable
private fun RelatedVideoRow(
    video: ViralVideo,
    badgeStyle: BadgeStyle,
    animationsEnabled: Boolean,
    onClick: () -> Unit
) {
    val ext = LocalZumbidoColors.current
    val shape = RoundedCornerShape(12.dp)
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(ext.subtleSurface.copy(alpha = 0.7f))
            .tvFocusRing(shape = shape, scaleOnFocus = 1.02f, animationsEnabled = animationsEnabled)
            .clickable(onClick = onClick)
            .padding(8.dp)
    ) {
        Box(
            modifier = Modifier
                .width(108.dp)
                .height(64.dp)
                .clip(RoundedCornerShape(8.dp))
                .background(Color.Black)
        ) {
            if (video.isVertical) {
                AsyncImage(
                    model = video.thumbnailUrl,
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize().alpha(0.35f)
                )
                AsyncImage(
                    model = video.thumbnailUrl,
                    contentDescription = video.title,
                    contentScale = ContentScale.Fit,
                    modifier = Modifier.fillMaxSize()
                )
            } else {
                AsyncImage(
                    model = video.thumbnailUrl,
                    contentDescription = video.title,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
            }
            PlatformBadge(
                platform = video.platform,
                badgeStyle = badgeStyle,
                compact = true,
                modifier = Modifier.align(Alignment.TopStart).padding(4.dp)
            )
        }
        Spacer(Modifier.width(10.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = video.title,
                style = MaterialTheme.typography.labelLarge,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(Modifier.height(3.dp))
            Text(
                text = "${video.creatorName} · ${Formatters.metricLabel(video.views, video.viewsEstimated)} vistas",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}
