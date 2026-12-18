package com.zumbido.app.ui.screens

import android.annotation.SuppressLint
import android.graphics.Color as AndroidColor
import android.view.KeyEvent
import android.view.ViewGroup
import android.webkit.CookieManager
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.annotation.OptIn
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.pager.VerticalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.VolumeOff
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.BookmarkBorder
import androidx.compose.material.icons.rounded.ChatBubbleOutline
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FilterList
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material.icons.rounded.OpenInFull
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material.icons.rounded.Tag
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.PlayerView
import coil.compose.AsyncImage
import com.zumbido.app.model.HashtagTrend
import com.zumbido.app.model.Platform
import com.zumbido.app.model.UserPreferences
import com.zumbido.app.model.ViralVideo
import com.zumbido.app.ui.ZappingUiState
import com.zumbido.app.ui.components.ActionCircleButton
import com.zumbido.app.ui.components.HashtagChip
import com.zumbido.app.ui.components.PlatformAvatar
import com.zumbido.app.ui.components.PlatformBadge
import com.zumbido.app.ui.components.ViralScorePill
import com.zumbido.app.ui.components.ZumbidoFilterChip
import com.zumbido.app.ui.components.platformIcon
import com.zumbido.app.ui.theme.AdaptiveUiInfo
import com.zumbido.app.ui.theme.LocalZumbidoColors
import com.zumbido.app.util.Formatters
import kotlinx.coroutines.launch

/**
 * TikTok/Reels-grade inline auto-playing Zapping feed with:
 * - Instant quick filters by single Platform or specific #Hashtag (with live cross-platform fetch)
 * - Persistent hidden #hashtags respected automatically (long-press any chip to hide/manage)
 * - Double-tap favorite heart burst animation
 * - Thin progress bar, frosted glass controls, and Android TV D-Pad navigation
 */
