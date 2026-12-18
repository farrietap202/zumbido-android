package com.zumbido.app.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.zumbido.app.model.AccentPalette
import com.zumbido.app.model.ThemeMode
import com.zumbido.app.model.UserPreferences

@Immutable
data class ZumbidoExtendedColors(
    val isDark: Boolean,
    val accentPrimary: Color,
    val accentSecondary: Color,
    val accentTertiary: Color,
    val cardElevated: Color,
    val cardBorder: Color,
    val cardBorderHighlight: Color,
    val cardSheenTop: Color,
    val subtleSurface: Color,
    val glassSurface: Color,
    val floatingDockSurface: Color,
    val ambientGlowStart: Color,
    val ambientGlowEnd: Color,
    val dangerRed: Color,
    val successGreen: Color,
    val cardCornerDp: Dp
)

val LocalZumbidoColors = staticCompositionLocalOf {
    ZumbidoExtendedColors(
        isDark = true,
        accentPrimary = Color(0xFFFF2E63),
        accentSecondary = Color(0xFF00F5D4),
        accentTertiary = Color(0xFFFF9F1C),
        cardElevated = Color(0xFF101423),
        cardBorder = Color(0xFF222B44),
        cardBorderHighlight = Color(0xFF3A486E),
        cardSheenTop = Color(0x22FFFFFF),
        subtleSurface = Color(0xFF171D31),
        glassSurface = Color(0xD90D111E),
        floatingDockSurface = Color(0xEB0E1220),
        ambientGlowStart = Color(0x30FF2E63),
        ambientGlowEnd = Color(0x1C00F5D4),
        dangerRed = Color(0xFFFF4757),
        successGreen = Color(0xFF00D68F),
        cardCornerDp = 18.dp
    )
}

