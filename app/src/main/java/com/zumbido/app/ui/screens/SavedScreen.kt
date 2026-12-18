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
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.BookmarkBorder
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.History
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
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
    onDeleteDownload: (DownloadedVideo, Boolean) -> Unit,
    onHashtagClick: (String) -> Unit,
    onHashtagLongClick: (String) -> Unit,
    onShareVideo: (ViralVideo) -> Unit,
    onClearHistory: () -> Unit
) {
    val ext = LocalZumbidoColors.current
    var selectedTab by remember { mutableIntStateOf(0) }
    var platformFilter by remember { mutableStateOf<Platform?>(null) }
    var pendingDelete by remember { mutableStateOf<DownloadedVideo?>(null) }

    val downloadsByVideoId = remember(downloads) {
        downloads.associateBy { it.video.id }
    }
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

    Column(modifier = Modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(
                    Brush.verticalGradient(
                        listOf(ext.ambientGlowStart.copy(alpha = 0.14f), Color.Transparent)
                    )
                )
                .padding(top = 12.dp + adaptive.verticalSafePadding, bottom = 8.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = adaptive.horizontalPadding)
            ) {
                Column {
                    Text(
                        text = "Tu Biblioteca",
                        style = MaterialTheme.typography.headlineSmall
                    )
                    Text(
                        text = "${favorites.size} guardados · ${downloads.size} offline · ${history.size} vistos",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                if (selectedTab == 2 && history.isNotEmpty()) {
                    TextButton(onClick = onClearHistory) {
                        Text("Limpiar", color = ext.accentPrimary, fontWeight = FontWeight.Bold)
                    }
                }
            }

            Spacer(Modifier.height(10.dp))

            val totalOfflineMb = remember(downloads) {
                String.format(Locale.US, "%.1f MB", downloads.sumOf { it.fileSizeBytes } / (1024.0 * 1024.0))
            }

            // Compact Library Stats Summary Strip
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = adaptive.horizontalPadding)
            ) {
                LibraryStatTile(
                    label = "Guardados",
                    value = "${favorites.size}",
                    accent = ext.accentPrimary,
                    modifier = Modifier.weight(1f)
                )
                LibraryStatTile(
                    label = "Offline",
                    value = totalOfflineMb,
                    accent = ext.accentSecondary,
                    modifier = Modifier.weight(1f)
                )
                LibraryStatTile(
                    label = "Vistos",
                    value = "${history.size}",
                    accent = ext.accentTertiary,
                    modifier = Modifier.weight(1f)
                )
            }

            Spacer(Modifier.height(10.dp))

            // Recessed Unified Tab Pill Bar
            Surface(
                shape = RoundedCornerShape(15.dp),
                color = ext.cardElevated,
                border = BorderStroke(1.dp, ext.cardBorder),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = adaptive.horizontalPadding)
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    modifier = Modifier.padding(4.dp)
                ) {
                    listOf(
                        Triple(0, "Guardados", ext.accentPrimary),
                        Triple(1, "Descargas", ext.accentSecondary),
                        Triple(2, "Historial", ext.accentTertiary)
                    ).forEach { (idx, label, accent) ->
                        val active = selectedTab == idx
                        val shape = RoundedCornerShape(11.dp)
                        val isLightAccent = accent == ext.accentSecondary && ext.isDark
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .weight(1f)
                                .height(36.dp)
                                .clip(shape)
                                .background(if (active) accent else Color.Transparent)
                                .clickable { selectedTab = idx }
                        ) {
                            Text(
                                text = label,
                                color = if (active) (if (isLightAccent) Color(0xFF042227) else Color.White) else MaterialTheme.colorScheme.onSurface,
                                style = MaterialTheme.typography.labelMedium.copy(
                                    fontWeight = if (active) FontWeight.ExtraBold else FontWeight.SemiBold
                                ),
                                maxLines = 1
                            )
                        }
                    }
                }
            }

            Spacer(Modifier.height(8.dp))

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
        }

        Spacer(Modifier.height(6.dp))

        if (displayed.isEmpty()) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .fillMaxSize()
                    .padding(24.dp)
            ) {
                Surface(
                    shape = RoundedCornerShape(22.dp),
                    color = ext.cardElevated,
                    border = BorderStroke(1.dp, ext.cardBorder),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier.padding(28.dp)
                    ) {
                        val icon = when (selectedTab) {
                            0 -> Icons.Rounded.BookmarkBorder
                            1 -> Icons.Rounded.Download
                            else -> Icons.Rounded.History
                        }
                        val tint = when (selectedTab) {
                            0 -> ext.accentPrimary
                            1 -> ext.accentSecondary
                            else -> ext.accentTertiary
                        }
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .size(56.dp)
                                .clip(RoundedCornerShape(16.dp))
                                .background(tint.copy(alpha = 0.16f))
                        ) {
                            Icon(icon, null, tint = tint, modifier = Modifier.size(30.dp))
                        }
                        Spacer(Modifier.height(14.dp))
                        Text(
                            text = when (selectedTab) {
                                0 -> "Aún no tienes videos guardados"
                                1 -> "Aún no tienes videos descargados"
                                else -> "Tu historial está vacío"
                            },
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            textAlign = TextAlign.Center
                        )
                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = when (selectedTab) {
                                0 -> "Toca el ícono de guardar en cualquier video viral de TikTok, Instagram, YouTube o Facebook."
                                1 -> "Toca Descargar (⬇️) en cualquier video para guardarlo en Movies/Zumbido y verlo sin internet."
                                else -> "Los videos que reproduzcas aparecerán aquí para volver a verlos al instante."
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center
                        )
                    }
                }
            }
        } else {
            LazyVerticalGrid(
                columns = GridCells.Fixed(columns),
                contentPadding = PaddingValues(
                    start = adaptive.horizontalPadding,
                    end = adaptive.horizontalPadding,
                    bottom = if (adaptive.useNavigationRail) 28.dp else 108.dp
                ),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
                modifier = Modifier.fillMaxSize()
            ) {
                items(displayed, key = { "saved_${selectedTab}_${it.id}" }) { video ->
                    val dlItem = downloadsByVideoId[video.id]
                    ViralVideoCard(
                        video = video,
                        isFavorite = favoriteIds.contains(video.id),
                        isDownloaded = dlItem != null,
                        badgeStyle = preferences.badgeStyle,
                        showViralScore = preferences.showViralScore,
                        compactMetrics = preferences.compactMetrics,
                        animationsEnabled = preferences.animationsEnabled,
                        onClick = { onOpenVideo(video) },
                        onToggleFavorite = { onToggleFavorite(video) },
                        onDownload = { onDownloadVideo(video) },
                        onRemoveDownload = if (selectedTab == 1 && dlItem != null) {
                            { pendingDelete = dlItem }
                        } else null,
                        onHashtagClick = onHashtagClick,
                        onHashtagLongClick = onHashtagLongClick,
                        onShare = { onShareVideo(video) }
                    )
                }
            }
        }
    }

    pendingDelete?.let { dl ->
        Dialog(onDismissRequest = { pendingDelete = null }) {
            Surface(
                shape = RoundedCornerShape(22.dp),
                color = ext.cardElevated,
                border = BorderStroke(1.2.dp, ext.cardBorder)
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier.padding(22.dp)
                ) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .size(50.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .background(ext.dangerRed.copy(alpha = 0.16f))
                    ) {
                        Icon(Icons.Rounded.DeleteOutline, null, tint = ext.dangerRed, modifier = Modifier.size(26.dp))
                    }
                    Spacer(Modifier.height(12.dp))
                    Text(
                        text = "¿Eliminar descarga?",
                        style = MaterialTheme.typography.titleLarge,
                        textAlign = TextAlign.Center
                    )
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = "Puedes quitar \"${dl.video.title.take(50)}\" solo de la lista o borrar también el archivo MP4 de tu galería.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center
                    )
                    Spacer(Modifier.height(18.dp))
                    Button(
                        onClick = {
                            onDeleteDownload(dl, true)
                            pendingDelete = null
                        },
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = ext.dangerRed, contentColor = Color.White),
                        modifier = Modifier.fillMaxWidth().height(46.dp)
                    ) {
                        Text("Eliminar de lista y galería", fontWeight = FontWeight.Bold)
                    }
                    Spacer(Modifier.height(8.dp))
                    OutlinedButton(
                        onClick = {
                            onDeleteDownload(dl, false)
                            pendingDelete = null
                        },
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth().height(44.dp)
                    ) {
                        Text("Solo quitar de lista")
                    }
                    Spacer(Modifier.height(4.dp))
                    TextButton(onClick = { pendingDelete = null }) {
                        Text("Cancelar")
                    }
                }
            }
        }
    }
}

@Composable
private fun LibraryStatTile(
    label: String,
    value: String,
    accent: Color,
    modifier: Modifier = Modifier
) {
    val ext = LocalZumbidoColors.current
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = ext.cardElevated,
        border = BorderStroke(1.dp, accent.copy(alpha = 0.28f)),
        modifier = modifier
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 8.dp)
        ) {
            Text(
                text = value,
                color = accent,
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Black),
                maxLines = 1
            )
            Text(
                text = label,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                style = MaterialTheme.typography.labelSmall,
                maxLines = 1
            )
        }
    }
}