@Composable
fun ZappingScreen(
    videos: List<ViralVideo>,
    allCatalogVideos: List<ViralVideo>,
    zappingState: ZappingUiState,
    trendingHashtags: List<HashtagTrend>,
    favoriteIds: Set<String>,
    preferences: UserPreferences,
    adaptive: AdaptiveUiInfo,
    onSelectPlatform: (Platform?) -> Unit,
    onSelectHashtag: (String?) -> Unit,
    onClearFilters: () -> Unit,
    onResolveInlineVideo: suspend (ViralVideo) -> ViralVideo,
    onCapturedMediaUrl: (String, String) -> Unit,
    onLoadMore: () -> Unit,
    onOpenFullDetails: (ViralVideo) -> Unit,
    onToggleFavorite: (ViralVideo) -> Unit,
    onDownloadVideo: (ViralVideo) -> Unit,
    onHashtagLongClick: (String) -> Unit,
    onShareVideo: (ViralVideo) -> Unit
) {
    val ext = LocalZumbidoColors.current
    val scope = rememberCoroutineScope()
    var shuffleNonce by remember { mutableLongStateOf(System.currentTimeMillis()) }
    var globalMuted by remember { mutableStateOf(false) }
    var showFiltersDrawer by remember { mutableStateOf(false) }
    var hashtagDraft by remember { mutableStateOf("") }

    val hasActiveFilter = zappingState.selectedPlatform != null || !zappingState.selectedHashtag.isNullOrBlank()
    val hiddenCount = preferences.hiddenHashtags.size

    val feedList = remember(
        videos.size,
        zappingState.selectedPlatform,
        zappingState.selectedHashtag,
        shuffleNonce
    ) {
        if (!zappingState.selectedHashtag.isNullOrBlank()) {
            videos
        } else {
            videos.shuffled(java.util.Random(shuffleNonce))
        }
    }

    val platformCounts = remember(allCatalogVideos) {
        Platform.entries.associateWith { p -> allCatalogVideos.count { it.platform == p } }
    }

    val bottomDockReserve = if (adaptive.useNavigationRail) 18.dp else 88.dp

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black)
    ) {
        // Main Vertical Pager or Empty/Loading State
        if (feedList.isEmpty()) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 28.dp)
            ) {
                if (zappingState.isSearchingRemote) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        CircularProgressIndicator(color = ext.accentSecondary)
                        Spacer(Modifier.height(14.dp))
                        Text(
                            text = "Buscando #${zappingState.selectedHashtag.orEmpty()} en vivo...",
                            color = Color.White,
                            style = MaterialTheme.typography.titleMedium
                        )
                    }
                } else {
                    Surface(
                        shape = RoundedCornerShape(24.dp),
                        color = Color(0xFF111524),
                        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.16f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            modifier = Modifier.padding(26.dp)
                        ) {
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier
                                    .size(54.dp)
                                    .clip(RoundedCornerShape(16.dp))
                                    .background(ext.accentSecondary.copy(alpha = 0.18f))
                            ) {
                                Icon(Icons.Rounded.Tag, null, tint = ext.accentSecondary, modifier = Modifier.size(28.dp))
                            }
                            Spacer(Modifier.height(12.dp))
                            Text(
                                text = "Sin videos para este filtro",
                                color = Color.White,
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                textAlign = TextAlign.Center
                            )
                            Spacer(Modifier.height(6.dp))
                            Text(
                                text = if (!zappingState.selectedHashtag.isNullOrBlank()) {
                                    "No encontramos más clips con #${zappingState.selectedHashtag}. Prueba otra red o limpia el filtro."
                                } else {
                                    "Cambia de plataforma o carga más videos virales."
                                },
                                color = Color.White.copy(alpha = 0.72f),
                                style = MaterialTheme.typography.bodySmall,
                                textAlign = TextAlign.Center
                            )
                            Spacer(Modifier.height(16.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                ZumbidoFilterChip(
                                    label = "Ver todas",
                                    selected = true,
                                    accentOverride = ext.accentPrimary,
                                    onClick = onClearFilters
                                )
                                ZumbidoFilterChip(
                                    label = "Cargar más",
                                    selected = false,
                                    onDarkOverlay = true,
                                    onClick = onLoadMore
                                )
                            }
                        }
                    }
                }
            }
        } else {
            val pagerState = rememberPagerState(pageCount = { feedList.size })

            LaunchedEffect(zappingState.selectedPlatform, zappingState.selectedHashtag, shuffleNonce) {
                pagerState.scrollToPage(0)
            }

            LaunchedEffect(pagerState.currentPage, feedList.size) {
                if (feedList.size > 4 && pagerState.currentPage >= feedList.size - 5 && !hasActiveFilter) {
                    onLoadMore()
                }
            }

            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .onPreviewKeyEvent { keyEvent ->
                        if (keyEvent.nativeKeyEvent.action == KeyEvent.ACTION_DOWN) {
                            when (keyEvent.nativeKeyEvent.keyCode) {
                                KeyEvent.KEYCODE_DPAD_DOWN -> {
                                    val next = (pagerState.currentPage + 1).coerceAtMost(feedList.lastIndex)
                                    scope.launch { pagerState.animateScrollToPage(next) }
                                    true
                                }
                                KeyEvent.KEYCODE_DPAD_UP -> {
                                    val prev = (pagerState.currentPage - 1).coerceAtLeast(0)
                                    scope.launch { pagerState.animateScrollToPage(prev) }
                                    true
                                }
                                KeyEvent.KEYCODE_DPAD_RIGHT -> {
                                    globalMuted = !globalMuted
                                    true
                                }
                                KeyEvent.KEYCODE_MENU -> {
                                    showFiltersDrawer = !showFiltersDrawer
                                    true
                                }
                                else -> false
                            }
                        } else false
                    }
            ) {
                VerticalPager(
                    state = pagerState,
                    beyondViewportPageCount = 0,
                    modifier = Modifier.fillMaxSize()
                ) { page ->
                    val video = feedList[page]
                    val isActive = pagerState.currentPage == page
                    val isFav = favoriteIds.contains(video.id)

                    ZappingVideoPage(
                        video = video,
                        pageIndex = page,
                        totalCount = feedList.size,
                        isActive = isActive,
                        isMuted = globalMuted,
                        isFavorite = isFav,
                        bottomDockReserve = bottomDockReserve,
                        preferences = preferences,
                        adaptive = adaptive,
                        onResolveInlineVideo = onResolveInlineVideo,
                        onCapturedMediaUrl = onCapturedMediaUrl,
                        onPrevPage = {
                            scope.launch { pagerState.animateScrollToPage((page - 1).coerceAtLeast(0)) }
                        },
                        onNextPage = {
                            scope.launch { pagerState.animateScrollToPage((page + 1).coerceAtMost(feedList.lastIndex)) }
                        },
                        onOpenFullDetails = { onOpenFullDetails(video) },
                        onToggleFavorite = { onToggleFavorite(video) },
                        onDownload = { onDownloadVideo(video) },
                        onHashtagClick = { tag -> onSelectHashtag(tag) },
                        onHashtagLongClick = onHashtagLongClick,
                        onShare = { onShareVideo(video) }
                    )
                }

                // Thin top position progress bar
                val progress = ((pagerState.currentPage + 1).toFloat() / feedList.size.coerceAtLeast(1).toFloat()).coerceIn(0f, 1f)
                LinearProgressIndicator(
                    progress = { progress },
                    color = ext.accentPrimary,
                    trackColor = Color.White.copy(alpha = 0.14f),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(2.5.dp)
                        .align(Alignment.TopCenter)
                )
            }
        }

        // Persistent Frosted Top Header + Animated Quick Filter Drawer
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .align(Alignment.TopCenter)
                .background(
                    Brush.verticalGradient(
                        listOf(
                            Color.Black.copy(alpha = if (showFiltersDrawer) 0.90f else 0.68f),
                            Color.Black.copy(alpha = if (showFiltersDrawer) 0.80f else 0.25f),
                            Color.Transparent
                        )
                    )
                )
                .statusBarsPadding()
                .padding(
                    start = adaptive.horizontalPadding,
                    end = adaptive.horizontalPadding,
                    top = 10.dp + adaptive.verticalSafePadding,
                    bottom = 10.dp
                )
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .clip(RoundedCornerShape(99.dp))
                            .background(Color.Black.copy(alpha = 0.56f))
                            .border(
                                1.dp,
                                Brush.horizontalGradient(listOf(ext.accentPrimary.copy(alpha = 0.7f), ext.accentSecondary.copy(alpha = 0.6f))),
                                RoundedCornerShape(99.dp)
                            )
                            .padding(horizontal = 10.dp, vertical = 5.dp)
                    ) {
                        Icon(Icons.Rounded.Bolt, null, tint = ext.accentTertiary, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(3.dp))
                        Text(
                            text = "ZAPPING",
                            color = Color.White,
                            style = MaterialTheme.typography.labelLarge.copy(
                                fontWeight = FontWeight.Black,
                                letterSpacing = 0.9.sp
                            )
                        )
                    }
                    if (zappingState.isSearchingRemote) {
                        CircularProgressIndicator(
                            color = ext.accentSecondary,
                            strokeWidth = 2.dp,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    ActionCircleButton(
                        icon = Icons.Rounded.FilterList,
                        contentDescription = "Filtros rápidos de Zapping",
                        onClick = { showFiltersDrawer = !showFiltersDrawer },
                        tint = if (showFiltersDrawer || hasActiveFilter) Color(0xFF042227) else Color.White,
                        containerColor = if (showFiltersDrawer || hasActiveFilter) ext.accentSecondary else Color.Black.copy(alpha = 0.55f),
                        showBadgeDot = hasActiveFilter && !showFiltersDrawer,
                        badgeDotColor = ext.accentPrimary,
                        size = 38.dp
                    )
                    ActionCircleButton(
                        icon = if (globalMuted) Icons.AutoMirrored.Rounded.VolumeOff else Icons.AutoMirrored.Rounded.VolumeUp,
                        contentDescription = "Silenciar",
                        onClick = { globalMuted = !globalMuted },
                        tint = Color.White,
                        containerColor = Color.Black.copy(alpha = 0.55f),
                        size = 38.dp
                    )
                    ActionCircleButton(
                        icon = Icons.Rounded.Shuffle,
                        contentDescription = "Mezclar",
                        onClick = { shuffleNonce = System.nanoTime() },
                        tint = Color.White,
                        containerColor = Color.Black.copy(alpha = 0.55f),
                        size = 38.dp
                    )
                }
            }

            // Active Filter Pills Strip (visible even when drawer is closed!)
            if (hasActiveFilter && !showFiltersDrawer) {
                Spacer(Modifier.height(8.dp))
                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(7.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    zappingState.selectedPlatform?.let { p ->
                        item {
                            ZumbidoFilterChip(
                                label = "${p.displayName} ×",
                                selected = true,
                                leadingIcon = platformIcon(p),
                                accentOverride = Color(p.brandColorHex),
                                onClick = { onSelectPlatform(null) }
                            )
                        }
                    }
                    zappingState.selectedHashtag?.let { tag ->
                        item {
                            HashtagChip(
                                tag = tag,
                                highlighted = true,
                                onDarkOverlay = true,
                                showRemoveIcon = true,
                                onClick = { onSelectHashtag(null) },
                                onLongClick = { onHashtagLongClick(tag) }
                            )
                        }
                    }
                    item {
                        ZumbidoFilterChip(
                            label = "Limpiar",
                            selected = false,
                            onDarkOverlay = true,
                            onClick = onClearFilters
                        )
                    }
                }
            }

            // Expandable Frosted Filter Drawer
            AnimatedVisibility(
                visible = showFiltersDrawer,
                enter = expandVertically(animationSpec = tween(220)) + fadeIn(animationSpec = tween(180)),
                exit = shrinkVertically(animationSpec = tween(180)) + fadeOut(animationSpec = tween(150))
            ) {
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = Color(0xE80D1120),
                    border = BorderStroke(1.dp, Color.White.copy(alpha = 0.16f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 10.dp)
                ) {
                    Column(
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.padding(14.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = "Filtros rápidos de Zapping",
                                color = Color.White,
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.ExtraBold)
                            )
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                if (hiddenCount > 0) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(99.dp))
                                            .background(ext.dangerRed.copy(alpha = 0.18f))
                                            .padding(horizontal = 7.dp, vertical = 3.dp)
                                    ) {
                                        Icon(Icons.Rounded.VisibilityOff, null, tint = ext.dangerRed, modifier = Modifier.size(12.dp))
                                        Spacer(Modifier.width(3.dp))
                                        Text(
                                            text = "$hiddenCount ocultos",
                                            color = Color.White,
                                            style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp)
                                        )
                                    }
                                }
                                if (hasActiveFilter) {
                                    Text(
                                        text = "Limpiar",
                                        color = ext.accentSecondary,
                                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                        modifier = Modifier.clickable {
                                            hashtagDraft = ""
                                            onClearFilters()
                                        }
                                    )
                                }
                            }
                        }

                        // Platform Filter Row
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                            item {
                                ZumbidoFilterChip(
                                    label = "Todas (${allCatalogVideos.size})",
                                    selected = zappingState.selectedPlatform == null,
                                    accentOverride = ext.accentPrimary,
                                    onDarkOverlay = true,
                                    onClick = { onSelectPlatform(null) }
                                )
                            }
                            items(Platform.entries) { p ->
                                ZumbidoFilterChip(
                                    label = "${p.displayName} (${platformCounts[p] ?: 0})",
                                    selected = zappingState.selectedPlatform == p,
                                    leadingIcon = platformIcon(p),
                                    accentOverride = Color(p.brandColorHex),
                                    onDarkOverlay = true,
                                    onClick = {
                                        onSelectPlatform(if (zappingState.selectedPlatform == p) null else p)
                                    }
                                )
                            }
                        }

                        // Custom #Hashtag Input
                        OutlinedTextField(
                            value = hashtagDraft,
                            onValueChange = { hashtagDraft = it },
                            placeholder = {
                                Text(
                                    text = "Filtrar por #hashtag (ej: humor, gatos)...",
                                    color = Color.White.copy(alpha = 0.55f),
                                    style = MaterialTheme.typography.bodySmall,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            },
                            leadingIcon = {
                                Icon(Icons.Rounded.Tag, null, tint = ext.accentSecondary, modifier = Modifier.size(18.dp))
                            },
                            trailingIcon = {
                                if (hashtagDraft.isNotBlank()) {
                                    IconButton(
                                        onClick = {
                                            val target = hashtagDraft
                                            hashtagDraft = ""
                                            onSelectHashtag(target)
                                            showFiltersDrawer = false
                                        }
                                    ) {
                                        Icon(Icons.Rounded.Bolt, contentDescription = "Aplicar hashtag", tint = ext.accentSecondary)
                                    }
                                } else if (!zappingState.selectedHashtag.isNullOrBlank()) {
                                    IconButton(onClick = { onSelectHashtag(null) }) {
                                        Icon(Icons.Rounded.Close, contentDescription = "Quitar hashtag", tint = Color.White)
                                    }
                                }
                            },
                            singleLine = true,
                            shape = RoundedCornerShape(14.dp),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedTextColor = Color.White,
                                unfocusedTextColor = Color.White,
                                focusedBorderColor = ext.accentSecondary,
                                unfocusedBorderColor = Color.White.copy(alpha = 0.24f),
                                focusedContainerColor = Color.White.copy(alpha = 0.08f),
                                unfocusedContainerColor = Color.White.copy(alpha = 0.06f)
                            ),
                            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                            keyboardActions = KeyboardActions(
                                onSearch = {
                                    if (hashtagDraft.isNotBlank()) {
                                        val target = hashtagDraft
                                        hashtagDraft = ""
                                        onSelectHashtag(target)
                                        showFiltersDrawer = false
                                    }
                                }
                            ),
                            modifier = Modifier.fillMaxWidth()
                        )

                        // Trending #Hashtags Quick Row (tap = filter Zapping, long-press = hide/manage!)
                        if (trendingHashtags.isNotEmpty()) {
                            Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                                Text(
                                    text = "Toca para filtrar · Mantén pulsado para ocultar",
                                    color = Color.White.copy(alpha = 0.56f),
                                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp)
                                )
                                LazyRow(horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                                    items(trendingHashtags.take(14), key = { "zf_${it.tag}" }) { trend ->
                                        val isActiveTag = zappingState.selectedHashtag?.equals(
                                            Formatters.normalizeTagSlug(trend.tag), ignoreCase = true
                                        ) == true
                                        HashtagChip(
                                            tag = trend.tag,
                                            count = trend.count,
                                            highlighted = isActiveTag,
                                            onDarkOverlay = !isActiveTag,
                                            onClick = {
                                                onSelectHashtag(if (isActiveTag) null else trend.tag)
                                                showFiltersDrawer = false
                                            },
                                            onLongClick = { onHashtagLongClick(trend.tag) }
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ZappingVideoPage(
    video: ViralVideo,
    pageIndex: Int,
    totalCount: Int,
    isActive: Boolean,
    isMuted: Boolean,
    isFavorite: Boolean,
    bottomDockReserve: androidx.compose.ui.unit.Dp,
    preferences: UserPreferences,
    adaptive: AdaptiveUiInfo,
    onResolveInlineVideo: suspend (ViralVideo) -> ViralVideo,
    onCapturedMediaUrl: (String, String) -> Unit,
    onPrevPage: () -> Unit,
    onNextPage: () -> Unit,
    onOpenFullDetails: () -> Unit,
    onToggleFavorite: () -> Unit,
    onDownload: () -> Unit,
    onHashtagClick: (String) -> Unit,
    onHashtagLongClick: (String) -> Unit,
    onShare: () -> Unit
) {
    val ext = LocalZumbidoColors.current
    val scope = rememberCoroutineScope()
    var resolvedVideo by remember(video.id) { mutableStateOf(video) }
    var isResolving by remember(video.id) { mutableStateOf(false) }
    var exoFailed by remember(video.id) { mutableStateOf(false) }
    val heartScale = remember { Animatable(0f) }
    val heartAlpha = remember { Animatable(0f) }

    LaunchedEffect(video.id, isActive) {
        if (isActive && resolvedVideo.directStreamUrl.isNullOrBlank() &&
            (video.platform == Platform.TIKTOK || video.platform == Platform.FACEBOOK)
        ) {
            isResolving = true
            resolvedVideo = runCatching { onResolveInlineVideo(video) }.getOrDefault(video)
            isResolving = false
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black)
            .pointerInput(video.id, isFavorite) {
                detectTapGestures(
                    onDoubleTap = {
                        if (!isFavorite) onToggleFavorite()
                        scope.launch {
                            heartScale.snapTo(0.4f)
                            heartAlpha.snapTo(1f)
                            launch {
                                heartScale.animateTo(
                                    1.25f,
                                    animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy)
                                )
                            }
                            heartAlpha.animateTo(0f, animationSpec = tween(durationMillis = 650, delayMillis = 120))
                        }
                    }
                )
            }
    ) {
        AsyncImage(
            model = video.thumbnailUrl,
            contentDescription = video.title,
            contentScale = if (video.isVertical) ContentScale.Crop else ContentScale.Fit,
            modifier = Modifier.fillMaxSize()
        )

        if (isActive) {
            val mp4Url = resolvedVideo.directStreamUrl
            if (!mp4Url.isNullOrBlank() && !exoFailed) {
                ZappingInlineExoPlayer(
                    streamUrl = mp4Url,
                    isVertical = resolvedVideo.isVertical,
                    isMuted = isMuted,
                    onError = { exoFailed = true },
                    modifier = Modifier.fillMaxSize()
                )
            } else if (!isResolving) {
                ZappingInlineWebView(
                    video = resolvedVideo,
                    screenWidthDp = adaptive.screenWidthDp,
                    onCapturedMediaUrl = onCapturedMediaUrl,
                    modifier = Modifier.fillMaxSize()
                )
            } else {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.35f))
                ) {
                    CircularProgressIndicator(color = ext.accentPrimary)
                }
            }
        }

        // Bursting double-tap heart feedback
        if (heartAlpha.value > 0.01f) {
            Icon(
                imageVector = Icons.Rounded.Favorite,
                contentDescription = null,
                tint = ext.accentPrimary,
                modifier = Modifier
                    .align(Alignment.Center)
                    .size(104.dp)
                    .scale(heartScale.value)
                    .alpha(heartAlpha.value)
            )
        }

        // Bottom subtle legibility gradient
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(250.dp)
                .align(Alignment.BottomCenter)
                .background(
                    Brush.verticalGradient(
                        listOf(Color.Transparent, Color.Black.copy(alpha = 0.55f), Color.Black.copy(alpha = 0.90f))
                    )
                )
        )

        // Right TikTok-Style Metrics & Actions Rail
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .navigationBarsPadding()
                .padding(end = adaptive.horizontalPadding, bottom = bottomDockReserve)
        ) {
            ZappingMetricPill(
                icon = Icons.Rounded.Visibility,
                value = Formatters.formatCompactCount(video.views),
                tint = ext.accentSecondary
            )
            ZappingMetricPill(
                icon = Icons.Rounded.Favorite,
                value = Formatters.formatCompactCount(video.likes),
                tint = ext.accentPrimary
            )
            ZappingMetricPill(
                icon = Icons.Rounded.ChatBubbleOutline,
                value = Formatters.formatCompactCount(video.comments),
                tint = Color.White
            )
            ActionCircleButton(
                icon = if (isFavorite) Icons.Rounded.Bookmark else Icons.Rounded.BookmarkBorder,
                contentDescription = "Guardar",
                onClick = onToggleFavorite,
                tint = if (isFavorite) ext.accentPrimary else Color.White,
                containerColor = Color.Black.copy(alpha = 0.58f),
                borderColor = if (isFavorite) ext.accentPrimary.copy(alpha = 0.7f) else Color.White.copy(alpha = 0.22f),
                size = 42.dp
            )
            ActionCircleButton(
                icon = Icons.Rounded.Download,
                contentDescription = "Descargar",
                onClick = onDownload,
                tint = ext.accentSecondary,
                containerColor = Color.Black.copy(alpha = 0.58f),
                borderColor = ext.accentSecondary.copy(alpha = 0.35f),
                size = 42.dp
            )
            ActionCircleButton(
                icon = Icons.Rounded.Share,
                contentDescription = "Compartir",
                onClick = onShare,
                tint = Color.White,
                containerColor = Color.Black.copy(alpha = 0.58f),
                size = 42.dp
            )
            ActionCircleButton(
                icon = Icons.Rounded.OpenInFull,
                contentDescription = "Abrir reproductor completo",
                onClick = onOpenFullDetails,
                tint = Color.White,
                containerColor = Color.Black.copy(alpha = 0.58f),
                size = 38.dp
            )
            if (adaptive.isTv) {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    ActionCircleButton(
                        icon = Icons.Rounded.KeyboardArrowUp,
                        contentDescription = "Anterior",
                        onClick = onPrevPage,
                        tint = Color.White,
                        containerColor = Color.Black.copy(alpha = 0.6f),
                        size = 36.dp
                    )
                    ActionCircleButton(
                        icon = Icons.Rounded.KeyboardArrowDown,
                        contentDescription = "Siguiente",
                        onClick = onNextPage,
                        tint = Color.White,
                        containerColor = Color.Black.copy(alpha = 0.6f),
                        size = 36.dp
                    )
                }
            }
        }

        // Bottom-Left Caption, Platform Badge, Creator Avatar & Interactive #Hashtags
        Column(
            modifier = Modifier
                .align(Alignment.BottomStart)
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(start = adaptive.horizontalPadding, end = 86.dp, bottom = bottomDockReserve)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(7.dp)
            ) {
                PlatformBadge(platform = video.platform, badgeStyle = preferences.badgeStyle, compact = true)
                ViralScorePill(score = video.viralScore)
                Text(
                    text = "${pageIndex + 1}/$totalCount",
                    color = Color.White.copy(alpha = 0.72f),
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold)
                )
            }
            Spacer(Modifier.height(7.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                PlatformAvatar(creatorName = video.creatorName, platform = video.platform, size = 26.dp)
                Spacer(Modifier.width(8.dp))
                Column {
                    Text(
                        text = video.creatorName,
                        color = Color.White,
                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.ExtraBold),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "${video.category.emoji} ${video.category.displayName}",
                        color = ext.accentSecondary,
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                        maxLines = 1
                    )
                }
            }
            Spacer(Modifier.height(5.dp))
            Text(
                text = video.title,
                color = Color.White,
                style = MaterialTheme.typography.titleMedium.copy(
                    fontWeight = FontWeight.Bold,
                    lineHeight = 20.sp
                ),
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            val zTags = remember(video.id, video.title, video.tags) {
                Formatters.extractDisplayHashtags(video.title, video.description, video.tags, video.creatorName, limit = 3)
            }
            if (zTags.isNotEmpty()) {
                Spacer(Modifier.height(7.dp))
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    zTags.forEach { tag ->
                        HashtagChip(
                            tag = tag,
                            compact = true,
                            onDarkOverlay = true,
                            onClick = { onHashtagClick(tag) },
                            onLongClick = { onHashtagLongClick(tag) }
                        )
                    }
                }
            }
        }
    }
}

