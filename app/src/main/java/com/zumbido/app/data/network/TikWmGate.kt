package com.zumbido.app.data.network

import kotlinx.coroutines.delay
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/**
 * TikWM rejects more than one request per second per device. Every caller (feed, search,
 * playback) shares this gate, so opening a video while the feed refreshes no longer fails.
 */
internal object TikWmGate {
    private const val MIN_SPACING_MS = 1_150L
    private val mutex = Mutex()
    private var lastStartNs = System.nanoTime() - MIN_SPACING_MS * 1_000_000L

    suspend fun awaitTurn() = mutex.withLock {
        val elapsedMs = (System.nanoTime() - lastStartNs) / 1_000_000L
        if (elapsedMs < MIN_SPACING_MS) delay(MIN_SPACING_MS - elapsedMs)
        lastStartNs = System.nanoTime()
    }
}
