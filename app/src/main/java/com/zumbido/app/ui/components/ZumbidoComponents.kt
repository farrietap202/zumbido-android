package com.zumbido.app.ui.components

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ChatBubbleOutline
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.PhotoCamera
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.Tag
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.zumbido.app.R
import com.zumbido.app.model.BadgeStyle
import com.zumbido.app.model.Platform
import com.zumbido.app.model.ViralVideo
import com.zumbido.app.ui.theme.LocalZumbidoColors
import com.zumbido.app.ui.theme.tvFocusRing
import com.zumbido.app.util.Formatters

fun platformIcon(platform: Platform): ImageVector = when (platform) {
    Platform.TIKTOK -> Icons.Rounded.MusicNote
    Platform.INSTAGRAM -> Icons.Rounded.PhotoCamera
    Platform.YOUTUBE -> Icons.Rounded.PlayArrow
    Platform.FACEBOOK -> Icons.Rounded.Public
}

@Composable
fun cardSheenBorderBrush(): Brush {
    val ext = LocalZumbidoColors.current
    return Brush.linearGradient(
        colors = listOf(
            ext.cardSheenTop,
            ext.cardBorder,
            ext.cardBorder.copy(alpha = 0.7f)
        )
    )
}

@Composable
fun ZumbidoLogoBadge(
    size: Dp = 36.dp,
    showWordmark: Boolean = true,
    showTagline: Boolean = false
) {
    val ext = LocalZumbidoColors.current
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(
            modifier = Modifier
                .size(size)
                .clip(RoundedCornerShape(size * 0.28f))
                .border(
                    width = 1.2.dp,
                    brush = Brush.linearGradient(
                        listOf(
                            ext.accentPrimary.copy(alpha = 0.85f),
                            ext.accentTertiary.copy(alpha = 0.6f),
                            ext.accentSecondary.copy(alpha = 0.7f)
                        )
                    ),
                    shape = RoundedCornerShape(size * 0.28f)
                )
        ) {
            Image(
                painter = painterResource(id = R.drawable.zumbido_logo),
                contentDescription = "Zumbido",
                contentScale = ContentScale.Crop,
                modifier = Modifier.size(size)
            )
        }
        if (showWordmark) {
            Spacer(Modifier.width(10.dp))
            Column {
                Text(
                    text = "ZUMBIDO",
                    style = MaterialTheme.typography.titleLarge.copy(
                        fontWeight = FontWeight.Black,
                        letterSpacing = 1.5.sp,
                        brush = Brush.horizontalGradient(
                            listOf(ext.accentPrimary, ext.accentTertiary, ext.accentSecondary)
                        )
                    ),
                    maxLines = 1
                )
                if (showTagline) {
                    Text(
                        text = "Humor · Comedia · Trends",
                        style = MaterialTheme.typography.labelSmall.copy(
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            fontSize = 9.5.sp,
                            letterSpacing = 0.5.sp
                        ),
                        maxLines = 1
                    )
                }
            }
        }
    }
}

@Composable
fun SectionHeader(
    title: String,
    icon: ImageVector,
    tint: Color = LocalZumbidoColors.current.accentPrimary,
    trailingText: String? = null,
    modifier: Modifier = Modifier
) {
    val ext = LocalZumbidoColors.current
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = modifier.fillMaxWidth()
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .size(30.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(
                    Brush.linearGradient(
                        listOf(tint.copy(alpha = 0.24f), tint.copy(alpha = 0.08f))
                    )
                )
                .border(0.8.dp, tint.copy(alpha = 0.28f), RoundedCornerShape(10.dp))
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = tint,
                modifier = Modifier.size(16.dp)
            )
        }
        Spacer(Modifier.width(9.dp))
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium.copy(
                fontWeight = FontWeight.ExtraBold,
                letterSpacing = (-0.2).sp
            ),
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f)
        )
        if (!trailingText.isNullOrBlank()) {
            Surface(
                shape = RoundedCornerShape(99.dp),
                color = tint.copy(alpha = 0.12f),
                border = BorderStroke(0.8.dp, tint.copy(alpha = 0.30f))
            ) {
                Text(
                    text = trailingText,
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                    color = tint,
                    modifier = Modifier.padding(horizontal = 9.dp, vertical = 3.dp)
                )
            }
        }
    }
}

