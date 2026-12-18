package com.zumbido.app.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.zumbido.app.model.DownloadedVideo
import com.zumbido.app.model.UserPreferences
import com.zumbido.app.model.ViralVideo
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.io.File

private val Context.zumbidoDataStore: DataStore<Preferences> by preferencesDataStore(name = "zumbido_prefs")

class SettingsRepository(private val context: Context) {

    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
        coerceInputValues = true
    }

    private object Keys {
        val USER_PREFS = stringPreferencesKey("user_prefs_json")
        val FAVORITES = stringPreferencesKey("favorites_json")
        val HISTORY = stringPreferencesKey("history_json")
        val SEARCH_HISTORY = stringPreferencesKey("search_history_json")
        val FEED_CACHE = stringPreferencesKey("feed_cache_json")
        val DOWNLOADS = stringPreferencesKey("downloads_json")
        val LAST_PROMPTED_UPDATE = stringPreferencesKey("last_prompted_update_version")
    }

    val preferencesFlow: Flow<UserPreferences> = context.zumbidoDataStore.data.map { prefs ->
        prefs[Keys.USER_PREFS]?.let {
            runCatching { json.decodeFromString<UserPreferences>(it) }.getOrNull()
        } ?: UserPreferences()
    }

    val favoritesFlow: Flow<List<ViralVideo>> = context.zumbidoDataStore.data.map { prefs ->
        prefs[Keys.FAVORITES]?.let {
            runCatching { json.decodeFromString<List<ViralVideo>>(it) }.getOrNull()
        } ?: emptyList()
    }

    val historyFlow: Flow<List<ViralVideo>> = context.zumbidoDataStore.data.map { prefs ->
        prefs[Keys.HISTORY]?.let {
            runCatching { json.decodeFromString<List<ViralVideo>>(it) }.getOrNull()
        } ?: emptyList()
    }

    val searchHistoryFlow: Flow<List<String>> = context.zumbidoDataStore.data.map { prefs ->
        prefs[Keys.SEARCH_HISTORY]?.let {
            runCatching { json.decodeFromString<List<String>>(it) }.getOrNull()
        } ?: emptyList()
    }

    val downloadsFlow: Flow<List<DownloadedVideo>> = context.zumbidoDataStore.data.map { prefs ->
        prefs[Keys.DOWNLOADS]?.let {
            runCatching { json.decodeFromString<List<DownloadedVideo>>(it) }.getOrNull()
        } ?: emptyList()
    }

    suspend fun addDownloadedVideo(item: DownloadedVideo) {
        context.zumbidoDataStore.edit { prefs ->
            val current = prefs[Keys.DOWNLOADS]?.let {
                runCatching { json.decodeFromString<List<DownloadedVideo>>(it) }.getOrNull()
            } ?: emptyList()
            val updated = listOf(item) + current.filterNot { it.video.id == item.video.id }
            prefs[Keys.DOWNLOADS] = json.encodeToString(updated)
        }
    }

    suspend fun removeDownloadedVideo(videoId: String) {
        context.zumbidoDataStore.edit { prefs ->
            val current = prefs[Keys.DOWNLOADS]?.let {
                runCatching { json.decodeFromString<List<DownloadedVideo>>(it) }.getOrNull()
            } ?: emptyList()
            prefs[Keys.DOWNLOADS] = json.encodeToString(current.filterNot { it.video.id == videoId })
        }
    }

    suspend fun deleteDownloadedVideo(item: DownloadedVideo, deleteMediaFile: Boolean): Boolean {
        var fileDeleted = false
        if (deleteMediaFile) {
            withContext(Dispatchers.IO) {
                runCatching {
                    val uri = android.net.Uri.parse(item.localUri)
                    fileDeleted = when (uri.scheme) {
                        "content" -> context.contentResolver.delete(uri, null, null) > 0
                        "file" -> uri.path?.let { File(it).delete() } == true
                        else -> false
                    }
                }
            }
        }
        removeDownloadedVideo(item.video.id)
        return fileDeleted
    }

    suspend fun updatePreferences(transform: (UserPreferences) -> UserPreferences) {
        context.zumbidoDataStore.edit { prefs ->
            val current = prefs[Keys.USER_PREFS]?.let {
                runCatching { json.decodeFromString<UserPreferences>(it) }.getOrNull()
            } ?: UserPreferences()
            prefs[Keys.USER_PREFS] = json.encodeToString(transform(current))
        }
    }

    suspend fun toggleFavorite(video: ViralVideo): Boolean {
        var added = false
        context.zumbidoDataStore.edit { prefs ->
            val current = prefs[Keys.FAVORITES]?.let {
                runCatching { json.decodeFromString<List<ViralVideo>>(it) }.getOrNull()
            } ?: emptyList()
            val exists = current.any { it.id == video.id }
            val updated = if (exists) {
                added = false
                current.filterNot { it.id == video.id }
            } else {
                added = true
                (listOf(video) + current).take(200)
            }
            prefs[Keys.FAVORITES] = json.encodeToString(updated)
        }
        return added
    }

    suspend fun recordWatchHistory(video: ViralVideo) {
        context.zumbidoDataStore.edit { prefs ->
            val current = prefs[Keys.HISTORY]?.let {
                runCatching { json.decodeFromString<List<ViralVideo>>(it) }.getOrNull()
            } ?: emptyList()
            val updated = (listOf(video) + current.filterNot { it.id == video.id }).take(80)
            prefs[Keys.HISTORY] = json.encodeToString(updated)
        }
    }

    suspend fun clearWatchHistory() {
        context.zumbidoDataStore.edit { prefs ->
            prefs.remove(Keys.HISTORY)
        }
    }

    suspend fun addSearchQuery(query: String) {
        val trimmed = query.trim()
        if (trimmed.length < 2) return
        context.zumbidoDataStore.edit { prefs ->
            val current = prefs[Keys.SEARCH_HISTORY]?.let {
                runCatching { json.decodeFromString<List<String>>(it) }.getOrNull()
            } ?: emptyList()
            val updated = (listOf(trimmed) + current.filterNot { it.equals(trimmed, ignoreCase = true) }).take(15)
            prefs[Keys.SEARCH_HISTORY] = json.encodeToString(updated)
        }
    }

    suspend fun removeSearchQuery(query: String) {
        context.zumbidoDataStore.edit { prefs ->
            val current = prefs[Keys.SEARCH_HISTORY]?.let {
                runCatching { json.decodeFromString<List<String>>(it) }.getOrNull()
            } ?: emptyList()
            prefs[Keys.SEARCH_HISTORY] = json.encodeToString(current.filterNot { it.equals(query, ignoreCase = true) })
        }
    }

    suspend fun clearSearchHistory() {
        context.zumbidoDataStore.edit { prefs ->
            prefs.remove(Keys.SEARCH_HISTORY)
        }
    }

    suspend fun saveFeedCache(videos: List<ViralVideo>) {
        if (videos.isEmpty()) return
        context.zumbidoDataStore.edit { prefs ->
            prefs[Keys.FEED_CACHE] = json.encodeToString(videos.take(600))
        }
    }

    suspend fun loadFeedCache(): List<ViralVideo> {
        val raw = context.zumbidoDataStore.data.first()[Keys.FEED_CACHE] ?: return emptyList()
        return runCatching { json.decodeFromString<List<ViralVideo>>(raw) }.getOrDefault(emptyList())
    }

    suspend fun getLastPromptedUpdateVersion(): String {
        return context.zumbidoDataStore.data.first()[Keys.LAST_PROMPTED_UPDATE].orEmpty()
    }

    suspend fun setLastPromptedUpdateVersion(version: String) {
        context.zumbidoDataStore.edit { prefs ->
            prefs[Keys.LAST_PROMPTED_UPDATE] = version
        }
    }

    suspend fun clearFeedCache() {
        context.zumbidoDataStore.edit { prefs ->
            prefs.remove(Keys.FEED_CACHE)
        }
    }

    suspend fun computeCacheSizeBytes(): Long = withContext(Dispatchers.IO) {
        fun folderSize(dir: File?): Long {
            if (dir == null || !dir.exists()) return 0L
            return runCatching {
                dir.walkTopDown().filter { it.isFile }.sumOf { it.length() }
            }.getOrDefault(0L)
        }
        folderSize(context.cacheDir) + folderSize(context.externalCacheDir)
    }

    suspend fun clearAppCaches(): Long = withContext(Dispatchers.IO) {
        clearFeedCache()
        context.cacheDir?.listFiles()?.forEach { runCatching { it.deleteRecursively() } }
        context.externalCacheDir?.listFiles()?.forEach { runCatching { it.deleteRecursively() } }
        computeCacheSizeBytes()
    }
}
