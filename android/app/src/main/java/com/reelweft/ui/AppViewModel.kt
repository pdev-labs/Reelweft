package com.reelweft.ui

import android.app.Application
import android.content.ActivityNotFoundException
import android.content.Intent
import android.net.Uri
import android.os.Build
import androidx.core.content.FileProvider
import androidx.lifecycle.AndroidViewModel
import androidx.media3.common.Player
import androidx.lifecycle.viewModelScope
import com.reelweft.BuildConfig
import com.reelweft.data.ALL_PROVIDER
import com.reelweft.data.CatalogItem
import com.reelweft.data.CustomProvider
import com.reelweft.data.Episode
import com.reelweft.data.EpisodeNavigator
import com.reelweft.data.EpisodeQueue
import com.reelweft.data.HomeRecommendationRow
import com.reelweft.data.MAX_PLAYLISTS
import com.reelweft.data.MediaDetails
import com.reelweft.data.MediaId
import com.reelweft.data.NetMirrorUrlStore
import com.reelweft.data.Playlist
import com.reelweft.data.PlaylistItem
import com.reelweft.data.PlaylistStore
import com.reelweft.data.RecommendationSeed
import com.reelweft.data.ReelweftRepository
import com.reelweft.data.NativeReelweftRepository
import com.reelweft.data.PlaybackSource
import com.reelweft.data.RelayInfo
import com.reelweft.data.Release
import com.reelweft.data.Season
import com.reelweft.data.SearchHistoryStore
import com.reelweft.data.SearchProviderStore
import com.reelweft.data.SubtitleOption
import com.reelweft.data.WatchHistoryEntry
import com.reelweft.data.WatchHistoryStore
import com.reelweft.data.WatchlistItem
import com.reelweft.data.WatchlistStore
import com.reelweft.data.consumedMediaKeys
import com.reelweft.data.isWatchCompleted
import com.reelweft.data.normalizePlaylistName
import com.reelweft.data.normalizeProviderId
import com.reelweft.data.parseRelease
import com.reelweft.data.releaseToJson
import com.reelweft.data.resumePositionMs
import com.reelweft.data.selectHomeRecommendationSeeds
import com.reelweft.data.selectHomeRecommendations
import com.reelweft.data.selectPlayerRecommendations
import com.reelweft.download.DownloadExporter
import com.reelweft.download.DownloadItem
import com.reelweft.download.DownloadPaths
import com.reelweft.download.DownloadService
import com.reelweft.download.DownloadState
import com.reelweft.download.DownloadStore
import com.reelweft.player.ExternalPlaybackService
import com.reelweft.player.PlaybackController
import com.reelweft.player.PlaybackRuntime
import com.reelweft.player.PlaybackService
import com.reelweft.update.UpdateChannel
import com.reelweft.update.UpdateChannelStore
import com.reelweft.update.UpdateInfo
import com.reelweft.update.UpdateManager
import com.reelweft.ui.theme.AppearanceSettings
import com.reelweft.ui.theme.MiniPlayerStyle
import com.reelweft.ui.theme.AppearanceStore
import com.reelweft.ui.theme.ThemeMode
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.File
import java.util.UUID

enum class HomeTab(val label: String) {
    HOME("Home"),
    SEARCH("Search"),
    DOWNLOADS("Downloads"),
    YOU("You"),
}

sealed interface Screen {
    data object Home : Screen
    data object Search : Screen
    data object Downloads : Screen
    data object You : Screen
    data class Details(val item: CatalogItem) : Screen
    data class Player(val request: PlayerRequest) : Screen
    data object Settings : Screen
    data object WatchHistory : Screen
    data object Watchlist : Screen
    data object Playlists : Screen
    data class PlaylistDetail(val playlistId: String) : Screen
}

data class LoadState<T>(
    val data: T,
    val loading: Boolean = false,
    val error: String? = null,
)

data class PlayerRequest(
    val title: String,
    val streamUrl: String,
    val subtitleUrl: String?,
    val subtitleMimeType: String?,
    val subtitleName: String?,
    val sourceLabel: String,
    val episodeLabel: String? = null,
    val hasPrevious: Boolean = false,
    val hasNext: Boolean = false,
    val initialPositionMs: Long = 0L,
    val mediaProvider: String? = null,
    val mediaId: String? = null,
    val seasons: List<Season> = emptyList(),
    val seasonNumber: Int? = null,
    val episodeNumber: Int? = null,
)

data class PlayerNavigation(
    val switching: Boolean = false,
    val direction: Int = 0,
    val error: String? = null,
)

data class DetailsUi(
    val item: CatalogItem? = null,
    val loading: Boolean = true,
    val error: String? = null,
    val details: MediaDetails? = null,
    val seasonIndex: Int = 0,
    val episodeIndex: Int = 0,
    val releases: List<Release> = emptyList(),
    val releasesLoading: Boolean = false,
    val releasesError: String? = null,
    val selectedRelease: Int = 0,
    val resolving: Boolean = false,
)

data class PendingPlayback(
    val title: String,
    val filename: String,
    val release: Release,
    val source: PlaybackSource,
    val captions: List<SubtitleOption>,
    val selectedCaption: Int = -1,
    val queue: EpisodeQueue? = null,
    val media: MediaDetails,
)

private data class ActivePlayback(
    val queue: EpisodeQueue?,
    val playlist: PlaylistQueue? = null,
    val release: Release?,
    val captionName: String?,
)

private data class PlaylistQueue(
    val playlistId: String,
    val playlistName: String,
    val items: List<PlaylistItem>,
    val index: Int,
)

private data class PreparedPlayback(
    val media: MediaDetails,
    val release: Release,
    val source: PlaybackSource,
    val captions: List<SubtitleOption>,
    val episodeQueue: EpisodeQueue?,
)

private enum class PlayerOrigin {
    DETAILS,
    DOWNLOADS,
    YOU,
    PLAYLIST,
    PREVIOUS,
}

data class ExternalPlaybackRequest(
    val title: String,
    val url: String,
    val sourceLabel: String,
)

data class UpdateUi(
    val info: UpdateInfo? = null,
    val checking: Boolean = false,
    val downloading: Boolean = false,
    val installing: Boolean = false,
    val progress: Float = 0f,
    val downloadedApk: File? = null,
    val message: String? = null,
)

class AppViewModel(application: Application) : AndroidViewModel(application) {
    private val repository: ReelweftRepository = NativeReelweftRepository(application)
    private val updates = UpdateManager(application)
    private val updateChannelStore = UpdateChannelStore(application)
    private val appearanceStore = AppearanceStore(application)
    private val historyStore = SearchHistoryStore(application)
    private val providerStore = SearchProviderStore(application)
    private val initialSearchProvider = providerStore.load()
    private val netMirrorUrlStore = NetMirrorUrlStore(application)

    val appearance = MutableStateFlow(appearanceStore.load())
    val updateChannel = MutableStateFlow(updateChannelStore.load())
    val searchHistory = MutableStateFlow(historyStore.load())
    val incognito = MutableStateFlow(false)
    val screen = MutableStateFlow<Screen>(Screen.Home)
    val activeTab = MutableStateFlow(HomeTab.HOME)
    val home = MutableStateFlow(LoadState<List<CatalogItem>>(emptyList()))
    val homeRecommendations = MutableStateFlow<LoadState<List<HomeRecommendationRow>>>(LoadState(emptyList()))
    val search = MutableStateFlow(LoadState<List<CatalogItem>>(emptyList()))
    val searchQuery = MutableStateFlow("")
    val searchSuggestions = MutableStateFlow<List<String>>(emptyList())
    val details = MutableStateFlow(DetailsUi())
    val pendingPlayback = MutableStateFlow<PendingPlayback?>(null)
    val playerNavigation = MutableStateFlow(PlayerNavigation())
    val updateUi = MutableStateFlow(UpdateUi())
    val defaultSearchProvider = MutableStateFlow(initialSearchProvider)
    val searchProvider = MutableStateFlow(initialSearchProvider)
    val downloads = DownloadStore.items
    val watchHistory = WatchHistoryStore.entries
    val watchlist = WatchlistStore.items
    val playlists = PlaylistStore.playlists
    val resumingWatchKey = MutableStateFlow<String?>(null)
    val playlistOpeningKey = MutableStateFlow<String?>(null)
    val playerRecommendations = MutableStateFlow<LoadState<List<CatalogItem>>>(LoadState(emptyList()))
    val titleActionsItem = MutableStateFlow<CatalogItem?>(null)
    val addToPlaylistItem = MutableStateFlow<CatalogItem?>(null)
    val activePlayerRequest = MutableStateFlow<PlayerRequest?>(null)
    val inPip = MutableStateFlow(false)
    val netMirrorUrl = MutableStateFlow(netMirrorUrlStore.load())
    val customProviders = MutableStateFlow<List<CustomProvider>>(emptyList())
    val customProviderBusy = MutableStateFlow(false)

    private val _events = MutableSharedFlow<String>(extraBufferCapacity = 4)
    val events = _events.asSharedFlow()

    private val _externalPlayback = MutableSharedFlow<ExternalPlaybackRequest>(extraBufferCapacity = 2)
    val externalPlayback = _externalPlayback.asSharedFlow()