@Composable
fun PlatformAvatar(
    creatorName: String,
    platform: Platform,
    size: Dp = 26.dp,
    modifier: Modifier = Modifier
) {
    val initial = creatorName.trim().firstOrNull { it.isLetterOrDigit() }?.uppercaseChar()?.toString() ?: "Z"
    val p1 = Color(platform.brandColorHex)
    val p2 = Color(platform.secondaryColorHex)
    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .size(size)
            .clip(CircleShape)
            .background(Brush.linearGradient(listOf(p1, p2.copy(alpha = 0.88f))))
            .border(0.8.dp, Color.White.copy(alpha = 0.28f), CircleShape)
    ) {
        Text(
            text = initial,
            color = Color.White,
            style = MaterialTheme.typography.labelSmall.copy(
                fontWeight = FontWeight.Black,
                fontSize = (size.value * 0.44f).sp
            ),
            maxLines = 1
        )
    }
}

@Composable
fun PlatformBadge(
    platform: Platform,
    badgeStyle: BadgeStyle = BadgeStyle.SOLID,
    compact: Boolean = false,
    modifier: Modifier = Modifier
) {
    val primary = Color(platform.brandColorHex)
    val secondary = Color(platform.secondaryColorHex)
    val shape = RoundedCornerShape(99.dp)

    val bgModifier = if (badgeStyle == BadgeStyle.SOLID) {
        Modifier
            .background(
                brush = Brush.horizontalGradient(listOf(primary, secondary.copy(alpha = 0.9f))),
                shape = shape
            )
            .border(0.7.dp, Color.White.copy(alpha = 0.28f), shape)
    } else {
        Modifier
            .background(
                color = primary.copy(alpha = 0.24f),
                shape = shape
            )
            .border(0.9.dp, primary.copy(alpha = 0.58f), shape)
    }
    val contentColor = if (badgeStyle == BadgeStyle.SOLID) Color.White else primary

    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = modifier
            .clip(shape)
            .then(bgModifier)
            .padding(
                horizontal = if (compact) 7.dp else 10.dp,
                vertical = if (compact) 3.dp else 4.dp
            )
    ) {
        Icon(
            imageVector = platformIcon(platform),
            contentDescription = platform.displayName,
            tint = contentColor,
            modifier = Modifier.size(if (compact) 11.dp else 13.dp)
        )
        Spacer(Modifier.width(4.dp))
        Text(
            text = platform.shortName,
            color = contentColor,
            style = MaterialTheme.typography.labelSmall.copy(
                fontWeight = FontWeight.Bold,
                fontSize = if (compact) 9.8.sp else 11.sp
            ),
            maxLines = 1
        )
    }
}

@Composable
fun ViralScorePill(score: Int, modifier: Modifier = Modifier) {
    val heatColor = when {
        score >= 93 -> Color(0xFFFF2E63)
        score >= 85 -> Color(0xFFFF9F1C)
        else -> Color(0xFF00D68F)
    }
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = modifier
            .clip(RoundedCornerShape(99.dp))
            .background(Color.Black.copy(alpha = 0.74f))
            .border(0.9.dp, heatColor.copy(alpha = 0.62f), RoundedCornerShape(99.dp))
            .padding(horizontal = 7.dp, vertical = 3.dp)
    ) {
        Icon(
            imageVector = Icons.Rounded.LocalFireDepartment,
            contentDescription = "Viralómetro",
            tint = heatColor,
            modifier = Modifier.size(13.dp)
        )
        Spacer(Modifier.width(2.dp))
        Text(
            text = "$score",
            color = Color.White,
            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.ExtraBold)
        )
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun HashtagChip(
    tag: String,
    count: Int = 0,
    platforms: Set<Platform> = emptySet(),
    compact: Boolean = false,
    highlighted: Boolean = false,
    onDarkOverlay: Boolean = false,
    showRemoveIcon: Boolean = false,
    animationsEnabled: Boolean = true,
    onClick: () -> Unit,
    onLongClick: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val ext = LocalZumbidoColors.current
    val cleanTag = tag.trim().removePrefix("#")
    val shape = RoundedCornerShape(99.dp)
    val bgColor = when {
        highlighted -> ext.accentSecondary.copy(alpha = 0.24f)
        onDarkOverlay -> Color.Black.copy(alpha = 0.56f)
        compact -> ext.accentSecondary.copy(alpha = 0.11f)
        else -> ext.cardElevated
    }
    val borderColor = when {
        highlighted -> ext.accentSecondary.copy(alpha = 0.85f)
        onDarkOverlay -> Color.White.copy(alpha = 0.28f)
        compact -> ext.accentSecondary.copy(alpha = 0.30f)
        else -> ext.cardBorder
    }
    val textColor = when {
        highlighted -> ext.accentSecondary
        onDarkOverlay -> Color.White
        compact -> ext.accentSecondary
        else -> MaterialTheme.colorScheme.onSurface
    }
    val iconTint = when {
        highlighted -> ext.accentSecondary
        onDarkOverlay -> ext.accentSecondary
        else -> ext.accentSecondary
    }

    Surface(
        shape = shape,
        color = bgColor,
        border = BorderStroke(1.dp, borderColor),
        modifier = modifier
            .clip(shape)
            .tvFocusRing(shape = shape, scaleOnFocus = 1.05f, focusColor = ext.accentSecondary, animationsEnabled = animationsEnabled)
            .combinedClickable(
                onClick = onClick,
                onLongClick = onLongClick
            )
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(
                horizontal = if (compact) 7.dp else 10.dp,
                vertical = if (compact) 3.5.dp else 6.dp
            )
        ) {
            Icon(
                imageVector = Icons.Rounded.Tag,
                contentDescription = null,
                tint = iconTint,
                modifier = Modifier.size(if (compact) 11.dp else 13.dp)
            )
            Spacer(Modifier.width(if (compact) 1.dp else 2.dp))
            Text(
                text = cleanTag,
                color = textColor,
                style = (if (compact) MaterialTheme.typography.labelSmall else MaterialTheme.typography.labelMedium).copy(
                    fontWeight = if (highlighted) FontWeight.ExtraBold else FontWeight.SemiBold,
                    fontSize = if (compact) 10.sp else 12.sp
                ),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            if (count > 0 && !compact) {
                Spacer(Modifier.width(5.dp))
                Text(
                    text = "$count",
                    color = if (onDarkOverlay) Color.White.copy(alpha = 0.72f) else MaterialTheme.colorScheme.onSurfaceVariant,
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp)
                )
            }
            if (platforms.size > 1 && !compact) {
                Spacer(Modifier.width(5.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                    platforms.take(4).forEach { p ->
                        Box(
                            modifier = Modifier
                                .size(5.dp)
                                .clip(CircleShape)
                                .background(Color(p.brandColorHex))
                        )
                    }
                }
            }
            if (showRemoveIcon) {
                Spacer(Modifier.width(4.dp))
                Icon(
                    imageVector = Icons.Rounded.Close,
                    contentDescription = "Quitar",
                    tint = textColor.copy(alpha = 0.85f),
                    modifier = Modifier.size(13.dp)
                )
            }
        }
    }
}

