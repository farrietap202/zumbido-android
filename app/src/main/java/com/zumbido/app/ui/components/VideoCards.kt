package com.zumbido.app.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.BookmarkBorder
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.zumbido.app.model.BadgeStyle
import com.zumbido.app.model.ViralVideo
import com.zumbido.app.ui.theme.LocalZumbidoColors
import com.zumbido.app.ui.theme.tvFocusRing
import com.zumbido.app.util.Formatters

@Composable
fun ViralVideoCard(
    video: ViralVideo,
    isFavorite: Boolean,
    badgeStyle: BadgeStyle,
    showViralScore: Boolean,
    compactMetrics: Boolean,
    animationsEnabled: Boolean,
    onClick: () -> Unit,
    onToggleFavorite: () -> Unit,
    onDownload: () -> Unit,
    onShare: () -> Unit,
    modifier: Modifier = Modifier
) {
    val ext = LocalZumbidoColors.current
    val shape = RoundedCornerShape(ext.cardCornerDp)

    Surface(
        shape = shape,
        color = ext.cardElevated,
        border = BorderStroke(1.dp, ext.cardBorder),
        tonalElevation = 2.dp,
        modifier = modifier
            .fillMaxWidth()
            .clip(shape)
            .tvFocusRing(shape = shape, scaleOnFocus = 1.03f, animationsEnabled = animationsEnabled)
            .clickable(onClick = onClick)
    ) {
        Column {
            // Thumbnail with overlays
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(16f / 9.5f)
                    .background(Color(0xFF0C0F1A))
            ) {
                if (video.isVertical) {
                    // Cinematic dual-layer framing for vertical Reels/TikToks:
                    // subtle dimmed backdrop + uncropped centered vertical poster so heads/text are never cut off!
                    AsyncImage(
                        model = video.thumbnailUrl,
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .fillMaxSize()
                            .alpha(0.32f)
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

                // Subtle bottom & top scrim for crisp badge legibility
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.verticalGradient(
                                0f to Color.Black.copy(alpha = 0.35f),
                                0.45f to Color.Transparent,
                                1f to Color.Black.copy(alpha = 0.65f)
                            )
                        )
                )

                // Top-left Platform Badge
                PlatformBadge(
                    platform = video.platform,
                    badgeStyle = badgeStyle,
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(10.dp)
                )

                // Top-right Viral Score
                if (showViralScore) {
                    ViralScorePill(
                        score = video.viralScore,
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(10.dp)
                    )
                }

                // Center subtle play indicator
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .align(Alignment.Center)
                        .size(46.dp)
                        .clip(CircleShape)
                        .background(Color.Black.copy(alpha = 0.52f))
                ) {
                    Icon(
                        imageVector = Icons.Rounded.PlayArrow,
                        contentDescription = "Reproducir",
                        tint = Color.White,
                        modifier = Modifier.size(28.dp)
                    )
                }

                // Bottom-left category chip
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .padding(10.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(Color.Black.copy(alpha = 0.65f))
                        .padding(horizontal = 7.dp, vertical = 3.dp)
                ) {
                    Text(
                        text = "${video.category.emoji} ${video.category.displayName}",
                        color = Color.White,
                        style = MaterialTheme.typography.labelSmall,
                        maxLines = 1
                    )
                }

                // Bottom-right duration / live stream tag
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(10.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(Color.Black.copy(alpha = 0.78f))
                        .padding(horizontal = 7.dp, vertical = 3.dp)
                ) {
                    Text(
                        text = Formatters.formatDuration(video.durationSeconds),
                        color = Color.White,
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold)
                    )
                }
            }

            // Metadata content with generous spacing and comfortable touch targets
            Column(modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp)) {
                Text(
                    text = video.title,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(Modifier.height(8.dp))
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "${video.creatorName} · ${video.publishedLabel}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    Spacer(Modifier.width(10.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .size(36.dp)
                                .clip(CircleShape)
                                .background(ext.subtleSurface)
                                .clickable(onClick = onToggleFavorite)
                        ) {
                            Icon(
                                imageVector = if (isFavorite) Icons.Rounded.Bookmark else Icons.Rounded.BookmarkBorder,
                                contentDescription = "Guardar",
                                tint = if (isFavorite) ext.accentPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(19.dp)
                            )
                        }
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .size(36.dp)
                                .clip(CircleShape)
                                .background(ext.subtleSurface)
                                .clickable(onClick = onDownload)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Download,
                                contentDescription = "Descargar",
                                tint = ext.accentSecondary,
                                modifier = Modifier.size(19.dp)
                            )
                        }
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .size(36.dp)
                                .clip(CircleShape)
                                .background(ext.subtleSurface)
                                .clickable(onClick = onShare)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Share,
                                contentDescription = "Compartir",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(19.dp)
                            )
                        }
                    }
                }
                Spacer(Modifier.height(10.dp))
                MetricsRow(
                    views = video.views,
                    likes = video.likes,
                    comments = video.comments,
                    compact = compactMetrics
                )
            }
        }
    }
}

