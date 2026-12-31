package com.zumbido.app.ui.screens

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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.TrendingUp
import androidx.compose.material.icons.rounded.AddCircleOutline
import androidx.compose.material.icons.rounded.AlternateEmail
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.SearchOff
import androidx.compose.material.icons.rounded.Tag
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.zumbido.app.data.SearchEngine
import com.zumbido.app.model.DurationFilter
import com.zumbido.app.model.HashtagTrend
import com.zumbido.app.model.LayoutStyle
import com.zumbido.app.model.Platform
import com.zumbido.app.model.SearchMode
import com.zumbido.app.model.SearchSuggestion
import com.zumbido.app.model.SortMode
import com.zumbido.app.model.UserPreferences
import com.zumbido.app.model.VideoCategory
import com.zumbido.app.model.ViralVideo
import com.zumbido.app.ui.SearchUiState
import com.zumbido.app.ui.components.CompactGridVideoCard
import com.zumbido.app.ui.components.HashtagChip
import com.zumbido.app.ui.components.SectionHeader
import com.zumbido.app.ui.components.ShimmerVideoCardPlaceholder
import com.zumbido.app.ui.components.ViralVideoCard
import com.zumbido.app.ui.components.ZumbidoFilterChip
import com.zumbido.app.ui.components.platformIcon
import com.zumbido.app.ui.theme.AdaptiveUiInfo
import com.zumbido.app.ui.theme.LocalZumbidoColors
import com.zumbido.app.ui.theme.tvFocusRing
import com.zumbido.app.util.Formatters

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SearchScreen(
    searchState: SearchUiState,
    results: List<ViralVideo>,
    trendingHashtags: List<HashtagTrend>,
    autocompleteSuggestions: List<SearchSuggestion>,
    searchHistory: List<String>,
    favoriteIds: Set<String>,
    downloadedIds: Set<String>,
    preferences: UserPreferences,
    adaptive: AdaptiveUiInfo,
    onQueryChange: (String) -> Unit,
    onSubmitQuery: (String, SearchMode?) -> Unit,
    onSelectSearchMode: (SearchMode) -> Unit,
    onHashtagClick: (String) -> Unit,
    onHashtagLongClick: (String) -> Unit,
    onVoiceSearch: () -> Unit,
    onSelectPlatform: (Platform?) -> Unit,
    onSelectCategory: (VideoCategory) -> Unit,
    onSelectDuration: (DurationFilter) -> Unit,
    onSelectSort: (SortMode) -> Unit,
    onClearFilters: () -> Unit,
    onRemoveHistory: (String) -> Unit,
    onClearHistory: () -> Unit,
    onLoadMoreSearch: (auto: Boolean) -> Unit,
    onOpenVideo: (ViralVideo) -> Unit,
    onToggleFavorite: (ViralVideo) -> Unit,
    onDownloadVideo: (ViralVideo) -> Unit,
    onShareVideo: (ViralVideo) -> Unit
) {
    val ext = LocalZumbidoColors.current
    val columns = adaptive.gridColumns(preferences.layoutStyle)
    val gridState = rememberLazyGridState()
    val effectiveMode = SearchEngine.resolveEffectiveMode(searchState.query, searchState.searchMode)

    val platformCounts = remember(results) {
        Platform.entries.associateWith { p -> results.count { it.platform == p } }
    }

    val shouldAutoLoadMore by remember(
        results.size,
        searchState.query,
        searchState.isLoadingMore,
        searchState.isSearchingRemote
    ) {
        derivedStateOf {
            val total = gridState.layoutInfo.totalItemsCount
            val lastVisible = gridState.layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: 0
            searchState.query.trim().length >= 2 &&
                results.size >= 4 &&
                lastVisible >= total - 4 &&
                !searchState.isLoadingMore &&
                !searchState.isSearchingRemote
        }
    }
    LaunchedEffect(shouldAutoLoadMore) {
        if (shouldAutoLoadMore) {
            onLoadMoreSearch(true)
        }
    }

    Column(modifier = Modifier.fillMaxSize()) {
        // Ambient Header + Mode Selector + Smart Search Bar
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(
                    Brush.verticalGradient(
                        colors = listOf(ext.ambientGlowEnd, ext.ambientGlowStart.copy(alpha = 0.08f), Color.Transparent)
                    )
                )
                .padding(
                    start = adaptive.horizontalPadding,
                    end = adaptive.horizontalPadding,
                    top = 12.dp + adaptive.verticalSafePadding,
                    bottom = 8.dp
                )
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column {
                    Text(
                        text = "Buscador Inteligente",
                        style = MaterialTheme.typography.headlineSmall
                    )
                    Text(
                        text = "Busca por palabra, creador o #hashtag en las 4 redes",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            Spacer(Modifier.height(10.dp))

            // Recessed Unified Segmented Search Mode Track (Todo / # Hashtags / Creadores)
            Surface(
                shape = RoundedCornerShape(15.dp),
                color = ext.cardElevated,
                border = BorderStroke(1.dp, ext.cardBorder),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(4.dp)
                ) {
                    SearchMode.entries.forEach { mode ->
                        val selected = searchState.searchMode == mode
                        val accent = when (mode) {
                            SearchMode.ALL -> ext.accentPrimary
                            SearchMode.HASHTAG -> ext.accentSecondary
                            SearchMode.CREATOR -> ext.accentTertiary
                        }
                        val icon = when (mode) {
                            SearchMode.ALL -> Icons.Rounded.Search
                            SearchMode.HASHTAG -> Icons.Rounded.Tag
                            SearchMode.CREATOR -> Icons.Rounded.AlternateEmail
                        }
                        val shape = RoundedCornerShape(11.dp)
                        Surface(
                            shape = shape,
                            color = if (selected) accent else Color.Transparent,
                            modifier = Modifier
                                .weight(1f)
                                .height(36.dp)
                                .clip(shape)
                                .tvFocusRing(shape = shape, focusColor = accent, animationsEnabled = preferences.animationsEnabled)
                                .clickable { onSelectSearchMode(mode) }
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.Center,
                                modifier = Modifier.padding(horizontal = 8.dp)
                            ) {
                                Icon(
                                    imageVector = icon,
                                    contentDescription = null,
                                    tint = if (selected) (if (mode == SearchMode.HASHTAG && ext.isDark) Color(0xFF042227) else Color.White) else MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(15.dp)
                                )
                                Spacer(Modifier.width(4.dp))
                                Text(
                                    text = when (mode) {
                                        SearchMode.ALL -> "Todo"
                                        SearchMode.HASHTAG -> "Hashtags"
                                        SearchMode.CREATOR -> "Creadores"
                                    },
                                    color = if (selected) (if (mode == SearchMode.HASHTAG && ext.isDark) Color(0xFF042227) else Color.White) else MaterialTheme.colorScheme.onSurface,
                                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
            }

            Spacer(Modifier.height(10.dp))

            val placeholderText = when (effectiveMode) {
                SearchMode.HASHTAG -> "Escribe una palabra (ej: humor, memes, gatos)..."
                SearchMode.CREATOR -> "Nombre o @usuario del creador..."
                SearchMode.ALL -> "Palabra, #hashtag, creador o enlace..."
            }
            val focusedColor = when (effectiveMode) {
                SearchMode.HASHTAG -> ext.accentSecondary
                SearchMode.CREATOR -> ext.accentTertiary
                SearchMode.ALL -> ext.accentPrimary
            }

            OutlinedTextField(
                value = searchState.query,
                onValueChange = onQueryChange,
                placeholder = {
                    Text(text = placeholderText, maxLines = 1, overflow = TextOverflow.Ellipsis)
                },
                leadingIcon = {
                    when (effectiveMode) {
                        SearchMode.HASHTAG -> Icon(Icons.Rounded.Tag, contentDescription = null, tint = ext.accentSecondary)
                        SearchMode.CREATOR -> Icon(Icons.Rounded.AlternateEmail, contentDescription = null, tint = ext.accentTertiary)
                        SearchMode.ALL -> Icon(Icons.Rounded.Search, contentDescription = null, tint = ext.accentPrimary)
                    }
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
                    focusedBorderColor = focusedColor,
                    unfocusedBorderColor = ext.cardBorderHighlight.copy(alpha = 0.7f),
                    focusedContainerColor = ext.cardElevated,
                    unfocusedContainerColor = ext.cardElevated
                ),
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                keyboardActions = KeyboardActions(onSearch = { onSubmitQuery(searchState.query, null) }),
                modifier = Modifier.fillMaxWidth()
            )
        }

        if (searchState.isSearchingRemote) {
            LinearProgressIndicator(
                color = if (effectiveMode == SearchMode.HASHTAG) ext.accentSecondary else ext.accentPrimary,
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
                bottom = if (adaptive.useNavigationRail) 28.dp else 108.dp
            ),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier.fillMaxSize()
        ) {
            // Instant Autocomplete Suggestions Bar while typing
            if (searchState.query.isNotBlank() && autocompleteSuggestions.isNotEmpty()) {
                item(span = { GridItemSpan(maxLineSpan) }, key = "autocomplete_row") {
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(autocompleteSuggestions, key = { "ac_${it.mode}_${it.text}" }) { sug ->
                            val isTag = sug.mode == SearchMode.HASHTAG
                            val shape = RoundedCornerShape(12.dp)
                            Surface(
                                shape = shape,
                                color = if (isTag) ext.accentSecondary.copy(alpha = 0.14f) else ext.cardElevated,
                                border = BorderStroke(
                                    1.dp,
                                    if (isTag) ext.accentSecondary.copy(alpha = 0.45f) else ext.cardBorder
                                ),
                                modifier = Modifier
                                    .clip(shape)
                                    .tvFocusRing(shape = shape, animationsEnabled = preferences.animationsEnabled)
                                    .clickable {
                                        if (isTag) {
                                            onHashtagClick(sug.text)
                                        } else {
                                            onSubmitQuery(sug.text, sug.mode)
                                        }
                                    }
                            ) {
                                Column(modifier = Modifier.padding(horizontal = 11.dp, vertical = 7.dp)) {
                                    Text(
                                        text = if (sug.mode == SearchMode.CREATOR) "@${sug.text}" else sug.text,
                                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                        color = if (isTag) ext.accentSecondary else MaterialTheme.colorScheme.onSurface,
                                        maxLines = 1
                                    )
                                    if (sug.subtitle.isNotBlank()) {
                                        Text(
                                            text = sug.subtitle,
                                            style = MaterialTheme.typography.labelSmall.copy(
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            ),
                                            maxLines = 1
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Platform Hit Count Filter Pills
            item(span = { GridItemSpan(maxLineSpan) }, key = "search_filters") {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                        item {
                            ZumbidoFilterChip(
                                label = "Todas (${results.size})",
                                selected = searchState.selectedPlatform == null,
                                onClick = { onSelectPlatform(null) }
                            )
                        }
                        items(Platform.entries) { p ->
                            val c = platformCounts[p] ?: 0
                            ZumbidoFilterChip(
                                label = if (searchState.query.isNotBlank()) "${p.displayName} ($c)" else p.displayName,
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
                                SortMode.RECENT,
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

            // Recent Searches + Live #Hashtag Cloud + Suggestions when query is empty
            if (searchState.query.isBlank()) {
                if (searchHistory.isNotEmpty()) {
                    item(span = { GridItemSpan(maxLineSpan) }, key = "recent_history") {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                SectionHeader(
                                    title = "Búsquedas recientes",
                                    icon = Icons.Rounded.History,
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.weight(1f)
                                )
                                TextButton(onClick = onClearHistory) {
                                    Text("Borrar todo", color = ext.accentPrimary)
                                }
                            }
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                searchHistory.forEach { term ->
                                    val isTag = term.startsWith("#")
                                    val shape = RoundedCornerShape(99.dp)
                                    Surface(
                                        shape = shape,
                                        color = if (isTag) ext.accentSecondary.copy(alpha = 0.14f) else ext.subtleSurface,
                                        border = BorderStroke(1.dp, if (isTag) ext.accentSecondary.copy(alpha = 0.45f) else ext.cardBorder),
                                        modifier = Modifier
                                            .clip(shape)
                                            .tvFocusRing(shape = shape)
                                            .clickable {
                                                if (isTag) onHashtagClick(term)
                                                else onSubmitQuery(term, null)
                                            }
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            modifier = Modifier.padding(start = 12.dp, end = 6.dp, top = 6.dp, bottom = 6.dp)
                                        ) {
                                            Text(
                                                text = term,
                                                style = MaterialTheme.typography.labelLarge,
                                                color = if (isTag) ext.accentSecondary else MaterialTheme.colorScheme.onSurface
                                            )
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

                // Cross-platform Live Trending #Hashtags Cloud
                item(span = { GridItemSpan(maxLineSpan) }, key = "hashtag_cloud") {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        SectionHeader(
                            title = "Nube de #Hashtags Virales",
                            icon = Icons.Rounded.Tag,
                            tint = ext.accentSecondary,
                            trailingText = "Las 4 redes"
                        )
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            trendingHashtags.forEach { trend ->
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

                item(span = { GridItemSpan(maxLineSpan) }, key = "trending_suggestions") {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        SectionHeader(
                            title = "Búsquedas populares",
                            icon = Icons.AutoMirrored.Rounded.TrendingUp,
                            tint = ext.accentPrimary
                        )
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            SearchEngine.trendingSuggestions.forEach { suggestion ->
                                ZumbidoFilterChip(
                                    label = suggestion,
                                    selected = false,
                                    onClick = { onSubmitQuery(suggestion, SearchMode.ALL) }
                                )
                            }
                        }
                    }
                }
            }

            // Active query & mode summary header
            item(span = { GridItemSpan(maxLineSpan) }, key = "result_count") {
                val activeLabel = when {
                    searchState.query.isBlank() -> "Explorar catálogo (${results.size})"
                    effectiveMode == SearchMode.HASHTAG ->
                        "${results.size} videos para #${Formatters.normalizeTagSlug(searchState.query)} en las 4 redes"
                    effectiveMode == SearchMode.CREATOR ->
                        "${results.size} videos del creador \"${searchState.query}\""
                    else -> "${results.size} resultados para \"${searchState.query}\""
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = activeLabel,
                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                        color = if (effectiveMode == SearchMode.HASHTAG && searchState.query.isNotBlank()) ext.accentSecondary else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.weight(1f)
                    )
                    if (searchState.query.isNotBlank() && effectiveMode != SearchMode.HASHTAG) {
                        TextButton(onClick = { onHashtagClick(searchState.query) }) {
                            Text("Buscar como #tag", color = ext.accentSecondary, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }

            if (searchState.isSearchingRemote && results.isEmpty()) {
                items(count = if (columns == 1) 2 else 4, key = { "sr_shimmer_$it" }) {
                    ShimmerVideoCardPlaceholder()
                }
            } else if (results.isEmpty() && !searchState.isSearchingRemote) {
                item(span = { GridItemSpan(maxLineSpan) }, key = "no_results") {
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
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier
                                    .size(56.dp)
                                    .clip(RoundedCornerShape(16.dp))
                                    .background(ext.accentPrimary.copy(alpha = 0.14f))
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.SearchOff,
                                    contentDescription = null,
                                    tint = ext.accentPrimary,
                                    modifier = Modifier.size(30.dp)
                                )
                            }
                            Spacer(Modifier.height(12.dp))
                            Text(
                                text = "Sin coincidencias exactas",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                            Spacer(Modifier.height(6.dp))
                            Text(
                                text = "Prueba buscando como #hashtag en las 4 plataformas o quita algún filtro.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Spacer(Modifier.height(16.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                OutlinedButton(onClick = onClearFilters, shape = RoundedCornerShape(12.dp)) {
                                    Text("Quitar filtros")
                                }
                                if (searchState.query.isNotBlank()) {
                                    Button(
                                        onClick = { onHashtagClick(searchState.query) },
                                        shape = RoundedCornerShape(12.dp),
                                        colors = ButtonDefaults.buttonColors(
                                            containerColor = ext.accentSecondary,
                                            contentColor = Color(0xFF062126)
                                        )
                                    ) {
                                        Text("Buscar #${Formatters.normalizeTagSlug(searchState.query)}", fontWeight = FontWeight.Bold)
                                    }
                                }
                            }
                        }
                    }
                }
            } else {
                items(results, key = { "sr_${it.id}" }) { video ->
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
                            .clickable(enabled = !searchState.isLoadingMore, onClick = { onLoadMoreSearch(false) })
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