@Composable
fun MetricsRow(
    video: ViralVideo,
    compact: Boolean = false,
    tint: Color = MaterialTheme.colorScheme.onSurfaceVariant,
    useColorIcons: Boolean = true,
    modifier: Modifier = Modifier
) {
    val ext = LocalZumbidoColors.current
    val onDark = tint == Color.White.copy(alpha = 0.85f) || tint == Color.White
    Row(
        modifier = modifier,
        horizontalArrangement = Arrangement.spacedBy(if (compact) 9.dp else 13.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        MetricItem(
            icon = Icons.Rounded.Visibility,
            value = Formatters.metricLabel(video.views, video.viewsEstimated),
            iconTint = if (useColorIcons) ext.accentSecondary else tint,
            textTint = tint,
            compact = compact
        )
        MetricItem(
            icon = Icons.Rounded.FavoriteBorder,
            value = Formatters.metricLabel(video.likes, video.engagementEstimated),
            iconTint = if (useColorIcons) ext.accentPrimary else tint,
            textTint = tint,
            compact = compact
        )
        MetricItem(
            icon = Icons.Rounded.ChatBubbleOutline,
            value = Formatters.metricLabel(video.comments, video.engagementEstimated),
            iconTint = if (useColorIcons && !onDark) ext.accentTertiary else tint,
            textTint = tint,
            compact = compact
        )
    }
}

@Composable
private fun MetricItem(
    icon: ImageVector,
    value: String,
    iconTint: Color,
    textTint: Color,
    compact: Boolean
) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = iconTint,
            modifier = Modifier.size(if (compact) 12.5.dp else 14.5.dp)
        )
        Spacer(Modifier.width(3.5.dp))
        Text(
            text = value,
            color = textTint,
            style = (if (compact) MaterialTheme.typography.labelSmall else MaterialTheme.typography.labelMedium).copy(
                fontWeight = FontWeight.Bold
            ),
            maxLines = 1,
            overflow = TextOverflow.Clip
        )
    }
}