@OptIn(UnstableApi::class)
@Composable
private fun ZappingInlineExoPlayer(
    streamUrl: String,
    isVertical: Boolean,
    isMuted: Boolean,
    onError: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    var isPaused by remember(streamUrl) { mutableStateOf(false) }
    var isBuffering by remember(streamUrl) { mutableStateOf(true) }

    val exoPlayer = remember(streamUrl) {
        ExoPlayer.Builder(context).build().apply {
            setMediaItem(MediaItem.fromUri(streamUrl))
            repeatMode = Player.REPEAT_MODE_ONE
            volume = if (isMuted) 0f else 1f
            playWhenReady = true
            prepare()
        }
    }

    LaunchedEffect(isMuted) {
        exoPlayer.volume = if (isMuted) 0f else 1f
    }

    DisposableEffect(exoPlayer) {
        val listener = object : Player.Listener {
            override fun onPlaybackStateChanged(playbackState: Int) {
                isBuffering = playbackState == Player.STATE_BUFFERING
            }

            override fun onPlayerError(error: PlaybackException) {
                onError()
            }
        }
        exoPlayer.addListener(listener)
        onDispose {
            exoPlayer.removeListener(listener)
            exoPlayer.release()
        }
    }

    Box(
        modifier = modifier
            .background(Color.Black)
            .clickable {
                if (exoPlayer.isPlaying) {
                    exoPlayer.pause()
                    isPaused = true
                } else {
                    exoPlayer.play()
                    isPaused = false
                }
            }
    ) {
        AndroidView(
            factory = { ctx ->
                PlayerView(ctx).apply {
                    player = exoPlayer
                    useController = false
                    resizeMode = if (isVertical) AspectRatioFrameLayout.RESIZE_MODE_ZOOM else AspectRatioFrameLayout.RESIZE_MODE_FIT
                    setBackgroundColor(AndroidColor.BLACK)
                }
            },
            update = { it.player = exoPlayer },
            modifier = Modifier.fillMaxSize()
        )

        if (isBuffering) {
            CircularProgressIndicator(
                color = LocalZumbidoColors.current.accentPrimary,
                modifier = Modifier.align(Alignment.Center)
            )
        } else if (isPaused) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .align(Alignment.Center)
                    .size(72.dp)
                    .clip(CircleShape)
                    .background(Color.Black.copy(alpha = 0.56f))
                    .border(1.4.dp, Color.White.copy(alpha = 0.35f), CircleShape)
            ) {
                Icon(
                    imageVector = Icons.Rounded.PlayArrow,
                    contentDescription = "Reanudar",
                    tint = Color.White,
                    modifier = Modifier.size(44.dp)
                )
            }
        }
    }
}

