package com.zumbido.app.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AddCircleOutline
import androidx.compose.material.icons.rounded.Casino
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.LightMode
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material.icons.rounded.SystemUpdate
import androidx.compose.material.icons.rounded.Tag
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.zumbido.app.data.UpdateCheckStatus
import com.zumbido.app.model.HashtagTrend
import com.zumbido.app.model.HispanicRegion
import com.zumbido.app.model.LayoutStyle
import com.zumbido.app.model.Platform
import com.zumbido.app.model.SortMode
import com.zumbido.app.model.UserPreferences
import com.zumbido.app.model.VideoCategory
import com.zumbido.app.model.ViralVideo
import com.zumbido.app.ui.HomeUiState
import com.zumbido.app.ui.components.ActionCircleButton
import com.zumbido.app.ui.components.CompactGridVideoCard
import com.zumbido.app.ui.components.HashtagChip
import com.zumbido.app.ui.components.HeroSpotlightCard
import com.zumbido.app.ui.components.SectionHeader
import com.zumbido.app.ui.components.ShimmerVideoCardPlaceholder
import com.zumbido.app.ui.components.TrendingRankCard
import com.zumbido.app.ui.components.ViralVideoCard
import com.zumbido.app.ui.components.ZumbidoFilterChip
import com.zumbido.app.ui.components.ZumbidoLogoBadge
import com.zumbido.app.ui.components.platformIcon
import com.zumbido.app.ui.theme.AdaptiveUiInfo
import com.zumbido.app.ui.theme.LocalZumbidoColors
import com.zumbido.app.ui.theme.tvFocusRing