@Composable
fun ZumbidoTheme(
    preferences: UserPreferences,
    content: @Composable () -> Unit
) {
    val systemDark = isSystemInDarkTheme()
    val useDark = when (preferences.themeMode) {
        ThemeMode.DARK, ThemeMode.AMOLED -> true
        ThemeMode.LIGHT -> false
        ThemeMode.SYSTEM -> systemDark
    }
    val isAmoled = preferences.themeMode == ThemeMode.AMOLED

    val palette: AccentPalette = preferences.accentPalette
    val primary = Color(palette.primaryHex)
    val secondary = Color(palette.secondaryHex)
    val tertiary = Color(palette.tertiaryHex)

    val colorScheme: ColorScheme = if (useDark) {
        darkColorScheme(
            primary = primary,
            onPrimary = Color.White,
            primaryContainer = primary.copy(alpha = 0.22f),
            onPrimaryContainer = Color.White,
            secondary = secondary,
            onSecondary = Color(0xFF081217),
            secondaryContainer = secondary.copy(alpha = 0.18f),
            onSecondaryContainer = secondary,
            tertiary = tertiary,
            onTertiary = Color(0xFF1B1000),
            background = if (isAmoled) Color(0xFF000000) else Color(0xFF070912),
            onBackground = Color(0xFFF5F7FC),
            surface = if (isAmoled) Color(0xFF05060A) else Color(0xFF0D101B),
            onSurface = Color(0xFFF5F7FC),
            surfaceVariant = if (isAmoled) Color(0xFF0E1018) else Color(0xFF161C2E),
            onSurfaceVariant = Color(0xFFA0AAC4),
            outline = if (isAmoled) Color(0xFF202533) else Color(0xFF28324D),
            error = Color(0xFFFF4D6D),
            onError = Color.White
        )
    } else {
        lightColorScheme(
            primary = primary,
            onPrimary = Color.White,
            primaryContainer = primary.copy(alpha = 0.14f),
            onPrimaryContainer = primary,
            secondary = secondary.copy(alpha = 0.9f),
            onSecondary = Color(0xFF062126),
            secondaryContainer = secondary.copy(alpha = 0.16f),
            onSecondaryContainer = Color(0xFF005C53),
            tertiary = tertiary,
            onTertiary = Color.White,
            background = Color(0xFFF5F7FB),
            onBackground = Color(0xFF10131F),
            surface = Color(0xFFFFFFFF),
            onSurface = Color(0xFF10131F),
            surfaceVariant = Color(0xFFE9EDF5),
            onSurfaceVariant = Color(0xFF535D75),
            outline = Color(0xFFD2D8E6),
            error = Color(0xFFD92D4B),
            onError = Color.White
        )
    }

    val extended = ZumbidoExtendedColors(
        isDark = useDark,
        accentPrimary = primary,
        accentSecondary = secondary,
        accentTertiary = tertiary,
        cardElevated = when {
            isAmoled -> Color(0xFF080A11)
            useDark -> Color(0xFF101423)
            else -> Color(0xFFFFFFFF)
        },
        cardBorder = when {
            isAmoled -> Color(0xFF1D2231)
            useDark -> Color(0xFF222B44)
            else -> Color(0xFFE0E6F2)
        },
        cardBorderHighlight = when {
            isAmoled -> Color(0xFF303850)
            useDark -> Color(0xFF39476D)
            else -> Color(0xFFC3CEE5)
        },
        cardSheenTop = when {
            useDark -> Color(0x24FFFFFF)
            else -> Color(0xFFFFFFFF)
        },
        subtleSurface = when {
            isAmoled -> Color(0xFF111420)
            useDark -> Color(0xFF171D31)
            else -> Color(0xFFEEF2F9)
        },
        glassSurface = when {
            isAmoled -> Color(0xE805060B)
            useDark -> Color(0xDF0D111E)
            else -> Color(0xF0FFFFFF)
        },
        floatingDockSurface = when {
            isAmoled -> Color(0xF2080A12)
            useDark -> Color(0xF00E1221)
            else -> Color(0xF5FFFFFF)
        },
        ambientGlowStart = primary.copy(alpha = if (useDark) 0.24f else 0.12f),
        ambientGlowEnd = secondary.copy(alpha = if (useDark) 0.15f else 0.09f),
        dangerRed = Color(0xFFFF3B5C),
        successGreen = Color(0xFF00D68F),
        cardCornerDp = preferences.cardCornerStyle.radiusDp.dp
    )

    val s = preferences.fontScale.scale
    val typography = Typography(
        headlineMedium = TextStyle(fontSize = (24 * s).sp, lineHeight = (30 * s).sp, fontWeight = FontWeight.Black, letterSpacing = (-0.4).sp),
        headlineSmall = TextStyle(fontSize = (20 * s).sp, lineHeight = (26 * s).sp, fontWeight = FontWeight.ExtraBold, letterSpacing = (-0.25).sp),
        titleLarge = TextStyle(fontSize = (18 * s).sp, lineHeight = (24 * s).sp, fontWeight = FontWeight.Bold, letterSpacing = (-0.15).sp),
        titleMedium = TextStyle(fontSize = (15 * s).sp, lineHeight = (20.5f * s).sp, fontWeight = FontWeight.Bold),
        titleSmall = TextStyle(fontSize = (13.5f * s).sp, lineHeight = (18 * s).sp, fontWeight = FontWeight.SemiBold),
        bodyLarge = TextStyle(fontSize = (15 * s).sp, lineHeight = (21 * s).sp, fontWeight = FontWeight.Normal),
        bodyMedium = TextStyle(fontSize = (13.5f * s).sp, lineHeight = (19 * s).sp, fontWeight = FontWeight.Normal),
        bodySmall = TextStyle(fontSize = (12 * s).sp, lineHeight = (16 * s).sp, fontWeight = FontWeight.Normal),
        labelLarge = TextStyle(fontSize = (13 * s).sp, lineHeight = (17 * s).sp, fontWeight = FontWeight.SemiBold, letterSpacing = 0.1.sp),
        labelMedium = TextStyle(fontSize = (11.5f * s).sp, lineHeight = (15 * s).sp, fontWeight = FontWeight.Medium, letterSpacing = 0.15.sp),
        labelSmall = TextStyle(fontSize = (10.5f * s).sp, lineHeight = (14 * s).sp, fontWeight = FontWeight.SemiBold, letterSpacing = 0.2.sp)
    )

    val corner = preferences.cardCornerStyle.radiusDp.dp
    val shapes = Shapes(
        small = RoundedCornerShape((corner.value * 0.6f).dp),
        medium = RoundedCornerShape(corner),
        large = RoundedCornerShape((corner.value * 1.2f).dp)
    )

    CompositionLocalProvider(LocalZumbidoColors provides extended) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = typography,
            shapes = shapes,
            content = content
        )
    }
}
