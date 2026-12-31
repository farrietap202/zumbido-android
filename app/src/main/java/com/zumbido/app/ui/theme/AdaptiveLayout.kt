package com.zumbido.app.ui.theme

import android.app.UiModeManager
import android.content.Context
import android.content.pm.PackageManager
import android.content.res.Configuration
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.border
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.scale
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.zumbido.app.model.LayoutStyle

enum class DeviceFormFactor(val labelEs: String) {
    PHONE_PORTRAIT("Teléfono (Vertical)"),
    PHONE_LANDSCAPE("Teléfono (Horizontal)"),
    TABLET("Tablet / Plegable"),
    ANDROID_TV("Android TV / Google TV")
}

@Immutable
data class AdaptiveUiInfo(
    val formFactor: DeviceFormFactor,
    val isTv: Boolean,
    val useNavigationRail: Boolean,
    val screenWidthDp: Int,
    val screenHeightDp: Int,
    val horizontalPadding: Dp,
    val verticalSafePadding: Dp
) {
    fun gridColumns(layoutStyle: LayoutStyle): Int {
        return when (layoutStyle) {
            LayoutStyle.IMMERSIVE_FEED -> if (screenWidthDp >= 960) 2 else 1
            LayoutStyle.COMFORTABLE_CARDS -> when {
                screenWidthDp >= 1200 -> 4
                screenWidthDp >= 840 -> 3
                screenWidthDp >= 580 -> 2
                else -> 1
            }
            LayoutStyle.COMPACT_GRID -> when {
                screenWidthDp >= 1100 -> 5
                screenWidthDp >= 820 -> 4
                screenWidthDp >= 560 -> 3
                else -> 2
            }
        }
    }
}

@Suppress("DEPRECATION")
fun isAndroidTvDevice(context: Context): Boolean {
    val uiModeManager = context.getSystemService(Context.UI_MODE_SERVICE) as? UiModeManager
    if (uiModeManager?.currentModeType == Configuration.UI_MODE_TYPE_TELEVISION) return true
    val pm = context.packageManager
    return pm.hasSystemFeature(PackageManager.FEATURE_LEANBACK) ||
        pm.hasSystemFeature(PackageManager.FEATURE_TELEVISION)
}

@Composable
fun rememberAdaptiveUiInfo(tvOverscanSafe: Boolean): AdaptiveUiInfo {
    val context = LocalContext.current
    val config = LocalConfiguration.current
    val widthDp = config.screenWidthDp
    val heightDp = config.screenHeightDp
    val isTv = remember(context) { isAndroidTvDevice(context) }

    val formFactor = when {
        isTv -> DeviceFormFactor.ANDROID_TV
        widthDp >= 600 && heightDp >= 520 -> DeviceFormFactor.TABLET
        widthDp > heightDp -> DeviceFormFactor.PHONE_LANDSCAPE
        else -> DeviceFormFactor.PHONE_PORTRAIT
    }

    val useRail = isTv || widthDp >= 600
    val horizontalPadding = when {
        isTv && tvOverscanSafe -> 36.dp
        isTv -> 20.dp
        widthDp >= 840 -> 24.dp
        widthDp >= 600 -> 18.dp
        else -> 14.dp
    }
    val verticalSafe = if (isTv && tvOverscanSafe) 18.dp else 0.dp

    return AdaptiveUiInfo(
        formFactor = formFactor,
        isTv = isTv,
        useNavigationRail = useRail,
        screenWidthDp = widthDp,
        screenHeightDp = heightDp,
        horizontalPadding = horizontalPadding,
        verticalSafePadding = verticalSafe
    )
}

/**
 * Adds unmistakable D-Pad / Android TV remote focus styling (glowing accent border + smooth scale)
 * while remaining completely transparent to touch users.
 *
 * Put it right before the clickable: it draws the clickable's own focus. It must not be focusable
 * itself, or every element would take two presses on the remote (one to focus, one to enter).
 */
fun Modifier.tvFocusRing(
    shape: Shape = RoundedCornerShape(16.dp),
    scaleOnFocus: Float = 1.035f,
    focusColor: Color? = null,
    animationsEnabled: Boolean = true
): Modifier = composed {
    val ext = LocalZumbidoColors.current
    val ringColor = focusColor ?: ext.accentPrimary
    var focused by remember { mutableStateOf(false) }
    val scale by animateFloatAsState(
        targetValue = if (focused && animationsEnabled) scaleOnFocus else 1f,
        animationSpec = tween(durationMillis = 130),
        label = "tvFocusScale"
    )
    this
        .scale(scale)
        .onFocusChanged { focused = it.isFocused }
        .then(
            if (focused) {
                Modifier.border(width = 2.5.dp, color = ringColor, shape = shape)
            } else {
                Modifier
            }
        )
}