@Composable
fun CompactGridVideoCard(
    video: ViralVideo,
    badgeStyle: BadgeStyle,
    showViralScore: Boolean,
    animationsEnabled: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val ext = LocalZumbidoColors.current
    val shape = RoundedCornerShape(ext.cardCornerDp)

    Surface(
        shape = shape,
        color = ext.cardElevated,
        border = BorderStroke(1.dp, ext.cardBorder),
        modifier = modifier
            .fillMaxWidth()
            .clip(shape)
            .tvFocusRing(shape = shape, scaleOnFocus = 1.04f, animationsEnabled = animationsEnabled)
            .clickable(onClick = onClick)
    ) {
        Column {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(4f / 3f)
                    .background(Color(0xFF0C0F1A))
            ) {
                if (video.isVertical) {
                    // Cinematic dual-layer framing for vertical Reels/TikToks:
                    // subtle dimmed backdrop + uncropped centered vertical poster so heads/text are never cut off!
                    AsyncImage(
                        model = video.thumbnailUrl,
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .fillMaxSize()
                            .alpha(0.32f)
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
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.verticalGradient(
                                0f to Color.Black.copy(alpha = 0.25f),
                                1f to Color.Black.copy(alpha = 0.65f)
                            )
                        )
                )
                PlatformBadge(
                    platform = video.platform,
                    badgeStyle = badgeStyle,
                    compact = true,
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(7.dp)
                )
                if (showViralScore) {
                    ViralScorePill(
                        score = video.viralScore,
                        modifier = Modifier
                            .align(Alignment.BottomStart)
                            .padding(7.dp)
                    )
                }
                Text(
                    text = Formatters.formatDuration(video.durationSeconds),
                    color = Color.White,
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(7.dp)
                        .clip(RoundedCornerShape(6.dp))
                        .background(Color.Black.copy(alpha = 0.75f))
                        .padding(horizontal = 5.dp, vertical = 2.dp)
                )
            }
            Column(modifier = Modifier.padding(9.dp)) {
                Text(
                    text = video.title,
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    text = video.creatorName,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(Modifier.height(6.dp))
                MetricsRow(
                    views = video.views,
                    likes = video.likes,
                    comments = video.comments,
                    compact = true
                )
            }
        }
    }
}

@Composable
fun TrendingRankCard(
    video: ViralVideo,
    rank: Int,
    badgeStyle: BadgeStyle,
    animationsEnabled: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val ext = LocalZumbidoColors.current
    val shape = RoundedCornerShape(ext.cardCornerDp)
    val rankColor = when (rank) {
        1 -> Color(0xFFFFD166)
        2 -> Color(0xFFE0E6F0)
        3 -> Color(0xFFFF9F68)
        else -> ext.accentPrimary
    }

    Box(
        modifier = modifier
            .width(230.dp)
            .height(148.dp)
            .clip(shape)
            .tvFocusRing(shape = shape, scaleOnFocus = 1.045f, animationsEnabled = animationsEnabled)
            .clickable(onClick = onClick)
    ) {
        AsyncImage(
            model = video.thumbnailUrl,
            contentDescription = video.title,
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize()
        )
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        0f to Color.Black.copy(alpha = 0.35f),
                        0.4f to Color.Black.copy(alpha = 0.15f),
                        1f to Color.Black.copy(alpha = 0.90f)
                    )
                )
        )
        Row(
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxWidth()
                .align(Alignment.TopCenter)
                .padding(9.dp)
        ) {
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .background(rankColor)
                    .padding(horizontal = 7.dp, vertical = 2.dp)
            ) {
                Text(
                    text = "#$rank",
                    color = Color(0xFF0A0C14),
                    fontWeight = FontWeight.Black,
                    fontSize = 11.sp
                )
            }
            PlatformBadge(platform = video.platform, badgeStyle = badgeStyle, compact = true)
        }
        Column(
            modifier = Modifier
                .align(Alignment.BottomStart)
                .padding(10.dp)
        ) {
            Text(
                text = video.title,
                color = Color.White,
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(Modifier.height(4.dp))
            MetricsRow(
                views = video.views,
                likes = video.likes,
                comments = video.comments,
                compact = true,
                tint = Color.White.copy(alpha = 0.85f)
            )
        }
    }
}