    private var currentRelaySession: String? = null
    private var activePlayback: ActivePlayback? = null
    private var currentWatchEntry: WatchHistoryEntry? = null
    private var playerOrigin = PlayerOrigin.DETAILS
    private var playerReturnScreen: Screen? = null
    private var playerReturnPlaylistId: String? = null
    private var playbackGeneration = 0L
    private var lastWatchUiUpdateAt = 0L
    private var lastWatchPersistAt = 0L
    private var autoAdvanceHandled = false
    private var recommendationJob: kotlinx.coroutines.Job? = null
    private var homeRecommendationJob: kotlinx.coroutines.Job? = null
    private var searchJob: kotlinx.coroutines.Job? = null
    private var suggestJob: kotlinx.coroutines.Job? = null
    private var detailJob: kotlinx.coroutines.Job? = null
    private var releasesJob: kotlinx.coroutines.Job? = null

    private val controller = PlaybackController(
        context = application,
        onProgress = { positionMs, durationMs, ended, persistNow ->
            onPlaybackProgress(positionMs, durationMs, ended, persistNow)
        },
        onEnded = { handlePlaybackEnded() },
        onPlayingChanged = { playing -> updatePlaybackService(playing) },
        onError = { message -> emit(message) },
    )

    val playback: PlaybackController get() = controller

    init {
        DownloadStore.ensureLoaded(application)
        WatchHistoryStore.ensureLoaded(application)
        WatchlistStore.ensureLoaded(application)
        PlaylistStore.ensureLoaded(application)
        PlaybackRuntime.controller = controller
        PlaybackRuntime.onStopRequested = {
            viewModelScope.launch { closePlayer() }
        }
        viewModelScope.launch {
            runCatching {
                repository.setNetMirrorBase(netMirrorUrl.value.takeIf { it.isNotBlank() })
            }.onSuccess { normalized ->
                if (normalized != netMirrorUrl.value) {
                    netMirrorUrl.value = normalized
                    netMirrorUrlStore.save(normalized)
                }
            }
        }
        viewModelScope.launch {
            combine(watchHistory, watchlist, playlists) { history, saved, lists ->
                selectHomeRecommendationSeeds(history, saved, lists)
            }
                .distinctUntilChanged()
                .collect { seeds -> loadHomeRecommendations(seeds) }
        }
        loadCustomProviders()
        loadHome()
        checkForUpdates(manual = false)
    }

    fun setIncognito(enabled: Boolean) {
        if (incognito.value == enabled) return
        if (enabled) {
            if (currentWatchEntry != null) {
                flushActiveProgress()
            }
            currentWatchEntry = null
            incognito.value = true
            emit("Incognito mode on. Searches and watch history won't be saved.")
        } else {
            incognito.value = false
            emit("Incognito mode off.")
        }
    }

    fun toggleIncognito() = setIncognito(!incognito.value)

    fun loadCustomProviders() {
        viewModelScope.launch {
            runCatching { repository.listAddons() }
                .onSuccess { refreshCustomProviders(it) }
                .onFailure { refreshCustomProviders(emptyList()) }
        }
    }

    private fun refreshCustomProviders(items: List<CustomProvider>) {
        customProviders.value = items
        val hasEnabledCustom = items.any { !it.isCore && it.enabled }
        if (!hasEnabledCustom) {
            if (defaultSearchProvider.value == "addons") {
                defaultSearchProvider.value = ALL_PROVIDER
                providerStore.save(ALL_PROVIDER)
            }
            if (searchProvider.value == "addons") {
                searchProvider.value = ALL_PROVIDER
                if (searchQuery.value.isNotBlank()) {
                    submitSearch()
                }
            }
        }
    }

    fun addCustomProvider(
        manifestUrl: String,
        name: String,
        onDone: (Boolean) -> Unit = {},
    ) {
        if (customProviderBusy.value) return
        customProviderBusy.value = true
        viewModelScope.launch {
            var ok = false
            try {
                val items = repository.addAddon(
                    manifestUrl.trim(),
                    name.trim().takeIf { it.isNotEmpty() },
                )
                refreshCustomProviders(items)
                emit("Provider added")
                ok = true
            } catch (e: Exception) {
                emit(friendly(e))
            } finally {
                customProviderBusy.value = false
                onDone(ok)
            }
        }
    }

    fun setCustomProviderEnabled(manifestUrl: String, enabled: Boolean) {
        viewModelScope.launch {
            try {
                refreshCustomProviders(repository.setAddonEnabled(manifestUrl, enabled))
            } catch (e: Exception) {
                emit(friendly(e))
            }
        }
    }

    fun removeCustomProvider(manifestUrl: String) {
        viewModelScope.launch {
            try {
                refreshCustomProviders(repository.removeAddon(manifestUrl))
                emit("Provider removed")
            } catch (e: Exception) {
                emit(friendly(e))
            }
        }
    }

    fun setThemeMode(mode: ThemeMode) {
        appearanceStore.setThemeMode(mode)
        appearance.value = appearance.value.copy(themeMode = mode)
    }

    fun setDynamicColor(enabled: Boolean) {
        appearanceStore.setDynamicColor(enabled)
        appearance.value = appearance.value.copy(useDynamicColor = enabled)
    }

    fun setPlayerGestures(enabled: Boolean) {
        appearanceStore.setPlayerGestures(enabled)
        appearance.value = appearance.value.copy(playerGestures = enabled)
    }

    fun setMiniPlayerStyle(style: MiniPlayerStyle) {
        appearanceStore.setMiniPlayerStyle(style)
        appearance.value = appearance.value.copy(miniPlayerStyle = style)
    }

    fun setUpdateChannel(channel: UpdateChannel) {
        if (updateChannel.value == channel) return
        val current = updateUi.value
        if (current.checking || current.downloading || current.installing) return
        updateChannelStore.save(channel)
        updateChannel.value = channel
        updateUi.value = UpdateUi()
        checkForUpdates(manual = true)
    }

    fun emit(message: String) {
        _events.tryEmit(message)
    }

    fun selectTab(tab: HomeTab) {
        activeTab.value = tab
        screen.value = when (tab) {
            HomeTab.HOME -> Screen.Home
            HomeTab.SEARCH -> Screen.Search
            HomeTab.DOWNLOADS -> Screen.Downloads
            HomeTab.YOU -> Screen.You
        }
    }

    fun openSettings() {
        activeTab.value = HomeTab.YOU
        screen.value = Screen.Settings
    }

    fun openWatchHistory() {
        activeTab.value = HomeTab.YOU
        screen.value = Screen.WatchHistory
    }

    fun openWatchlist() {
        activeTab.value = HomeTab.YOU
        screen.value = Screen.Watchlist
    }

    fun openPlaylists() {
        activeTab.value = HomeTab.YOU
        screen.value = Screen.Playlists
    }

    fun openPlaylistScreen(playlistId: String) {
        activeTab.value = HomeTab.YOU
        screen.value = Screen.PlaylistDetail(playlistId)
    }

    fun backToPlaylists() {
        activeTab.value = HomeTab.YOU
        screen.value = Screen.Playlists
    }

    fun setNetMirrorBaseUrl(raw: String) {
        viewModelScope.launch {
            try {
                val normalized = repository.setNetMirrorBase(raw)
                netMirrorUrlStore.save(normalized)
                netMirrorUrl.value = normalized
                emit(
                    if (normalized.isBlank()) {
                        "NetMirror is back on automatic discovery."
                    } else {
                        "NetMirror server updated."
                    },
                )
            } catch (e: Exception) {
                emit("Could not save that NetMirror URL: ${friendly(e)}")
            }
        }
    }

    fun setDefaultSearchProvider(providerId: String) {
        val normalized = normalizeProviderId(providerId)
        val changed = defaultSearchProvider.value != normalized
        providerStore.save(normalized)
        defaultSearchProvider.value = normalized
        searchProvider.value = normalized
        if (changed && searchQuery.value.isNotBlank()) submitSearch()
    }

    fun loadHome() {
        if (home.value.loading) return
        home.value = home.value.copy(loading = true, error = null)
        refreshHomeRecommendations()
        viewModelScope.launch {
            try {
                val items = repository.home(tabId = "2", page = 1)
                home.value = LoadState(items)
            } catch (e: Exception) {
                home.value = home.value.copy(loading = false, error = friendly(e))
            }
        }
    }

    fun openDetails(item: CatalogItem) {
        detailJob?.cancel()
        details.value = DetailsUi(item = item, loading = true)
        screen.value = Screen.Details(item)
        detailJob = viewModelScope.launch {
            try {
                val loaded = repository.details(item.id.provider, item.id.value)
                val firstSeason = if (loaded.isSeries) 0 else -1
                val firstEpisode = if (loaded.isSeries) 0 else -1
                details.value = details.value.copy(
                    loading = false,
                    details = loaded,
                    error = null,
                    seasonIndex = firstSeason.coerceAtLeast(0),
                    episodeIndex = firstEpisode.coerceAtLeast(0),
                )
                loadReleases()
            } catch (e: Exception) {
                details.value = details.value.copy(loading = false, error = friendly(e))
            }
        }
    }

    fun selectSeason(index: Int) {
        val state = details.value
        val loaded = state.details ?: return
        if (index !in loaded.seasons.indices) return
        details.value = state.copy(seasonIndex = index, episodeIndex = 0, selectedRelease = 0)
        loadReleases()
    }

    fun selectEpisode(index: Int) {
        val state = details.value
        val loaded = state.details ?: return
        val season = loaded.seasons.getOrNull(state.seasonIndex) ?: return
        if (index !in season.episodes.indices) return
        details.value = state.copy(episodeIndex = index, selectedRelease = 0)
        loadReleases()
    }

    fun refreshReleases() {
        loadReleases()
    }

