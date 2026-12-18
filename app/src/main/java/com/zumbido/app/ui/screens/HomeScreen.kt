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
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material.icons.rounded.SystemUpdate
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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.zumbido.app.data.UpdateCheckStatus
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
    favoriteIds: Set<String>,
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
    onLoadMore: () -> Unit,
    onCheckAppUpdate: () -> Unit,
    onQuickToggleTheme: () -> Unit,
    onOpenImportUrl: () -> Unit,
    onOpenVideo: (ViralVideo) -> Unit,
    onToggleFavorite: (ViralVideo) -> Unit,
    onDownloadVideo: (ViralVideo) -> Unit,
    onShareVideo: (ViralVideo) -> Unit
) {
    val ext = LocalZumbidoColors.current
    val columns = adaptive.gridColumns(preferences.layoutStyle)
    var regionMenuExpanded by remember { mutableStateOf(false) }
    val gridState = rememberLazyGridState()

    // Automatic infinite scroll when user reaches the last 4 items (in addition to the manual button)
    val shouldAutoLoadMore by remember(filteredVideos.size, homeState.isLoadingMore, homeState.isRefreshing) {
        derivedStateOf {
            val total = gridState.layoutInfo.totalItemsCount
            val lastVisible = gridState.layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: 0
            filteredVideos.isNotEmpty() && lastVisible >= total - 4 && !homeState.isLoadingMore && !homeState.isRefreshing
        }
    }
    LaunchedEffect(shouldAutoLoadMore) {
        if (shouldAutoLoadMore) {
            onLoadMore()
        }
    }

    Column(modifier = Modifier.fillMaxSize()) {
        // Spacious Branded Top Bar (never crowded on narrow phones)
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier
                .fillMaxWidth()
                .padding(
                    start = adaptive.horizontalPadding,
                    end = adaptive.horizontalPadding,
                    top = 12.dp + adaptive.verticalSafePadding,
                    bottom = 10.dp
                )
        ) {
            ZumbidoLogoBadge(
                size = if (adaptive.isTv) 42.dp else 36.dp,
                showWordmark = true
            )
            Spacer(Modifier.weight(1f))
            ActionCircleButton(
                icon = Icons.Rounded.SystemUpdate,
                contentDescription = "Actualizar app",
                onClick = onCheckAppUpdate,
                tint = if (updateStatus is UpdateCheckStatus.Available) Color.White else MaterialTheme.colorScheme.onSurface,
                containerColor = if (updateStatus is UpdateCheckStatus.Available) ext.accentPrimary else ext.subtleSurface,
                size = 40.dp,
                animationsEnabled = preferences.animationsEnabled
            )
            ActionCircleButton(
                icon = Icons.Rounded.Link,
                contentDescription = "Pegar enlace viral",
                onClick = onOpenImportUrl,
                size = 40.dp,
                animationsEnabled = preferences.animationsEnabled
            )
            ActionCircleButton(
                icon = if (ext.isDark) Icons.Rounded.LightMode else Icons.Rounded.DarkMode,
                contentDescription = "Cambiar tema claro/oscuro",
                onClick = onQuickToggleTheme,
                size = 40.dp,
                animationsEnabled = preferences.animationsEnabled
            )
            ActionCircleButton(
                icon = Icons.Rounded.Refresh,
                contentDescription = "Recargar videos",
                onClick = onRefresh,
                size = 40.dp,
                animationsEnabled = preferences.animationsEnabled
            )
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
                top = 8.dp,
                bottom = 32.dp
            ),
            horizontalArrangement = Arrangement.spacedBy(14.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
            modifier = Modifier.fillMaxSize()
        ) {
            // Spacious Quick Actions Row: Region + Ruleta Viral + Mezclar
            item(span = { GridItemSpan(maxLineSpan) }, key = "hero_actions") {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    val actionShape = RoundedCornerShape(14.dp)

                    // Region Dropdown Button
                    Box(modifier = Modifier.weight(0.95f)) {
                        Surface(
                            shape = actionShape,
                            color = ext.subtleSurface,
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
                                modifier = Modifier.padding(horizontal = 10.dp)
                            ) {
                                Text(
                                    text = "${preferences.region.flag} ${if (preferences.region == HispanicRegion.ALL_HISPANIC) "Hispano" else preferences.region.displayName}",
                                    style = MaterialTheme.typography.labelLarge,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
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

                    // Ruleta Viral CTA
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center,
                        modifier = Modifier
                            .weight(1.15f)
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

                    // Mezclar Aleatorio CTA
                    Surface(
                        shape = actionShape,
                        color = ext.subtleSurface,
                        border = BorderStroke(1.dp, ext.cardBorder),
                        modifier = Modifier
                            .weight(0.9f)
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

            // Top 10 Virales del Momento Carousel
            if (topTrending.isNotEmpty() && homeState.selectedPlatform == null && homeState.selectedCategory == VideoCategory.ALL) {
                item(span = { GridItemSpan(maxLineSpan) }, key = "top_trending_section") {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Rounded.LocalFireDepartment,
                                contentDescription = null,
                                tint = ext.accentPrimary,
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(Modifier.width(6.dp))
                            Text(
                                text = "Top Virales del Momento",
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.ExtraBold)
                            )
                        }
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            itemsIndexed(topTrending, key = { _, v -> "top_${v.id}" }) { idx, video ->
                                TrendingRankCard(
                                    video = video,
                                    rank = idx + 1,
                                    badgeStyle = preferences.badgeStyle,
                                    animationsEnabled = preferences.animationsEnabled,
                                    onClick = { onOpenVideo(video) }
                                )
                            }
                        }
                    }
                }
            }

            // Clearly Separated Filter Rows (Platforms, Categories, Sort)
            item(span = { GridItemSpan(maxLineSpan) }, key = "platform_filters") {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(9.dp)) {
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
                            val count = homeState.allVideos.count { it.platform == platform }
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

                    LazyRow(horizontalArrangement = Arrangement.spacedBy(9.dp)) {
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

                    LazyRow(horizontalArrangement = Arrangement.spacedBy(9.dp)) {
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

            // Loading / Empty / Content
            if ((homeState.isLoading || homeState.isRefreshing) && filteredVideos.isEmpty()) {
                item(span = { GridItemSpan(maxLineSpan) }, key = "loading") {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 48.dp)
                    ) {
                        CircularProgressIndicator(color = ext.accentPrimary)
                        Spacer(Modifier.height(12.dp))
                        Text(
                            text = "Cargando videos reales de las 4 redes...",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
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
                            badgeStyle = preferences.badgeStyle,
                            showViralScore = preferences.showViralScore,
                            animationsEnabled = preferences.animationsEnabled,
                            onClick = { onOpenVideo(video) }
                        )
                    } else {
                        ViralVideoCard(
                            video = video,
                            isFavorite = favoriteIds.contains(video.id),
                            badgeStyle = preferences.badgeStyle,
                            showViralScore = preferences.showViralScore,
                            compactMetrics = preferences.compactMetrics,
                            animationsEnabled = preferences.animationsEnabled,
                            onClick = { onOpenVideo(video) },
                            onToggleFavorite = { onToggleFavorite(video) },
                            onDownload = { onDownloadVideo(video) },
                            onShare = { onShareVideo(video) }
                        )
                    }
                }

                // Prominent Endless "Cargar más videos" Button (touch & TV D-Pad ready)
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
                            .clickable(enabled = !homeState.isLoadingMore, onClick = onLoadMore)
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
