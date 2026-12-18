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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Casino
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.LightMode
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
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
import androidx.compose.ui.unit.dp
import com.zumbido.app.model.HispanicRegion
import com.zumbido.app.model.LayoutStyle
import com.zumbido.app.model.Platform
import com.zumbido.app.model.SortMode
import com.zumbido.app.model.ThemeMode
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
    preferences: UserPreferences,
    adaptive: AdaptiveUiInfo,
    onSelectPlatform: (Platform?) -> Unit,
    onSelectCategory: (VideoCategory) -> Unit,
    onSelectSort: (SortMode) -> Unit,
    onSelectRegion: (HispanicRegion) -> Unit,
    onReshuffle: () -> Unit,
    onSurpriseMe: () -> Unit,
    onRefresh: () -> Unit,
    onQuickToggleTheme: () -> Unit,
    onOpenImportUrl: () -> Unit,
    onOpenVideo: (ViralVideo) -> Unit,
    onToggleFavorite: (ViralVideo) -> Unit,
    onShareVideo: (ViralVideo) -> Unit
) {
    val ext = LocalZumbidoColors.current
    val columns = adaptive.gridColumns(preferences.layoutStyle)
    var regionMenuExpanded by remember { mutableStateOf(false) }

    Column(modifier = Modifier.fillMaxSize()) {
        // Branded Top Bar
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier
                .fillMaxWidth()
                .padding(
                    start = adaptive.horizontalPadding,
                    end = adaptive.horizontalPadding,
                    top = 10.dp + adaptive.verticalSafePadding,
                    bottom = 8.dp
                )
        ) {
            ZumbidoLogoBadge(
                size = if (adaptive.isTv) 42.dp else 36.dp,
                showWordmark = true
            )
            Spacer(Modifier.weight(1f))

            // Region picker pill
            Box {
                val pillShape = RoundedCornerShape(99.dp)
                Surface(
                    shape = pillShape,
                    color = ext.subtleSurface,
                    border = BorderStroke(1.dp, ext.cardBorder),
                    modifier = Modifier
                        .clip(pillShape)
                        .tvFocusRing(shape = pillShape, animationsEnabled = preferences.animationsEnabled)
                        .clickable { regionMenuExpanded = true }
                ) {
                    Text(
                        text = "${preferences.region.flag} ${if (adaptive.screenWidthDp >= 480) preferences.region.displayName else preferences.region.countryCode}",
                        style = MaterialTheme.typography.labelLarge,
                        modifier = Modifier.padding(horizontal = 11.dp, vertical = 7.dp)
                    )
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

            ActionCircleButton(
                icon = Icons.Rounded.Link,
                contentDescription = "Pegar enlace viral",
                onClick = onOpenImportUrl,
                size = 38.dp,
                animationsEnabled = preferences.animationsEnabled
            )
            ActionCircleButton(
                icon = if (ext.isDark) Icons.Rounded.LightMode else Icons.Rounded.DarkMode,
                contentDescription = "Cambiar modo claro/oscuro",
                onClick = onQuickToggleTheme,
                size = 38.dp,
                animationsEnabled = preferences.animationsEnabled
            )
            ActionCircleButton(
                icon = Icons.Rounded.Refresh,
                contentDescription = "Actualizar virales",
                onClick = onRefresh,
                size = 38.dp,
                animationsEnabled = preferences.animationsEnabled
            )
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
            columns = GridCells.Fixed(columns),
            contentPadding = PaddingValues(
                start = adaptive.horizontalPadding,
                end = adaptive.horizontalPadding,
                top = 6.dp,
                bottom = 28.dp
            ),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
            modifier = Modifier.fillMaxSize()
        ) {
            // Ruleta Viral + Quick Shuffle Hero Banner
            item(span = { GridItemSpan(maxLineSpan) }, key = "hero_actions") {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    val shape = RoundedCornerShape(16.dp)
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center,
                        modifier = Modifier
                            .weight(1.25f)
                            .clip(shape)
                            .background(
                                Brush.horizontalGradient(
                                    listOf(ext.accentPrimary, ext.accentTertiary)
                                )
                            )
                            .tvFocusRing(shape = shape, animationsEnabled = preferences.animationsEnabled)
                            .clickable(onClick = onSurpriseMe)
                            .padding(horizontal = 14.dp, vertical = 12.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Casino,
                            contentDescription = null,
                            tint = Color.White,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = "Ruleta Viral · Sorpréndeme",
                            color = Color.White,
                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.ExtraBold),
                            maxLines = 1
                        )
                    }

                    Surface(
                        shape = shape,
                        color = ext.subtleSurface,
                        border = BorderStroke(1.dp, ext.cardBorder),
                        modifier = Modifier
                            .weight(0.75f)
                            .clip(shape)
                            .tvFocusRing(shape = shape, animationsEnabled = preferences.animationsEnabled)
                            .clickable(onClick = onReshuffle)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Center,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 12.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Shuffle,
                                contentDescription = "Mezclar todo",
                                tint = ext.accentSecondary,
                                modifier = Modifier.size(19.dp)
                            )
                            Spacer(Modifier.width(6.dp))
                            Text(
                                text = "Mezclar",
                                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                maxLines = 1
                            )
                        }
                    }
                }
            }

            // Top 10 Virales del Momento Carousel
            if (topTrending.isNotEmpty() && homeState.selectedPlatform == null && homeState.selectedCategory == VideoCategory.ALL) {
                item(span = { GridItemSpan(maxLineSpan) }, key = "top_trending_section") {
                    Column {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(bottom = 8.dp)
                        ) {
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
                        LazyRow(
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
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

            // Platform Filter Row (Todas + TikTok + Instagram + YouTube + Facebook)
            item(span = { GridItemSpan(maxLineSpan) }, key = "platform_filters") {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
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

                    // Category Filter Row
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                        items(VideoCategory.entries) { cat ->
                            ZumbidoFilterChip(
                                label = "${cat.emoji} ${cat.displayName}",
                                selected = homeState.selectedCategory == cat,
                                accentOverride = ext.accentTertiary,
                                onClick = { onSelectCategory(cat) },
                                animationsEnabled = preferences.animationsEnabled
                            )
                        }
                    }

                    // Sort / Shuffle Mode Bar
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(7.dp)) {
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

            // Loading or Empty state
            if (homeState.isLoading && filteredVideos.isEmpty()) {
                item(span = { GridItemSpan(maxLineSpan) }, key = "loading") {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 48.dp)
                    ) {
                        CircularProgressIndicator(color = ext.accentPrimary)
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
                                text = "Prueba cambiando la categoría o tocando \"Todas\" para mezclar las 4 redes.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Spacer(Modifier.height(14.dp))
                            ZumbidoFilterChip(
                                label = "Mostrar todos los virales",
                                selected = true,
                                onClick = {
                                    onSelectPlatform(null)
                                    onSelectCategory(VideoCategory.ALL)
                                }
                            )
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
                            onShare = { onShareVideo(video) }
                        )
                    }
                }
            }
        }
    }
}