    private fun loadReleases() {
        val state = details.value
        val loaded = state.details ?: return
        val season = loaded.seasons.getOrNull(state.seasonIndex)
        val episode = season?.episodes?.getOrNull(state.episodeIndex)
        val seasonNumber = season?.number ?: 0
        val episodeNumber = episode?.number ?: 0
        details.value = state.copy(
            releasesLoading = true,
            releasesError = null,
            releases = emptyList(),
            selectedRelease = 0,
        )
        releasesJob?.cancel()
        releasesJob = viewModelScope.launch {
            try {
                val releases = repository.releases(loaded.id.provider, loaded.id.value, seasonNumber, episodeNumber)
                val current = details.value
                if (current.details?.id != loaded.id ||
                    current.currentSeasonNumber() != seasonNumber ||
                    current.currentEpisodeNumber() != episodeNumber
                ) {
                    return@launch
                }
                details.value = current.copy(releases = releases, releasesLoading = false)
            } catch (e: kotlinx.coroutines.CancellationException) {
                throw e
            } catch (e: Exception) {
                val current = details.value
                if (current.details?.id != loaded.id ||
                    current.currentSeasonNumber() != seasonNumber ||
                    current.currentEpisodeNumber() != episodeNumber
                ) {
                    return@launch
                }
                details.value = current.copy(
                    releasesLoading = false,
                    releasesError = friendly(e),
                )
            }
        }
    }

    private fun DetailsUi.currentSeasonNumber(): Int =
        details?.seasons?.getOrNull(seasonIndex)?.number ?: 0

    private fun DetailsUi.currentEpisodeNumber(): Int =
        details?.seasons?.getOrNull(seasonIndex)?.episodes?.getOrNull(episodeIndex)?.number ?: 0

    fun selectRelease(index: Int) {
        details.value = details.value.copy(selectedRelease = index)
    }

    fun onSearchQueryChange(value: String) {
        searchQuery.value = value
        suggestJob?.cancel()
        val clean = value.trim()
        if (clean.length < 2) {
            searchSuggestions.value = emptyList()
            if (clean.isEmpty()) {
                searchJob?.cancel()
                search.value = LoadState(emptyList())
            }
            return
        }
        suggestJob = viewModelScope.launch {
            delay(250)
            try {
                val items = repository.suggest(clean)
                if (searchQuery.value.trim() == clean) {
                    searchSuggestions.value = items.map { it.trim() }.filter { it.isNotBlank() }.distinct().take(10)
                }
            } catch (_: Exception) {
                if (searchQuery.value.trim() == clean) {
                    searchSuggestions.value = emptyList()
                }
            }
        }
    }

    fun selectSuggestion(suggestion: String) {
        suggestJob?.cancel()
        searchQuery.value = suggestion
        searchSuggestions.value = emptyList()
        submitSearch(suggestion)
    }

    fun clearSearch() {
        suggestJob?.cancel()
        searchJob?.cancel()
        searchQuery.value = ""
        searchSuggestions.value = emptyList()
        search.value = LoadState(emptyList())
    }

    fun removeSearchHistory(query: String) {
        searchHistory.value = historyStore.remove(query)
    }

    fun clearSearchHistory() {
        searchHistory.value = historyStore.clear()
    }

    fun submitSearch(query: String = searchQuery.value) {
        suggestJob?.cancel()
        searchSuggestions.value = emptyList()
        val clean = query.trim()
        searchQuery.value = query
        if (clean.isEmpty()) {
            search.value = LoadState(emptyList())
            return
        }
        if (!incognito.value) {
            searchHistory.value = historyStore.add(clean)
        }
        searchJob?.cancel()
        search.value = search.value.copy(loading = true, error = null)
        searchJob = viewModelScope.launch {
            try {
                val results = repository.search(searchProvider.value, clean, 1)
                search.value = LoadState(results)
            } catch (e: Exception) {
                search.value = search.value.copy(loading = false, error = friendly(e))
            }
        }
    }

    fun selectProvider(provider: String) {
        searchProvider.value = normalizeProviderId(provider)
        if (searchQuery.value.isNotBlank()) submitSearch()
    }

    private fun refreshHomeRecommendations() {
        loadHomeRecommendations(
            selectHomeRecommendationSeeds(watchHistory.value, watchlist.value, playlists.value),
        )
    }

    private fun loadHomeRecommendations(seeds: List<RecommendationSeed>) {
        homeRecommendationJob?.cancel()
        if (seeds.isEmpty()) {
            homeRecommendations.value = LoadState(emptyList())
            return
        }
        homeRecommendations.value = homeRecommendations.value.copy(loading = true, error = null)
        homeRecommendationJob = viewModelScope.launch {
            try {
                val excluded = consumedMediaKeys(watchHistory.value, watchlist.value, playlists.value)
                val rows = seeds.mapNotNull { seed ->
                    val results = try {
                        repository.search("all", seed.query, 1)
                    } catch (e: kotlinx.coroutines.CancellationException) {
                        throw e
                    } catch (_: Exception) {
                        emptyList()
                    }
                    val items = selectHomeRecommendations(results, seed, excluded)
                    if (items.isEmpty()) {
                        null
                    } else {
                        HomeRecommendationRow(
                            key = "${seed.provider ?: "all"}:${seed.mediaId ?: seed.query}",
                            title = "${seed.reason} ${seed.query}",
                            items = items,
                        )
                    }
                }
                homeRecommendations.value = LoadState(rows)
            } catch (e: kotlinx.coroutines.CancellationException) {
                throw e
            } catch (e: Exception) {
                homeRecommendations.value = homeRecommendations.value.copy(
                    loading = false,
                    error = friendly(e),
                )
            }
        }
    }

    fun loadPlayerRecommendations(title: String, provider: String?, mediaId: String?) {
        recommendationJob?.cancel()
        val clean = title.trim()
        if (clean.isEmpty()) {
            playerRecommendations.value = LoadState(emptyList())
            return
        }
        playerRecommendations.value = LoadState(emptyList(), loading = true)
        recommendationJob = viewModelScope.launch {
            try {
                val results = repository.search("all", clean, 1)
                val filtered = selectPlayerRecommendations(results, provider, mediaId, clean)
                playerRecommendations.value = LoadState(filtered)
            } catch (e: kotlinx.coroutines.CancellationException) {
                throw e
            } catch (e: Exception) {
                playerRecommendations.value = LoadState(emptyList(), error = friendly(e))
            }
        }
    }

    fun openPlayerRecommendation(item: CatalogItem) {
        recommendationJob?.cancel()
        playerRecommendations.value = LoadState(emptyList())
        if (activePlayerRequest.value != null) minimizePlayer() else closePlayer()
        openDetails(item)
    }

    private fun playbackSubtitle(request: PlayerRequest): String =
        listOfNotNull(request.episodeLabel, request.sourceLabel).joinToString(" · ").ifBlank { "Reelweft" }

    private fun updatePlaybackService(playing: Boolean) {
        val request = activePlayerRequest.value ?: return
        PlaybackService.update(getApplication(), request.title, playbackSubtitle(request), playing)
    }

    private fun startEngine(request: PlayerRequest) {
        activePlayerRequest.value = request
        autoAdvanceHandled = false
        controller.start(request)
        screen.value = Screen.Player(request)
        PlaybackService.start(
            getApplication(),
            request.title,
            playbackSubtitle(request),
            controller.playing.value,
        )
    }

    private fun stopEngine() {
        activePlayerRequest.value = null
        controller.stop()
        PlaybackService.stop(getApplication())
        inPip.value = false
        recommendationJob?.cancel()
        playerRecommendations.value = LoadState(emptyList())
    }

    private fun handlePlaybackEnded() {
        if (autoAdvanceHandled) return
        val active = activePlayback ?: return
        val hasNext = active.playlist?.let { it.index < it.items.lastIndex } ?: (active.queue?.hasNext == true)
        if (!hasNext) return
        autoAdvanceHandled = true
        if (!playerNavigation.value.switching) {
            playNextEpisode()
        }
    }

    private fun currentOriginScreen(): Screen = when (playerOrigin) {
        PlayerOrigin.DETAILS -> details.value.item?.let { Screen.Details(it) } ?: Screen.Home
        PlayerOrigin.DOWNLOADS -> Screen.Downloads
        PlayerOrigin.YOU -> Screen.You
        PlayerOrigin.PLAYLIST -> playerReturnPlaylistId?.let { Screen.PlaylistDetail(it) } ?: Screen.You
        PlayerOrigin.PREVIOUS -> playerReturnScreen ?: Screen.Home
    }

    fun minimizePlayer() {
        if (activePlayerRequest.value == null) return
        if (screen.value !is Screen.Player) return
        screen.value = currentOriginScreen()
    }

    fun expandPlayer() {
        val request = activePlayerRequest.value ?: return
        screen.value = Screen.Player(request)
    }

    fun setPipMode(active: Boolean) {
        inPip.value = active
    }

    fun canEnterPictureInPicture(): Boolean =
        screen.value is Screen.Player &&
            activePlayerRequest.value != null &&
            controller.player.playbackState != Player.STATE_IDLE

    private suspend fun resolvePreparedPlayback(provider: String, mediaId: String): PreparedPlayback {
        val media = repository.details(provider, mediaId)
        val episodeQueue = if (media.isSeries) {
            val ordered = EpisodeNavigator.orderedEpisodes(media.seasons)
            if (ordered.isNotEmpty()) EpisodeQueue(media = media, episodes = ordered, index = 0) else null
        } else {
            null
        }
        val currentEpisode = episodeQueue?.current
        val seasonNumber = currentEpisode?.season ?: 0
        val episodeNumber = currentEpisode?.number ?: 0
        val releases = repository.releases(media.id.provider, media.id.value, seasonNumber, episodeNumber)
        if (releases.isEmpty()) error("No playable source is available for \"${media.title}\".")
        val release = releases.first()
        val source = repository.resolve(release)
        val captions = try {
            if (release.provider == "moviebox" && !release.resourceId.isNullOrBlank()) {
                repository.captions(
                    subjectId = media.id.value,
                    resourceId = release.resourceId,
                    siblingIds = media.siblingIds(),
                    season = seasonNumber,
                    episode = episodeNumber,
                )
            } else {
                emptyList()
            }
        } catch (_: Exception) {
            emptyList()
        }
        return PreparedPlayback(
            media = media,
            release = release,
            source = source,
            captions = captions,
            episodeQueue = episodeQueue,
        )
    }

