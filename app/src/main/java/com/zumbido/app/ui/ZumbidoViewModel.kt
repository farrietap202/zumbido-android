package com.zumbido.app.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.zumbido.app.ZumbidoApplication
import com.zumbido.app.data.DownloadProgressState
import com.zumbido.app.data.SearchEngine
import com.zumbido.app.data.UpdateCheckStatus
import com.zumbido.app.data.UpdateReleaseInfo
import com.zumbido.app.model.DownloadedVideo
import com.zumbido.app.model.DurationFilter
import com.zumbido.app.model.HashtagTrend
import com.zumbido.app.model.HispanicRegion
import com.zumbido.app.model.Platform
import com.zumbido.app.model.SearchMode
import com.zumbido.app.model.SearchSuggestion
import com.zumbido.app.model.SortMode
import com.zumbido.app.model.UserPreferences
import com.zumbido.app.model.VideoCategory
import com.zumbido.app.model.ViralVideo
import com.zumbido.app.util.ContentFilter
import com.zumbido.app.util.Formatters
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class HomeUiState(
    val allVideos: List<ViralVideo> = emptyList(),
    val selectedPlatform: Platform? = null,
    val selectedCategory: VideoCategory = VideoCategory.ALL,
    val sortMode: SortMode = SortMode.RANDOM,
    val shuffleSeed: Long = System.currentTimeMillis(),
    val isLoading: Boolean = true,
    val isRefreshing: Boolean = false,
    val isLoadingMore: Boolean = false,
    val loadMorePage: Int = 1,
    val statusBanner: String? = null
)

data class SearchUiState(
    val query: String = "",
    val searchMode: SearchMode = SearchMode.ALL,
    val selectedPlatform: Platform? = null,
    val selectedCategory: VideoCategory = VideoCategory.ALL,
    val durationFilter: DurationFilter = DurationFilter.ANY,
    val sortMode: SortMode = SortMode.MOST_VIRAL,
    val remoteResults: List<ViralVideo> = emptyList(),
    val isSearchingRemote: Boolean = false,
    val isLoadingMore: Boolean = false,
    val searchPage: Int = 0
)

data class ZappingUiState(
    val selectedPlatform: Platform? = null,
    val selectedHashtag: String? = null,
    val remoteResults: List<ViralVideo> = emptyList(),
    val isSearchingRemote: Boolean = false
)

class ZumbidoViewModel(application: Application) : AndroidViewModel(application) {

    private val app = application as ZumbidoApplication
    private val settingsRepo = app.settingsRepository
    private val viralRepo = app.viralRepository
    val appUpdater = app.appUpdater

    val preferences: StateFlow<UserPreferences> = settingsRepo.preferencesFlow
        .stateIn(viewModelScope, SharingStarted.Eagerly, UserPreferences())

    val favorites: StateFlow<List<ViralVideo>> = settingsRepo.favoritesFlow
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    val history: StateFlow<List<ViralVideo>> = settingsRepo.historyFlow
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    val searchHistory: StateFlow<List<String>> = settingsRepo.searchHistoryFlow
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    val downloads: StateFlow<List<DownloadedVideo>> = settingsRepo.downloadsFlow
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    private val _downloadProgress = MutableStateFlow<DownloadProgressState?>(null)
    val downloadProgress: StateFlow<DownloadProgressState?> = _downloadProgress.asStateFlow()

    private val _homeState = MutableStateFlow(HomeUiState())
    val homeState: StateFlow<HomeUiState> = _homeState.asStateFlow()

    private val _searchState = MutableStateFlow(SearchUiState())
    val searchState: StateFlow<SearchUiState> = _searchState.asStateFlow()

    private val _zappingState = MutableStateFlow(ZappingUiState())
    val zappingState: StateFlow<ZappingUiState> = _zappingState.asStateFlow()

    private var zappingSearchJob: Job? = null

    private val _activeVideo = MutableStateFlow<ViralVideo?>(null)
    val activeVideo: StateFlow<ViralVideo?> = _activeVideo.asStateFlow()

    private val _isResolvingPlayback = MutableStateFlow(false)
    val isResolvingPlayback: StateFlow<Boolean> = _isResolvingPlayback.asStateFlow()