@Composable
fun ZumbidoFilterChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    leadingIcon: ImageVector? = null,
    accentOverride: Color? = null,
    onDarkOverlay: Boolean = false,
    animationsEnabled: Boolean = true,
    modifier: Modifier = Modifier
) {
    val ext = LocalZumbidoColors.current
    val activeColor = accentOverride ?: ext.accentPrimary
    val isLightAccent = activeColor == ext.accentSecondary && ext.isDark
    val activeContentColor = if (isLightAccent) Color(0xFF042227) else Color.White
    val shape = RoundedCornerShape(99.dp)
    Surface(
        shape = shape,
        color = when {
            selected -> activeColor
            onDarkOverlay -> Color.Black.copy(alpha = 0.56f)
            else -> ext.cardElevated
        },
        border = BorderStroke(
            width = 1.dp,
            color = when {
                selected -> activeColor.copy(alpha = 0.95f)
                onDarkOverlay -> Color.White.copy(alpha = 0.24f)
                else -> ext.cardBorder
            }
        ),
        modifier = modifier
            .clip(shape)
            .tvFocusRing(shape = shape, scaleOnFocus = 1.05f, focusColor = activeColor, animationsEnabled = animationsEnabled)
            .clickable(onClick = onClick)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(horizontal = 13.dp, vertical = 7.dp)
        ) {
            if (leadingIcon != null) {
                Icon(
                    imageVector = leadingIcon,
                    contentDescription = null,
                    tint = if (selected) activeContentColor else if (onDarkOverlay) Color.White.copy(alpha = 0.85f) else MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(15.dp)
                )
                Spacer(Modifier.width(5.dp))
            }
            Text(
                text = label,
                color = if (selected) activeContentColor else if (onDarkOverlay) Color.White else MaterialTheme.colorScheme.onSurface,
                style = MaterialTheme.typography.labelLarge.copy(
                    fontWeight = if (selected) FontWeight.ExtraBold else FontWeight.Medium
                ),
                maxLines = 1
            )
        }
    }
}

@Composable
fun ActionCircleButton(
    icon: ImageVector,
    contentDescription: String,
    onClick: () -> Unit,
    tint: Color = MaterialTheme.colorScheme.onSurface,
    containerColor: Color = LocalZumbidoColors.current.subtleSurface,
    size: Dp = 40.dp,
    borderColor: Color? = null,
    showBadgeDot: Boolean = false,
    badgeDotColor: Color = LocalZumbidoColors.current.accentSecondary,
    animationsEnabled: Boolean = true,
    modifier: Modifier = Modifier
) {
    val ext = LocalZumbidoColors.current
    val effectiveBorder = borderColor ?: if (containerColor == ext.subtleSurface) ext.cardBorder else Color.White.copy(alpha = 0.18f)
    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .size(size)
            .clip(CircleShape)
            .background(containerColor)
            .border(0.9.dp, effectiveBorder, CircleShape)
            .tvFocusRing(shape = CircleShape, scaleOnFocus = 1.08f, animationsEnabled = animationsEnabled)
            .clickable(onClick = onClick)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = tint,
            modifier = Modifier.size(size * 0.50f)
        )
        if (showBadgeDot) {
            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(top = 6.dp, end = 6.dp)
                    .size(8.dp)
                    .clip(CircleShape)
                    .background(badgeDotColor)
                    .border(1.dp, Color.Black.copy(alpha = 0.6f), CircleShape)
            )
        }
    }
}

@Composable
fun rememberShimmerBrush(): Brush {
    val ext = LocalZumbidoColors.current
    val base = if (ext.isDark) Color(0xFF13182B) else Color(0xFFE3E8F3)
    val highlight = if (ext.isDark) Color(0xFF263050) else Color(0xFFF3F6FC)
    val transition = rememberInfiniteTransition(label = "zumbidoShimmer")
    val translate by transition.animateFloat(
        initialValue = 0f,
        targetValue = 900f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1_150, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "shimmerOffset"
    )
    return Brush.linearGradient(
        colors = listOf(base, highlight, base),
        start = Offset(translate - 320f, 0f),
        end = Offset(translate, 220f)
    )
}

@Composable
fun ShimmerVideoCardPlaceholder(modifier: Modifier = Modifier) {
    val ext = LocalZumbidoColors.current
    val brush = rememberShimmerBrush()
    val shape = RoundedCornerShape(ext.cardCornerDp)
    Surface(
        shape = shape,
        color = ext.cardElevated,
        border = BorderStroke(1.dp, ext.cardBorder),
        modifier = modifier.fillMaxWidth()
    ) {
        Column {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(16f / 9.5f)
                    .background(brush)
            )
            Column(modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp)) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth(0.9f)
                        .height(14.dp)
                        .clip(RoundedCornerShape(6.dp))
                        .background(brush)
                )
                Spacer(Modifier.height(7.dp))
                Box(
                    modifier = Modifier
                        .fillMaxWidth(0.6f)
                        .height(12.dp)
                        .clip(RoundedCornerShape(6.dp))
                        .background(brush)
                )
                Spacer(Modifier.height(12.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    repeat(3) {
                        Box(
                            modifier = Modifier
                                .width(58.dp)
                                .height(16.dp)
                                .clip(RoundedCornerShape(99.dp))
                                .background(brush)
                        )
                    }
                }
            }
        }
    }
}