    private fun buildPlaylistQueue(playlist: Playlist, index: Int): PlaylistQueue? {
        if (index !in playlist.items.indices) return null
        return PlaylistQueue(
            playlistId = playlist.id,
            playlistName = playlist.name,
            items = playlist.items,
            index = index,
        )
    }

    private fun onlineFreshEntry(prepared: PreparedPlayback, caption: SubtitleOption?): Pair<WatchHistoryEntry, WatchHistoryEntry?> {
        val fresh = onlineHistoryEntry(
            prepared.media,
            prepared.episodeQueue,
            prepared.release,
            caption?.name,
            prepared.source.sourceLabel,
        )
        val existing = if (incognito.value) null else WatchHistoryStore.find(fresh.key)
        return fresh to existing
    }

    private fun pickPlaylistCaption(prepared: PreparedPlayback, existing: WatchHistoryEntry?): SubtitleOption? {
        val captionIndex = EpisodeNavigator.pickCaptionIndex(prepared.captions, existing?.captionName)
        return prepared.captions.getOrNull(captionIndex)
    }

    fun playCatalogItem(item: CatalogItem) {
        titleActionsItem.value = null
        if (playlistOpeningKey.value != null) return
        val token = "catalog:${item.id.provider}:${item.id.value}"
        playlistOpeningKey.value = token
        val returnScreen = if (screen.value is Screen.Player) currentOriginScreen() else screen.value
        viewModelScope.launch {
            var pendingRelay: RelayInfo? = null
            try {
                val prepared = resolvePreparedPlayback(item.id.provider, item.id.value)
                val captionProbe = onlineFreshEntry(prepared, null).second
                val caption = pickPlaylistCaption(prepared, captionProbe)
                flushActiveProgress()
                previousRelay()?.let { repository.stopRelay(it) }
                currentRelaySession = null
                ExternalPlaybackService.stop(getApplication())
                val relay = repository.startRelay(prepared.source, caption?.url)
                pendingRelay = relay
                currentRelaySession = relay.sessionId
                pendingRelay = null
                playbackGeneration += 1
                val (fresh, existing) = onlineFreshEntry(prepared, caption)
                val initialPosition = existing?.let {
                    resumePositionMs(it.positionMs, it.durationMs, it.completed)
                } ?: 0L
                currentWatchEntry = if (incognito.value) {
                    null
                } else {
                    fresh.copy(
                        positionMs = initialPosition,
                        durationMs = existing?.durationMs ?: 0L,
                        completed = false,
                    )
                }
                lastWatchUiUpdateAt = 0L
                lastWatchPersistAt = 0L
                activePlayback = ActivePlayback(
                    queue = prepared.episodeQueue,
                    playlist = null,
                    release = prepared.release,
                    captionName = caption?.name,
                )
                playerOrigin = PlayerOrigin.PREVIOUS
                playerReturnScreen = returnScreen.takeUnless { it is Screen.Player } ?: Screen.Home
                playerReturnPlaylistId = null
                playerNavigation.value = PlayerNavigation()
                startEngine(
                    buildPlayerRequest(
                        title = prepared.media.title,
                        relay = relay,
                        caption = caption,
                        sourceLabel = prepared.source.sourceLabel,
                        queue = prepared.episodeQueue,
                        initialPositionMs = initialPosition,
                        media = prepared.media.id,
                    ),
                )
            } catch (e: Exception) {
                pendingRelay?.let { runCatching { repository.stopRelay(it.sessionId) } }
                emit(friendly(e))
            } finally {
                if (playlistOpeningKey.value == token) playlistOpeningKey.value = null
            }
        }
    }

    fun playPlaylist(playlistId: String) {
        playPlaylistAt(playlistId, 0, "$playlistId:all")
    }

    fun playPlaylistItem(playlistId: String, index: Int) {
        playPlaylistAt(playlistId, index, "$playlistId:$index")
    }

    private fun playPlaylistAt(playlistId: String, index: Int, token: String) {
        if (playlistOpeningKey.value != null) return
        val playlist = playlists.value.firstOrNull { it.id == playlistId } ?: return
        val item = playlist.items.getOrNull(index) ?: return
        val queue = buildPlaylistQueue(playlist, index) ?: return
        playlistOpeningKey.value = token
        viewModelScope.launch {
            var pendingRelay: RelayInfo? = null
            try {
                val prepared = resolvePreparedPlayback(item.provider, item.mediaId)
                val captionProbe = onlineFreshEntry(prepared, null).second
                val caption = pickPlaylistCaption(prepared, captionProbe)
                flushActiveProgress()
                previousRelay()?.let { repository.stopRelay(it) }
                currentRelaySession = null
                ExternalPlaybackService.stop(getApplication())
                val relay = repository.startRelay(prepared.source, caption?.url)
                pendingRelay = relay
                if (screen.value is Screen.Player) {
                    repository.stopRelay(relay.sessionId)
                    pendingRelay = null
                    return@launch
                }
                currentRelaySession = relay.sessionId
                pendingRelay = null
                playbackGeneration += 1
                val (fresh, existing) = onlineFreshEntry(prepared, caption)
                val initialPosition = existing?.let {
                    resumePositionMs(it.positionMs, it.durationMs, it.completed)
                } ?: 0L
                currentWatchEntry = if (incognito.value) {
                    null
                } else {
                    fresh.copy(
                        positionMs = initialPosition,
                        durationMs = existing?.durationMs ?: 0L,
                        completed = false,
                    )
                }
                lastWatchUiUpdateAt = 0L
                lastWatchPersistAt = 0L
                activePlayback = ActivePlayback(
                    queue = prepared.episodeQueue,
                    playlist = queue,
                    release = prepared.release,
                    captionName = caption?.name,
                )
                playerOrigin = PlayerOrigin.PLAYLIST
                playerReturnScreen = null
                playerReturnPlaylistId = playlistId
                playerNavigation.value = PlayerNavigation()
                startEngine(
                    buildPlayerRequest(
                        title = prepared.media.title,
                        relay = relay,
                        caption = caption,
                        sourceLabel = prepared.source.sourceLabel,
                        queue = prepared.episodeQueue,
                        playlist = queue,
                        initialPositionMs = initialPosition,
                        media = prepared.media.id,
                    ),
                )
            } catch (e: Exception) {
                pendingRelay?.let { runCatching { repository.stopRelay(it.sessionId) } }
                emit(friendly(e))
            } finally {
                if (playlistOpeningKey.value == token) playlistOpeningKey.value = null
            }
        }
    }

    private fun switchPlaylistItem(active: ActivePlayback, playlist: PlaylistQueue, direction: Int) {
        val targetIndex = playlist.index + direction
        val item = playlist.items.getOrNull(targetIndex) ?: return
        if (playerNavigation.value.switching) return
        flushActiveProgress()
        val generation = playbackGeneration
        playerNavigation.value = PlayerNavigation(switching = true, direction = direction)
        viewModelScope.launch {
            var pendingRelay: RelayInfo? = null
            try {
                val prepared = resolvePreparedPlayback(item.provider, item.mediaId)
                if (generation != playbackGeneration || screen.value !is Screen.Player) return@launch
                val captionProbe = onlineFreshEntry(prepared, null).second
                val caption = pickPlaylistCaption(prepared, captionProbe)
                val relay = repository.startRelay(prepared.source, caption?.url)
                pendingRelay = relay
                if (generation != playbackGeneration || screen.value !is Screen.Player) {
                    repository.stopRelay(relay.sessionId)
                    pendingRelay = null
                    return@launch
                }
                val oldSession = currentRelaySession
                currentRelaySession = relay.sessionId
                pendingRelay = null
                oldSession?.let { repository.stopRelay(it) }
                val nextQueue = playlist.copy(index = targetIndex)
                val (fresh, existing) = onlineFreshEntry(prepared, caption)
                val initialPosition = existing?.let {
                    resumePositionMs(it.positionMs, it.durationMs, it.completed)
                } ?: 0L
                currentWatchEntry = if (incognito.value) {
                    null
                } else {
                    fresh.copy(
                        positionMs = initialPosition,
                        durationMs = existing?.durationMs ?: 0L,
                        completed = false,
                    )
                }
                lastWatchUiUpdateAt = 0L
                lastWatchPersistAt = 0L
                activePlayback = ActivePlayback(
                    queue = prepared.episodeQueue,
                    playlist = nextQueue,
                    release = prepared.release,
                    captionName = caption?.name,
                )
                playerNavigation.value = PlayerNavigation()
                startEngine(
                    buildPlayerRequest(
                        title = prepared.media.title,
                        relay = relay,
                        caption = caption,
                        sourceLabel = prepared.source.sourceLabel,
                        queue = prepared.episodeQueue,
                        playlist = nextQueue,
                        initialPositionMs = initialPosition,
                        media = prepared.media.id,
                    ),
                )
            } catch (e: Exception) {
                pendingRelay?.let { runCatching { repository.stopRelay(it.sessionId) } }
                if (generation == playbackGeneration && screen.value is Screen.Player) {
                    playerNavigation.value = PlayerNavigation(
                        error = "Couldn't play ${item.title}: ${friendly(e)}",
                    )
                } else {
                    emit(friendly(e))
                }
            } finally {
                if (generation == playbackGeneration && playerNavigation.value.switching) {
                    playerNavigation.value = playerNavigation.value.copy(switching = false, direction = 0)
                }
            }
        }
    }

