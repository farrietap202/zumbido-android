package com.zumbido.app.ui.screens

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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.zumbido.app.model.DownloadedVideo
import com.zumbido.app.model.Platform
import com.zumbido.app.model.UserPreferences
import com.zumbido.app.model.ViralVideo
import com.zumbido.app.ui.components.ViralVideoCard
import com.zumbido.app.ui.components.ZumbidoFilterChip
import com.zumbido.app.ui.components.platformIcon
import com.zumbido.app.ui.theme.AdaptiveUiInfo
import com.zumbido.app.ui.theme.LocalZumbidoColors
import java.util.Locale

@Composable
fun SavedScreen(
    favorites: List<ViralVideo>,
    downloads: List<DownloadedVideo>,
    history: List<ViralVideo>,
    preferences: UserPreferences,
    adaptive: AdaptiveUiInfo,
    onOpenVideo: (ViralVideo) -> Unit,
    onToggleFavorite: (ViralVideo) -> Unit,
    onDownloadVideo: (ViralVideo) -> Unit,
    onShareVideo: (ViralVideo) -> Unit,
    onClearHistory: () -> Unit
) {
    val ext = LocalZumbidoColors.current
    var selectedTab by remember { mutableIntStateOf(0) }
    var platformFilter by remember { mutableStateOf<Platform?>(null) }

    val downloadVideos = remember(downloads) {
        downloads.map { dl ->
            val mb = String.format(Locale.US, "%.1f MB", dl.fileSizeBytes / (1024.0 * 1024.0))
            dl.video.copy(
                directStreamUrl = dl.localUri,
                publishedLabel = "Offline · $mb"
            )
        }
    }

    val sourceList = when (selectedTab) {
        0 -> favorites
        1 -> downloadVideos
        else -> history
    }
    val displayed = remember(sourceList, platformFilter) {
        if (platformFilter == null) sourceList
        else sourceList.filter { it.platform == platformFilter }
    }
    val favoriteIds = remember(favorites) { favorites.map { it.id }.toSet() }
    val columns = adaptive.gridColumns(preferences.layoutStyle)

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(top = 12.dp + adaptive.verticalSafePadding)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = adaptive.horizontalPadding)
        ) {
            Text(
                text = "Tu Biblioteca",
                style = MaterialTheme.typography.headlineSmall
            )
            if (selectedTab == 2 && history.isNotEmpty()) {
                TextButton(onClick = onClearHistory) {
                    Text("Limpiar historial", color = ext.accentPrimary)
                }
            }
        }

        Spacer(Modifier.height(10.dp))

        LazyRow(
            contentPadding = PaddingValues(horizontal = adaptive.horizontalPadding),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            item {
                ZumbidoFilterChip(
                    label = "❤️ Guardados (${favorites.size})",
                    selected = selectedTab == 0,
                    onClick = { selectedTab = 0 }
                )
            }
            item {
                ZumbidoFilterChip(
                    label = "⬇️ Descargas (${downloads.size})",
                    selected = selectedTab == 1,
                    accentOverride = ext.accentSecondary,
                    onClick = { selectedTab = 1 }
                )
            }
            item {
                ZumbidoFilterChip(
                    label = "🕒 Historial (${history.size})",
                    selected = selectedTab == 2,
                    accentOverride = ext.accentTertiary,
                    onClick = { selectedTab = 2 }
                )
            }
        }

        Spacer(Modifier.height(10.dp))

        LazyRow(
            contentPadding = PaddingValues(horizontal = adaptive.horizontalPadding),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            item {
                ZumbidoFilterChip(
                    label = "Todas",
                    selected = platformFilter == null,
                    onClick = { platformFilter = null }
                )
            }
            items(Platform.entries) { p ->
                ZumbidoFilterChip(
                    label = p.displayName,
                    selected = platformFilter == p,
                    leadingIcon = platformIcon(p),
                    accentOverride = Color(p.brandColorHex),
                    onClick = { platformFilter = if (platformFilter == p) null else p }
                )
            }
        }

        Spacer(Modifier.height(12.dp))

        if (displayed.isEmpty()) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .fillMaxSize()
                    .padding(32.dp)
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        text = when (selectedTab) {
                            0 -> "Aún no tienes videos guardados"
                            1 -> "Aún no tienes videos descargados"
                            else -> "Tu historial está vacío"
                        },
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = when (selectedTab) {
                            0 -> "Toca el ícono de guardar en cualquier video viral de TikTok, Instagram, YouTube o Facebook."
                            1 -> "Toca el botón Descargar (⬇️) en cualquier video para guardarlo en tu galería (Movies/Zumbido) y verlo aquí sin internet."
                            else -> "Los videos que reproduzcas en Zumbido aparecerán aquí para volver a verlos al instante."
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        } else {
            LazyVerticalGrid(
                columns = GridCells.Fixed(columns),
                contentPadding = PaddingValues(
                    start = adaptive.horizontalPadding,
                    end = adaptive.horizontalPadding,
                    bottom = 28.dp
                ),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
                modifier = Modifier.fillMaxSize()
            ) {
                items(displayed, key = { "saved_${selectedTab}_${it.id}" }) { video ->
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
        }
    }
}