@Composable
fun HomeScreen(
    homeState: HomeUiState,
    filteredVideos: List<ViralVideo>,
    topTrending: List<ViralVideo>,
    trendingHashtags: List<HashtagTrend>,
    favoriteIds: Set<String>,
    downloadedIds: Set<String>,
    updateStatus: UpdateCheckStatus,
    preferences: UserPreferences,
    adaptive: AdaptiveUiInfo,
    onSelectPlatform: (Platform?) -> Unit,
    onSelectCategory: (VideoCategory) -> Unit,
    onSelectSort: (SortMode) -> Unit,
    onSelectRegion: (HispanicRegion) -> Unit,
    onReshuffle: () -> Unit,
    onSurpriseMe: () -> Unit,
    onRefresh: () -> Unit,
    onLoadMore: (auto: Boolean) -> Unit,
    onCheckAppUpdate: () -> Unit,
    onQuickToggleTheme: () -> Unit,
    onOpenImportUrl: () -> Unit,
    onOpenSearch: (Boolean) -> Unit,
    onHashtagClick: (String) -> Unit,
    onHashtagLongClick: (String) -> Unit,
    onOpenVideo: (ViralVideo) -> Unit,
    onToggleFavorite: (ViralVideo) -> Unit,
    onDownloadVideo: (ViralVideo) -> Unit,
    onShareVideo: (ViralVideo) -> Unit
) {
    val ext = LocalZumbidoColors.current
    val columns = adaptive.gridColumns(preferences.layoutStyle)
    var regionMenuExpanded by remember { mutableStateOf(false) }
    val gridState = rememberLazyGridState()
    // The grid keeps its position by item, so sections that arrive a moment later (the #1 card,
    // hashtags) would end up hidden above. Stay at the top until the user actually scrolls.
    var userScrolled by remember { mutableStateOf(false) }
    LaunchedEffect(gridState) {
        snapshotFlow { gridState.isScrollInProgress }.collect {
            userScrolled = gridState.firstVisibleItemIndex > 0 || gridState.firstVisibleItemScrollOffset > 0
        }
    }
    LaunchedEffect(topTrending.isNotEmpty(), trendingHashtags.isNotEmpty(), topTrending.firstOrNull()?.id) {
        if (!userScrolled) gridState.scrollToItem(0)
    }
    val platformCounts = remember(homeState.allVideos) { homeState.allVideos.groupingBy { it.platform }.eachCount() }

    val shouldAutoLoadMore by remember(filteredVideos.size, homeState.isLoadingMore, homeState.isRefreshing) {
        derivedStateOf {
            val total = gridState.layoutInfo.totalItemsCount
            val lastVisible = gridState.layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: 0
            filteredVideos.isNotEmpty() && lastVisible >= total - 4 && !homeState.isLoadingMore && !homeState.isRefreshing
        }
    }
    LaunchedEffect(shouldAutoLoadMore) {
        if (shouldAutoLoadMore) {
            onLoadMore(true)
        }
    }

    Column(modifier = Modifier.fillMaxSize()) {
        // Ambient Gradient Branded Header
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(
                    Brush.verticalGradient(
                        colors = listOf(ext.ambientGlowStart, ext.ambientGlowEnd, Color.Transparent)
                    )
                )
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(
                        start = adaptive.horizontalPadding,
                        end = adaptive.horizontalPadding,
                        top = 12.dp + adaptive.verticalSafePadding,
                        bottom = 8.dp
                    )
            ) {
                ZumbidoLogoBadge(
                    size = if (adaptive.isTv) 42.dp else 38.dp,
                    showWordmark = true,
                    showTagline = true
                )
                Spacer(Modifier.weight(1f))
                ActionCircleButton(
                    icon = Icons.Rounded.SystemUpdate,
                    contentDescription = "Actualizar app",
                    onClick = onCheckAppUpdate,
                    tint = if (updateStatus is UpdateCheckStatus.Available) Color.White else MaterialTheme.colorScheme.onSurface,
                    containerColor = if (updateStatus is UpdateCheckStatus.Available) ext.accentPrimary else ext.subtleSurface,
                    size = 38.dp,
                    animationsEnabled = preferences.animationsEnabled
                )
                ActionCircleButton(
                    icon = Icons.Rounded.Link,
                    contentDescription = "Pegar enlace viral",
                    onClick = onOpenImportUrl,
                    size = 38.dp,
                    animationsEnabled = preferences.animationsEnabled
                )
                ActionCircleButton(
                    icon = if (ext.isDark) Icons.Rounded.LightMode else Icons.Rounded.DarkMode,
                    contentDescription = "Cambiar tema claro/oscuro",
                    onClick = onQuickToggleTheme,
                    size = 38.dp,
                    animationsEnabled = preferences.animationsEnabled
                )
                ActionCircleButton(
                    icon = Icons.Rounded.Refresh,
                    contentDescription = "Recargar videos",
                    onClick = onRefresh,
                    size = 38.dp,
                    animationsEnabled = preferences.animationsEnabled
                )
            }

            // Quick Search & #Hashtag Pill Trigger
            val searchPillShape = RoundedCornerShape(99.dp)
            Surface(
                shape = searchPillShape,
                color = ext.cardElevated.copy(alpha = 0.92f),
                border = BorderStroke(1.dp, ext.cardBorderHighlight.copy(alpha = 0.65f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = adaptive.horizontalPadding, vertical = 2.dp)
                    .clip(searchPillShape)
                    .tvFocusRing(shape = searchPillShape, animationsEnabled = preferences.animationsEnabled)
                    .clickable { onOpenSearch(false) }
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.padding(start = 14.dp, end = 6.dp, top = 6.dp, bottom = 6.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Search,
                        contentDescription = null,
                        tint = ext.accentPrimary,
                        modifier = Modifier.size(19.dp)
                    )
                    Spacer(Modifier.width(9.dp))
                    Text(
                        text = "Buscar videos, creadores o #hashtags...",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    Spacer(Modifier.width(6.dp))
                    Surface(
                        shape = RoundedCornerShape(99.dp),
                        color = ext.accentSecondary.copy(alpha = 0.16f),
                        border = BorderStroke(1.dp, ext.accentSecondary.copy(alpha = 0.45f)),
                        modifier = Modifier
                            .clip(RoundedCornerShape(99.dp))
                            .clickable { onOpenSearch(true) }
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Tag,
                                contentDescription = "Buscar por hashtag",
                                tint = ext.accentSecondary,
                                modifier = Modifier.size(14.dp)
                            )
                            Spacer(Modifier.width(2.dp))
                            Text(
                                text = "Hashtags",
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                color = ext.accentSecondary,
                                maxLines = 1
                            )
                        }
                    }
                }
            }
            Spacer(Modifier.height(6.dp))
        }

        if (updateStatus is UpdateCheckStatus.Available) {
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = ext.accentPrimary.copy(alpha = 0.18f),
                border = BorderStroke(1.dp, ext.accentPrimary),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = adaptive.horizontalPadding, vertical = 4.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .tvFocusRing(shape = RoundedCornerShape(14.dp))
                    .clickable(onClick = onCheckAppUpdate)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.SystemUpdate,
                        contentDescription = null,
                        tint = ext.accentPrimary,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(Modifier.width(10.dp))
                    Text(
                        text = "Nueva actualización v${updateStatus.release.versionName} disponible · Toca para actualizar",
                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 2
                    )
                }
            }
        }

        if (homeState.isRefreshing) {
            LinearProgressIndicator(
                color = ext.accentPrimary,
                trackColor = ext.subtleSurface,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(3.dp)
            )
        }

        LazyVerticalGrid(
            state = gridState,
            columns = GridCells.Fixed(columns),
            contentPadding = PaddingValues(
                start = adaptive.horizontalPadding,
                end = adaptive.horizontalPadding,
                top = 6.dp,
                bottom = if (adaptive.useNavigationRail) 32.dp else 108.dp
            ),
            horizontalArrangement = Arrangement.spacedBy(14.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
            modifier = Modifier.fillMaxSize()
        ) {
            // Cinematic #1 Viral Spotlight Card
            if (topTrending.isNotEmpty() && homeState.selectedPlatform == null && homeState.selectedCategory == VideoCategory.ALL) {
                item(span = { GridItemSpan(maxLineSpan) }, key = "hero_spotlight") {
                    HeroSpotlightCard(
                        video = topTrending.first(),
                        badgeStyle = preferences.badgeStyle,
                        animationsEnabled = preferences.animationsEnabled,
                        onPlay = { onOpenVideo(topTrending.first()) },
                        onSurpriseMe = onSurpriseMe
                    )
                }
            }

            // Sleek Quick Actions Row: Region + Ruleta Viral + Mezclar
            item(span = { GridItemSpan(maxLineSpan) }, key = "hero_actions") {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    val actionShape = RoundedCornerShape(14.dp)

                    Box(modifier = Modifier.weight(0.95f)) {
                        Surface(
                            shape = actionShape,
                            color = ext.cardElevated,
                            border = BorderStroke(1.dp, ext.cardBorder),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(46.dp)
                                .clip(actionShape)
                                .tvFocusRing(shape = actionShape, animationsEnabled = preferences.animationsEnabled)
                                .clickable { regionMenuExpanded = true }
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.Center,
                                modifier = Modifier.padding(horizontal = 7.dp)
                            ) {
                                Text(
                                    text = "${preferences.region.flag} ${if (preferences.region == HispanicRegion.ALL_HISPANIC) "Hispano" else preferences.region.displayName}",
                                    style = MaterialTheme.typography.labelLarge,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    // Long names give way to the arrow, not the other way round
                                    modifier = Modifier.weight(1f, fill = false)
                                )
                                Spacer(Modifier.width(2.dp))
                                Icon(
                                    imageVector = Icons.Rounded.KeyboardArrowDown,
                                    contentDescription = "Elegir región",
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                        DropdownMenu(
                            expanded = regionMenuExpanded,
                            onDismissRequest = { regionMenuExpanded = false }
                        ) {
                            HispanicRegion.entries.forEach { region ->
                                DropdownMenuItem(
                                    text = {
                                        Text(
                                            text = "${region.flag}  ${region.displayName}",
                                            fontWeight = if (region == preferences.region) FontWeight.Bold else FontWeight.Normal
                                        )
                                    },
                                    onClick = {
                                        regionMenuExpanded = false
                                        onSelectRegion(region)
                                    }
                                )
                            }
                        }
                    }

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center,
                        modifier = Modifier
                            .weight(1.18f)
                            .height(46.dp)
                            .clip(actionShape)
                            .background(
                                Brush.horizontalGradient(listOf(ext.accentPrimary, ext.accentTertiary))
                            )
                            .tvFocusRing(shape = actionShape, animationsEnabled = preferences.animationsEnabled)
                            .clickable(onClick = onSurpriseMe)
                            .padding(horizontal = 12.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Casino,
                            contentDescription = null,
                            tint = Color.White,
                            modifier = Modifier.size(19.dp)
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = "Ruleta Viral",
                            color = Color.White,
                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.ExtraBold),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    Surface(
                        shape = actionShape,
                        color = ext.cardElevated,
                        border = BorderStroke(1.dp, ext.cardBorder),
                        modifier = Modifier
                            .weight(0.87f)
                            .height(46.dp)
                            .clip(actionShape)
                            .tvFocusRing(shape = actionShape, animationsEnabled = preferences.animationsEnabled)
                            .clickable(onClick = onReshuffle)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Center,
                            modifier = Modifier.padding(horizontal = 10.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Shuffle,
                                contentDescription = "Mezclar todo",
                                tint = ext.accentSecondary,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(Modifier.width(5.dp))
                            Text(
                                text = "Mezclar",
                                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }

            // Live Trending #Hashtags Strip (cross-platform!)
            if (trendingHashtags.isNotEmpty() && homeState.selectedPlatform == null && homeState.selectedCategory == VideoCategory.ALL) {
                item(span = { GridItemSpan(maxLineSpan) }, key = "trending_hashtags_strip") {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        SectionHeader(
                            title = "#Hashtags en tendencia",
                            icon = Icons.Rounded.Tag,
                            tint = ext.accentSecondary,
                            trailingText = "4 redes"
                        )
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            items(trendingHashtags.take(14), key = { "ht_${it.tag}" }) { trend ->
                                HashtagChip(
                                    tag = trend.tag,
                                    count = trend.count,
                                    platforms = trend.platforms,
                                    animationsEnabled = preferences.animationsEnabled,
                                    onClick = { onHashtagClick(trend.tag) },
                                    onLongClick = { onHashtagLongClick(trend.tag) }
                                )
                            }
                        }
                    }
                }
            }

            // Top Virales del Momento Carousel (#2..#10 when Spotlight shows #1)
            val carouselItems = if (topTrending.size > 1) topTrending.drop(1) else emptyList()
            if (carouselItems.isNotEmpty() && homeState.selectedPlatform == null && homeState.selectedCategory == VideoCategory.ALL) {
                item(span = { GridItemSpan(maxLineSpan) }, key = "top_trending_section") {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        SectionHeader(
                            title = if (preferences.region == HispanicRegion.ALL_HISPANIC) "Top Virales del Momento"
                            else "Top en ${preferences.region.flag} ${preferences.region.displayName}",
                            icon = Icons.Rounded.LocalFireDepartment,
                            tint = ext.accentPrimary,
                            trailingText = "Top ${topTrending.size}"
                        )
                        // A new ranking starts from #2 again instead of following the old position
                        val rankingState = remember(carouselItems.map { it.id }) { LazyListState() }
                        LazyRow(state = rankingState, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            itemsIndexed(carouselItems, key = { _, v -> "top_${v.id}" }) { idx, video ->
                                TrendingRankCard(
                                    video = video,
                                    rank = idx + 2,
                                    badgeStyle = preferences.badgeStyle,
                                    animationsEnabled = preferences.animationsEnabled,
                                    onClick = { onOpenVideo(video) }
                                )
                            }
                        }
                    }
                }
            }

            // Clearly Separated Filter Rows
            item(span = { GridItemSpan(maxLineSpan) }, key = "platform_filters") {
                Column(verticalArrangement = Arrangement.spacedBy(9.dp)) {
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        item {
                            val totalCount = homeState.allVideos.size
                            ZumbidoFilterChip(
                                label = "Todas ($totalCount)",
                                selected = homeState.selectedPlatform == null,
                                onClick = { onSelectPlatform(null) },
                                animationsEnabled = preferences.animationsEnabled
                            )
                        }
                        items(Platform.entries) { platform ->
                            val count = platformCounts[platform] ?: 0
                            ZumbidoFilterChip(
                                label = "${platform.displayName} ($count)",
                                selected = homeState.selectedPlatform == platform,
                                leadingIcon = platformIcon(platform),
                                accentOverride = Color(platform.brandColorHex),
                                onClick = {
                                    onSelectPlatform(if (homeState.selectedPlatform == platform) null else platform)
                                },
                                animationsEnabled = preferences.animationsEnabled
                            )
                        }
                    }

                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(VideoCategory.visibleEntries) { cat ->
                            ZumbidoFilterChip(
                                label = "${cat.emoji} ${cat.displayName}",
                                selected = homeState.selectedCategory == cat,
                                accentOverride = ext.accentTertiary,
                                onClick = { onSelectCategory(cat) },
                                animationsEnabled = preferences.animationsEnabled
                            )
                        }
                    }

                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(SortMode.entries) { mode ->
                            val prefix = when (mode) {
                                SortMode.RANDOM -> "🎲 "
                                SortMode.MOST_VIRAL -> "🔥 "
                                SortMode.MOST_LIKED -> "❤️ "
                                SortMode.MOST_COMMENTED -> "💬 "
                                SortMode.RECENT -> "🕒 "
                            }
                            ZumbidoFilterChip(
                                label = "$prefix${mode.displayName}",
                                selected = homeState.sortMode == mode,
                                accentOverride = ext.accentSecondary,
                                onClick = { onSelectSort(mode) },
                                animationsEnabled = preferences.animationsEnabled
                            )
                        }
                    }
                }
            }

            // Shimmer Loading / Empty / Content
            if ((homeState.isLoading || homeState.isRefreshing) && filteredVideos.isEmpty()) {
                items(count = if (columns == 1) 3 else 4, key = { "shimmer_$it" }) {
                    ShimmerVideoCardPlaceholder()
                }
            } else if (filteredVideos.isEmpty()) {
                item(span = { GridItemSpan(maxLineSpan) }, key = "empty") {
                    Surface(
                        shape = RoundedCornerShape(18.dp),
                        color = ext.cardElevated,
                        border = BorderStroke(1.dp, ext.cardBorder),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            modifier = Modifier.padding(28.dp)
                        ) {
                            Text(
                                text = "Sin videos para este filtro",
                                style = MaterialTheme.typography.titleMedium
                            )
                            Spacer(Modifier.height(6.dp))
                            Text(
                                text = "Toca Actualizar o cambia de categoría para cargar más virales.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Spacer(Modifier.height(14.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                ZumbidoFilterChip(
                                    label = "Ver todas",
                                    selected = true,
                                    onClick = {
                                        onSelectPlatform(null)
                                        onSelectCategory(VideoCategory.ALL)
                                    }
                                )
                                ZumbidoFilterChip(
                                    label = "Actualizar",
                                    selected = false,
                                    onClick = onRefresh
                                )
                            }
                        }
                    }
                }
            } else {
                items(
                    items = filteredVideos,
                    key = { it.id }
                ) { video ->
                    if (preferences.layoutStyle == LayoutStyle.COMPACT_GRID) {
                        CompactGridVideoCard(
                            video = video,
                            isFavorite = favoriteIds.contains(video.id),
                            isDownloaded = downloadedIds.contains(video.id),
                            badgeStyle = preferences.badgeStyle,
                            showViralScore = preferences.showViralScore,
                            animationsEnabled = preferences.animationsEnabled,
                            onClick = { onOpenVideo(video) }
                        )
                    } else {
                        ViralVideoCard(
                            video = video,
                            isFavorite = favoriteIds.contains(video.id),
                            isDownloaded = downloadedIds.contains(video.id),
                            badgeStyle = preferences.badgeStyle,
                            showViralScore = preferences.showViralScore,
                            compactMetrics = preferences.compactMetrics,
                            animationsEnabled = preferences.animationsEnabled,
                            onClick = { onOpenVideo(video) },
                            onToggleFavorite = { onToggleFavorite(video) },
                            onDownload = { onDownloadVideo(video) },
                            onShare = { onShareVideo(video) },
                            onHashtagClick = onHashtagClick,
                            onHashtagLongClick = onHashtagLongClick
                        )
                    }
                }

                // Prominent Endless "Cargar más videos" Button
                item(span = { GridItemSpan(maxLineSpan) }, key = "load_more_home") {
                    val btnShape = RoundedCornerShape(16.dp)
                    Surface(
                        shape = btnShape,
                        color = ext.cardElevated,
                        border = BorderStroke(1.2.dp, ext.accentPrimary.copy(alpha = 0.65f)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 8.dp, bottom = 12.dp)
                            .clip(btnShape)
                            .tvFocusRing(shape = btnShape, animationsEnabled = preferences.animationsEnabled)
                            .clickable(enabled = !homeState.isLoadingMore, onClick = { onLoadMore(false) })
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Center,
                            modifier = Modifier.padding(horizontal = 20.dp, vertical = 15.dp)
                        ) {
                            if (homeState.isLoadingMore) {
                                CircularProgressIndicator(
                                    color = ext.accentPrimary,
                                    strokeWidth = 2.5.dp,
                                    modifier = Modifier.size(20.dp)
                                )
                                Spacer(Modifier.width(10.dp))
                                Text(
                                    text = "Cargando más videos virales...",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            } else {
                                Icon(
                                    imageVector = Icons.Rounded.AddCircleOutline,
                                    contentDescription = null,
                                    tint = ext.accentPrimary,
                                    modifier = Modifier.size(22.dp)
                                )
                                Spacer(Modifier.width(8.dp))
                                Text(
                                    text = "Cargar más videos (${filteredVideos.size} mostrados)",
                                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