@SuppressLint("SetJavaScriptEnabled")
@Composable
private fun ZappingInlineWebView(
    video: ViralVideo,
    screenWidthDp: Int,
    onCapturedMediaUrl: (String, String) -> Unit,
    modifier: Modifier = Modifier
) {
    var isLoading by remember(video.id) { mutableStateOf(true) }

    Box(modifier = modifier.background(Color.Black)) {
        AndroidView(
            factory = { ctx ->
                WebView(ctx).apply {
                    layoutParams = ViewGroup.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT,
                        ViewGroup.LayoutParams.MATCH_PARENT
                    )
                    setBackgroundColor(AndroidColor.BLACK)
                    CookieManager.getInstance().setAcceptCookie(true)
                    CookieManager.getInstance().setAcceptThirdPartyCookies(this, true)
                    settings.apply {
                        javaScriptEnabled = true
                        domStorageEnabled = true
                        mediaPlaybackRequiresUserGesture = false
                        loadWithOverviewMode = true
                        useWideViewPort = true
                        mixedContentMode = WebSettings.MIXED_CONTENT_ALWAYS_ALLOW
                        userAgentString =
                            "Mozilla/5.0 (Linux; Android 14; Pixel 8) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0 Mobile Safari/537.36"
                    }
                    webViewClient = object : WebViewClient() {
                        override fun shouldInterceptRequest(
                            view: WebView?,
                            request: WebResourceRequest?
                        ): WebResourceResponse? {
                            val u = request?.url?.toString().orEmpty()
                            val lower = u.lowercase()
                            if (u.startsWith("https://") && lower.contains(".mp4") &&
                                !lower.contains("bytestart=") && !lower.contains("&range=")
                            ) {
                                onCapturedMediaUrl(video.id, u)
                            }
                            return super.shouldInterceptRequest(view, request)
                        }

                        override fun onPageFinished(view: WebView?, url: String?) {
                            isLoading = false
                            if (video.platform == Platform.INSTAGRAM) {
                                view?.evaluateJavascript(
                                    """
                                    (function(){
                                      var st = document.createElement('style');
                                      st.innerHTML = 'html,body{background:#000!important;margin:0!important;padding:0!important;} .Embed{background:#000!important;border:0!important;} .Header,.Footer,.SocialProof,.Feedback{display:none!important;} video{width:100vw!important;height:100vh!important;object-fit:contain!important;background:#000!important;}';
                                      document.head.appendChild(st);
                                      var v = document.querySelector('video');
                                      if (v) { v.play().catch(function(){}); }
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
                            return !(target.startsWith("http://") || target.startsWith("https://"))
                        }
                    }
                }
            },
            update = { webView ->
                if (webView.tag != video.id) {
                    webView.tag = video.id
                    isLoading = true
                    val embed = video.embedUrl
                    when {
                        embed.isNullOrBlank() -> webView.loadUrl(video.videoUrl)
                        video.platform == Platform.INSTAGRAM -> webView.loadUrl(embed)
                        video.platform == Platform.FACEBOOK -> {
                            val w = screenWidthDp.coerceIn(320, 720)
                            val sized = if (embed.contains("width=")) embed else "$embed&width=$w"
                            val html = "<!DOCTYPE html><html><body style='margin:0;background:#000;display:flex;align-items:center;justify-content:center;height:100vh;overflow:hidden'><iframe src='$sized' style='width:100vw;height:100vh;border:0' allow='autoplay;fullscreen'></iframe></body></html>"
                            webView.loadDataWithBaseURL("https://www.facebook.com", html, "text/html", "UTF-8", null)
                        }
                        else -> {
                            val origin = if (video.platform == Platform.YOUTUBE) "https://www.youtube-nocookie.com" else "https://www.tiktok.com"
                            val html = "<!DOCTYPE html><html><body style='margin:0;background:#000;overflow:hidden'><iframe src='$embed' style='width:100vw;height:100vh;border:0' allow='autoplay;fullscreen;encrypted-media;picture-in-picture' allowfullscreen></iframe></body></html>"
                            webView.loadDataWithBaseURL(origin, html, "text/html", "UTF-8", null)
                        }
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

        if (isLoading) {
            CircularProgressIndicator(
                color = LocalZumbidoColors.current.accentPrimary,
                modifier = Modifier.align(Alignment.Center)
            )
        }
    }
}

@Composable
private fun ZappingMetricPill(
    icon: ImageVector,
    value: String,
    tint: Color
) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .size(38.dp)
                .clip(CircleShape)
                .background(Color.Black.copy(alpha = 0.42f))
        ) {
            Icon(icon, null, tint = tint, modifier = Modifier.size(22.dp))
        }
        Spacer(Modifier.height(2.dp))
        Text(
            text = value,
            color = Color.White,
            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.ExtraBold)
        )
    }
}
