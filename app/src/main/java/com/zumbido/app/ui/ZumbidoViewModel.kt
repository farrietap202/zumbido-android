package com.zumbido.app.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.zumbido.app.ZumbidoApplication
import com.zumbido.app.data.DownloadProgressState
import com.zumbido.app.data.SearchEngine
import com.zumbido.app.data.UpdateCheckStatus
import com.zumbido.app.data.UpdateReleaseInfo
import com.zumbido.app.data.network.runCatchingCancellable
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
import com.zumbido.app.util.Formatters
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class HomeUiState(
    val allVideos: List<ViralVideo> = emptyList(),
    val selectedPlatform: Platform? = null,
    val selectedCategory: VideoCategory = VideoCategory.ALL,
    val sortMode: SortMode = SortMode.RANDOM,
    val shuffleSeed: Long = System.currentTimeMillis(),
    /** How many of [allVideos] take part in the shuffle; anything loaded later is appended in order. */
    val shuffleCount: Int = 0,
    val isLoading: Boolean = true,
    val isRefreshing: Boolean = false,
    val isLoadingMore: Boolean = false,
    val loadMorePage: Int = 1,
    /** The last page brought nothing new: stop loading on scroll until the user changes something. */
    val reachedEnd: Boolean = false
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
    val searchPage: Int = 0,
    val reachedEnd: Boolean = false
)

