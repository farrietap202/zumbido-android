package com.zumbido.app.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.material.icons.rounded.Casino
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.DownloadDone
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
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

/**
 * Editorial streaming-style Hero Spotlight Card showcasing the #1 Viral Video del Momento.
 */
@Composable
fun HeroSpotlightCard(
    video: ViralVideo,
    badgeStyle: BadgeStyle,
    animationsEnabled: Boolean,
    onPlay: () -> Unit,
    onSurpriseMe: () -> Unit,
    modifier: Modifier = Modifier
) {
    val ext = LocalZumbidoColors.current
    val shape = RoundedCornerShape((ext.cardCornerDp.value + 4f).dp)

    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(216.dp)
            .clip(shape)
            .background(Color(0xFF070A14))
            .border(
                width = 1.3.dp,
                brush = Brush.linearGradient(
                    listOf(
                        ext.accentPrimary.copy(alpha = 0.72f),
                        ext.accentTertiary.copy(alpha = 0.35f),
                        ext.accentSecondary.copy(alpha = 0.55f)
                    )
                ),
                shape = shape
            )
            .tvFocusRing(shape = shape, scaleOnFocus = 1.02f, animationsEnabled = animationsEnabled)
            .clickable(onClick = onPlay)
    ) {
        if (video.isVertical) {
            AsyncImage(
                model = video.thumbnailUrl,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize().alpha(0.38f)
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

        // Rich cinematic bottom & left scrim
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        0f to Color.Black.copy(alpha = 0.35f),
                        0.38f to Color.Black.copy(alpha = 0.16f),
                        0.72f to Color.Black.copy(alpha = 0.78f),
                        1f to Color(0xFF05070E).copy(alpha = 0.96f)
                    )
                )
        )

        // Top badges row
        Row(
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxWidth()
                .align(Alignment.TopCenter)
                .padding(12.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .clip(RoundedCornerShape(99.dp))
                    .background(
                        Brush.horizontalGradient(listOf(ext.accentPrimary, ext.accentTertiary))
                    )
                    .padding(horizontal = 10.dp, vertical = 4.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.LocalFireDepartment,
                    contentDescription = null,
                    tint = Color.White,
                    modifier = Modifier.size(13.dp)
                )
                Spacer(Modifier.width(4.dp))
                Text(
                    text = "#1 VIRAL AHORA",
                    color = Color.White,
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontWeight = FontWeight.Black,
                        letterSpacing = 0.6.sp
                    )
                )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                PlatformBadge(platform = video.platform, badgeStyle = badgeStyle, compact = true)
                ViralScorePill(score = video.viralScore)
            }
        }

        // Bottom content & action CTAs
        Column(
            modifier = Modifier
                .align(Alignment.BottomStart)
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 13.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                PlatformAvatar(creatorName = video.creatorName, platform = video.platform, size = 20.dp)
                Spacer(Modifier.width(6.dp))
                Text(
                    text = "${video.creatorName} · ${video.category.emoji} ${video.category.displayName}",
                    color = Color.White.copy(alpha = 0.86f),
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Spacer(Modifier.height(4.dp))
            Text(
                text = video.title,
                color = Color.White,
                style = MaterialTheme.typography.titleMedium.copy(
                    fontWeight = FontWeight.Black,
                    lineHeight = 20.sp
                ),
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(Modifier.height(9.dp))
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth()
            ) {
                MetricsRow(
                    views = video.views,
                    likes = video.likes,
                    comments = video.comments,
                    compact = true,
                    tint = Color.White.copy(alpha = 0.85f)
                )
                Row(horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .clip(RoundedCornerShape(99.dp))
                            .background(Color.White.copy(alpha = 0.18f))
                            .border(0.8.dp, Color.White.copy(alpha = 0.28f), RoundedCornerShape(99.dp))
                            .clickable(onClick = onSurpriseMe)
                            .padding(horizontal = 10.dp, vertical = 6.dp)
                    ) {
                        Icon(Icons.Rounded.Casino, null, tint = Color.White, modifier = Modifier.size(15.dp))
                        Spacer(Modifier.width(4.dp))
                        Text(
                            text = "Ruleta",
                            color = Color.White,
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold)
                        )
                    }
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .clip(RoundedCornerShape(99.dp))
                            .background(Brush.horizontalGradient(listOf(ext.accentPrimary, ext.accentTertiary)))
                            .clickable(onClick = onPlay)
                            .padding(horizontal = 12.dp, vertical = 6.dp)
                    ) {
                        Icon(Icons.Rounded.PlayArrow, null, tint = Color.White, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(2.dp))
                        Text(
                            text = "Ver",
                            color = Color.White,
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.ExtraBold)
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ViralVideoCard(
    video: ViralVideo,
    isFavorite: Boolean,
    isDownloaded: Boolean = false,
    badgeStyle: BadgeStyle,
    showViralScore: Boolean,
    compactMetrics: Boolean,
    animationsEnabled: Boolean,
    onClick: () -> Unit,
    onToggleFavorite: () -> Unit,
    onDownload: () -> Unit,
    onShare: () -> Unit,
    onHashtagClick: ((String) -> Unit)? = null,
    onHashtagLongClick: ((String) -> Unit)? = null,
    onRemoveDownload: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val ext = LocalZumbidoColors.current
    val shape = RoundedCornerShape(ext.cardCornerDp)
    val cardHashtags = remember(video.id, video.title, video.tags) {
        Formatters.extractDisplayHashtags(
            title = video.title,
            description = video.description,
            tags = video.tags,
            creatorName = video.creatorName,
            limit = 3
        )
    }

    Surface(
        shape = shape,
        color = ext.cardElevated,
        border = BorderStroke(1.dp, cardSheenBorderBrush()),
        tonalElevation = 2.dp,
        shadowElevation = if (ext.isDark) 0.dp else 6.dp,
        modifier = modifier
            .fillMaxWidth()
            .clip(shape)
            .tvFocusRing(shape = shape, scaleOnFocus = 1.03f, animationsEnabled = animationsEnabled)
            .clickable(onClick = onClick)
    ) {
        Column {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(16f / 9.5f)
                    .background(Color(0xFF070A14))
            ) {
                if (video.isVertical) {
                    AsyncImage(
                        model = video.thumbnailUrl,
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize().alpha(0.32f)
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
                                0f to Color.Black.copy(alpha = 0.44f),
                                0.34f to Color.Transparent,
                                0.64f to Color.Transparent,
                                1f to Color.Black.copy(alpha = 0.78f)
                            )
                        )
                )

                PlatformBadge(
                    platform = video.platform,
                    badgeStyle = badgeStyle,
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(10.dp)
                )

                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(10.dp)
                ) {
                    if (isDownloaded) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .clip(RoundedCornerShape(99.dp))
                                .background(ext.successGreen.copy(alpha = 0.92f))
                                .padding(horizontal = 7.dp, vertical = 3.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.DownloadDone,
                                contentDescription = "Guardado offline",
                                tint = Color(0xFF042419),
                                modifier = Modifier.size(12.dp)
                            )
                            Spacer(Modifier.width(3.dp))
                            Text(
                                text = "Offline",
                                color = Color(0xFF042419),
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.ExtraBold)
                            )
                        }
                    }
                    if (showViralScore) {
                        ViralScorePill(score = video.viralScore)
                    }
                }

                // Glowing Frosted Play Orb
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .align(Alignment.Center)
                        .size(54.dp)
                        .clip(CircleShape)
                        .background(Color.Black.copy(alpha = 0.50f))
                        .border(
                            width = 1.5.dp,
                            brush = Brush.linearGradient(
                                listOf(Color.White.copy(alpha = 0.7f), ext.accentPrimary.copy(alpha = 0.65f))
                            ),
                            shape = CircleShape
                        )
                ) {
                    Icon(
                        imageVector = Icons.Rounded.PlayArrow,
                        contentDescription = "Reproducir",
                        tint = Color.White,
                        modifier = Modifier.size(30.dp)
                    )
                }

                Box(
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .padding(10.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(Color.Black.copy(alpha = 0.70f))
                        .border(0.6.dp, Color.White.copy(alpha = 0.16f), RoundedCornerShape(8.dp))
                        .padding(horizontal = 8.dp, vertical = 3.dp)
                ) {
                    Text(
                        text = "${video.category.emoji} ${video.category.displayName}",
                        color = Color.White,
                        style = MaterialTheme.typography.labelSmall,
                        maxLines = 1
                    )
                }

                Box(
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(10.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(Color.Black.copy(alpha = 0.82f))
                        .padding(horizontal = 7.dp, vertical = 3.dp)
                ) {
                    Text(
                        text = Formatters.formatDuration(video.durationSeconds),
                        color = Color.White,
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold)
                    )
                }
            }

            Column(modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp)) {
                Text(
                    text = video.title,
                    style = MaterialTheme.typography.titleMedium.copy(
                        fontWeight = FontWeight.Bold,
                        lineHeight = 20.sp
                    ),
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )

                if (cardHashtags.isNotEmpty() && onHashtagClick != null) {
                    Spacer(Modifier.height(7.dp))
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        cardHashtags.forEach { tag ->
                            HashtagChip(
                                tag = tag,
                                compact = true,
                                animationsEnabled = animationsEnabled,
                                onClick = { onHashtagClick(tag) },
                                onLongClick = onHashtagLongClick?.let { cb -> { cb(tag) } }
                            )
                        }
                    }
                }

                Spacer(Modifier.height(10.dp))
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    PlatformAvatar(
                        creatorName = video.creatorName,
                        platform = video.platform,
                        size = 30.dp
                    )
                    Spacer(Modifier.width(9.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = video.creatorName,
                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = video.publishedLabel,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Spacer(Modifier.width(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                        CardIconAction(
                            icon = if (isFavorite) Icons.Rounded.Bookmark else Icons.Rounded.BookmarkBorder,
                            contentDescription = "Guardar",
                            tint = if (isFavorite) ext.accentPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
                            bgTint = if (isFavorite) ext.accentPrimary.copy(alpha = 0.16f) else ext.subtleSurface,
                            onClick = onToggleFavorite
                        )
                        if (onRemoveDownload != null) {
                            CardIconAction(
                                icon = Icons.Rounded.DeleteOutline,
                                contentDescription = "Eliminar descarga",
                                tint = ext.dangerRed,
                                bgTint = ext.dangerRed.copy(alpha = 0.14f),
                                onClick = onRemoveDownload
                            )
                        } else {
                            CardIconAction(
                                icon = if (isDownloaded) Icons.Rounded.DownloadDone else Icons.Rounded.Download,
                                contentDescription = "Descargar",
                                tint = if (isDownloaded) ext.successGreen else ext.accentSecondary,
                                bgTint = if (isDownloaded) ext.successGreen.copy(alpha = 0.14f) else ext.subtleSurface,
                                onClick = onDownload
                            )
                        }
                        CardIconAction(
                            icon = Icons.Rounded.Share,
                            contentDescription = "Compartir",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            bgTint = ext.subtleSurface,
                            onClick = onShare
                        )
                    }
                }
                Spacer(Modifier.height(10.dp))
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(1.dp)
                        .background(ext.cardBorder.copy(alpha = 0.55f))
                )
                Spacer(Modifier.height(9.dp))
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
private fun CardIconAction(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    contentDescription: String,
    tint: Color,
    bgTint: Color,
    onClick: () -> Unit
) {
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .size(35.dp)
            .clip(CircleShape)
            .background(bgTint)
            .border(0.8.dp, LocalZumbidoColors.current.cardBorder.copy(alpha = 0.65f), CircleShape)
            .clickable(onClick = onClick)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = tint,
            modifier = Modifier.size(18.dp)
        )
    }
}

