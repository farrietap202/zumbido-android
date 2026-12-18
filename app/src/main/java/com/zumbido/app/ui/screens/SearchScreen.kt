package com.zumbido.app.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.TrendingUp
import androidx.compose.material.icons.rounded.AddCircleOutline
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import com.zumbido.app.data.SearchEngine
import com.zumbido.app.model.DurationFilter
import com.zumbido.app.model.LayoutStyle
import com.zumbido.app.model.Platform
import com.zumbido.app.model.SortMode
import com.zumbido.app.model.UserPreferences
import com.zumbido.app.model.VideoCategory
import com.zumbido.app.model.ViralVideo
import com.zumbido.app.ui.SearchUiState
import com.zumbido.app.ui.components.CompactGridVideoCard
import com.zumbido.app.ui.components.ViralVideoCard
import com.zumbido.app.ui.components.ZumbidoFilterChip
import com.zumbido.app.ui.components.platformIcon
import com.zumbido.app.ui.theme.AdaptiveUiInfo
import com.zumbido.app.ui.theme.LocalZumbidoColors
import com.zumbido.app.ui.theme.tvFocusRing

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SearchScreen(
    searchState: SearchUiState,
    results: List<ViralVideo>,
    searchHistory: List<String>,
    favoriteIds: Set<String>,
    preferences: UserPreferences,
    adaptive: AdaptiveUiInfo,
    onQueryChange: (String) -> Unit,
    onSubmitQuery: (String) -> Unit,
    onVoiceSearch: () -> Unit,
    onSelectPlatform: (Platform?) -> Unit,
    onSelectCategory: (VideoCategory) -> Unit,
    onSelectDuration: (DurationFilter) -> Unit,
    onSelectSort: (SortMode) -> Unit,
    onRemoveHistory: (String) -> Unit,
    onClearHistory: () -> Unit,
    onLoadMoreSearch: () -> Unit,
    onOpenVideo: (ViralVideo) -> Unit,
    onToggleFavorite: (ViralVideo) -> Unit,
    onDownloadVideo: (ViralVideo) -> Unit,
    onShareVideo: (ViralVideo) -> Unit
) {
    val ext = LocalZumbidoColors.current
    val columns = adaptive.gridColumns(preferences.layoutStyle)
    val gridState = rememberLazyGridState()

    val shouldAutoLoadMore by remember(results.size, searchState.isLoadingMore, searchState.isSearchingRemote) {
        derivedStateOf {
            val total = gridState.layoutInfo.totalItemsCount
            val lastVisible = gridState.layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: 0
            total > 6 && lastVisible >= total - 4 && !searchState.isLoadingMore && !searchState.isSearchingRemote
        }
    }
    LaunchedEffect(shouldAutoLoadMore) {
        if (shouldAutoLoadMore) {
            onLoadMoreSearch()
        }
    }

    Column(modifier = Modifier.fillMaxSize()) {
        // Smart Search Input Bar
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(
                    start = adaptive.horizontalPadding,
                    end = adaptive.horizontalPadding,
                    top = 12.dp + adaptive.verticalSafePadding,
                    bottom = 8.dp
                )
        ) {
            Text(
                text = "Buscador Viral Inteligente",
                style = MaterialTheme.typography.headlineSmall
            )
            Spacer(Modifier.height(8.dp))
            OutlinedTextField(
                value = searchState.query,
                onValueChange = onQueryChange,
                placeholder = {
                    Text(
                        text = "Busca creador, tema, #hashtag o pega un link...",
                        maxLines = 1
                    )
                },
                leadingIcon = {
                    Icon(Icons.Rounded.Search, contentDescription = null, tint = ext.accentPrimary)
                },
                trailingIcon = {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        if (searchState.query.isNotEmpty()) {
                            IconButton(onClick = { onQueryChange("") }) {
                                Icon(Icons.Rounded.Close, contentDescription = "Limpiar")
                            }
                        }
                        IconButton(onClick = onVoiceSearch) {
                            Icon(Icons.Rounded.Mic, contentDescription = "Búsqueda por voz", tint = ext.accentSecondary)
                        }
                    }
                },
                singleLine = true,
                shape = RoundedCornerShape(16.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = ext.accentPrimary,
                    unfocusedBorderColor = ext.cardBorder,
                    focusedContainerColor = ext.cardElevated,
                    unfocusedContainerColor = ext.cardElevated
                ),
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                keyboardActions = KeyboardActions(onSearch = { onSubmitQuery(searchState.query) }),
                modifier = Modifier.fillMaxWidth()
            )
        }

        if (searchState.isSearchingRemote) {
            LinearProgressIndicator(
                color = ext.accentPrimary,
                trackColor = ext.subtleSurface,
                modifier = Modifier.fillMaxWidth().height(3.dp)
            )
        }

        LazyVerticalGrid(
            state = gridState,
            columns = GridCells.Fixed(columns),
            contentPadding = PaddingValues(
                start = adaptive.horizontalPadding,
                end = adaptive.horizontalPadding,
                top = 6.dp,
                bottom = 28.dp
            ),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier.fillMaxSize()
        ) {
            // Advanced Search Filter Bars
            item(span = { GridItemSpan(maxLineSpan) }, key = "search_filters") {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                        item {
                            ZumbidoFilterChip(
                                label = "Todas las redes",
                                selected = searchState.selectedPlatform == null,
                                onClick = { onSelectPlatform(null) }
                            )
                        }
                        items(Platform.entries) { p ->
                            ZumbidoFilterChip(
                                label = p.displayName,
                                selected = searchState.selectedPlatform == p,
                                leadingIcon = platformIcon(p),
                                accentOverride = Color(p.brandColorHex),
                                onClick = { onSelectPlatform(if (searchState.selectedPlatform == p) null else p) }
                            )
                        }
                    }

                    LazyRow(horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                        items(DurationFilter.entries) { d ->
                            ZumbidoFilterChip(
                                label = d.displayName,
                                selected = searchState.durationFilter == d,
                                accentOverride = ext.accentSecondary,
                                onClick = { onSelectDuration(d) }
                            )
                        }
                        items(
                            listOf(
                                SortMode.MOST_VIRAL,
                                SortMode.MOST_LIKED,
                                SortMode.MOST_COMMENTED,
                                SortMode.RANDOM
                            )
                        ) { sort ->
                            ZumbidoFilterChip(
                                label = "Orden: ${sort.displayName}",
                                selected = searchState.sortMode == sort,
                                accentOverride = ext.accentTertiary,
                                onClick = { onSelectSort(sort) }
                            )
                        }
                    }

                    LazyRow(horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                        items(VideoCategory.visibleEntries) { cat ->
                            ZumbidoFilterChip(
                                label = "${cat.emoji} ${cat.displayName}",
                                selected = searchState.selectedCategory == cat,
                                onClick = { onSelectCategory(cat) }
                            )
                        }
                    }
                }
            }

            // Recent Searches + Trending Suggestions when query is empty
            if (searchState.query.isBlank()) {
                if (searchHistory.isNotEmpty()) {
                    item(span = { GridItemSpan(maxLineSpan) }, key = "recent_history") {
                        Column {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(Icons.Rounded.History, null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("Búsquedas recientes", style = MaterialTheme.typography.titleSmall)
                                }
                                TextButton(onClick = onClearHistory) {
                                    Text("Borrar todo", color = ext.accentPrimary)
                                }
                            }
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                searchHistory.forEach { term ->
                                    val shape = RoundedCornerShape(99.dp)
                                    Surface(
                                        shape = shape,
                                        color = ext.subtleSurface,
                                        border = BorderStroke(1.dp, ext.cardBorder),
                                        modifier = Modifier
                                            .clip(shape)
                                            .tvFocusRing(shape = shape)
                                            .clickable { onSubmitQuery(term) }
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            modifier = Modifier.padding(start = 12.dp, end = 6.dp, top = 6.dp, bottom = 6.dp)
                                        ) {
                                            Text(term, style = MaterialTheme.typography.labelLarge)
                                            Spacer(Modifier.width(4.dp))
                                            Icon(
                                                imageVector = Icons.Rounded.Close,
                                                contentDescription = "Quitar",
                                                modifier = Modifier
                                                    .size(16.dp)
                                                    .clickable { onRemoveHistory(term) }
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                item(span = { GridItemSpan(maxLineSpan) }, key = "trending_suggestions") {
                    Column {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.AutoMirrored.Rounded.TrendingUp, null, tint = ext.accentPrimary, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Tendencias en español", style = MaterialTheme.typography.titleSmall)
                        }
                        Spacer(Modifier.height(8.dp))
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            SearchEngine.trendingSuggestions.forEach { suggestion ->
                                ZumbidoFilterChip(
                                    label = suggestion,
                                    selected = false,
                                    onClick = { onSubmitQuery(suggestion) }
                                )
                            }
                        }
                    }
                }
            }

            // Result count header
            item(span = { GridItemSpan(maxLineSpan) }, key = "result_count") {
                Text(
                    text = if (searchState.query.isBlank()) {
                        "Explorar resultados (${results.size})"
                    } else {
                        "${results.size} resultados para \"${searchState.query}\""
                    },
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            if (results.isEmpty() && !searchState.isSearchingRemote) {
                item(span = { GridItemSpan(maxLineSpan) }, key = "no_results") {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier.fillMaxWidth().padding(32.dp)
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(
                                text = "No encontramos coincidencias exactas",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                            Spacer(Modifier.height(6.dp))
                            Text(
                                text = "Intenta con otras palabras clave o quita algún filtro de plataforma o duración.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            } else {
                items(results, key = { "sr_${it.id}" }) { video ->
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

                item(span = { GridItemSpan(maxLineSpan) }, key = "load_more_search") {
                    val btnShape = RoundedCornerShape(16.dp)
                    Surface(
                        shape = btnShape,
                        color = ext.cardElevated,
                        border = BorderStroke(1.2.dp, ext.accentSecondary.copy(alpha = 0.65f)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 6.dp, bottom = 12.dp)
                            .clip(btnShape)
                            .tvFocusRing(shape = btnShape, animationsEnabled = preferences.animationsEnabled)
                            .clickable(enabled = !searchState.isLoadingMore, onClick = onLoadMoreSearch)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Center,
                            modifier = Modifier.padding(horizontal = 18.dp, vertical = 14.dp)
                        ) {
                            if (searchState.isLoadingMore) {
                                CircularProgressIndicator(
                                    color = ext.accentSecondary,
                                    strokeWidth = 2.5.dp,
                                    modifier = Modifier.size(20.dp)
                                )
                                Spacer(Modifier.width(10.dp))
                                Text("Buscando más videos...", style = MaterialTheme.typography.titleSmall)
                            } else {
                                Icon(
                                    imageVector = Icons.Rounded.AddCircleOutline,
                                    contentDescription = null,
                                    tint = ext.accentSecondary,
                                    modifier = Modifier.size(22.dp)
                                )
                                Spacer(Modifier.width(8.dp))
                                Text(
                                    text = "Cargar más resultados",
                                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
