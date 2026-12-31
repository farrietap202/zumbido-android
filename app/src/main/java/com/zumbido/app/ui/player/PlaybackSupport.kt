package com.zumbido.app.ui.player

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Bitmap
import android.webkit.CookieManager
import android.webkit.WebChromeClient
import android.webkit.WebSettings
import android.webkit.WebView
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer

/** Looping player that behaves with the rest of the phone: calls, other music apps, unplugged headphones. */
internal fun createLoopingPlayer(context: Context, streamUrl: String, autoplay: Boolean): ExoPlayer =
    ExoPlayer.Builder(context)
        .setAudioAttributes(
            AudioAttributes.Builder()
                .setUsage(C.USAGE_MEDIA)
                .setContentType(C.AUDIO_CONTENT_TYPE_MOVIE)
                .build(),
            /* handleAudioFocus = */ true
        )
        .setHandleAudioBecomingNoisy(true)
        .build()
        .apply {
            setMediaItem(MediaItem.fromUri(streamUrl))
            repeatMode = Player.REPEAT_MODE_ONE
            playWhenReady = autoplay
            prepare()
        }

/** Stops the sound when the app leaves the screen and picks up where it was on return. */
@Composable
internal fun PauseInBackground(player: Player) {
    var wasPlaying = false
    OnAppVisibility(
        key = player,
        onHidden = {
            wasPlaying = player.playWhenReady
            player.pause()
        },
        onVisible = {
            if (wasPlaying) player.play()
            wasPlaying = false
        }
    )
}

@Composable
internal fun PauseInBackground(webView: WebView?) {
    OnAppVisibility(key = webView, onHidden = { webView?.onPause() }, onVisible = { webView?.onResume() })
}

@Composable
private fun OnAppVisibility(key: Any?, onHidden: () -> Unit, onVisible: () -> Unit) {
    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(key, lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_STOP -> onHidden()
                Lifecycle.Event.ON_START -> onVisible()
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }
}

/** Hides the giant grey "play" icon that WebView draws while a video has no frame yet. */
internal open class EmbedChromeClient : WebChromeClient() {
    override fun getDefaultVideoPoster(): Bitmap = Bitmap.createBitmap(1, 1, Bitmap.Config.ARGB_8888)
}

private const val EMBED_USER_AGENT =
    "Mozilla/5.0 (Linux; Android 14; Pixel 8) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0 Mobile Safari/537.36"

/** Shared setup for the official TikTok, Instagram, YouTube and Facebook embeds. */
@SuppressLint("SetJavaScriptEnabled")
internal fun WebView.applyEmbedSettings() {
    CookieManager.getInstance().setAcceptCookie(true)
    CookieManager.getInstance().setAcceptThirdPartyCookies(this, true)
    settings.apply {
        javaScriptEnabled = true
        domStorageEnabled = true
        mediaPlaybackRequiresUserGesture = false
        loadWithOverviewMode = true
        useWideViewPort = true
        mixedContentMode = WebSettings.MIXED_CONTENT_NEVER_ALLOW
        allowFileAccess = false
        allowContentAccess = false
        builtInZoomControls = false
        displayZoomControls = false
        setSupportMultipleWindows(false)
        userAgentString = EMBED_USER_AGENT
    }
}