@Composable
fun CompactGridVideoCard(
    video: ViralVideo,
    isFavorite: Boolean = false,
    isDownloaded: Boolean = false,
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
        border = BorderStroke(1.dp, cardSheenBorderBrush()),
        shadowElevation = if (ext.isDark) 0.dp else 4.dp,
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
                    .background(Color(0xFF070A14))
            ) {
                if (video.isVertical) {
                    AsyncImage(
                        model = video.thumbnailUrl,
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize().alpha(0.32f)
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
                                0f to Color.Black.copy(alpha = 0.28f),
                                0.5f to Color.Transparent,
                                1f to Color.Black.copy(alpha = 0.76f)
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
                if (isDownloaded || isFavorite) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(7.dp)
                            .size(22.dp)
                            .clip(CircleShape)
                            .background(Color.Black.copy(alpha = 0.72f))
                            .border(0.7.dp, Color.White.copy(alpha = 0.25f), CircleShape)
                    ) {
                        Icon(
                            imageVector = if (isDownloaded) Icons.Rounded.DownloadDone else Icons.Rounded.Bookmark,
                            contentDescription = null,
                            tint = if (isDownloaded) ext.successGreen else ext.accentPrimary,
                            modifier = Modifier.size(13.dp)
                        )
                    }
                }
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
                        .background(Color.Black.copy(alpha = 0.80f))
                        .padding(horizontal = 5.dp, vertical = 2.dp)
                )
            }
            Column(modifier = Modifier.padding(10.dp)) {
                Text(
                    text = video.title,
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(Modifier.height(5.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    PlatformAvatar(creatorName = video.creatorName, platform = video.platform, size = 18.dp)
                    Spacer(Modifier.width(5.dp))
                    Text(
                        text = video.creatorName,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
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
        2 -> Color(0xFFE2E8F4)
        3 -> Color(0xFFFF9F68)
        else -> ext.accentPrimary
    }

    Box(
        modifier = modifier
            .width(248.dp)
            .height(158.dp)
            .clip(shape)
            .background(Color(0xFF070A14))
            .border(
                width = if (rank <= 3) 1.5.dp else 1.dp,
                brush = if (rank <= 3) {
                    Brush.linearGradient(listOf(rankColor.copy(alpha = 0.85f), rankColor.copy(alpha = 0.25f)))
                } else {
                    cardSheenBorderBrush()
                },
                shape = shape
            )
            .tvFocusRing(shape = shape, scaleOnFocus = 1.045f, animationsEnabled = animationsEnabled)
            .clickable(onClick = onClick)
    ) {
        if (video.isVertical) {
            AsyncImage(
                model = video.thumbnailUrl,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize().alpha(0.32f)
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
                        0f to Color.Black.copy(alpha = 0.42f),
                        0.40f to Color.Black.copy(alpha = 0.14f),
                        1f to Color(0xFF05070E).copy(alpha = 0.94f)
                    )
                )
        )
        Row(
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxWidth()
                .align(Alignment.TopCenter)
                .padding(10.dp)
        ) {
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(9.dp))
                    .background(rankColor)
                    .padding(horizontal = 8.dp, vertical = 2.5.dp)
            ) {
                Text(
                    text = "#$rank",
                    color = Color(0xFF0A0C14),
                    fontWeight = FontWeight.Black,
                    fontSize = 11.5.sp
                )
            }
            PlatformBadge(platform = video.platform, badgeStyle = badgeStyle, compact = true)
        }
        Column(
            modifier = Modifier
                .align(Alignment.BottomStart)
                .padding(11.dp)
        ) {
            Text(
                text = video.title,
                color = Color.White,
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(Modifier.height(5.dp))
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