data class ZappingUiState(
    val selectedPlatform: Platform? = null,
    val selectedHashtag: String? = null,
    val shuffleSeed: Long = 0L,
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
    private var refreshJob: Job? = null
    private var isInForeground = true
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

    private val hiddenSlugs: Flow<Set<String>> = preferences
        .map { prefs -> prefs.hiddenHashtags.map(Formatters::normalizeTagSlug).filter { it.isNotBlank() }.toSet() }
        .distinctUntilChanged()

    private val region: Flow<HispanicRegion> = preferences.map { it.region }.distinctUntilChanged()

    /** Only the parts of the home state that change which videos are shown (not spinners or page numbers). */
    private data class HomeQuery(
        val videos: List<ViralVideo>,
        val platform: Platform?,
        val category: VideoCategory,
        val sortMode: SortMode,
        val shuffleSeed: Long,
        val shuffleCount: Int
    )

    private val homeQuery: Flow<HomeQuery> = _homeState
        .map { HomeQuery(it.allVideos, it.selectedPlatform, it.selectedCategory, it.sortMode, it.shuffleSeed, it.shuffleCount) }
        .distinctUntilChanged()

    private val catalog: Flow<List<ViralVideo>> = _homeState.map { it.allVideos }.distinctUntilChanged { a, b -> a === b }

    /** Ranking and hashtag extraction walk the whole catalogue, so they never run on the main thread. */
    private fun <T> Flow<List<T>>.stateInBackground(): StateFlow<List<T>> =
        flowOn(Dispatchers.Default).stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val filteredHomeVideos: StateFlow<List<ViralVideo>> =
        combine(homeQuery, hiddenSlugs, region) { home, hidden, region ->
            SearchEngine.filterAndRank(
                videos = home.videos,
                platform = home.platform,
                category = home.category,
                sortMode = home.sortMode,
                shuffleSeed = home.shuffleSeed,
                shuffleCount = home.shuffleCount,
                hiddenHashtags = hidden,
                preferredRegion = region
            )
        }.stateInBackground()

    val topTrendingVideos: StateFlow<List<ViralVideo>> =
        combine(catalog, hiddenSlugs, region) { videos, hidden, region ->
            SearchEngine.filterAndRank(
                videos = videos,
                sortMode = SortMode.MOST_VIRAL,
                hiddenHashtags = hidden,
                preferredRegion = region
            ).take(10)
        }.stateInBackground()

    val trendingHashtags: StateFlow<List<HashtagTrend>> = combine(
        catalog,
        _searchState.map { it.remoteResults }.distinctUntilChanged(),
        hiddenSlugs
    ) { videos, searchHits, hidden ->
        val pool = (searchHits + videos).distinctBy { it.id }
        SearchEngine.extractTrendingHashtags(pool, limit = 32)
            .filterNot { Formatters.normalizeTagSlug(it.tag) in hidden }
            .take(24)
    }.stateInBackground()

    val zappingVideos: StateFlow<List<ViralVideo>> = combine(
        homeQuery,
        _zappingState,
        hiddenSlugs,
        region
    ) { home, zap, hidden, region ->
        val remoteIds = zap.remoteResults.mapTo(HashSet()) { it.id }
        val activeTag = zap.selectedHashtag?.trim()?.takeIf { it.length >= 2 }
        val activeSlug = activeTag?.let { Formatters.normalizeTagSlug(it) }
        // Same stable shuffle as home: loading more videos must not reorder the feed being watched
        SearchEngine.filterAndRank(
            videos = if (activeTag == null) home.videos else (zap.remoteResults + home.videos).distinctBy { it.id },
            query = activeTag.orEmpty(),
            searchMode = if (activeTag != null) SearchMode.HASHTAG else SearchMode.ALL,
            platform = zap.selectedPlatform,
            sortMode = if (activeTag != null) SortMode.MOST_VIRAL else SortMode.RANDOM,
            shuffleSeed = home.shuffleSeed xor zap.shuffleSeed,
            shuffleCount = home.shuffleCount,
            remoteMatchedIds = remoteIds,
            hiddenHashtags = if (activeSlug != null) hidden - activeSlug else hidden,
            preferredRegion = region
        )
    }.stateInBackground()

    val autocompleteSuggestions: StateFlow<List<SearchSuggestion>> = combine(
        _searchState,
        catalog
    ) { search, videos ->
        if (search.query.isBlank()) emptyList()
        else SearchEngine.buildAutocompleteSuggestions(
            videos = (search.remoteResults + videos).distinctBy { it.id },
            rawQuery = search.query,
            mode = search.searchMode,
            limit = 8
        )
    }.stateInBackground()

    val searchResults: StateFlow<List<ViralVideo>> = combine(
        _searchState,
        catalog,
        hiddenSlugs,
        region
    ) { search, videos, hidden, region ->
        val querySlug = Formatters.normalizeTagSlug(search.query)
        SearchEngine.filterAndRank(
            videos = (search.remoteResults + videos).distinctBy { it.id },
            query = search.query,
            searchMode = search.searchMode,
            platform = search.selectedPlatform,
            category = search.selectedCategory,
            durationFilter = search.durationFilter,
            sortMode = search.sortMode,
            remoteMatchedIds = search.remoteResults.mapTo(HashSet()) { it.id },
            hiddenHashtags = if (querySlug.isNotBlank()) hidden - querySlug else hidden,
            preferredRegion = region
        )
    }.stateInBackground()

    init {
        viewModelScope.launch {
            val initialPrefs = settingsRepo.preferencesFlow.first()
            val instant = viralRepo.loadInitialInstantFeed()
            _homeState.update {
                it.copy(
                    allVideos = instant,
                    shuffleCount = instant.size,
                    sortMode = initialPrefs.defaultSortMode,
                    isLoading = false
                )
            }
            refreshFeed(initialPrefs.region)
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
     * every 3 minutes while Zumbido is on screen, without disturbing scroll or playback.
     */
    private fun startAutoFeedExpansionLoop() {
        viewModelScope.launch {
            while (true) {
                delay(180_000L)
                val st = _homeState.value
                val allowed = isInForeground && !preferences.value.dataSaver && st.allVideos.size < MAX_BACKGROUND_CATALOG
                if (allowed && !st.isRefreshing && !st.isLoadingMore) {
                    val existingIds = st.allVideos.map { it.id }.toSet()
                    val fresh = runCatchingCancellable {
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
                                loadMorePage = curr.loadMorePage + 1,
                                reachedEnd = false
                            )
                        }
                    }
                }
            }
        }
    }

    suspend fun resolveForInlineZapping(video: ViralVideo): ViralVideo {
        val resolved = runCatchingCancellable { viralRepo.resolveForPlayback(video) }.getOrDefault(video)
        if (resolved.directStreamUrl != null) {
            _homeState.update { st ->
                st.copy(allVideos = st.allVideos.map { if (it.id == resolved.id) resolved else it })
            }
        }
        return resolved
    }

    fun onForegroundChanged(foreground: Boolean) {
        isInForeground = foreground
    }

    fun refreshFeed(region: HispanicRegion = preferences.value.region) {
        // The last request wins: switching country twice must not end up showing the first one
        refreshJob?.cancel()
        refreshJob = viewModelScope.launch {
            _homeState.update { it.copy(isRefreshing = true) }
            val live = runCatchingCancellable { viralRepo.fetchLiveViralFeed(region) }.getOrDefault(emptyList())
            _homeState.update { state ->
                val merged = if (live.isNotEmpty()) (live + state.allVideos).distinctBy { it.id } else state.allVideos
                state.copy(
                    allVideos = merged,
                    isLoading = false,
                    isRefreshing = false,
                    loadMorePage = 1,
                    reachedEnd = false,
                    shuffleSeed = System.currentTimeMillis(),
                    shuffleCount = merged.size
                )
            }
            if (live.isEmpty()) showToast("Sin conexión: mostrando los videos guardados")
            refreshCacheSize()
        }
    }

    fun reshuffleZapping() {
        _zappingState.update { it.copy(shuffleSeed = System.nanoTime()) }
    }

    fun setZappingPlatform(platform: Platform?) {
        _zappingState.update { it.copy(selectedPlatform = platform) }
        val activeTag = _zappingState.value.selectedHashtag
        if (!activeTag.isNullOrBlank()) {
            fetchZappingHashtagLive(activeTag, platform)
        } else if (platform != null) {
            val matching = _homeState.value.allVideos.count { it.platform == platform }
            if (matching < 18) {
                loadMoreHomeVideos(platform = platform)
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
        _zappingState.update { ZappingUiState(shuffleSeed = it.shuffleSeed) }
    }

    private fun fetchZappingHashtagLive(slug: String, platform: Platform?) {
        zappingSearchJob?.cancel()
        zappingSearchJob = viewModelScope.launch {
            _zappingState.update { it.copy(isSearchingRemote = true) }
            val live = runCatchingCancellable {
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

    /**
     * @param auto true when triggered by scrolling rather than by a tap: stays quiet, and stops once
     * a page brings nothing new so a short list does not keep hitting the network in a loop.
     */
    fun loadMoreHomeVideos(auto: Boolean = false, platform: Platform? = _homeState.value.selectedPlatform) {
        val state = _homeState.value
        if (state.isLoadingMore || state.isRefreshing) return
        if (auto && (state.reachedEnd || preferences.value.dataSaver)) return
        _homeState.update { it.copy(isLoadingMore = true) }
        viewModelScope.launch {
            val existingIds = state.allVideos.map { it.id }.toSet()
            val more = runCatchingCancellable {
                viralRepo.loadMoreViralVideos(
                    page = state.loadMorePage,
                    region = preferences.value.region,
                    selectedPlatform = platform,
                    selectedCategory = state.selectedCategory,
                    existingIds = existingIds
                )
            }.getOrDefault(emptyList())

            _homeState.update { curr ->
                curr.copy(
                    allVideos = (curr.allVideos + more).distinctBy { it.id },
                    isLoadingMore = false,
                    loadMorePage = curr.loadMorePage + 1,
                    reachedEnd = SearchEngine.filterAndRank(
                        videos = more,
                        platform = platform,
                        category = curr.selectedCategory
                    ).isEmpty()
                )
            }
            if (!auto) {
                showToast(
                    if (more.isNotEmpty()) "+${more.size} videos nuevos cargados"
                    else "Por ahora no hay más nuevos · Prueba otra categoría"
                )
            }
        }
    }

    fun selectPlatform(platform: Platform?) {
        _homeState.update { it.copy(selectedPlatform = platform, reachedEnd = false) }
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
        _homeState.update { it.copy(selectedCategory = category, reachedEnd = false) }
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
                shuffleSeed = if (mode == SortMode.RANDOM) System.currentTimeMillis() else it.shuffleSeed,
                shuffleCount = if (mode == SortMode.RANDOM) it.allVideos.size else it.shuffleCount
            )
        }
    }

    fun reshuffleNow() {
        _homeState.update {
            it.copy(
                sortMode = SortMode.RANDOM,
                shuffleSeed = System.nanoTime(),
                shuffleCount = it.allVideos.size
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

        if (isLocalFile) {
            _isResolvingPlayback.value = false
            return
        }

        playbackResolveJob = viewModelScope.launch {
            val resolved = runCatchingCancellable { viralRepo.resolveForPlayback(video) }.getOrDefault(video)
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
            _searchState.update {
                it.copy(
                    remoteResults = emptyList(),
                    isSearchingRemote = false,
                    isLoadingMore = false,
                    searchPage = 0,
                    reachedEnd = false
                )
            }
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
        // A "load more" still running for the previous query is discarded, so release its spinner here
        _searchState.update {
            it.copy(isSearchingRemote = true, isLoadingMore = false, searchPage = 0, reachedEnd = false)
        }
        val remote = runCatchingCancellable {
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

    fun loadMoreSearchResults(auto: Boolean = false) {
        val st = _searchState.value
        if (st.isLoadingMore || st.isSearchingRemote) return
        if (auto && (st.reachedEnd || preferences.value.dataSaver)) return
        val q = st.query.trim()
        if (q.length < 2) {
            loadMoreHomeVideos(auto)
            return
        }
        val reqId = searchRequestId
        viewModelScope.launch {
            _searchState.update { it.copy(isLoadingMore = true) }
            val extra = runCatchingCancellable {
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
            if (added == 0) _searchState.update { it.copy(reachedEnd = true) }
            if (!auto) showToast(if (added > 0) "+$added resultados nuevos" else "No hay más resultados por ahora")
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
                    state.copy(allVideos = state.allVideos.filterNot { it.id == parsed.id } + parsed)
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
            // Someone who fell asleep will not answer the dialog: stop the video, then ask
            closePlayer()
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
        val current = _updateStatus.value
        if (current is UpdateCheckStatus.Downloading || current is UpdateCheckStatus.ReadyToInstall) {
            // Never throw away a download in progress or an APK waiting for the install permission
            if (manualRequest) _showUpdateDialog.value = true
            return
        }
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
        if (_updateStatus.value is UpdateCheckStatus.Downloading) return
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

    private companion object {
        /** On a TV the app can stay open all day; past this size it only grows when asked to. */
        const val MAX_BACKGROUND_CATALOG = 1_200
    }
}
