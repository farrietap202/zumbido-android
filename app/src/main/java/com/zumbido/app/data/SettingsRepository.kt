package com.zumbido.app.data

import android.content.Context
import android.telephony.TelephonyManager
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.zumbido.app.model.DownloadedVideo
import com.zumbido.app.model.HispanicRegion
import com.zumbido.app.model.UserPreferences
import com.zumbido.app.model.ViralVideo
import java.io.File
import java.util.Locale
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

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
        /** Up to v1.9 the feed lived here; now it has its own file. Kept only to delete it. */
        val LEGACY_FEED_CACHE = stringPreferencesKey("feed_cache_json")
        val DOWNLOADS = stringPreferencesKey("downloads_json")
        val LAST_PROMPTED_UPDATE = stringPreferencesKey("last_prompted_update_version")
    }

    private val feedCacheFile = File(context.noBackupFilesDir, "feed_cache.json")

    /** Until the user picks a country, start with the one their phone is in. */
    private val defaultPreferences by lazy { UserPreferences(region = detectRegion()) }

    val preferencesFlow: Flow<UserPreferences> = jsonFlow(Keys.USER_PREFS) { raw ->
        raw?.let { decodeOrNull<UserPreferences>(it) } ?: defaultPreferences
    }

    val favoritesFlow: Flow<List<ViralVideo>> = jsonFlow(Keys.FAVORITES) { decodeOrNull<List<ViralVideo>>(it).orEmpty() }

    val historyFlow: Flow<List<ViralVideo>> = jsonFlow(Keys.HISTORY) { decodeOrNull<List<ViralVideo>>(it).orEmpty() }

    val searchHistoryFlow: Flow<List<String>> = jsonFlow(Keys.SEARCH_HISTORY) { decodeOrNull<List<String>>(it).orEmpty() }

    val downloadsFlow: Flow<List<DownloadedVideo>> =
        jsonFlow(Keys.DOWNLOADS) { decodeOrNull<List<DownloadedVideo>>(it).orEmpty() }

    /** Decodes off the main thread, and only when that key actually changed. */
    private fun <T> jsonFlow(key: Preferences.Key<String>, decode: (String?) -> T): Flow<T> =
        context.zumbidoDataStore.data
            .map { it[key] }
            .distinctUntilChanged()
            .map { decode(it) }
            .flowOn(Dispatchers.Default)

    private inline fun <reified T> decodeOrNull(raw: String?): T? =
        raw?.let { runCatching { json.decodeFromString<T>(it) }.getOrNull() }

    private fun detectRegion(): HispanicRegion {
        val telephony = context.getSystemService(Context.TELEPHONY_SERVICE) as? TelephonyManager
        return listOf(telephony?.networkCountryIso, telephony?.simCountryIso, Locale.getDefault().country)
            .firstNotNullOfOrNull { HispanicRegion.fromCountryCode(it) }
            ?: HispanicRegion.ALL_HISPANIC
    }

    suspend fun addDownloadedVideo(item: DownloadedVideo) {
        context.zumbidoDataStore.edit { prefs ->
            val current = decodeOrNull<List<DownloadedVideo>>(prefs[Keys.DOWNLOADS]).orEmpty()
            val updated = listOf(item) + current.filterNot { it.video.id == item.video.id }
            prefs[Keys.DOWNLOADS] = json.encodeToString(updated)
        }
    }

    suspend fun removeDownloadedVideo(videoId: String) {
        context.zumbidoDataStore.edit { prefs ->
            val current = decodeOrNull<List<DownloadedVideo>>(prefs[Keys.DOWNLOADS]).orEmpty()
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
            val current = decodeOrNull<UserPreferences>(prefs[Keys.USER_PREFS]) ?: defaultPreferences
            prefs[Keys.USER_PREFS] = json.encodeToString(transform(current))
        }
    }

    suspend fun toggleFavorite(video: ViralVideo): Boolean {
        var added = false
        context.zumbidoDataStore.edit { prefs ->
            val current = decodeOrNull<List<ViralVideo>>(prefs[Keys.FAVORITES]).orEmpty()
            val exists = current.any { it.id == video.id }
            val updated = if (exists) {
                added = false
                current.filterNot { it.id == video.id }
            } else {
                added = true
                (listOf(video.withoutTemporaryStream()) + current).take(200)
            }
            prefs[Keys.FAVORITES] = json.encodeToString(updated)
        }
        return added
    }

    suspend fun recordWatchHistory(video: ViralVideo) {
        context.zumbidoDataStore.edit { prefs ->
            val current = decodeOrNull<List<ViralVideo>>(prefs[Keys.HISTORY]).orEmpty()
            val updated = (listOf(video.withoutTemporaryStream()) + current.filterNot { it.id == video.id }).take(80)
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
            val current = decodeOrNull<List<String>>(prefs[Keys.SEARCH_HISTORY]).orEmpty()
            val updated = (listOf(trimmed) + current.filterNot { it.equals(trimmed, ignoreCase = true) }).take(15)
            prefs[Keys.SEARCH_HISTORY] = json.encodeToString(updated)
        }
    }

    suspend fun removeSearchQuery(query: String) {
        context.zumbidoDataStore.edit { prefs ->
            val current = decodeOrNull<List<String>>(prefs[Keys.SEARCH_HISTORY]).orEmpty()
            prefs[Keys.SEARCH_HISTORY] = json.encodeToString(current.filterNot { it.equals(query, ignoreCase = true) })
        }
    }

    suspend fun clearSearchHistory() {
        context.zumbidoDataStore.edit { prefs ->
            prefs.remove(Keys.SEARCH_HISTORY)
        }
    }

    /** Network MP4 links expire within hours: storing them only makes the next playback fail. */
    private fun ViralVideo.withoutTemporaryStream(): ViralVideo =
        if (directStreamUrl?.startsWith("http") == true) copy(directStreamUrl = null) else this

    suspend fun saveFeedCache(videos: List<ViralVideo>) = withContext(Dispatchers.IO) {
        if (videos.isEmpty()) return@withContext
        runCatching {
            val tmp = File(feedCacheFile.path + ".tmp")
            tmp.writeText(json.encodeToString(videos.take(600).map { it.withoutTemporaryStream() }))
            if (!tmp.renameTo(feedCacheFile)) tmp.delete()
        }
        Unit
    }

    suspend fun loadFeedCache(): List<ViralVideo> = withContext(Dispatchers.IO) {
        if (context.zumbidoDataStore.data.first().contains(Keys.LEGACY_FEED_CACHE)) {
            context.zumbidoDataStore.edit { it.remove(Keys.LEGACY_FEED_CACHE) }
        }
        if (!feedCacheFile.exists()) return@withContext emptyList()
        decodeOrNull<List<ViralVideo>>(runCatching { feedCacheFile.readText() }.getOrNull()).orEmpty()
    }

    suspend fun getLastPromptedUpdateVersion(): String {
        return context.zumbidoDataStore.data.first()[Keys.LAST_PROMPTED_UPDATE].orEmpty()
    }

    suspend fun setLastPromptedUpdateVersion(version: String) {
        context.zumbidoDataStore.edit { prefs ->
            prefs[Keys.LAST_PROMPTED_UPDATE] = version
        }
    }

    private fun clearFeedCache() {
        feedCacheFile.delete()
    }

    suspend fun computeCacheSizeBytes(): Long = withContext(Dispatchers.IO) {
        fun folderSize(dir: File?): Long {
            if (dir == null || !dir.exists()) return 0L
            return runCatching {
                dir.walkTopDown().filter { it.isFile }.sumOf { it.length() }
            }.getOrDefault(0L)
        }
        folderSize(context.cacheDir) + folderSize(context.externalCacheDir) + feedCacheFile.length()
    }

    suspend fun clearAppCaches(): Long = withContext(Dispatchers.IO) {
        clearFeedCache()
        context.cacheDir?.listFiles()?.forEach { runCatching { it.deleteRecursively() } }
        context.externalCacheDir?.listFiles()?.forEach { runCatching { it.deleteRecursively() } }
        computeCacheSizeBytes()
    }
}