    fun toggleWatchlist(media: MediaDetails) {
        toggleWatchlistItem(media.asCatalogItem())
    }

    fun toggleWatchlistItem(item: CatalogItem) {
        val existing = watchlist.value.firstOrNull {
            it.provider == item.id.provider && it.mediaId == item.id.value
        }
        if (existing != null) {
            WatchlistStore.remove(existing.key)
            emit("Removed from Watchlist")
            return
        }
        val added = WatchlistStore.toggle(
            WatchlistItem(
                provider = item.id.provider,
                mediaId = item.id.value,
                title = item.title,
                mediaType = item.mediaType,
                year = item.year,
                posterUrl = item.posterUrl,
                addedAt = System.currentTimeMillis(),
            ),
        )
        if (added) emit("Added to Watchlist")
    }

    fun openTitleActions(item: CatalogItem) {
        titleActionsItem.value = item
    }

    fun dismissTitleActions() {
        titleActionsItem.value = null
    }

    fun requestAddToPlaylist(item: CatalogItem) {
        titleActionsItem.value = null
        addToPlaylistItem.value = item
    }

    fun dismissAddToPlaylist() {
        addToPlaylistItem.value = null
    }

    fun searchSimilar(item: CatalogItem) {
        titleActionsItem.value = null
        searchSuggestions.value = emptyList()
        selectTab(HomeTab.SEARCH)
        submitSearch(item.title)
    }

    private fun MediaDetails.asCatalogItem(): CatalogItem = CatalogItem(
        id = id,
        title = title,
        mediaType = mediaType,
        year = year,
        posterUrl = posterUrl,
        seasonCount = seasons.size.takeIf { it > 0 },
    )

    private fun playlistNameProblem(rawName: String, ignoreId: String? = null): String? {
        val name = normalizePlaylistName(rawName)
        return when {
            name.isEmpty() -> "Give your playlist a name."
            playlists.value.any { it.id != ignoreId && it.name.equals(name, ignoreCase = true) } ->
                "You already have a playlist with that name."
            else -> null
        }
    }

    fun createPlaylist(rawName: String, item: CatalogItem? = null): Boolean {
        playlistNameProblem(rawName)?.let {
            emit(it)
            return false
        }
        if (playlists.value.size >= MAX_PLAYLISTS) {
            emit("You have reached the playlist limit.")
            return false
        }
        val clean = normalizePlaylistName(rawName)
        val created = PlaylistStore.create(clean)
        if (created == null) {
            emit("Could not create that playlist.")
            return false
        }
        if (item != null) {
            PlaylistStore.setItem(created.id, PlaylistItem.fromCatalogItem(item), true)
            emit("Added \"${item.title}\" to \"${created.name}\"")
        } else {
            emit("Created \"${created.name}\"")
        }
        return true
    }

    fun renamePlaylist(playlistId: String, rawName: String): Boolean {
        playlistNameProblem(rawName, ignoreId = playlistId)?.let {
            emit(it)
            return false
        }
        val clean = normalizePlaylistName(rawName)
        if (!PlaylistStore.rename(playlistId, clean)) {
            emit("Could not rename that playlist.")
            return false
        }
        emit("Renamed playlist.")
        return true
    }

    fun deletePlaylist(playlist: Playlist) {
        if (!PlaylistStore.delete(playlist.id)) return
        if (screen.value == Screen.PlaylistDetail(playlist.id)) {
            activeTab.value = HomeTab.YOU
            screen.value = Screen.Playlists
        }
        emit("Deleted \"${playlist.name}\"")
    }

    fun setPlaylistMembership(playlistId: String, item: CatalogItem, included: Boolean) {
        val playlist = playlists.value.firstOrNull { it.id == playlistId } ?: return
        val changed = PlaylistStore.setItem(playlistId, PlaylistItem.fromCatalogItem(item), included)
        if (!changed) return
        emit(
            if (included) {
                "Added \"${item.title}\" to \"${playlist.name}\""
            } else {
                "Removed \"${item.title}\" from \"${playlist.name}\""
            },
        )
    }

