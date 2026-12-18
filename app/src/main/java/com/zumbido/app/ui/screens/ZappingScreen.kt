package com.zumbido.app.ui.screens

import android.view.KeyEvent
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.pager.VerticalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.BookmarkBorder
import androidx.compose.material.icons.rounded.ChatBubbleOutline
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.zumbido.app.model.UserPreferences
import com.zumbido.app.model.ViralVideo
import com.zumbido.app.ui.components.ActionCircleButton
import com.zumbido.app.ui.components.PlatformBadge
import com.zumbido.app.ui.components.ViralScorePill
import com.zumbido.app.ui.theme.AdaptiveUiInfo
import com.zumbido.app.ui.theme.LocalZumbidoColors
import com.zumbido.app.ui.theme.tvFocusRing
import com.zumbido.app.util.Formatters
import kotlinx.coroutines.launch

/**
 * Unique Zumbido feature: "Modo Zapping" — an immersive vertical swipe / TV D-Pad Up-Down
 * random viral showcase mixing TikTok, Instagram, YouTube, and Facebook in one stream.
 */
@Composable
fun ZappingScreen(
    videos: List<ViralVideo>,
    favoriteIds: Set<String>,
    preferences: UserPreferences,
    adaptive: AdaptiveUiInfo,
    onOpenVideo: (ViralVideo) -> Unit,
    onToggleFavorite: (ViralVideo) -> Unit,
    onDownloadVideo: (ViralVideo) -> Unit,
    onShareVideo: (ViralVideo) -> Unit
) {
    val ext = LocalZumbidoColors.current
    val scope = rememberCoroutineScope()
    var shuffleNonce by remember { mutableLongStateOf(System.currentTimeMillis()) }
    val shuffled = remember(videos, shuffleNonce) {
        videos.shuffled(java.util.Random(shuffleNonce))
    }

    if (shuffled.isEmpty()) {
        Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxSize()) {
            Text("Cargando Zapping viral...", color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        return
    }

    val pagerState = rememberPagerState(pageCount = { shuffled.size })

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black)
            .onPreviewKeyEvent { keyEvent ->
                if (keyEvent.nativeKeyEvent.action == KeyEvent.ACTION_DOWN) {
                    when (keyEvent.nativeKeyEvent.keyCode) {
                        KeyEvent.KEYCODE_DPAD_DOWN -> {
                            val next = (pagerState.currentPage + 1).coerceAtMost(shuffled.lastIndex)
                            scope.launch { pagerState.animateScrollToPage(next) }
                            true
                        }
                        KeyEvent.KEYCODE_DPAD_UP -> {
                            val prev = (pagerState.currentPage - 1).coerceAtLeast(0)
                            scope.launch { pagerState.animateScrollToPage(prev) }
                            true
                        }
                        KeyEvent.KEYCODE_DPAD_CENTER, KeyEvent.KEYCODE_ENTER -> {
                            onOpenVideo(shuffled[pagerState.currentPage])
                            true
                        }
                        else -> false
                    }
                } else false
            }
    ) {
        VerticalPager(
            state = pagerState,
            modifier = Modifier.fillMaxSize()
        ) { page ->
            val video = shuffled[page]
            val isFav = favoriteIds.contains(video.id)

            Box(modifier = Modifier.fillMaxSize()) {
                AsyncImage(
                    model = video.thumbnailUrl,
                    contentDescription = video.title,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )

                // Cinematic gradient overlays
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.verticalGradient(
                                0f to Color.Black.copy(alpha = 0.65f),
                                0.35f to Color.Black.copy(alpha = 0.22f),
                                0.72f to Color.Black.copy(alpha = 0.55f),
                                1f to Color.Black.copy(alpha = 0.92f)
                            )
                        )
                )

                // Top Zapping Header
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier
                        .fillMaxWidth()
                        .align(Alignment.TopCenter)
                        .statusBarsPadding()
                        .padding(
                            horizontal = adaptive.horizontalPadding,
                            vertical = 12.dp + adaptive.verticalSafePadding
                        )
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = "⚡ ZAPPING VIRAL",
                            color = Color.White,
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Black)
                        )
                        PlatformBadge(platform = video.platform, badgeStyle = preferences.badgeStyle)
                        ViralScorePill(score = video.viralScore)
                    }
                    ActionCircleButton(
                        icon = Icons.Rounded.Shuffle,
                        contentDescription = "Nueva mezcla",
                        onClick = {
                            shuffleNonce = System.nanoTime()
                            scope.launch { pagerState.scrollToPage(0) }
                        },
                        tint = Color.White,
                        containerColor = Color.Black.copy(alpha = 0.55f)
                    )
                }

                // Center Play Now Hero Button
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .align(Alignment.Center)
                        .size(76.dp)
                        .clip(CircleShape)
                        .background(ext.accentPrimary.copy(alpha = 0.9f))
                        .tvFocusRing(shape = CircleShape, scaleOnFocus = 1.1f)
                        .clickable { onOpenVideo(video) }
                ) {
                    Icon(
                        imageVector = Icons.Rounded.PlayArrow,
                        contentDescription = "Reproducir ahora",
                        tint = Color.White,
                        modifier = Modifier.size(46.dp)
                    )
                }

                // Right Vertical Metrics + Action Rail
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(16.dp),
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .navigationBarsPadding()
                        .padding(end = adaptive.horizontalPadding, bottom = 28.dp)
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
                        icon = if (isFav) Icons.Rounded.Bookmark else Icons.Rounded.BookmarkBorder,
                        contentDescription = "Guardar",
                        onClick = { onToggleFavorite(video) },
                        tint = if (isFav) ext.accentPrimary else Color.White,
                        containerColor = Color.Black.copy(alpha = 0.55f),
                        size = 44.dp
                    )
                    ActionCircleButton(
                        icon = Icons.Rounded.Download,
                        contentDescription = "Descargar video",
                        onClick = { onDownloadVideo(video) },
                        tint = ext.accentSecondary,
                        containerColor = Color.Black.copy(alpha = 0.55f),
                        size = 44.dp
                    )
                    ActionCircleButton(
                        icon = Icons.Rounded.Share,
                        contentDescription = "Compartir",
                        onClick = { onShareVideo(video) },
                        tint = Color.White,
                        containerColor = Color.Black.copy(alpha = 0.55f),
                        size = 44.dp
                    )
                    if (adaptive.isTv) {
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            ActionCircleButton(
                                icon = Icons.Rounded.KeyboardArrowUp,
                                contentDescription = "Anterior",
                                onClick = {
                                    scope.launch { pagerState.animateScrollToPage((page - 1).coerceAtLeast(0)) }
                                },
                                tint = Color.White,
                                containerColor = Color.Black.copy(alpha = 0.6f),
                                size = 36.dp
                            )
                            ActionCircleButton(
                                icon = Icons.Rounded.KeyboardArrowDown,
                                contentDescription = "Siguiente",
                                onClick = {
                                    scope.launch { pagerState.animateScrollToPage((page + 1).coerceAtMost(shuffled.lastIndex)) }
                                },
                                tint = Color.White,
                                containerColor = Color.Black.copy(alpha = 0.6f),
                                size = 36.dp
                            )
                        }
                    }
                }

                // Bottom-Left Video Info + CTA (strict right clearance so text never overlaps metrics rail)
                Column(
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .fillMaxWidth()
                        .navigationBarsPadding()
                        .padding(start = adaptive.horizontalPadding, end = 88.dp, bottom = 24.dp)
                ) {
                    Text(
                        text = "${video.category.emoji} ${video.category.displayName} · ${Formatters.formatDuration(video.durationSeconds)}",
                        color = ext.accentSecondary,
                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold)
                    )
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = video.title,
                        color = Color.White,
                        style = MaterialTheme.typography.headlineSmall,
                        maxLines = 3,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = "${video.creatorName} · ${video.creatorHandle}",
                        color = Color.White.copy(alpha = 0.8f),
                        style = MaterialTheme.typography.bodyMedium
                    )
                    Spacer(Modifier.height(14.dp))
                    Button(
                        onClick = { onOpenVideo(video) },
                        shape = RoundedCornerShape(99.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = ext.accentPrimary),
                        modifier = Modifier.tvFocusRing(shape = RoundedCornerShape(99.dp))
                    ) {
                        Icon(Icons.Rounded.PlayArrow, null, tint = Color.White)
                        Spacer(Modifier.width(6.dp))
                        Text("Ver video ahora", color = Color.White, fontWeight = FontWeight.Bold)
                    }
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = if (adaptive.isTv) "Usa ▲ / ▼ del control para cambiar (${page + 1}/${shuffled.size})"
                        else "Desliza hacia arriba para el siguiente viral (${page + 1}/${shuffled.size})",
                        color = Color.White.copy(alpha = 0.6f),
                        style = MaterialTheme.typography.labelSmall
                    )
                }
            }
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
        Icon(icon, null, tint = tint, modifier = Modifier.size(24.dp))
        Spacer(Modifier.height(2.dp))
        Text(
            text = value,
            color = Color.White,
            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold)
        )
    }
}
