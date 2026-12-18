package com.zumbido.app.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ChatBubbleOutline
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.PhotoCamera
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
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
fun ZumbidoLogoBadge(
    size: Dp = 36.dp,
    showWordmark: Boolean = true
) {
    val ext = LocalZumbidoColors.current
    Row(verticalAlignment = Alignment.CenterVertically) {
        Image(
            painter = painterResource(id = R.drawable.zumbido_logo),
            contentDescription = "Zumbido",
            contentScale = ContentScale.Crop,
            modifier = Modifier
                .size(size)
                .clip(RoundedCornerShape(size * 0.28f))
        )
        if (showWordmark) {
            Spacer(Modifier.width(10.dp))
            Text(
                text = "ZUMBIDO",
                style = MaterialTheme.typography.titleLarge.copy(
                    fontWeight = FontWeight.Black,
                    letterSpacing = 1.2.sp,
                    brush = Brush.horizontalGradient(
                        listOf(ext.accentPrimary, ext.accentTertiary, ext.accentSecondary)
                    )
                ),
                maxLines = 1
            )
        }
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
        Modifier.background(
            brush = Brush.horizontalGradient(listOf(primary, secondary.copy(alpha = 0.88f))),
            shape = shape
        )
    } else {
        Modifier.background(
            color = primary.copy(alpha = 0.22f),
            shape = shape
        )
    }
    val contentColor = if (badgeStyle == BadgeStyle.SOLID) Color.White else primary

    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = modifier
            .clip(shape)
            .then(bgModifier)
            .padding(
                horizontal = if (compact) 7.dp else 9.dp,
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
                fontSize = if (compact) 10.sp else 11.sp
            ),
            maxLines = 1
        )
    }
}

@Composable
fun ViralScorePill(score: Int, modifier: Modifier = Modifier) {
    val heatColor = when {
        score >= 93 -> Color(0xFFFF2E63)
        score >= 85 -> Color(0xFFFF8C00)
        else -> Color(0xFF00C9A7)
    }
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = modifier
            .clip(RoundedCornerShape(99.dp))
            .background(Color.Black.copy(alpha = 0.72f))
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

@Composable
fun MetricsRow(
    views: Long,
    likes: Long,
    comments: Long,
    compact: Boolean = false,
    tint: Color = MaterialTheme.colorScheme.onSurfaceVariant,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier,
        horizontalArrangement = Arrangement.spacedBy(if (compact) 8.dp else 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        MetricItem(
            icon = Icons.Rounded.Visibility,
            value = Formatters.formatCompactCount(views),
            tint = tint,
            compact = compact
        )
        MetricItem(
            icon = Icons.Rounded.FavoriteBorder,
            value = Formatters.formatCompactCount(likes),
            tint = tint,
            compact = compact
        )
        MetricItem(
            icon = Icons.Rounded.ChatBubbleOutline,
            value = Formatters.formatCompactCount(comments),
            tint = tint,
            compact = compact
        )
    }
}

@Composable
private fun MetricItem(
    icon: ImageVector,
    value: String,
    tint: Color,
    compact: Boolean
) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = tint,
            modifier = Modifier.size(if (compact) 12.dp else 14.dp)
        )
        Spacer(Modifier.width(3.dp))
        Text(
            text = value,
            color = tint,
            style = if (compact) MaterialTheme.typography.labelSmall else MaterialTheme.typography.labelMedium,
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
    animationsEnabled: Boolean = true,
    modifier: Modifier = Modifier
) {
    val ext = LocalZumbidoColors.current
    val activeColor = accentOverride ?: ext.accentPrimary
    val shape = RoundedCornerShape(99.dp)
    Surface(
        shape = shape,
        color = if (selected) activeColor else ext.subtleSurface,
        border = if (selected) null else BorderStroke(1.dp, ext.cardBorder),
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
                    tint = if (selected) Color.White else MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(15.dp)
                )
                Spacer(Modifier.width(5.dp))
            }
            Text(
                text = label,
                color = if (selected) Color.White else MaterialTheme.colorScheme.onSurface,
                style = MaterialTheme.typography.labelLarge.copy(
                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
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
    animationsEnabled: Boolean = true
) {
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .size(size)
            .clip(CircleShape)
            .background(containerColor)
            .tvFocusRing(shape = CircleShape, scaleOnFocus = 1.08f, animationsEnabled = animationsEnabled)
            .clickable(onClick = onClick)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = tint,
            modifier = Modifier.size(size * 0.52f)
        )
    }
}