    fun removePlaylistItem(playlistId: String, item: PlaylistItem) {
        if (PlaylistStore.setItem(playlistId, item, false)) {
            val playlist = playlists.value.firstOrNull { it.id == playlistId }
            emit("Removed \"${item.title}\"${playlist?.let { " from \"${it.name}\"" } ?: ""}")
        }
    }

    fun removeWatchlistItem(item: WatchlistItem) {
        WatchlistStore.remove(item.key)
        emit("Removed from Watchlist")
    }

    fun openWatchlistItem(item: WatchlistItem) {
        openDetails(item.toCatalogItem())
    }

    fun removeWatchHistory(entry: WatchHistoryEntry) {
        if (currentWatchEntry?.key == entry.key) currentWatchEntry = null
        WatchHistoryStore.remove(entry.key)
    }

    fun clearWatchHistory() {
        if (screen.value is Screen.Player) currentWatchEntry = null
        WatchHistoryStore.clear()
    }

    private fun onlineHistoryEntry(
        media: MediaDetails,
        queue: EpisodeQueue?,
        release: Release,
        captionName: String?,
        sourceLabel: String,
    ): WatchHistoryEntry {
        val current = queue?.current
        return WatchHistoryEntry(
            key = WatchHistoryEntry.onlineKey(
                media.id.provider,
                media.id.value,
                current?.season,
                current?.number,
            ),
            provider = media.id.provider,
            mediaId = media.id.value,
            title = media.title,
            mediaType = media.mediaType,
            year = media.year,
            posterUrl = media.posterUrl,
            season = current?.season,
            episode = current?.number,
            episodeTitle = current?.title,
            positionMs = 0L,
            durationMs = 0L,
            updatedAt = System.currentTimeMillis(),
            completed = false,
            releaseJson = releaseToJson(release).toString(),
            captionName = captionName,
            sourceLabel = sourceLabel,
            offlineDownloadId = null,
        )
    }

    private fun offlineHistoryEntry(item: DownloadItem): WatchHistoryEntry {
        val release = runCatching { parseRelease(JSONObject(item.releaseJson)) }.getOrNull()
        return WatchHistoryEntry(
            key = WatchHistoryEntry.offlineKey(item.id),
            provider = "offline",
            mediaId = item.id,
            title = item.title,
            mediaType = if (release?.season != null) "series" else "movie",
            year = null,
            posterUrl = item.posterUrl,
            season = release?.season,
            episode = release?.episode,
            episodeTitle = null,
            positionMs = 0L,
            durationMs = 0L,
            updatedAt = System.currentTimeMillis(),
            completed = false,
            releaseJson = item.releaseJson,
            captionName = null,
            sourceLabel = "Offline · ${item.quality}",
            offlineDownloadId = item.id,
        )
    }

    fun onPlaybackProgress(
        positionMs: Long,
        durationMs: Long,
        ended: Boolean = false,
        persistNow: Boolean = false,
    ) {
        if (incognito.value) return
        val base = currentWatchEntry ?: return
        val now = System.currentTimeMillis()
        val duration = if (durationMs > 0L) durationMs else base.durationMs
        val completed = ended || isWatchCompleted(positionMs, duration)
        if (!completed && positionMs < 1_000L) return
        if (!ended && !completed && base.completed && positionMs <= 1_500L) return
        val finalPosition = if (completed && duration > 0L) duration else positionMs.coerceAtLeast(0L)
        val updated = base.copy(
            positionMs = finalPosition,
            durationMs = duration,
            updatedAt = now,
            completed = completed,
        )
        currentWatchEntry = updated
        if (persistNow || completed || now - lastWatchUiUpdateAt >= 1_000L) {
            val persist = persistNow || completed || now - lastWatchPersistAt >= 1_000L
            WatchHistoryStore.upsert(updated, persist = persist)
            lastWatchUiUpdateAt = now
            if (persist) lastWatchPersistAt = now
        }
    }

    private fun flushActiveProgress(ended: Boolean = false, persist: Boolean = true) {
        if (incognito.value) return
        val base = currentWatchEntry ?: return
        if (!ended && !base.completed && base.positionMs < 1_000L) return
        val now = System.currentTimeMillis()
        val completed = ended || base.completed
        val finalPosition = if (completed && base.durationMs > 0L) base.durationMs else base.positionMs
        val updated = base.copy(
            positionMs = finalPosition,
            updatedAt = now,
            completed = completed,
        )
        currentWatchEntry = updated
        WatchHistoryStore.upsert(updated, persist = persist)
        lastWatchUiUpdateAt = now
        if (persist) lastWatchPersistAt = now
    }

    fun resumeWatchEntry(entry: WatchHistoryEntry) {
        if (resumingWatchKey.value != null) return
        if (entry.isOffline) {
            val downloadId = entry.offlineDownloadId ?: return
            val item = DownloadStore.find(downloadId)
            if (item == null || !File(item.filePath).isFile) {
                WatchHistoryStore.remove(entry.key)
                emit("That offline video is no longer on this device.")
                return
            }
            startOfflinePlayback(item, PlayerOrigin.YOU)
            return
        }
        resumingWatchKey.value = entry.key
        viewModelScope.launch {
            var pendingRelay: RelayInfo? = null
            try {
                val media = repository.details(entry.provider, entry.mediaId)
                val seasonNumber = entry.season ?: 0
                val episodeNumber = entry.episode ?: 0
                val releases = repository.releases(
                    entry.provider,
                    entry.mediaId,
                    seasonNumber,
                    episodeNumber,
                )
                if (releases.isEmpty()) error("No playable source is available.")
                val preferred = entry.releaseJson?.let {
                    runCatching { parseRelease(JSONObject(it)) }.getOrNull()
                }
                val releaseIndex = EpisodeNavigator.pickReleaseIndex(releases, preferred)
                val release = releases.getOrNull(releaseIndex.coerceAtLeast(0))
                    ?: error("No playable source is available.")
                val source = repository.resolve(release)
                val captions = try {
                    if (release.provider == "moviebox" && !release.resourceId.isNullOrBlank()) {
                        repository.captions(
                            subjectId = media.id.value,
                            resourceId = release.resourceId,
                            siblingIds = media.siblingIds(),
                            season = seasonNumber,
                            episode = episodeNumber,
                        )
                    } else {
                        emptyList()
                    }
                } catch (_: Exception) {
                    emptyList()
                }
                val captionIndex = EpisodeNavigator.pickCaptionIndex(captions, entry.captionName)
                val caption = captions.getOrNull(captionIndex)
                val queue = if (media.isSeries && entry.season != null && entry.episode != null) {
                    EpisodeNavigator.queueFor(media, entry.season, entry.episode)
                } else {
                    null
                }
                if (screen.value !is Screen.You && screen.value !is Screen.WatchHistory) return@launch
                previousRelay()?.let { repository.stopRelay(it) }
                currentRelaySession = null
                ExternalPlaybackService.stop(getApplication())
                val relay = repository.startRelay(source, caption?.url)
                pendingRelay = relay
                currentRelaySession = relay.sessionId
                pendingRelay = null
                playbackGeneration += 1
                val fresh = onlineHistoryEntry(media, queue, release, caption?.name, source.sourceLabel)
                val existing = WatchHistoryStore.find(fresh.key) ?: entry
                val initialPosition = resumePositionMs(
                    existing.positionMs,
                    existing.durationMs,
                    existing.completed,
                )
                currentWatchEntry = if (incognito.value) {
                    null
                } else {
                    fresh.copy(
                        positionMs = initialPosition,
                        durationMs = existing.durationMs,
                        completed = false,
                    )
                }
                lastWatchUiUpdateAt = 0L
                lastWatchPersistAt = 0L
                activePlayback = ActivePlayback(
                    queue = queue,
                    release = release,
                    captionName = caption?.name,
                )
                playerOrigin = PlayerOrigin.YOU
                playerReturnScreen = null
                playerReturnPlaylistId = null
                playerNavigation.value = PlayerNavigation()
                resumingWatchKey.value = null
                startEngine(
                    buildPlayerRequest(
                        title = media.title,
                        relay = relay,
                        caption = caption,
                        sourceLabel = source.sourceLabel,
                        queue = queue,
                        initialPositionMs = initialPosition,
                        media = media.id,
                    ),
                )
            } catch (e: Exception) {
                pendingRelay?.let { runCatching { repository.stopRelay(it.sessionId) } }
                emit(friendly(e))
            } finally {
                resumingWatchKey.value = null
            }
        }
    }

    fun playSelectedRelease() {
        val state = details.value
        if (state.resolving) return
        val loaded = state.details ?: return
        val release = state.releases.getOrNull(state.selectedRelease) ?: return
        val season = loaded.seasons.getOrNull(state.seasonIndex)
        val episode = season?.episodes?.getOrNull(state.episodeIndex)
        val queue = if (loaded.isSeries && season != null && episode != null) {
            EpisodeNavigator.queueFor(loaded, season.number, episode.number)
        } else {
            null
        }
        details.value = state.copy(resolving = true)
        viewModelScope.launch {
            try {
                val source = repository.resolve(release)
                val captions = try {
                    if (release.provider == "moviebox" && !release.resourceId.isNullOrBlank()) {
                        repository.captions(
                            subjectId = loaded.id.value,
                            resourceId = release.resourceId,
                            siblingIds = loaded.siblingIds(),
                            season = season?.number ?: 0,
                            episode = episode?.number ?: 0,
                        )
                    } else {
                        emptyList()
                    }
                } catch (_: Exception) {
                    emptyList()
                }
                pendingPlayback.value = PendingPlayback(
                    title = loaded.title,
                    filename = release.filename,
                    release = release,
                    source = source,
                    captions = captions,
                    queue = queue,
                    media = loaded,
                )
            } catch (e: Exception) {
                emit(friendly(e))
            } finally {
                details.value = details.value.copy(resolving = false)
            }
        }
    }

    fun chooseCaption(index: Int) {
        pendingPlayback.value = pendingPlayback.value?.copy(selectedCaption = index)
    }

    fun cancelPendingPlayback() {
        pendingPlayback.value = null
    }

    fun confirmPlayback() {
        val pending = pendingPlayback.value ?: return
        pendingPlayback.value = null
        viewModelScope.launch {
            try {
                val caption = pending.captions.getOrNull(pending.selectedCaption)
                flushActiveProgress()
                previousRelay()?.let { repository.stopRelay(it) }
                currentRelaySession = null
                ExternalPlaybackService.stop(getApplication())
                val relay = repository.startRelay(pending.source, caption?.url)
                currentRelaySession = relay.sessionId
                playbackGeneration += 1
                val fresh = onlineHistoryEntry(
                    pending.media,
                    pending.queue,
                    pending.release,
                    caption?.name,
                    pending.source.sourceLabel,
                )
                val existing = if (incognito.value) null else WatchHistoryStore.find(fresh.key)
                val initialPosition = existing?.let {
                    resumePositionMs(it.positionMs, it.durationMs, it.completed)
                } ?: 0L
                currentWatchEntry = if (incognito.value) {
                    null
                } else {
                    fresh.copy(
                        positionMs = initialPosition,
                        durationMs = existing?.durationMs ?: 0L,
                        completed = false,
                    )
                }
                lastWatchUiUpdateAt = 0L
                lastWatchPersistAt = 0L
                playerOrigin = PlayerOrigin.DETAILS
                playerReturnScreen = null
                playerReturnPlaylistId = null
                activePlayback = ActivePlayback(
                    queue = pending.queue,
                    release = pending.release,
                    captionName = caption?.name,
                )
                playerNavigation.value = PlayerNavigation()
                startEngine(
                    buildPlayerRequest(
                        title = pending.title,
                        relay = relay,
                        caption = caption,
                        sourceLabel = pending.source.sourceLabel,
                        queue = pending.queue,
                        initialPositionMs = initialPosition,
                        media = pending.media.id,
                    ),
                )
            } catch (e: Exception) {
                emit(friendly(e))
            }
        }
    }

    fun playPreviousEpisode() {
        switchPlayback(-1)
    }

    fun playNextEpisode() {
        switchPlayback(1)
    }

    fun playEpisode(season: Int, episode: Int) {
        val active = activePlayback ?: return
        val queue = active.queue ?: return
        val targetIndex = queue.episodes.indexOfFirst {
            it.season == season && it.number == episode
        }
        if (targetIndex < 0 || targetIndex == queue.index) return
        switchEpisodeTo(queue, active, targetIndex)
    }

    private fun switchPlayback(direction: Int) {
        val active = activePlayback ?: return
        val playlist = active.playlist
        if (playlist != null) {
            switchPlaylistItem(active, playlist, direction)
            return
        }
        switchEpisode(direction)
    }

    fun dismissPlayerNavigationError() {
        playerNavigation.value = playerNavigation.value.copy(error = null)
    }

    private fun switchEpisode(direction: Int) {
        val active = activePlayback ?: return
        val queue = active.queue ?: return
        val targetIndex = queue.index + direction
        if (targetIndex !in queue.episodes.indices) return
        switchEpisodeTo(queue, active, targetIndex)
    }

    private fun switchEpisodeTo(queue: EpisodeQueue, active: ActivePlayback, targetIndex: Int) {
        if (playerNavigation.value.switching) return
        val target = queue.episodes.getOrNull(targetIndex) ?: return
        if (targetIndex == queue.index) return
        val direction = if (targetIndex > queue.index) 1 else -1
        flushActiveProgress()
        val generation = playbackGeneration
        playerNavigation.value = PlayerNavigation(switching = true, direction = direction)
        viewModelScope.launch {
            var pendingRelay: RelayInfo? = null
            try {
                val releases = repository.releases(
                    queue.media.id.provider,
                    queue.media.id.value,
                    target.season,
                    target.number,
                )
                val releaseIndex = EpisodeNavigator.pickReleaseIndex(releases, active.release)
                if (releaseIndex < 0) {
                    error("No playable source is available.")
                }
                val release = releases[releaseIndex]
                val source = repository.resolve(release)
                val captions = try {
                    if (release.provider == "moviebox" && !release.resourceId.isNullOrBlank()) {
                        repository.captions(
                            subjectId = queue.media.id.value,
                            resourceId = release.resourceId,
                            siblingIds = queue.media.siblingIds(),
                            season = target.season,
                            episode = target.number,
                        )
                    } else {
                        emptyList()
                    }
                } catch (_: Exception) {
                    emptyList()
                }
                val captionIndex = EpisodeNavigator.pickCaptionIndex(captions, active.captionName)
                val caption = captions.getOrNull(captionIndex)
                if (generation != playbackGeneration || screen.value !is Screen.Player) return@launch
                val relay = repository.startRelay(source, caption?.url)
                pendingRelay = relay
                if (generation != playbackGeneration || screen.value !is Screen.Player) {
                    repository.stopRelay(relay.sessionId)
                    pendingRelay = null
                    return@launch
                }
                val oldSession = currentRelaySession
                currentRelaySession = relay.sessionId
                pendingRelay = null
                oldSession?.let { repository.stopRelay(it) }
                val nextQueue = queue.copy(index = targetIndex)
                val fresh = onlineHistoryEntry(
                    queue.media,
                    nextQueue,
                    release,
                    caption?.name,
                    source.sourceLabel,
                )
                val existing = if (incognito.value) null else WatchHistoryStore.find(fresh.key)
                val initialPosition = existing?.let {
                    resumePositionMs(it.positionMs, it.durationMs, it.completed)
                } ?: 0L
                currentWatchEntry = if (incognito.value) {
                    null
                } else {
                    fresh.copy(
                        positionMs = initialPosition,
                        durationMs = existing?.durationMs ?: 0L,
                        completed = false,
                    )
                }
                lastWatchUiUpdateAt = 0L
                lastWatchPersistAt = 0L
                activePlayback = ActivePlayback(
                    queue = nextQueue,
                    playlist = active.playlist,
                    release = release,
                    captionName = active.captionName,
                )
                syncDetailsToEpisode(queue.media, target)
                playerNavigation.value = PlayerNavigation()
                startEngine(
                    buildPlayerRequest(
                        title = queue.media.title,
                        relay = relay,
                        caption = caption,
                        sourceLabel = source.sourceLabel,
                        queue = nextQueue,
                        initialPositionMs = initialPosition,
                        media = queue.media.id,
                    ),
                )
            } catch (e: Exception) {
                pendingRelay?.let { runCatching { repository.stopRelay(it.sessionId) } }
                if (generation == playbackGeneration && screen.value is Screen.Player) {
                    playerNavigation.value = PlayerNavigation(
                        error = "Couldn't play ${EpisodeNavigator.episodeLabel(target)}: ${friendly(e)}",
                    )
                } else {
                    emit(friendly(e))
                }
            } finally {
                if (generation == playbackGeneration && playerNavigation.value.switching) {
                    playerNavigation.value = playerNavigation.value.copy(switching = false, direction = 0)
                }
            }
        }
    }

    private fun buildPlayerRequest(
        title: String,
        relay: RelayInfo,
        caption: SubtitleOption?,
        sourceLabel: String,
        queue: EpisodeQueue?,
        playlist: PlaylistQueue? = null,
        initialPositionMs: Long = 0L,
        media: MediaId? = null,
    ): PlayerRequest {
        val current = queue?.current
        val hasPrevious = if (playlist != null) playlist.index > 0 else queue?.hasPrevious == true
        val hasNext = if (playlist != null) playlist.index < playlist.items.lastIndex else queue?.hasNext == true
        return PlayerRequest(
            title = title,
            streamUrl = relay.url,
            subtitleUrl = relay.subtitleUrl,
            subtitleMimeType = subtitleMimeType(caption),
            subtitleName = caption?.name,
            sourceLabel = sourceLabel,
            episodeLabel = current?.let(EpisodeNavigator::episodeLabel),
            hasPrevious = hasPrevious,
            hasNext = hasNext,
            initialPositionMs = initialPositionMs,
            mediaProvider = media?.provider,
            mediaId = media?.value,
            seasons = queue?.media?.seasons.orEmpty(),
            seasonNumber = current?.season,
            episodeNumber = current?.number,
        )
    }

    private fun syncDetailsToEpisode(media: MediaDetails, target: Episode) {
        val state = details.value
        val loaded = state.details ?: return
        if (loaded.id != media.id) return
        val seasonIndex = loaded.seasons.indexOfFirst { it.number == target.season }
        if (seasonIndex < 0) return
        val episodeIndex = loaded.seasons[seasonIndex].episodes.indexOfFirst { it.number == target.number }
        if (episodeIndex < 0) return
        if (state.seasonIndex == seasonIndex && state.episodeIndex == episodeIndex) return
        details.value = state.copy(
            seasonIndex = seasonIndex,
            episodeIndex = episodeIndex,
            selectedRelease = 0,
        )
        loadReleases()
    }

    /**
     * Starts the relay, protects it with a foreground service, then hands its
     * loopback URL to the system chooser. Progress cannot be tracked reliably
     * once an external player owns playback.
     */
    fun openInExternalPlayer() {
        val pending = pendingPlayback.value ?: return
        pendingPlayback.value = null
        viewModelScope.launch {
            try {
                previousRelay()?.let { repository.stopRelay(it) }
                ExternalPlaybackService.stop(getApplication())
                val relay = repository.startRelay(pending.source, null)
                currentRelaySession = relay.sessionId
                ExternalPlaybackService.start(getApplication(), relay.sessionId, pending.title)
                _externalPlayback.emit(
                    ExternalPlaybackRequest(
                        title = pending.title,
                        url = relay.url,
                        sourceLabel = pending.source.sourceLabel,
                    ),
                )
            } catch (e: Exception) {
                ExternalPlaybackService.stop(getApplication())
                emit(friendly(e))
            }
        }
    }

    fun downloadSelectedRelease() {
        val state = details.value
        if (state.resolving) return
        val loaded = state.details ?: return
        val release = state.releases.getOrNull(state.selectedRelease) ?: return
        val season = loaded.seasons.getOrNull(state.seasonIndex)
        val episode = season?.episodes?.getOrNull(state.episodeIndex)
        details.value = state.copy(resolving = true)
        viewModelScope.launch {
            try {
                val source = repository.resolveDownload(release)
                val captions = try {
                    if (release.provider == "moviebox" && !release.resourceId.isNullOrBlank()) {
                        repository.captions(
                            subjectId = loaded.id.value,
                            resourceId = release.resourceId,
                            siblingIds = loaded.siblingIds(),
                            season = season?.number ?: 0,
                            episode = episode?.number ?: 0,
                        )
                    } else {
                        emptyList()
                    }
                } catch (_: Exception) {
                    emptyList()
                }
                enqueueDownload(
                    title = loaded.title,
                    posterUrl = loaded.posterUrl,
                    release = release,
                    source = source,
                    caption = captions.firstOrNull(),
                )
            } catch (e: Exception) {
                emit(friendly(e))
            } finally {
                details.value = details.value.copy(resolving = false)
            }
        }
    }

    fun downloadPendingPlayback() {
        val pending = pendingPlayback.value ?: return
        pendingPlayback.value = null
        val posterUrl = details.value.details?.posterUrl
        viewModelScope.launch {
            try {
                val source = repository.resolveDownload(pending.release)
                enqueueDownload(
                    title = pending.title,
                    posterUrl = posterUrl,
                    release = pending.release,
                    source = source,
                    caption = pending.captions.getOrNull(pending.selectedCaption),
                )
            } catch (e: Exception) {
                emit(friendly(e))
            }
        }
    }

    private fun enqueueDownload(
        title: String,
        posterUrl: String?,
        release: Release,
        source: PlaybackSource,
        caption: SubtitleOption?,
    ) {
        val app = getApplication<Application>()
        val directory = DownloadPaths.libraryDir(app)
        val fileName = DownloadPaths.fileNameFor(release, title)
        val destination = File(directory, fileName).absolutePath
        val existing = DownloadStore.items.value.firstOrNull { it.filePath == destination }
        if (existing != null) {
            when {
                existing.state == DownloadState.COMPLETED && File(destination).isFile -> {
                    emit("\"$title\" is already saved offline.")
                    return
                }
                existing.state != DownloadState.FAILED -> {
                    emit("\"$title\" is already in Downloads.")
                    return
                }
                else -> DownloadStore.remove(existing.id)
            }
        }
        val subtitleUrl = caption?.url?.takeIf { it.isNotBlank() }
        val item = DownloadItem(
            id = UUID.randomUUID().toString(),
            title = title,
            fileName = fileName,
            filePath = destination,
            posterUrl = posterUrl,
            quality = release.displayQuality,
            releaseJson = releaseToJson(release).toString(),
            downloadUrl = source.url,
            headers = source.headers,
            maxHeight = source.maxHeight,
            subtitleUrl = subtitleUrl,
            subtitlePath = subtitleUrl?.let { DownloadPaths.subtitlePathFor(destination, it) },
            state = DownloadState.QUEUED,
        )
        DownloadStore.add(item)
        DownloadService.start(app, item.id)
        emit("Added \"$title\" to Downloads")
    }

    fun pauseDownload(item: DownloadItem) {
        if (item.state == DownloadState.QUEUED) {
            DownloadStore.markPaused(item.id)
        } else if (item.state == DownloadState.DOWNLOADING || item.state == DownloadState.PAUSING) {
            DownloadService.pause(getApplication(), item.id)
        }
    }

    fun resumeDownload(item: DownloadItem) {
        if (item.state != DownloadState.PAUSED && item.state != DownloadState.FAILED) return
        DownloadStore.markQueued(item.id, refreshSource = true)
        DownloadService.resume(getApplication(), item.id)
    }

    fun cancelDownload(item: DownloadItem) {
        if (item.state == DownloadState.DOWNLOADING || item.state == DownloadState.PAUSING ||
            item.state == DownloadState.QUEUED
        ) {
            DownloadService.cancel(getApplication(), item.id)
        } else {
            deleteDownload(item)
        }
    }

    fun deleteDownload(item: DownloadItem) {
        if (item.state == DownloadState.DOWNLOADING || item.state == DownloadState.PAUSING ||
            item.state == DownloadState.QUEUED
        ) {
            DownloadService.cancel(getApplication(), item.id)
            return
        }
        viewModelScope.launch {
            withContext(Dispatchers.IO) {
                runCatching { repository.removeDownload(item.id) }
                deleteDownloadFiles(item)
            }
            DownloadStore.remove(item.id)
            WatchHistoryStore.removeOffline(item.id)
        }
    }

    fun playDownloaded(item: DownloadItem) {
        startOfflinePlayback(item, PlayerOrigin.DOWNLOADS)
    }

    private fun startOfflinePlayback(item: DownloadItem, origin: PlayerOrigin) {
        val file = File(item.filePath)
        if (!file.isFile) {
            emit("That offline file is no longer on this device.")
            return
        }
        val subtitleFile = item.subtitlePath?.let(::File)?.takeIf { it.isFile }
        flushActiveProgress()
        val fresh = offlineHistoryEntry(item)
        val existing = if (incognito.value) null else WatchHistoryStore.find(fresh.key)
        val initialPosition = existing?.let {
            resumePositionMs(it.positionMs, it.durationMs, it.completed)
        } ?: 0L
        playbackGeneration += 1
        currentWatchEntry = if (incognito.value) {
            null
        } else {
            fresh.copy(
                positionMs = initialPosition,
                durationMs = existing?.durationMs ?: 0L,
                completed = false,
            )
        }
        lastWatchUiUpdateAt = 0L
        lastWatchPersistAt = 0L
        activePlayback = null
        playerOrigin = origin
        playerReturnScreen = null
        playerReturnPlaylistId = null
        playerNavigation.value = PlayerNavigation()
        startEngine(
            PlayerRequest(
                title = item.title,
                streamUrl = Uri.fromFile(file).toString(),
                subtitleUrl = subtitleFile?.let { Uri.fromFile(it).toString() },
                subtitleMimeType = DownloadPaths.subtitleMimeForPath(subtitleFile?.absolutePath),
                subtitleName = subtitleFile?.name,
                sourceLabel = "Offline · ${item.quality}",
                initialPositionMs = initialPosition,
                mediaProvider = "offline",
                mediaId = item.id,
            ),
        )
    }

    fun openDownloadInExternalPlayer(item: DownloadItem) {
        val app = getApplication<Application>()
        val file = File(item.filePath)
        if (!file.isFile) {
            emit("That offline file is no longer on this device.")
            return
        }
        try {
            val uri = FileProvider.getUriForFile(app, "${BuildConfig.APPLICATION_ID}.downloads", file)
            val intent = Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(uri, "video/mp4")
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                putExtra("title", item.title)
            }
            app.startActivity(
                Intent.createChooser(intent, "Play with").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
            )
        } catch (_: ActivityNotFoundException) {
            emit("No app on this device can open this video. Install VLC or another player.")
        } catch (e: Exception) {
            emit("Could not open a player: ${friendly(e)}")
        }
    }

    fun exportDownload(item: DownloadItem) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) {
            emit("Choose where to save the exported file.")
            return
        }
        val app = getApplication<Application>()
        viewModelScope.launch {
            try {
                withContext(Dispatchers.IO) {
                    DownloadExporter.exportToMovies(app, File(item.filePath), item.fileName)
                }
                emit("Exported to Movies/Reelweft")
            } catch (e: Exception) {
                emit("Export failed: ${friendly(e)}")
            }
        }
    }

    fun exportDownloadToUri(item: DownloadItem, uri: Uri?) {
        if (uri == null) return
        val app = getApplication<Application>()
        viewModelScope.launch {
            try {
                withContext(Dispatchers.IO) {
                    DownloadExporter.copyToUri(app, File(item.filePath), uri)
                }
                emit("Exported \"${item.fileName}\"")
            } catch (e: Exception) {
                emit("Export failed: ${friendly(e)}")
            }
        }
    }

    private fun deleteDownloadFiles(item: DownloadItem) {
        runCatching { File(item.filePath).delete() }
        runCatching { File("${item.filePath}.part").delete() }
        runCatching { File("${item.filePath}.part.json").delete() }
        runCatching { File("${item.filePath}.part.lock").delete() }
        item.subtitlePath?.let { runCatching { File(it).delete() } }
    }

    private fun previousRelay(): String? = currentRelaySession

    fun closePlayer() {
        val wasOnPlayer = screen.value is Screen.Player
        flushActiveProgress()
        currentWatchEntry = null
        playbackGeneration += 1
        activePlayback = null
        autoAdvanceHandled = false
        playerNavigation.value = PlayerNavigation()
        val nextScreen = currentOriginScreen()
        playerReturnScreen = null
        playerReturnPlaylistId = null
        stopEngine()
        val session = currentRelaySession
        currentRelaySession = null
        if (session != null) {
            viewModelScope.launch { repository.stopRelay(session) }
        }
        if (wasOnPlayer) {
            screen.value = nextScreen
        }
    }

    fun checkForUpdates(manual: Boolean = true) {
        val current = updateUi.value
        if (current.checking || current.downloading || current.installing) return
        val channel = updateChannel.value
        updateUi.value = current.copy(checking = true, message = null)
        viewModelScope.launch {
            try {
                val info = updates.checkForUpdate(channel)
                if (updateChannel.value != channel) return@launch
                val existing = if (info != null) updates.verifiedCachedApk(info) else null
                updateUi.value = updateUi.value.copy(
                    info = info,
                    checking = false,
                    downloadedApk = existing,
                    message = when {
                        info != null -> null
                        manual -> noUpdateMessage(channel)
                        else -> null
                    },
                )
            } catch (e: Exception) {
                if (updateChannel.value != channel) return@launch
                updateUi.value = updateUi.value.copy(
                    checking = false,
                    message = if (manual) "Could not check for updates: ${friendly(e)}" else null,
                )
            }
        }
    }

    private fun noUpdateMessage(channel: UpdateChannel): String = when {
        channel == UpdateChannel.STABLE && BuildConfig.VERSION_NAME.contains("-dev.") ->
            "This dev build is newer than the latest stable release. Android can't install an older build over a newer one, so Stable will work once a newer stable release is published."
        channel == UpdateChannel.STABLE -> "You're on the latest stable build."
        else -> "You're on the latest development build."
    }

    fun downloadOrInstallUpdate() {
        val state = updateUi.value
        val info = state.info ?: return
        if (state.downloading || state.installing) return
        updateUi.value = state.copy(message = null)
        viewModelScope.launch {
            val existing = updates.verifiedCachedApk(info)
            if (existing != null) {
                updateUi.value = updateUi.value.copy(downloadedApk = existing)
                installDownloaded(existing)
                return@launch
            }
            updateUi.value = updateUi.value.copy(
                downloading = true,
                downloadedApk = null,
                progress = 0f,
                message = null,
            )
            try {
                val apk = updates.download(info) { progress ->
                    updateUi.value = updateUi.value.copy(progress = progress)
                }
                updateUi.value = updateUi.value.copy(
                    downloading = false,
                    downloadedApk = apk,
                    progress = 1f,
                )
                installDownloaded(apk)
            } catch (e: Exception) {
                updateUi.value = updateUi.value.copy(
                    downloading = false,
                    message = "Could not download the update: ${friendly(e)}",
                )
            }
        }
    }

    private fun installDownloaded(apk: File) {
        if (updateUi.value.installing) return
        if (!updates.canInstallPackages()) {
            updateUi.value = updateUi.value.copy(
                message = "Allow \"Install unknown apps\" for Reelweft, then tap Install again.",
            )
            updates.openInstallPermissionSettings()
            return
        }
        updateUi.value = updateUi.value.copy(installing = true, message = "Opening Android's installer…")
        viewModelScope.launch {
            var lastError: Exception? = null
            for (attempt in 0 until 2) {
                try {
                    val info = updateUi.value.info
                    val verified = if (info != null) {
                        updates.verifiedCachedApk(info)
                    } else {
                        apk.takeIf { it.isFile }
                    }
                    if (verified == null) {
                        updateUi.value = updateUi.value.copy(
                            installing = false,
                            downloadedApk = null,
                            message = "The update package is missing or changed. Check for updates again.",
                        )
                        return@launch
                    }
                    updates.install(verified)
                    updateUi.value = updateUi.value.copy(
                        installing = false,
                        downloadedApk = verified,
                        message = "Confirm the install in Android's dialog.",
                    )
                    return@launch
                } catch (e: Exception) {
                    lastError = e
                    if (attempt == 0) delay(500)
                }
            }
            updateUi.value = updateUi.value.copy(
                installing = false,
                message = "Could not open the installer: ${friendly(lastError ?: Exception("unknown error"))}",
            )
        }
    }

    private fun subtitleMimeType(caption: SubtitleOption?): String? {
        if (caption == null) return null
        val path = caption.url.substringBefore('?').substringBefore('#').lowercase()
        return when {
            path.endsWith(".vtt") -> "text/vtt"
            path.endsWith(".srt") -> "application/x-subrip"
            path.endsWith(".ass") || path.endsWith(".ssa") -> "text/x-ssa"
            path.endsWith(".ttml") || path.endsWith(".xml") -> "application/ttml+xml"
            else -> "text/vtt"
        }
    }

    private fun friendly(error: Throwable): String =
        error.message?.takeIf { it.isNotBlank() } ?: "Something went wrong. Try again."

    override fun onCleared() {
        runCatching { flushActiveProgress() }
        runCatching { controller.stop() }
        runCatching { controller.release() }
        if (PlaybackRuntime.controller === controller) {
            PlaybackRuntime.controller = null
        }
        if (PlaybackRuntime.onStopRequested != null) {
            PlaybackRuntime.onStopRequested = null
        }
        runCatching { PlaybackService.stop(getApplication()) }
        currentRelaySession?.let { session ->
            CoroutineScope(Dispatchers.IO).launch { repository.stopRelay(session) }
        }
        super.onCleared()
    }
}