    private var playbackResolveJob: Job? = null
    private var lastAutoUpdateCheckMs: Long = 0L

    private val _cacheSizeBytes = MutableStateFlow(0L)
    val cacheSizeBytes: StateFlow<Long> = _cacheSizeBytes.asStateFlow()

    private val _toastMessage = MutableStateFlow<String?>(null)
    val toastMessage: StateFlow<String?> = _toastMessage.asStateFlow()

    private val _sleepTimerExpired = MutableStateFlow(false)
    val sleepTimerExpired: StateFlow<Boolean> = _sleepTimerExpired.asStateFlow()

    private val _updateStatus = MutableStateFlow<UpdateCheckStatus>(UpdateCheckStatus.Idle)
    val updateStatus: StateFlow<UpdateCheckStatus> = _updateStatus.asStateFlow()

    private val _showUpdateDialog = MutableStateFlow(false)
    val showUpdateDialog: StateFlow<Boolean> = _showUpdateDialog.asStateFlow()

    private var searchDebounceJob: Job? = null
    private var searchRequestId: Long = 0L
    private var sleepTimerJob: Job? = null

    val filteredHomeVideos: StateFlow<List<ViralVideo>> = _homeState
        .combine(preferences) { home, prefs ->
            val hidden = prefs.hiddenHashtags.map { Formatters.normalizeTagSlug(it) }.filter { it.isNotBlank() }.toSet()
            val visiblePool = if (hidden.isEmpty()) home.allVideos else home.allVideos.filterNot { ContentFilter.hasHiddenHashtag(it, hidden) }
            SearchEngine.filterAndRank(
                videos = visiblePool,
                platform = home.selectedPlatform,
                category = home.selectedCategory,
                sortMode = home.sortMode,
                shuffleSeed = home.shuffleSeed
            )
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val topTrendingVideos: StateFlow<List<ViralVideo>> = _homeState
        .combine(preferences) { home, prefs ->
            val hidden = prefs.hiddenHashtags.map { Formatters.normalizeTagSlug(it) }.filter { it.isNotBlank() }.toSet()
            val visiblePool = if (hidden.isEmpty()) home.allVideos else home.allVideos.filterNot { ContentFilter.hasHiddenHashtag(it, hidden) }
            visiblePool
                .sortedWith(compareByDescending<ViralVideo> { it.viralScore }.thenByDescending { it.views })
                .take(10)
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val trendingHashtags: StateFlow<List<HashtagTrend>> = combine(
        _homeState,
        _searchState,
        preferences
    ) { home, search, prefs ->
        val hidden = prefs.hiddenHashtags.map { Formatters.normalizeTagSlug(it) }.filter { it.isNotBlank() }.toSet()
        val pool = (search.remoteResults + home.allVideos).distinctBy { it.id }
        SearchEngine.extractTrendingHashtags(pool, limit = 32)
            .filterNot { Formatters.normalizeTagSlug(it.tag) in hidden }
            .take(24)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val zappingVideos: StateFlow<List<ViralVideo>> = combine(
        _homeState,
        _zappingState,
        preferences
    ) { home, zap, prefs ->
        val hidden = prefs.hiddenHashtags.map { Formatters.normalizeTagSlug(it) }.filter { it.isNotBlank() }.toSet()
        val pool = LinkedHashMap<String, ViralVideo>()
        val remoteIds = HashSet<String>(zap.remoteResults.size)
        zap.remoteResults.forEach {
            pool[it.id] = it
            remoteIds.add(it.id)
        }
        home.allVideos.forEach { pool.putIfAbsent(it.id, it) }

        val activeTag = zap.selectedHashtag?.trim()?.takeIf { it.length >= 2 }
        val activeSlug = activeTag?.let { Formatters.normalizeTagSlug(it) }
        val effectiveHidden = if (activeSlug != null) hidden - activeSlug else hidden
        val visiblePool = pool.values.filterNot { ContentFilter.hasHiddenHashtag(it, effectiveHidden) }

        SearchEngine.filterAndRank(
            videos = visiblePool,
            query = activeTag.orEmpty(),
            searchMode = if (activeTag != null) SearchMode.HASHTAG else SearchMode.ALL,
            platform = zap.selectedPlatform,
            sortMode = SortMode.MOST_VIRAL,
            remoteMatchedIds = remoteIds
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val autocompleteSuggestions: StateFlow<List<SearchSuggestion>> = combine(
        _searchState,
        _homeState
    ) { search, home ->
        if (search.query.isBlank()) emptyList()
        else {
            val pool = (search.remoteResults + home.allVideos).distinctBy { it.id }
            SearchEngine.buildAutocompleteSuggestions(
                videos = pool,
                rawQuery = search.query,
                mode = search.searchMode,
                limit = 8
            )
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val searchResults: StateFlow<List<ViralVideo>> = combine(
        _searchState,
        _homeState,
        preferences
    ) { search, home, prefs ->
        val hidden = prefs.hiddenHashtags.map { Formatters.normalizeTagSlug(it) }.filter { it.isNotBlank() }.toSet()
        val querySlug = Formatters.normalizeTagSlug(search.query)
        val effectiveHidden = if (querySlug.isNotBlank()) hidden - querySlug else hidden
        val pool = LinkedHashMap<String, ViralVideo>()
        val remoteIds = HashSet<String>(search.remoteResults.size)
        search.remoteResults.forEach {
            pool[it.id] = it
            remoteIds.add(it.id)
        }
        home.allVideos.forEach { pool.putIfAbsent(it.id, it) }

        val visiblePool = if (effectiveHidden.isEmpty()) pool.values.toList()
        else pool.values.filterNot { ContentFilter.hasHiddenHashtag(it, effectiveHidden) }

        SearchEngine.filterAndRank(
            videos = visiblePool,
            query = search.query,
            searchMode = search.searchMode,
            platform = search.selectedPlatform,
            category = search.selectedCategory,
            durationFilter = search.durationFilter,
            sortMode = search.sortMode,
            remoteMatchedIds = remoteIds
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    init {
        viewModelScope.launch {
            val initialPrefs = settingsRepo.preferencesFlow.first()
            val instant = viralRepo.loadInitialInstantFeed()
            _homeState.update {
                it.copy(
                    allVideos = instant,
                    sortMode = initialPrefs.defaultSortMode,
                    isLoading = false
                )
            }
            refreshFeed(initialPrefs.region, silent = false)
            refreshCacheSize()
            checkForAppUpdate(manualRequest = false)
            startAutoFeedExpansionLoop()
            if (initialPrefs.sleepTimerMinutes > 0) {
                armSleepTimer(initialPrefs.sleepTimerMinutes)
            }
        }
    }

    /**
     * Automatically grows and refreshes the multi-platform viral catalog in the background
     * every 3 minutes while Zumbido is open, without disturbing scroll or playback.
     */
    private fun startAutoFeedExpansionLoop() {
        viewModelScope.launch {
            while (true) {
                delay(180_000L)
                val st = _homeState.value
                if (!st.isRefreshing && !st.isLoadingMore) {
                    val existingIds = st.allVideos.map { it.id }.toSet()
                    val fresh = runCatching {
                        viralRepo.loadMoreViralVideos(
                            page = st.loadMorePage,
                            region = preferences.value.region,
                            selectedPlatform = null,
                            selectedCategory = VideoCategory.ALL,
                            existingIds = existingIds
                        )
                    }.getOrDefault(emptyList())
                    if (fresh.isNotEmpty()) {
                        _homeState.update { curr ->
                            curr.copy(
                                allVideos = (curr.allVideos + fresh).distinctBy { it.id },
                                loadMorePage = curr.loadMorePage + 1
                            )
                        }
                    }
                }
            }
        }
    }

    suspend fun resolveForInlineZapping(video: ViralVideo): ViralVideo {
        val resolved = runCatching { viralRepo.resolveForPlayback(video) }.getOrDefault(video)
        if (resolved.directStreamUrl != null) {
            _homeState.update { st ->
                st.copy(allVideos = st.allVideos.map { if (it.id == resolved.id) resolved else it })
            }
        }
        return resolved
    }

    fun refreshFeed(region: HispanicRegion = preferences.value.region, silent: Boolean = false) {
        viewModelScope.launch {
            if (!silent) {
                _homeState.update { it.copy(isRefreshing = true, statusBanner = "Actualizando virales en vivo...") }
            }
            val live = runCatching { viralRepo.fetchLiveViralFeed(region) }.getOrDefault(emptyList())
            _homeState.update { state ->
                val merged = if (live.isNotEmpty()) (live + state.allVideos).distinctBy { it.id } else state.allVideos
                state.copy(
                    allVideos = merged,
                    isLoading = false,
                    isRefreshing = false,
                    loadMorePage = 1,
                    shuffleSeed = System.currentTimeMillis(),
                    statusBanner = null
                )
            }
            refreshCacheSize()
        }
    }

    fun setZappingPlatform(platform: Platform?) {
        _zappingState.update { it.copy(selectedPlatform = platform) }
        val activeTag = _zappingState.value.selectedHashtag
        if (!activeTag.isNullOrBlank()) {
            fetchZappingHashtagLive(activeTag, platform)
        } else if (platform != null) {
            val matching = _homeState.value.allVideos.count { it.platform == platform }
            if (matching < 18) {
                loadMoreHomeVideos()
            }
        }
    }

    fun setZappingHashtag(rawTag: String?) {
        zappingSearchJob?.cancel()
        val slug = rawTag?.let { Formatters.normalizeTagSlug(it) }?.takeIf { it.length >= 2 }
        if (slug == null) {
            _zappingState.update { it.copy(selectedHashtag = null, remoteResults = emptyList(), isSearchingRemote = false) }
            return
        }
        _zappingState.update { it.copy(selectedHashtag = slug, remoteResults = emptyList()) }
        fetchZappingHashtagLive(slug, _zappingState.value.selectedPlatform)
    }

    fun clearZappingFilters() {
        zappingSearchJob?.cancel()
        _zappingState.value = ZappingUiState()
    }

    private fun fetchZappingHashtagLive(slug: String, platform: Platform?) {
        zappingSearchJob?.cancel()
        zappingSearchJob = viewModelScope.launch {
            _zappingState.update { it.copy(isSearchingRemote = true) }
            val live = runCatching {
                viralRepo.searchLiveAcrossPlatforms(
                    query = slug,
                    region = preferences.value.region,
                    platformFilter = platform,
                    searchMode = SearchMode.HASHTAG,
                    page = 0
                )
            }.getOrDefault(emptyList())
            _zappingState.update { curr ->
                if (curr.selectedHashtag == slug) {
                    curr.copy(remoteResults = live, isSearchingRemote = false)
                } else curr
            }
        }
    }

    fun hideHashtag(rawTag: String) {
        val slug = Formatters.normalizeTagSlug(rawTag)
        if (slug.length < 2) return
        viewModelScope.launch {
            settingsRepo.updatePreferences { prefs ->
                val existing = prefs.hiddenHashtags.map { Formatters.normalizeTagSlug(it) }
                if (slug in existing) prefs
                else prefs.copy(hiddenHashtags = (prefs.hiddenHashtags + slug).distinct())
            }
            if (_zappingState.value.selectedHashtag == slug) {
                setZappingHashtag(null)
            }
            showToast("Ocultado #$slug · Puedes restaurarlo en Ajustes")
        }
    }

    fun unhideHashtag(rawTag: String) {
        val slug = Formatters.normalizeTagSlug(rawTag)
        viewModelScope.launch {
            settingsRepo.updatePreferences { prefs ->
                prefs.copy(hiddenHashtags = prefs.hiddenHashtags.filterNot { Formatters.normalizeTagSlug(it) == slug })
            }
            showToast("Restaurado #$slug en el feed")
        }
    }

    fun clearHiddenHashtags() {
        viewModelScope.launch {
            settingsRepo.updatePreferences { it.copy(hiddenHashtags = emptyList()) }
            showToast("Todos los hashtags ocultos fueron restaurados")
        }
    }

    fun loadMoreHomeVideos() {
        val state = _homeState.value
        if (state.isLoadingMore || state.isRefreshing) return
        viewModelScope.launch {
            _homeState.update { it.copy(isLoadingMore = true) }
            val existingIds = state.allVideos.map { it.id }.toSet()
            val more = runCatching {
                viralRepo.loadMoreViralVideos(
                    page = state.loadMorePage,
                    region = preferences.value.region,
                    selectedPlatform = state.selectedPlatform,
                    selectedCategory = state.selectedCategory,
                    existingIds = existingIds
                )
            }.getOrDefault(emptyList())

            _homeState.update { curr ->
                val combined = (curr.allVideos + more).distinctBy { it.id }
                curr.copy(
                    allVideos = combined,
                    isLoadingMore = false,
                    loadMorePage = curr.loadMorePage + 1
                )
            }
            if (more.isNotEmpty()) {
                showToast("+${more.size} videos nuevos cargados")
            } else {
                showToast("Catálogo actualizado · Prueba otra categoría o mezcla")
            }
        }
    }

    fun selectPlatform(platform: Platform?) {
        _homeState.update { it.copy(selectedPlatform = platform) }
        val st = _homeState.value
        val matching = st.allVideos.count { v ->
            (platform == null || v.platform == platform) &&
                (st.selectedCategory == VideoCategory.ALL ||
                    st.selectedCategory == VideoCategory.SHORTS_REELS ||
                    v.category == st.selectedCategory)
        }
        if (matching < 25) {
            loadMoreHomeVideos()
        }
    }

    fun selectCategory(category: VideoCategory) {
        _homeState.update { it.copy(selectedCategory = category) }
        if (category != VideoCategory.ALL) {
            val currentCount = _homeState.value.allVideos.count { v ->
                (_homeState.value.selectedPlatform == null || v.platform == _homeState.value.selectedPlatform) &&
                    (category == VideoCategory.SHORTS_REELS || v.category == category)
            }
            if (currentCount < 25) {
                loadMoreHomeVideos()
            }
        }
    }

    fun selectSortMode(mode: SortMode) {
        _homeState.update {
            it.copy(
                sortMode = mode,
                shuffleSeed = if (mode == SortMode.RANDOM) System.currentTimeMillis() else it.shuffleSeed
            )
        }
    }

    fun reshuffleNow() {
        _homeState.update {
            it.copy(
                sortMode = SortMode.RANDOM,
                shuffleSeed = System.nanoTime()
            )
        }
        showToast("Mezcla aleatoria actualizada")
    }

    fun openSurpriseVideo() {
        val pool = filteredHomeVideos.value.ifEmpty { _homeState.value.allVideos }
        if (pool.isNotEmpty()) {
            val picked = pool.random()
            openVideo(picked)
            showToast("Ruleta Viral · ${picked.platform.displayName}")
        }
    }

    fun openVideo(video: ViralVideo) {
        playbackResolveJob?.cancel()
        _activeVideo.value = video
        val isLocalFile = video.directStreamUrl?.startsWith("content://") == true ||
            video.directStreamUrl?.startsWith("file://") == true
        val needsResolve = !isLocalFile && video.directStreamUrl.isNullOrBlank() &&
            (video.platform == Platform.TIKTOK || video.platform == Platform.FACEBOOK)
        _isResolvingPlayback.value = needsResolve

        viewModelScope.launch {
            settingsRepo.recordWatchHistory(video)
        }

        if (isLocalFile) return

        playbackResolveJob = viewModelScope.launch {
            val resolved = runCatching { viralRepo.resolveForPlayback(video) }.getOrDefault(video)
            if (_activeVideo.value?.id == video.id) {
                _activeVideo.value = resolved
                _isResolvingPlayback.value = false
                if (resolved.directStreamUrl != null) {
                    _homeState.update { st ->
                        st.copy(allVideos = st.allVideos.map { if (it.id == resolved.id) resolved else it })
                    }
                }
            }
        }
    }

    fun registerCapturedMediaUrl(videoId: String, mediaUrl: String) {
        viralRepo.videoDownloader.registerCapturedMediaUrl(videoId, mediaUrl)
    }

    fun downloadVideo(video: ViralVideo) {
        if (_downloadProgress.value != null) {
            showToast("Ya hay una descarga en progreso, espera un momento")
            return
        }
        viewModelScope.launch {
            _downloadProgress.value = DownloadProgressState(
                videoId = video.id,
                title = video.title,
                progress = -1f,
                statusText = "Preparando descarga de ${video.platform.displayName}..."
            )
            val result = viralRepo.videoDownloader.downloadVideo(video) { pct, text ->
                _downloadProgress.value = DownloadProgressState(
                    videoId = video.id,
                    title = video.title,
                    progress = pct,
                    statusText = text
                )
            }
            _downloadProgress.value = null
            result.onSuccess { saved ->
                settingsRepo.addDownloadedVideo(saved)
                showToast("Video guardado en Galería (Movies/Zumbido) y en Descargas")
            }.onFailure { err ->
                showToast(err.localizedMessage ?: "No se pudo descargar este video")
            }
        }
    }

    fun removeDownloadedVideo(videoId: String) {
        viewModelScope.launch {
            settingsRepo.removeDownloadedVideo(videoId)
            showToast("Eliminado de la lista de descargas")
        }
    }

    fun deleteDownloadedVideo(item: DownloadedVideo, deleteMediaFile: Boolean = true) {
        viewModelScope.launch {
            val fileDeleted = settingsRepo.deleteDownloadedVideo(item, deleteMediaFile)
            showToast(
                if (fileDeleted) "Video eliminado de Zumbido y de tu Galería"
                else "Eliminado de la lista de descargas"
            )
        }
    }

    fun closePlayer() {
        playbackResolveJob?.cancel()
        _isResolvingPlayback.value = false
        _activeVideo.value = null
    }

    fun playNextFromPool(current: ViralVideo, random: Boolean = false) {
        val pool = filteredHomeVideos.value.ifEmpty { _homeState.value.allVideos }
        if (pool.isEmpty()) return
        val next = if (random) {
            pool.filterNot { it.id == current.id }.randomOrNull() ?: pool.first()
        } else {
            val idx = pool.indexOfFirst { it.id == current.id }
            if (idx >= 0 && idx + 1 < pool.size) pool[idx + 1] else pool.first()
        }
        openVideo(next)
    }

    fun toggleFavorite(video: ViralVideo) {
        viewModelScope.launch {
            val added = settingsRepo.toggleFavorite(video)
            showToast(if (added) "Guardado en Favoritos" else "Quitado de Favoritos")
        }
    }

    fun updateSearchQuery(query: String) {
        _searchState.update { it.copy(query = query) }
        searchDebounceJob?.cancel()
        val trimmed = query.trim()
        if (trimmed.length < 2) {
            searchRequestId++
            _searchState.update { it.copy(remoteResults = emptyList(), isSearchingRemote = false, searchPage = 0) }
            return
        }
        val mode = _searchState.value.searchMode
        searchDebounceJob = viewModelScope.launch {
            delay(280L)
            executeLiveSearch(trimmed, mode)
        }
    }

    fun submitSearch(
        query: String = _searchState.value.query,
        overrideMode: SearchMode? = null
    ) {
        val trimmed = query.trim()
        if (trimmed.isBlank()) return
        val nextMode = overrideMode ?: _searchState.value.searchMode
        val displayQuery = if (nextMode == SearchMode.HASHTAG) {
            Formatters.normalizeTagSlug(trimmed).ifBlank { trimmed.removePrefix("#") }
        } else trimmed
        _searchState.update { it.copy(query = displayQuery, searchMode = nextMode) }
        searchDebounceJob?.cancel()
        searchDebounceJob = viewModelScope.launch {
            val historyLabel = if (nextMode == SearchMode.HASHTAG && !displayQuery.startsWith("#")) {
                "#$displayQuery"
            } else displayQuery
            settingsRepo.addSearchQuery(historyLabel)
            executeLiveSearch(displayQuery, nextMode)
        }
    }

    fun searchByHashtag(rawTag: String) {
        val slug = Formatters.normalizeTagSlug(rawTag)
        if (slug.length < 2) return
        _searchState.update {
            it.copy(
                query = slug,
                searchMode = SearchMode.HASHTAG,
                selectedPlatform = null,
                selectedCategory = VideoCategory.ALL,
                durationFilter = DurationFilter.ANY
            )
        }
        searchDebounceJob?.cancel()
        searchDebounceJob = viewModelScope.launch {
            settingsRepo.addSearchQuery("#$slug")
            executeLiveSearch(slug, SearchMode.HASHTAG)
        }
    }

    fun setSearchMode(mode: SearchMode) {
        _searchState.update { it.copy(searchMode = mode) }
        val q = _searchState.value.query.trim()
        if (q.length >= 2) {
            searchDebounceJob?.cancel()
            searchDebounceJob = viewModelScope.launch { executeLiveSearch(q, mode) }
        }
    }

    fun clearSearchFilters() {
        _searchState.update {
            it.copy(
                selectedPlatform = null,
                selectedCategory = VideoCategory.ALL,
                durationFilter = DurationFilter.ANY,
                sortMode = SortMode.MOST_VIRAL
            )
        }
    }

    private suspend fun executeLiveSearch(query: String, mode: SearchMode) {
        val reqId = ++searchRequestId
        _searchState.update { it.copy(isSearchingRemote = true, searchPage = 0) }
        val remote = runCatching {
            viralRepo.searchLiveAcrossPlatforms(
                query = query,
                region = preferences.value.region,
                platformFilter = _searchState.value.selectedPlatform,
                searchMode = mode,
                page = 0
            )
        }.getOrDefault(emptyList())
        if (reqId != searchRequestId) return
        _searchState.update {
            it.copy(remoteResults = remote, isSearchingRemote = false, searchPage = 1)
        }
        if (viralRepo.urlParser.looksLikeVideoUrl(query) && remote.size == 1) {
            openVideo(remote.first())
        }
    }

    fun loadMoreSearchResults() {
        val st = _searchState.value
        if (st.isLoadingMore || st.isSearchingRemote) return
        val q = st.query.trim()
        if (q.length < 2) {
            loadMoreHomeVideos()
            return
        }
        val reqId = searchRequestId
        viewModelScope.launch {
            _searchState.update { it.copy(isLoadingMore = true) }
            val extra = runCatching {
                viralRepo.searchLiveAcrossPlatforms(
                    query = q,
                    region = preferences.value.region,
                    platformFilter = st.selectedPlatform,
                    searchMode = st.searchMode,
                    page = st.searchPage
                )
            }.getOrDefault(emptyList())
            if (reqId != searchRequestId) return@launch
            val prevSize = _searchState.value.remoteResults.size
            _searchState.update { curr ->
                curr.copy(
                    remoteResults = (curr.remoteResults + extra).distinctBy { it.id },
                    isLoadingMore = false,
                    searchPage = curr.searchPage + 1
                )
            }
            val added = _searchState.value.remoteResults.size - prevSize
            if (added > 0) showToast("+$added resultados nuevos")
        }
    }

    fun setSearchPlatform(platform: Platform?) {
        _searchState.update { it.copy(selectedPlatform = platform) }
        val q = _searchState.value.query.trim()
        if (q.length >= 2) {
            searchDebounceJob?.cancel()
            searchDebounceJob = viewModelScope.launch { executeLiveSearch(q, _searchState.value.searchMode) }
        }
    }

    fun setSearchCategory(category: VideoCategory) {
        _searchState.update { it.copy(selectedCategory = category) }
    }

    fun setSearchDuration(duration: DurationFilter) {
        _searchState.update { it.copy(durationFilter = duration) }
    }

    fun setSearchSort(sortMode: SortMode) {
        _searchState.update { it.copy(sortMode = sortMode) }
    }

    fun removeSearchHistoryItem(query: String) {
        viewModelScope.launch { settingsRepo.removeSearchQuery(query) }
    }

    fun clearSearchHistory() {
        viewModelScope.launch {
            settingsRepo.clearSearchHistory()
            showToast("Historial de búsqueda borrado")
        }
    }

    fun clearWatchHistory() {
        viewModelScope.launch {
            settingsRepo.clearWatchHistory()
            showToast("Historial de videos borrado")
        }
    }

    fun importAndOpenUrl(rawText: String) {
        viewModelScope.launch {
            val parsed = viralRepo.urlParser.parseUrlToVideo(rawText)
            if (parsed != null) {
                _homeState.update { state ->
                    state.copy(allVideos = listOf(parsed) + state.allVideos.filterNot { it.id == parsed.id })
                }
                openVideo(parsed)
                showToast("Abriendo video de ${parsed.platform.displayName}")
            } else {
                showToast("Enlace no reconocido. Usa un link de TikTok, Instagram, YouTube o Facebook.")
            }
        }
    }

    fun updatePreferences(transform: (UserPreferences) -> UserPreferences) {
        val prevRegion = preferences.value.region
        val prevTimer = preferences.value.sleepTimerMinutes
        viewModelScope.launch {
            settingsRepo.updatePreferences(transform)
            val updated = settingsRepo.preferencesFlow.first()
            if (updated.region != prevRegion) {
                refreshFeed(updated.region)
            }
            if (updated.sleepTimerMinutes != prevTimer) {
                armSleepTimer(updated.sleepTimerMinutes)
            }
        }
    }

    private fun armSleepTimer(minutes: Int) {
        sleepTimerJob?.cancel()
        _sleepTimerExpired.value = false
        if (minutes <= 0) return
        sleepTimerJob = viewModelScope.launch {
            delay(minutes * 60_000L)
            _sleepTimerExpired.value = true
        }
    }

    fun dismissSleepTimerAlert() {
        _sleepTimerExpired.value = false
        updatePreferences { it.copy(sleepTimerMinutes = 0) }
    }

    fun refreshCacheSize() {
        viewModelScope.launch {
            _cacheSizeBytes.value = settingsRepo.computeCacheSizeBytes()
        }
    }

    fun clearAllCaches() {
        viewModelScope.launch {
            val remaining = settingsRepo.clearAppCaches()
            _cacheSizeBytes.value = remaining
            showToast("Caché optimizada y limpiada")
        }
    }

    fun checkForAppUpdate(manualRequest: Boolean = true) {
        val now = System.currentTimeMillis()
        if (!manualRequest && now - lastAutoUpdateCheckMs < 20 * 60_000L) return
        lastAutoUpdateCheckMs = now

        viewModelScope.launch {
            if (manualRequest) {
                _showUpdateDialog.value = true
                _updateStatus.value = UpdateCheckStatus.Checking
            }
            val result = appUpdater.checkForUpdate()
            _updateStatus.value = result
            if (result is UpdateCheckStatus.Available) {
                if (manualRequest) {
                    _showUpdateDialog.value = true
                } else {
                    val lastPrompted = settingsRepo.getLastPromptedUpdateVersion()
                    if (lastPrompted != result.release.versionName) {
                        settingsRepo.setLastPromptedUpdateVersion(result.release.versionName)
                        _showUpdateDialog.value = true
                    }
                }
            } else if (!manualRequest && result is UpdateCheckStatus.Error) {
                _updateStatus.value = UpdateCheckStatus.Idle
            }
        }
    }

    fun openUpdateDialog() {
        _showUpdateDialog.value = true
        if (_updateStatus.value is UpdateCheckStatus.Idle) {
            checkForAppUpdate(manualRequest = true)
        }
    }

    fun dismissUpdateDialog() {
        _showUpdateDialog.value = false
    }

    fun downloadUpdate(release: UpdateReleaseInfo, onDownloaded: (java.io.File) -> Unit) {
        viewModelScope.launch {
            _showUpdateDialog.value = true
            _updateStatus.value = UpdateCheckStatus.Downloading(release, 0f, 0f, release.apkSizeBytes / (1024f * 1024f))
            val res = appUpdater.downloadUpdateApk(release) { progress, downloadedMb, totalMb ->
                _updateStatus.value = UpdateCheckStatus.Downloading(release, progress, downloadedMb, totalMb)
            }
            res.onSuccess { apkFile ->
                _updateStatus.value = UpdateCheckStatus.ReadyToInstall(release, apkFile)
                onDownloaded(apkFile)
            }.onFailure { err ->
                _updateStatus.value = UpdateCheckStatus.Error(err.localizedMessage ?: "Error al descargar la actualización")
            }
        }
    }

    fun showToast(message: String) {
        _toastMessage.value = message
    }

    fun consumeToast() {
        _toastMessage.value = null
    }
}
