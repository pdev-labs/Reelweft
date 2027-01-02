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
import com.reelweft.data.BackupCodec
import com.reelweft.data.BackupData
import com.reelweft.data.CatalogItem
import com.reelweft.data.CustomProvider
import com.reelweft.data.Episode
import com.reelweft.data.EpisodeNavigator
import com.reelweft.data.EpisodeQueue
import com.reelweft.data.HomeFeedStore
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
import com.reelweft.data.providerOptions
import com.reelweft.data.PlaybackSource
import com.reelweft.data.RelayInfo
import com.reelweft.data.TutorialStore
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
import com.reelweft.download.groupDownloadsByTitle
import com.reelweft.download.DownloadPaths
import com.reelweft.download.DownloadPreferences
import com.reelweft.download.DownloadPreferencesStore
import com.reelweft.download.DownloadService
import com.reelweft.download.DownloadState
import com.reelweft.download.DownloadStore
import com.reelweft.download.downloadGroupTitle
import com.reelweft.player.ExternalPlaybackService
import com.reelweft.player.PlaybackController
import com.reelweft.player.PlaybackRuntime
import com.reelweft.player.PlaybackService
import com.reelweft.player.PlayerPreferences
import com.reelweft.player.PlayerPreferencesStore
import com.reelweft.update.UpdateChannel
import com.reelweft.update.UpdateChannelStore
import com.reelweft.update.UpdateInfo
import com.reelweft.update.UpdateManager
import com.reelweft.ui.theme.AppearanceSettings
import com.reelweft.ui.theme.MiniPlayerStyle
import com.reelweft.ui.theme.AppearanceStore
import com.reelweft.ui.theme.ThemeMode
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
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
    data object Storage : Screen
}

data class LoadState<T>(
    val data: T,
    val loading: Boolean = false,
    val error: String? = null,
    val loadingMore: Boolean = false,
    val loadMoreError: String? = null,
    val page: Int = 0,
    val exhausted: Boolean = false,
)

data class HomeUi(
    val items: List<CatalogItem> = emptyList(),
    val featured: List<CatalogItem> = emptyList(),
    val loading: Boolean = false,
    val loadingMore: Boolean = false,
    val error: String? = null,
    val loadMoreError: String? = null,
    val nextPage: Int = 1,
    val shuffleSeed: Long = 0L,
    val sourcesExhausted: Boolean = false,
    val reshuffleRound: Int = 0,
)

private data class HomePageResult(
    val moviebox: List<CatalogItem> = emptyList(),
    val addons: List<CatalogItem> = emptyList(),
    val error: String? = null,
    val failed: Boolean = false,
)

private fun <T> List<T>.shuffledWith(seed: Long): List<T> {
    val copy = toMutableList()
    val random = java.util.Random(seed)
    for (index in copy.lastIndex downTo 1) {
        val swap = random.nextInt(index + 1)
        val value = copy[index]
        copy[index] = copy[swap]
        copy[swap] = value
    }
    return copy
}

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
    val subtitles: List<SubtitleOption> = emptyList(),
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
    val selectingEpisodes: Boolean = false,
    val selectedEpisodes: Set<Int> = emptySet(),
    val batchBusy: Boolean = false,
    val batchProgress: String? = null,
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

private data class OfflineQueue(
    val items: List<DownloadItem>,
    val index: Int,
) {
    val current: DownloadItem? get() = items.getOrNull(index)
    val hasPrevious: Boolean get() = index > 0
    val hasNext: Boolean get() = index >= 0 && index < items.lastIndex
}

private data class ActivePlayback(
    val queue: EpisodeQueue?,
    val playlist: PlaylistQueue? = null,
    val release: Release?,
    val captionName: String?,
    val offlineQueue: OfflineQueue? = null,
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

data class DestructivePrompt(
    val title: String,
    val message: String,
    val confirmLabel: String,
    val dismissLabel: String,
    val action: () -> Unit,
)

data class AppSnackbar(
    val id: Long,
    val message: String,
    val actionLabel: String? = null,
    val durationMs: Long = 4_000L,
    val onAction: (() -> Unit)? = null,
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

data class ProviderHealthResult(
    val id: String,
    val label: String,
    val ok: Boolean,
    val detail: String,
)

class AppViewModel(application: Application) : AndroidViewModel(application) {
    private val repository: ReelweftRepository = NativeReelweftRepository(application)
    private val updates = UpdateManager(application)
    private val updateChannelStore = UpdateChannelStore(application)
    private val appearanceStore = AppearanceStore(application)
    private val downloadPreferencesStore = DownloadPreferencesStore(application)
    private val playerPreferencesStore = PlayerPreferencesStore(application)
    private val tutorialStore = TutorialStore(application)
    private val historyStore = SearchHistoryStore(application)
    private val providerStore = SearchProviderStore(application)
    private val initialSearchProvider = providerStore.load()
    private val netMirrorUrlStore = NetMirrorUrlStore(application)
    private val homeFeedStore = HomeFeedStore(application)

    val appearance = MutableStateFlow(appearanceStore.load())
    val downloadPreferences = MutableStateFlow(downloadPreferencesStore.load())
    val playerPreferences = MutableStateFlow(playerPreferencesStore.load())
    val tutorialVisible = MutableStateFlow(!tutorialStore.isCompleted())
    val whatsNewVisible = MutableStateFlow(false)
    val providerHealth = MutableStateFlow<List<ProviderHealthResult>>(emptyList())
    val providerHealthChecking = MutableStateFlow(false)
    val updateChannel = MutableStateFlow(updateChannelStore.load())
    val searchHistory = MutableStateFlow(historyStore.load())
    val incognito = MutableStateFlow(false)
    val screen = MutableStateFlow<Screen>(Screen.Home)
    val activeTab = MutableStateFlow(HomeTab.HOME)
    val home = MutableStateFlow(HomeUi())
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
    private val pendingDownloadRemovals = MutableStateFlow<Set<String>>(emptySet())
    private val pendingDownloadJobs = mutableMapOf<String, Job>()
    val downloads = combine(DownloadStore.items, pendingDownloadRemovals) { items, hidden ->
        if (hidden.isEmpty()) items else items.filterNot { it.id in hidden }
    }.stateIn(viewModelScope, SharingStarted.Eagerly, DownloadStore.items.value)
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
    val homeProvider = MutableStateFlow(ALL_PROVIDER)
    val pendingConfirmation = MutableStateFlow<DestructivePrompt?>(null)
    val snackbar = MutableStateFlow<AppSnackbar?>(null)

    private var snackbarSequence = 0L
    private var activeUndoSnackbarId: Long? = null
    private var snackbarJob: Job? = null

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
    private var searchMoreJob: kotlinx.coroutines.Job? = null
    private var suggestJob: kotlinx.coroutines.Job? = null
    private var homeJob: kotlinx.coroutines.Job? = null
    private var homeLoadMoreJob: kotlinx.coroutines.Job? = null
    private val homePool = mutableListOf<CatalogItem>()
    private val homeSeenIds = mutableSetOf<String>()
    private val homeSeenTitles = mutableSetOf<String>()
    private var homeSeed = 0L
    private var homeNextPage = 1
    private var homeSourcesExhausted = false
    private var homeReshuffleRound = 0
    private var detailJob: kotlinx.coroutines.Job? = null
    private var releasesJob: kotlinx.coroutines.Job? = null
    private var batchDownloadJob: kotlinx.coroutines.Job? = null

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
        val prefs = application.getSharedPreferences("whats_new", android.content.Context.MODE_PRIVATE)
        val seenCode = prefs.getInt("last_seen_version_code", 0)
        val hasExistingData = watchHistory.value.isNotEmpty() ||
            watchlist.value.isNotEmpty() ||
            playlists.value.isNotEmpty() ||
            DownloadStore.items.value.isNotEmpty()
        if ((seenCode != 0 && seenCode != BuildConfig.VERSION_CODE) ||
            (seenCode == 0 && hasExistingData)
        ) {
            whatsNewVisible.value = true
        }
        prefs.edit()
            .putInt("last_seen_version_code", BuildConfig.VERSION_CODE)
            .putString("last_seen_version", BuildConfig.VERSION_NAME)
            .apply()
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
        restoreCachedHome()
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
        }
    }

    private fun refreshCustomProviders(items: List<CustomProvider>) {
        customProviders.value = items
        val enabled = items.filter { !it.isCore && it.enabled }
        val default = normalizeProviderId(defaultSearchProvider.value, enabled)
        if (default != defaultSearchProvider.value) {
            defaultSearchProvider.value = default
            providerStore.save(default)
        }
        val active = normalizeProviderId(searchProvider.value, enabled)
        if (active != searchProvider.value) {
            searchProvider.value = active
        }
        val activeHome = normalizeProviderId(homeProvider.value, enabled)
        if (activeHome != homeProvider.value) {
            homeProvider.value = activeHome
        }
    }

    fun saveCustomProvider(
        editingId: String?,
        manifestUrl: String,
        name: String,
        onDone: (String?) -> Unit = {},
    ) {
        if (customProviderBusy.value) return
        customProviderBusy.value = true
        viewModelScope.launch {
            var error: String? = null
            try {
                val cleanUrl = manifestUrl.trim()
                val cleanName = name.trim().takeIf { it.isNotEmpty() }
                val items = if (editingId.isNullOrBlank()) {
                    repository.addAddon(cleanUrl, cleanName)
                } else {
                    repository.updateAddon(editingId, cleanUrl, cleanName)
                }
                refreshCustomProviders(items)
                emit(if (editingId.isNullOrBlank()) "Provider added" else "Provider updated")
                if (searchQuery.value.isNotBlank()) submitSearch()
                loadHome()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                error = friendly(e)
                emit(error)
            } finally {
                customProviderBusy.value = false
                onDone(error)
            }
        }
    }

    fun setCustomProviderEnabled(id: String, manifestUrl: String, enabled: Boolean) {
        viewModelScope.launch {
            try {
                refreshCustomProviders(repository.setAddonEnabled(id, manifestUrl, enabled))
                if (searchQuery.value.isNotBlank()) submitSearch()
                loadHome()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                emit(friendly(e))
            }
        }
    }

    fun removeCustomProvider(id: String, manifestUrl: String) {
        val provider = customProviders.value.firstOrNull { it.id == id }
        if (provider?.isCore == true) return
        val label = provider?.displayLabel ?: "custom provider"
        askConfirmation(
            title = "Remove \"$label\"?",
            message = "This custom provider will be removed from Search and Home. You can undo for 3 seconds.",
            confirmLabel = "Remove",
            dismissLabel = "Keep",
        ) {
            viewModelScope.launch {
                try {
                    refreshCustomProviders(repository.removeAddon(id, manifestUrl))
                    emitUndo("Provider removed") {
                        viewModelScope.launch {
                            try {
                                val restored = repository.addAddon(manifestUrl, provider?.displayName)
                                val restoredProvider = restored.firstOrNull { it.id == id }
                                val finalList = if (provider != null && !provider.enabled && restoredProvider != null) {
                                    repository.setAddonEnabled(restoredProvider.id, manifestUrl, false)
                                } else {
                                    restored
                                }
                                refreshCustomProviders(finalList)
                                if (searchQuery.value.isNotBlank()) submitSearch()
                                loadHome()
                            } catch (e: CancellationException) {
                                throw e
                            } catch (e: Exception) {
                                emit(friendly(e))
                            }
                        }
                    }
                    if (searchQuery.value.isNotBlank()) submitSearch()
                    loadHome()
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    emit(friendly(e))
                }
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

    fun setDownloadWifiOnly(enabled: Boolean) {
        downloadPreferencesStore.setWifiOnly(enabled)
        downloadPreferences.value = downloadPreferences.value.copy(wifiOnly = enabled)
    }

    fun setDownloadMaxConcurrent(value: Int) {
        val clamped = value.coerceIn(1, 3)
        downloadPreferencesStore.setMaxConcurrent(clamped)
        downloadPreferences.value = downloadPreferences.value.copy(maxConcurrent = clamped)
    }

    fun setDownloadDefaultQuality(value: String) {
        val normalized = DownloadPreferencesStore.normalizeQuality(value)
        downloadPreferencesStore.setDefaultQuality(normalized)
        downloadPreferences.value = downloadPreferences.value.copy(defaultQuality = normalized)
    }

    fun setAutoplayNext(enabled: Boolean) {
        playerPreferencesStore.setAutoplayNext(enabled)
        playerPreferences.value = playerPreferences.value.copy(autoplayNext = enabled)
    }

    fun setPlayerSpeed(speed: Float) {
        val clamped = speed.coerceIn(0.05f, 32f)
        playerPreferencesStore.setSpeed(clamped)
        playerPreferences.value = playerPreferences.value.copy(speed = clamped)
    }

    fun setSubtitleSize(value: String) {
        playerPreferencesStore.setSubtitleSize(value)
        playerPreferences.value = playerPreferences.value.copy(
            subtitleSize = PlayerPreferencesStore.normalizeSubtitleSize(value),
        )
    }

    fun setSubtitleBackground(value: String) {
        playerPreferencesStore.setSubtitleBackground(value)
        playerPreferences.value = playerPreferences.value.copy(
            subtitleBackground = PlayerPreferencesStore.normalizeSubtitleBackground(value),
        )
    }

    fun setSubtitlePosition(value: String) {
        playerPreferencesStore.setSubtitlePosition(value)
        playerPreferences.value = playerPreferences.value.copy(
            subtitlePosition = PlayerPreferencesStore.normalizeSubtitlePosition(value),
        )
    }

    fun rememberQuality(quality: String?) {
        val clean = quality?.trim()?.takeIf { it.isNotEmpty() } ?: return
        playerPreferencesStore.setPreferredQuality(clean)
        playerPreferences.value = playerPreferences.value.copy(preferredQuality = clean)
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
        // Never cover an Undo snackbar with a routine notice while its 3-second window is open.
        if (activeUndoSnackbarId != null) return
        showSnackbar(message = message, actionLabel = null, durationMs = 4_000L, action = null, undo = false)
    }

    fun performSnackbarAction(id: Long) {
        val current = snackbar.value ?: return
        if (current.id != id) return
        snackbarJob?.cancel()
        snackbarJob = null
        snackbar.value = null
        if (activeUndoSnackbarId == id) activeUndoSnackbarId = null
        current.onAction?.invoke()
    }

    fun dismissSnackbar(id: Long) {
        val current = snackbar.value ?: return
        if (current.id != id) return
        snackbarJob?.cancel()
        snackbarJob = null
        snackbar.value = null
        if (activeUndoSnackbarId == id) activeUndoSnackbarId = null
    }

    private fun showSnackbar(
        message: String,
        actionLabel: String?,
        durationMs: Long,
        action: (() -> Unit)?,
        undo: Boolean,
    ) {
        snackbarJob?.cancel()
        val next = AppSnackbar(
            id = ++snackbarSequence,
            message = message,
            actionLabel = actionLabel,
            durationMs = durationMs,
            onAction = action,
        )
        activeUndoSnackbarId = if (undo) next.id else null
        snackbar.value = next
        snackbarJob = viewModelScope.launch {
            delay(durationMs)
            dismissSnackbar(next.id)
        }
    }

    fun dismissConfirmation() {
        pendingConfirmation.value = null
    }

    fun confirmPendingConfirmation() {
        val prompt = pendingConfirmation.value ?: return
        pendingConfirmation.value = null
        prompt.action()
    }

    private fun askConfirmation(
        title: String,
        message: String,
        confirmLabel: String,
        dismissLabel: String,
        action: () -> Unit,
    ) {
        pendingConfirmation.value = DestructivePrompt(
            title = title,
            message = message,
            confirmLabel = confirmLabel,
            dismissLabel = dismissLabel,
            action = action,
        )
    }

    private fun emitUndo(message: String, onUndo: () -> Unit) {
        showSnackbar(
            message = message,
            actionLabel = "Undo",
            durationMs = 3_000L,
            action = onUndo,
            undo = true,
        )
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

    fun openTutorial() {
        tutorialVisible.value = true
    }

    fun completeTutorial() {
        tutorialStore.markCompleted()
        tutorialVisible.value = false
    }

    fun skipTutorial() {
        tutorialStore.markCompleted()
        tutorialVisible.value = false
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

    fun openStorage() {
        activeTab.value = HomeTab.YOU
        screen.value = Screen.Storage
    }

    fun openWhatsNew() {
        whatsNewVisible.value = true
    }

    fun dismissWhatsNew() {
        whatsNewVisible.value = false
    }

    fun runProviderHealthCheck() {
        if (providerHealthChecking.value) return
        providerHealthChecking.value = true
        viewModelScope.launch {
            val options = providerOptions(customProviders.value).filter { it.id != ALL_PROVIDER }
            val results = ArrayList<ProviderHealthResult>()
            providerHealth.value = emptyList()
            options.forEach { option ->
                val outcome = runCatching { repository.search(option.id, "a", 1) }
                val result = outcome.fold(
                    onSuccess = { items ->
                        ProviderHealthResult(
                            id = option.id,
                            label = option.label,
                            ok = true,
                            detail = if (items.isEmpty()) "Connected" else "${items.size} results",
                        )
                    },
                    onFailure = { error ->
                        ProviderHealthResult(
                            id = option.id,
                            label = option.label,
                            ok = false,
                            detail = friendly(error),
                        )
                    },
                )
                results += result
                providerHealth.value = results.toList()
            }
            providerHealthChecking.value = false
        }
    }

    fun exportBackupJson(): String {
        val settings = linkedMapOf<String, Any?>(
            "themeMode" to appearance.value.themeMode.name,
            "dynamicColor" to appearance.value.useDynamicColor,
            "playerGestures" to appearance.value.playerGestures,
            "miniPlayerStyle" to appearance.value.miniPlayerStyle.name,
            "autoplayNext" to playerPreferences.value.autoplayNext,
            "playerSpeed" to playerPreferences.value.speed,
            "subtitleSize" to playerPreferences.value.subtitleSize,
            "subtitleBackground" to playerPreferences.value.subtitleBackground,
            "subtitlePosition" to playerPreferences.value.subtitlePosition,
            "preferredQuality" to playerPreferences.value.preferredQuality,
            "wifiOnly" to downloadPreferences.value.wifiOnly,
            "maxConcurrent" to downloadPreferences.value.maxConcurrent,
            "defaultDownloadQuality" to downloadPreferences.value.defaultQuality,
            "defaultSearchProvider" to defaultSearchProvider.value,
            "netMirrorUrl" to netMirrorUrl.value,
        )
        return BackupCodec.encode(
            BackupData(
                watchHistory = watchHistory.value,
                watchlist = watchlist.value,
                playlists = playlists.value,
                searchHistory = searchHistory.value,
                settings = settings,
            ),
        )
    }

    fun saveBackupToUri(uri: Uri) {
        viewModelScope.launch {
            try {
                val json = exportBackupJson()
                withContext(Dispatchers.IO) {
                    val stream = getApplication<Application>().contentResolver.openOutputStream(uri)
                        ?: error("Could not open that file for writing.")
                    stream.use { it.write(json.toByteArray(Charsets.UTF_8)) }
                }
                emit("Backup saved")
            } catch (e: Exception) {
                emit("Could not save backup: ${e.message ?: "unknown error"}")
            }
        }
    }

    fun restoreBackupFromUri(uri: Uri) {
        viewModelScope.launch {
            try {
                val text = withContext(Dispatchers.IO) {
                    getApplication<Application>().contentResolver.openInputStream(uri)
                        ?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }
                        ?: error("Could not open that backup file.")
                }
                val backup = BackupCodec.decode(text)
                askConfirmation(
                    title = "Restore this backup?",
                    message = "This adds ${backup.watchHistory.size} history entries, ${backup.watchlist.size} saved titles and ${backup.playlists.size} playlists, and applies the saved preferences. Existing data is kept, with backup items merged in.",
                    confirmLabel = "Restore",
                    dismissLabel = "Cancel",
                ) {
                    applyBackup(backup)
                }
            } catch (e: Exception) {
                emit("Could not restore backup: ${e.message ?: "invalid file"}")
            }
        }
    }

    private fun applyBackup(backup: BackupData) {
        WatchHistoryStore.restoreAll(backup.watchHistory)
        backup.watchlist.forEach(WatchlistStore::restore)
        backup.playlists.forEach { playlist -> PlaylistStore.restore(playlist) }
        searchHistory.value = historyStore.restore(backup.searchHistory)
        val settings = backup.settings
        (settings["themeMode"] as? String)?.let { value ->
            runCatching { ThemeMode.valueOf(value) }.getOrNull()?.let(::setThemeMode)
        }
        (settings["dynamicColor"] as? Boolean)?.let(::setDynamicColor)
        (settings["playerGestures"] as? Boolean)?.let(::setPlayerGestures)
        (settings["miniPlayerStyle"] as? String)?.let { value ->
            runCatching { MiniPlayerStyle.valueOf(value) }.getOrNull()?.let(::setMiniPlayerStyle)
        }
        (settings["autoplayNext"] as? Boolean)?.let(::setAutoplayNext)
        (settings["playerSpeed"] as? Number)?.let { setPlayerSpeed(it.toFloat()) }
        (settings["subtitleSize"] as? String)?.let(::setSubtitleSize)
        (settings["subtitleBackground"] as? String)?.let(::setSubtitleBackground)
        (settings["subtitlePosition"] as? String)?.let(::setSubtitlePosition)
        (settings["preferredQuality"] as? String)?.let { rememberQuality(it) }
        (settings["wifiOnly"] as? Boolean)?.let(::setDownloadWifiOnly)
        (settings["maxConcurrent"] as? Number)?.let { setDownloadMaxConcurrent(it.toInt()) }
        (settings["defaultDownloadQuality"] as? String)?.let(::setDownloadDefaultQuality)
        (settings["defaultSearchProvider"] as? String)?.let { provider ->
            runCatching { setDefaultSearchProvider(provider) }
        }
        (settings["netMirrorUrl"] as? String)?.let { url ->
            runCatching { setNetMirrorBaseUrl(url) }
        }
        emit("Backup restored")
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

    fun resetNetMirrorBaseUrl() {
        val before = netMirrorUrl.value
        if (before.isBlank()) return
        askConfirmation(
            title = "Use automatic NetMirror server?",
            message = "The saved server address will be cleared. You can undo for 3 seconds.",
            confirmLabel = "Use automatic",
            dismissLabel = "Keep",
        ) {
            viewModelScope.launch {
                try {
                    val normalized = repository.setNetMirrorBase("")
                    netMirrorUrlStore.save(normalized)
                    netMirrorUrl.value = normalized
                    emitUndo("NetMirror reset to automatic") {
                        viewModelScope.launch {
                            try {
                                val restored = repository.setNetMirrorBase(before)
                                netMirrorUrlStore.save(restored)
                                netMirrorUrl.value = restored
                            } catch (e: CancellationException) {
                                throw e
                            } catch (e: Exception) {
                                emit(friendly(e))
                            }
                        }
                    }
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    emit("Could not save that NetMirror URL: ${friendly(e)}")
                }
            }
        }
    }

    fun setDefaultSearchProvider(providerId: String) {
        val normalized = normalizeProviderId(providerId, customProviders.value)
        val changed = defaultSearchProvider.value != normalized
        providerStore.save(normalized)
        defaultSearchProvider.value = normalized
        searchProvider.value = normalized
        if (changed && searchQuery.value.isNotBlank()) submitSearch()
    }

    fun setHomeProvider(providerId: String) {
        val normalized = normalizeProviderId(providerId, customProviders.value)
        if (homeProvider.value != normalized) {
            homeProvider.value = normalized
        }
    }

    private fun newHomeSeed(): Long =
        System.nanoTime() xor System.currentTimeMillis() xor
            (Math.random() * 1_000_000_000_000.0).toLong()

    private fun homeItemId(item: CatalogItem): String =
        "${item.id.provider}:${item.id.value}"

    private fun homeTitleKey(item: CatalogItem): String? {
        val title = item.title.trim().lowercase()
        if (title.isEmpty()) return null
        return "${item.mediaType}|$title|${item.year.orEmpty()}"
    }

    private fun addHomePoolItems(items: List<CatalogItem>): List<CatalogItem> {
        val added = ArrayList<CatalogItem>()
        for (item in items) {
            val idKey = homeItemId(item)
            if (!homeSeenIds.add(idKey)) continue
            val titleKey = homeTitleKey(item)
            if (titleKey != null && !homeSeenTitles.add(titleKey)) continue
            homePool.add(item)
            added.add(item)
        }
        return added
    }

    private fun mixHomeSources(
        moviebox: List<CatalogItem>,
        addons: List<CatalogItem>,
        seed: Long,
        page: Int,
    ): List<CatalogItem> {
        val combined = ArrayList<CatalogItem>(moviebox.size + addons.size)
        combined.addAll(moviebox)
        combined.addAll(addons)
        return combined.shuffledWith(seed xor (page.toLong() * -0x61C8864680B583EBL))
    }

    private fun selectFeatured(pool: List<CatalogItem>, seed: Long): List<CatalogItem> {
        if (pool.isEmpty()) return emptyList()
        val withPoster = pool.filter { !it.posterUrl.isNullOrBlank() }
        val source = if (withPoster.size >= 5) withPoster else pool
        return source.shuffledWith(seed xor 0x7F4A7C15L).take(6)
    }

    private fun restoreCachedHome() {
        val cached = runCatching { homeFeedStore.load() }.getOrDefault(emptyList())
        if (cached.isEmpty()) return
        val seed = newHomeSeed()
        homeSeed = seed
        homePool.clear()
        homeSeenIds.clear()
        homeSeenTitles.clear()
        val added = addHomePoolItems(cached)
        if (added.isEmpty()) return
        val shuffled = added.shuffledWith(seed)
        home.value = HomeUi(
            items = shuffled,
            featured = selectFeatured(shuffled, seed),
            shuffleSeed = seed,
            nextPage = 1,
        )
        homeNextPage = 1
        homeSourcesExhausted = false
        homeReshuffleRound = 0
    }

    private fun cacheHome() {
        val snapshot = homePool.toList()
        if (snapshot.isEmpty()) return
        viewModelScope.launch(Dispatchers.IO) {
            runCatching { homeFeedStore.save(snapshot) }
        }
    }

    private suspend fun fetchHomePage(page: Int): HomePageResult = coroutineScope {
        val movieboxDeferred = async<Result<List<CatalogItem>>> {
            try {
                Result.success(repository.home(tabId = "2", page = page))
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Result.failure(e)
            }
        }
        val addonsDeferred = async<Result<List<CatalogItem>>> {
            try {
                Result.success(repository.homeAddons(page))
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Result.failure(e)
            }
        }
        val movieboxResult = movieboxDeferred.await()
        val addonsResult = addonsDeferred.await()
        val error = movieboxResult.exceptionOrNull() ?: addonsResult.exceptionOrNull()
        HomePageResult(
            moviebox = movieboxResult.getOrElse { emptyList() },
            addons = addonsResult.getOrElse { emptyList() },
            error = error?.let { friendly(it) },
            failed = movieboxResult.isFailure || addonsResult.isFailure,
        )
    }

    fun loadHome() {
        if (home.value.loading) return
        homeJob?.cancel()
        homeLoadMoreJob?.cancel()
        val seed = newHomeSeed()
        home.value = home.value.copy(
            loading = true,
            error = null,
            loadingMore = false,
            loadMoreError = null,
        )
        refreshHomeRecommendations()
        homeJob = viewModelScope.launch {
            val result = fetchHomePage(1)
            if (result.moviebox.isEmpty() && result.addons.isEmpty()) {
                home.value = home.value.copy(
                    loading = false,
                    loadingMore = false,
                    error = result.error ?: if (result.failed) {
                        "Couldn't load the home feed. Check your connection and try again."
                    } else {
                        null
                    },
                )
                return@launch
            }
            homeSeed = seed
            homePool.clear()
            homeSeenIds.clear()
            homeSeenTitles.clear()
            homeNextPage = 1
            homeSourcesExhausted = false
            homeReshuffleRound = 0
            val mixed = mixHomeSources(result.moviebox, result.addons, seed, 1)
            val added = addHomePoolItems(mixed)
            if (added.isEmpty()) {
                home.value = home.value.copy(
                    loading = false,
                    loadingMore = false,
                    error = result.error ?: "No new titles came back from the feed. Try again.",
                )
                return@launch
            }
            homeNextPage = 2
            val featured = selectFeatured(homePool, seed)
            home.value = HomeUi(
                items = added,
                featured = featured,
                loading = false,
                loadingMore = false,
                error = null,
                loadMoreError = null,
                nextPage = homeNextPage,
                shuffleSeed = seed,
                sourcesExhausted = false,
                reshuffleRound = 0,
            )
            cacheHome()
            if (added.size < 12 && !result.failed) {
                maybeLoadMoreHome()
            }
        }
    }

    private fun maybeLoadMoreHome() {
        val current = home.value
        if (current.loading || current.loadingMore) return
        if (current.items.isEmpty() || homePool.isEmpty()) return
        if (current.loadMoreError != null || homeSourcesExhausted) return
        loadMoreHome()
    }

    fun loadMoreHome() {
        val current = home.value
        if (current.loading || current.loadingMore) return
        if (current.items.isEmpty() || homePool.isEmpty()) return
        if (current.loadMoreError != null) return
        if (homeSourcesExhausted) {
            appendHomeReshuffle()
            return
        }
        homeLoadMoreJob?.cancel()
        home.value = current.copy(loadingMore = true, loadMoreError = null)
        homeLoadMoreJob = viewModelScope.launch {
            val page = homeNextPage
            val result = fetchHomePage(page)
            val mixed = mixHomeSources(result.moviebox, result.addons, homeSeed, page)
            val added = addHomePoolItems(mixed)
            if (added.isNotEmpty()) {
                homeNextPage = page + 1
                home.value = home.value.copy(
                    items = home.value.items + added,
                    loadingMore = false,
                    loadMoreError = null,
                    nextPage = homeNextPage,
                    sourcesExhausted = false,
                )
                cacheHome()
                return@launch
            }
            if (result.failed) {
                home.value = home.value.copy(
                    loadingMore = false,
                    loadMoreError = result.error
                        ?: "Couldn't load more titles. Check your connection and try again.",
                )
                return@launch
            }
            homeSourcesExhausted = true
            home.value = home.value.copy(
                loadingMore = false,
                sourcesExhausted = true,
                loadMoreError = null,
            )
            appendHomeReshuffle()
        }
    }

    fun retryHomeMore() {
        if (home.value.loadingMore) return
        home.value = home.value.copy(loadMoreError = null)
        loadMoreHome()
    }

    private fun appendHomeReshuffle() {
        val current = home.value
        if (homePool.isEmpty()) {
            home.value = current.copy(loadingMore = false)
            return
        }
        homeReshuffleRound += 1
        val shuffled = homePool.shuffledWith(homeSeed + homeReshuffleRound * 104729L)
        val lastId = current.items.lastOrNull()?.let(::homeItemId)
        val ordered = if (shuffled.size > 1 && homeItemId(shuffled.first()) == lastId) {
            shuffled.drop(1) + shuffled.first()
        } else {
            shuffled
        }
        home.value = current.copy(
            items = current.items + ordered,
            loadingMore = false,
            loadMoreError = null,
            sourcesExhausted = true,
            reshuffleRound = homeReshuffleRound,
        )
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
        details.value = state.copy(
            seasonIndex = index,
            episodeIndex = 0,
            selectedRelease = 0,
            selectingEpisodes = false,
            selectedEpisodes = emptySet(),
        )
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

    fun startEpisodeSelection() {
        val state = details.value
        if (state.batchBusy) return
        details.value = state.copy(selectingEpisodes = true, selectedEpisodes = emptySet())
    }

    fun cancelEpisodeSelection() {
        val state = details.value
        details.value = state.copy(selectingEpisodes = false, selectedEpisodes = emptySet())
    }

    fun toggleEpisodeSelected(episodeNumber: Int) {
        val state = details.value
        if (!state.selectingEpisodes) return
        val selected = state.selectedEpisodes
        details.value = state.copy(
            selectedEpisodes = if (episodeNumber in selected) {
                selected - episodeNumber
            } else {
                selected + episodeNumber
            },
        )
    }

    fun selectAllEpisodes() {
        val state = details.value
        val season = state.details?.seasons?.getOrNull(state.seasonIndex) ?: return
        if (!state.selectingEpisodes) return
        details.value = state.copy(
            selectedEpisodes = season.episodes.map { it.number }.toSet(),
        )
    }

    fun clearEpisodeSelection() {
        val state = details.value
        if (!state.selectingEpisodes) return
        details.value = state.copy(selectedEpisodes = emptySet())
    }

    fun downloadSelectedEpisodes() {
        val state = details.value
        val loaded = state.details ?: return
        val season = loaded.seasons.getOrNull(state.seasonIndex) ?: return
        val selected = season.episodes
            .filter { it.number in state.selectedEpisodes }
            .sortedBy { it.number }
        if (selected.isEmpty()) {
            emit("Select at least one episode first.")
            return
        }
        startBatchEpisodeDownload(loaded, season, selected)
    }

    fun downloadCurrentSeason() {
        val state = details.value
        val loaded = state.details ?: return
        val season = loaded.seasons.getOrNull(state.seasonIndex) ?: return
        val episodes = season.episodes.sortedBy { it.number }
        if (episodes.isEmpty()) return
        startBatchEpisodeDownload(loaded, season, episodes)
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
                val preferredQuality = playerPreferences.value.preferredQuality
                val matchIndex = if (preferredQuality != null) {
                    releases.indexOfFirst { it.displayQuality.equals(preferredQuality, ignoreCase = true) }
                } else {
                    -1
                }
                details.value = current.copy(
                    releases = releases,
                    releasesLoading = false,
                    selectedRelease = matchIndex.coerceAtLeast(0),
                )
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
                searchMoreJob?.cancel()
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
        searchMoreJob?.cancel()
        searchQuery.value = ""
        searchSuggestions.value = emptyList()
        search.value = LoadState(emptyList())
    }

    fun removeSearchHistory(query: String) {
        val clean = query.trim()
        val before = searchHistory.value
        if (clean.isEmpty() || before.none { it.equals(clean, ignoreCase = true) }) return
        askConfirmation(
            title = "Remove search?",
            message = "\"$clean\" will be removed from your recent searches.",
            confirmLabel = "Remove",
            dismissLabel = "Keep",
        ) {
            searchHistory.value = historyStore.remove(clean)
            emitUndo("Search removed") {
                searchHistory.value = historyStore.restore(searchHistory.value + before)
            }
        }
    }

    fun clearSearchHistory() {
        val before = searchHistory.value
        if (before.isEmpty()) return
        askConfirmation(
            title = "Clear search history?",
            message = "All recent searches on this device will be removed.",
            confirmLabel = "Clear all",
            dismissLabel = "Cancel",
        ) {
            searchHistory.value = historyStore.clear()
            emitUndo("Search history cleared") {
                searchHistory.value = historyStore.restore(searchHistory.value + before)
            }
        }
    }

    fun submitSearch(query: String = searchQuery.value) {
        suggestJob?.cancel()
        searchSuggestions.value = emptyList()
        val clean = query.trim()
        searchQuery.value = query
        if (clean.isEmpty()) {
            searchJob?.cancel()
            searchMoreJob?.cancel()
            search.value = LoadState(emptyList())
            return
        }
        if (!incognito.value) {
            searchHistory.value = historyStore.add(clean)
        }
        searchJob?.cancel()
        searchMoreJob?.cancel()
        val activeProvider = normalizeProviderId(searchProvider.value, customProviders.value)
        searchProvider.value = activeProvider
        search.value = search.value.copy(
            loading = true,
            error = null,
            loadingMore = false,
            loadMoreError = null,
            exhausted = false,
        )
        searchJob = viewModelScope.launch {
            try {
                val results = repository.search(activeProvider, clean, 1)
                if (searchQuery.value.trim() != clean ||
                    normalizeProviderId(searchProvider.value, customProviders.value) != activeProvider
                ) {
                    return@launch
                }
                search.value = LoadState(results, page = 1, exhausted = results.isEmpty())
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                search.value = search.value.copy(loading = false, error = friendly(e))
            }
        }
    }

    fun loadMoreSearch() {
        val current = search.value
        val clean = searchQuery.value.trim()
        if (clean.isEmpty() || current.loading || current.loadingMore ||
            current.exhausted || current.data.isEmpty() || current.loadMoreError != null
        ) {
            return
        }
        val provider = normalizeProviderId(searchProvider.value, customProviders.value)
        val nextPage = current.page + 1
        searchMoreJob?.cancel()
        search.value = current.copy(loadingMore = true, loadMoreError = null)
        searchMoreJob = viewModelScope.launch {
            try {
                val results = repository.search(provider, clean, nextPage)
                val latest = search.value
                if (searchQuery.value.trim() != clean ||
                    normalizeProviderId(searchProvider.value, customProviders.value) != provider
                ) {
                    return@launch
                }
                val known = latest.data.map { "${it.id.provider}:${it.id.value}" }.toHashSet()
                val fresh = results.filter { known.add("${it.id.provider}:${it.id.value}") }
                if (fresh.isEmpty()) {
                    search.value = latest.copy(
                        loadingMore = false,
                        loadMoreError = null,
                        page = nextPage,
                        exhausted = true,
                    )
                } else {
                    search.value = latest.copy(
                        data = latest.data + fresh,
                        loadingMore = false,
                        loadMoreError = null,
                        page = nextPage,
                        exhausted = false,
                    )
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                if (searchQuery.value.trim() == clean &&
                    normalizeProviderId(searchProvider.value, customProviders.value) == provider
                ) {
                    search.value = search.value.copy(
                        loadingMore = false,
                        loadMoreError = friendly(e),
                    )
                }
            }
        }
    }

    fun retrySearchMore() {
        if (search.value.loadingMore) return
        search.value = search.value.copy(loadMoreError = null)
        loadMoreSearch()
    }

    fun selectProvider(provider: String) {
        val normalized = normalizeProviderId(provider, customProviders.value)
        if (searchProvider.value == normalized) return
        searchProvider.value = normalized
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
        val hasNext = active.playlist?.let { it.index < it.items.lastIndex }
            ?: active.offlineQueue?.hasNext
            ?: (active.queue?.hasNext == true)
        if (!hasNext) return
        if (!playerPreferences.value.autoplayNext) return
        val request = activePlayerRequest.value
        // On the full player screen the countdown overlay owns autoplay so it can
        // offer Play now, Cancel and the autoplay toggle before switching.
        if (screen.value is Screen.Player && request?.hasNext == true) return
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
        val preferredQuality = playerPreferences.value.preferredQuality
        val release = if (preferredQuality != null) {
            releases.firstOrNull { it.displayQuality.equals(preferredQuality, ignoreCase = true) } ?: releases.first()
        } else {
            releases.first()
        }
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
                        captions = prepared.captions,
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
                        captions = prepared.captions,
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
                        captions = prepared.captions,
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
            removeWatchlistItem(existing)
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
        val index = playlists.value.indexOfFirst { it.id == playlist.id }
        if (index < 0) return
        val count = playlist.items.size
        askConfirmation(
            title = "Delete \"${playlist.name}\"?",
            message = "The playlist and its $count saved ${if (count == 1) "title" else "titles"} will be removed. Your watchlist and history stay.",
            confirmLabel = "Delete",
            dismissLabel = "Cancel",
        ) {
            if (PlaylistStore.delete(playlist.id)) {
                if (screen.value == Screen.PlaylistDetail(playlist.id)) {
                    activeTab.value = HomeTab.YOU
                    screen.value = Screen.Playlists
                }
                emitUndo("Deleted \"${playlist.name}\"") {
                    if (!PlaylistStore.restore(playlist, index)) {
                        emit("Could not restore \"${playlist.name}\".")
                    }
                }
            }
        }
    }

    fun setPlaylistMembership(playlistId: String, item: CatalogItem, included: Boolean) {
        val playlist = playlists.value.firstOrNull { it.id == playlistId } ?: return
        if (!included) {
            val itemKey = "${item.id.provider}:${item.id.value}"
            val existing = playlist.items.firstOrNull { it.key == itemKey }
            if (existing != null) removePlaylistItem(playlistId, existing)
            return
        }
        val changed = PlaylistStore.setItem(playlistId, PlaylistItem.fromCatalogItem(item), true)
        if (!changed) return
        emit("Added \"${item.title}\" to \"${playlist.name}\"")
    }

    fun removePlaylistItem(playlistId: String, item: PlaylistItem) {
        val playlist = playlists.value.firstOrNull { it.id == playlistId } ?: return
        val index = playlist.items.indexOfFirst { it.key == item.key }
        if (index < 0) return
        askConfirmation(
            title = "Remove from playlist?",
            message = "\"${item.title}\" will be removed from \"${playlist.name}\".",
            confirmLabel = "Remove",
            dismissLabel = "Keep",
        ) {
            if (PlaylistStore.setItem(playlistId, item, false)) {
                emitUndo("Removed \"${item.title}\" from \"${playlist.name}\"") {
                    if (!PlaylistStore.restoreItem(playlistId, item, index)) {
                        emit("Could not restore \"${item.title}\".")
                    }
                }
            }
        }
    }

    fun removeWatchlistItem(item: WatchlistItem) {
        val existing = watchlist.value.firstOrNull { it.key == item.key } ?: item
        askConfirmation(
            title = "Remove from Watchlist?",
            message = "\"${existing.title}\" will be removed from your Watchlist.",
            confirmLabel = "Remove",
            dismissLabel = "Keep",
        ) {
            WatchlistStore.remove(existing.key)
            emitUndo("Removed from Watchlist") {
                WatchlistStore.restore(existing)
            }
        }
    }

    fun openWatchlistItem(item: WatchlistItem) {
        openDetails(item.toCatalogItem())
    }

    fun removeWatchHistory(entry: WatchHistoryEntry) {
        val existing = WatchHistoryStore.find(entry.key) ?: entry
        val wasCurrent = currentWatchEntry?.key == existing.key
        askConfirmation(
            title = "Remove from watch history?",
            message = "\"${existing.title}\" and its saved progress will be removed from this device.",
            confirmLabel = "Remove",
            dismissLabel = "Keep",
        ) {
            if (wasCurrent) currentWatchEntry = null
            WatchHistoryStore.remove(existing.key)
            emitUndo("Removed from watch history") {
                WatchHistoryStore.restore(existing)
                if (wasCurrent && currentWatchEntry == null) currentWatchEntry = existing
            }
        }
    }

    fun clearWatchHistory() {
        val before = watchHistory.value
        if (before.isEmpty()) return
        val previousCurrent = currentWatchEntry
        askConfirmation(
            title = "Clear watch history?",
            message = "All watch history and continue-watching progress on this device will be removed. Your watchlist and downloads stay.",
            confirmLabel = "Clear all",
            dismissLabel = "Cancel",
        ) {
            if (screen.value is Screen.Player) currentWatchEntry = null
            WatchHistoryStore.clear()
            emitUndo("Watch history cleared") {
                WatchHistoryStore.restoreAll(before)
                if (previousCurrent != null && currentWatchEntry == null) currentWatchEntry = previousCurrent
            }
        }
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
            nextEpisodeLabel = queue?.let { currentQueue ->
                if (currentQueue.hasNext) EpisodeNavigator.next(currentQueue)?.let(EpisodeNavigator::episodeLabel) else null
            },
        )
    }

    private fun offlineHistoryEntry(item: DownloadItem, queue: OfflineQueue? = null): WatchHistoryEntry {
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
            episodeTitle = item.episodeTitle,
            positionMs = 0L,
            durationMs = 0L,
            updatedAt = System.currentTimeMillis(),
            completed = false,
            releaseJson = item.releaseJson,
            captionName = null,
            sourceLabel = "Offline · ${item.quality}",
            offlineDownloadId = item.id,
            nextEpisodeLabel = queue?.let { currentQueue ->
                currentQueue.items.getOrNull(currentQueue.index + 1)?.let { next ->
                    if (next.seasonNumber != null && next.episodeNumber != null) {
                        listOfNotNull(
                            "S${next.seasonNumber} E${next.episodeNumber}",
                            next.episodeTitle?.trim()?.takeIf { it.isNotEmpty() },
                        ).joinToString(" · ")
                    } else {
                        next.title
                    }
                }
            },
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
                        captions = captions,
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
        rememberQuality(release.displayQuality)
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
        rememberQuality(pending.release.displayQuality)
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
                        captions = pending.captions,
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
        val offline = active.offlineQueue
        if (offline != null) {
            switchOfflineQueue(offline, direction)
            return
        }
        val playlist = active.playlist
        if (playlist != null) {
            switchPlaylistItem(active, playlist, direction)
            return
        }
        switchEpisode(direction)
    }

    private fun switchOfflineQueue(queue: OfflineQueue, direction: Int) {
        val targetIndex = queue.index + direction
        if (targetIndex !in queue.items.indices) return
        val nextQueue = queue.copy(index = targetIndex)
        val target = nextQueue.current ?: return
        if (!File(target.filePath).isFile) {
            emit("That offline episode is no longer on this device.")
            return
        }
        startOfflineQueueItem(nextQueue, resetOrigin = false)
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
                        captions = captions,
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
        captions: List<SubtitleOption> = emptyList(),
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
            subtitles = captions,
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
        if (state.resolving || state.batchBusy) return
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
                } catch (e: CancellationException) {
                    throw e
                } catch (_: Exception) {
                    emptyList()
                }
                enqueueDownload(
                    title = loaded.title,
                    posterUrl = loaded.posterUrl,
                    release = release,
                    source = source,
                    caption = captions.firstOrNull(),
                    seasonNumber = if (loaded.isSeries) season?.number else null,
                    episodeNumber = if (loaded.isSeries) episode?.number else null,
                    episodeTitle = if (loaded.isSeries) episode?.title else null,
                )
            } catch (e: CancellationException) {
                throw e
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
        val posterUrl = details.value.details?.posterUrl ?: pending.media.posterUrl
        val episode = pending.queue?.current
        viewModelScope.launch {
            try {
                val source = repository.resolveDownload(pending.release)
                enqueueDownload(
                    title = pending.title,
                    posterUrl = posterUrl,
                    release = pending.release,
                    source = source,
                    caption = pending.captions.getOrNull(pending.selectedCaption),
                    seasonNumber = if (pending.media.isSeries) episode?.season else null,
                    episodeNumber = if (pending.media.isSeries) episode?.number else null,
                    episodeTitle = if (pending.media.isSeries) episode?.title else null,
                )
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                emit(friendly(e))
            }
        }
    }

    private enum class DownloadEnqueueOutcome { ADDED, SKIPPED, FAILED }

    private fun downloadLabel(
        title: String,
        seasonNumber: Int?,
        episodeNumber: Int?,
    ): String = if (seasonNumber != null && episodeNumber != null) {
        "$title S${seasonNumber}E${episodeNumber}"
    } else {
        title
    }

    private fun enqueueDownload(
        title: String,
        posterUrl: String?,
        release: Release,
        source: PlaybackSource,
        caption: SubtitleOption?,
        seasonNumber: Int? = null,
        episodeNumber: Int? = null,
        episodeTitle: String? = null,
        notify: Boolean = true,
    ): DownloadEnqueueOutcome {
        val app = getApplication<Application>()
        val baseDirectory = DownloadPaths.libraryDir(app)
        val directory = DownloadPaths.prepareDirectory(baseDirectory, title, seasonNumber)
        val fileName = DownloadPaths.fileNameFor(release, title, seasonNumber, episodeNumber)
        val destination = File(directory, fileName).absolutePath
        val label = downloadLabel(title, seasonNumber, episodeNumber)
        val freeBytes = runCatching { DownloadPaths.libraryDir(app).usableSpace }.getOrDefault(0L)
        val requiredBytes = release.sizeBytes?.takeIf { it > 0L } ?: 0L
        if (freeBytes > 0L && freeBytes <= requiredBytes + 64L * 1024L * 1024L) {
            if (notify) {
                emit("Not enough storage for \"$label\". Free up space in Downloads and try again.")
            }
            return DownloadEnqueueOutcome.FAILED
        }
        val existing = DownloadStore.items.value.firstOrNull { it.filePath == destination }
        if (existing != null) {
            when {
                existing.state == DownloadState.COMPLETED && File(destination).isFile -> {
                    if (notify) emit("\"$label\" is already saved offline.")
                    return DownloadEnqueueOutcome.SKIPPED
                }
                existing.state != DownloadState.FAILED -> {
                    if (notify) emit("\"$label\" is already in Downloads.")
                    return DownloadEnqueueOutcome.SKIPPED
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
            groupTitle = title,
            seasonNumber = seasonNumber,
            episodeNumber = episodeNumber,
            episodeTitle = episodeTitle?.trim()?.takeIf { it.isNotEmpty() },
        )
        DownloadStore.add(item)
        DownloadService.start(app, item.id)
        if (notify) emit("Added \"$label\" to Downloads")
        return DownloadEnqueueOutcome.ADDED
    }

    private fun startBatchEpisodeDownload(
        loaded: MediaDetails,
        season: Season,
        episodes: List<Episode>,
    ) {
        startBatchEpisodeDownloadTargets(loaded, episodes.map { season to it })
    }

    fun downloadAllSeasons() {
        val loaded = details.value.details ?: return
        val targets = loaded.seasons
            .sortedBy { it.number }
            .flatMap { season ->
                season.episodes.sortedBy { it.number }.map { episode -> season to episode }
            }
        if (targets.isEmpty()) {
            emit("No episodes were found for this series.")
            return
        }
        startBatchEpisodeDownloadTargets(loaded, targets)
    }

    fun downloadRemainingEpisodes() {
        val loaded = details.value.details ?: return
        val allTargets = loaded.seasons
            .sortedBy { it.number }
            .flatMap { season ->
                season.episodes.sortedBy { it.number }.map { episode -> season to episode }
            }
        if (allTargets.isEmpty()) {
            emit("No episodes were found for this series.")
            return
        }
        val existingKeys = DownloadStore.items.value
            .filter { downloadGroupTitle(it) == loaded.title }
            .filter { item ->
                isActiveDownload(item) ||
                    (item.state == DownloadState.COMPLETED && File(item.filePath).isFile)
            }
            .mapNotNull { item ->
                val season = item.seasonNumber ?: return@mapNotNull null
                val episode = item.episodeNumber ?: return@mapNotNull null
                season to episode
            }
            .toSet()
        val remaining = allTargets.filterNot { (season, episode) ->
            (season.number to episode.number) in existingKeys
        }
        if (remaining.isEmpty()) {
            emit("All episodes are already downloaded or queued.")
            return
        }
        startBatchEpisodeDownloadTargets(loaded, remaining)
    }

    private fun startBatchEpisodeDownloadTargets(
        loaded: MediaDetails,
        targets: List<Pair<Season, Episode>>,
    ) {
        val state = details.value
        if (targets.isEmpty()) return
        if (state.batchBusy || batchDownloadJob?.isActive == true) {
            emit("A batch download is already being prepared.")
            return
        }
        val template = state.releases.getOrNull(state.selectedRelease)
        val estimate = template?.sizeBytes?.takeIf { it > 0L }?.let { it * targets.size.toLong() }
        val freeBytes = runCatching { DownloadPaths.libraryDir(getApplication()).usableSpace }.getOrDefault(0L)
        if (estimate != null && freeBytes > 0L && estimate + 100L * 1024L * 1024L > freeBytes) {
            askConfirmation(
                title = "Storage space is low",
                message = "This batch needs about ${formatStorageBytes(estimate)}, but only ${formatStorageBytes(freeBytes)} is free on this device. Free up space in Downloads or continue anyway.",
                confirmLabel = "Download anyway",
                dismissLabel = "Cancel",
            ) {
                launchBatchEpisodeDownload(loaded, targets, template)
            }
            return
        }
        launchBatchEpisodeDownload(loaded, targets, template)
    }

    private fun formatStorageBytes(bytes: Long): String {
        if (bytes <= 0L) return "0 MB"
        val mb = bytes / (1024.0 * 1024.0)
        return if (mb >= 1024.0) {
            String.format(java.util.Locale.US, "%.1f GB", mb / 1024.0)
        } else {
            String.format(java.util.Locale.US, "%.0f MB", mb)
        }
    }

    private fun launchBatchEpisodeDownload(
        loaded: MediaDetails,
        targets: List<Pair<Season, Episode>>,
        template: Release?,
    ) {
        val state = details.value
        if (state.batchBusy || batchDownloadJob?.isActive == true) {
            emit("A batch download is already being prepared.")
            return
        }
        details.value = state.copy(
            batchBusy = true,
            batchProgress = "Preparing 1 of ${targets.size}…",
        )
        batchDownloadJob = viewModelScope.launch {
            var added = 0
            var skipped = 0
            var failed = 0
            var preferred = template
            try {
                targets.forEachIndexed { index, (season, episode) ->
                    val current = details.value
                    if (current.details?.id == loaded.id) {
                        details.value = current.copy(
                            batchProgress = "Preparing episode ${episode.number} (${index + 1} of ${targets.size})…",
                        )
                    }
                    try {
                        val releases = repository.releases(
                            loaded.id.provider,
                            loaded.id.value,
                            season.number,
                            episode.number,
                        )
                        if (releases.isEmpty()) {
                            failed += 1
                            return@forEachIndexed
                        }
                        val releaseIndex = if (preferred == null && downloadPreferences.value.defaultQuality != "auto") {
                            val wanted = downloadPreferences.value.defaultQuality
                            val match = releases.indexOfFirst {
                                it.displayQuality.equals(wanted, ignoreCase = true) ||
                                    it.displayQuality.contains(wanted, ignoreCase = true)
                            }
                            if (match >= 0) match else EpisodeNavigator.pickReleaseIndex(releases, null)
                        } else {
                            EpisodeNavigator.pickReleaseIndex(releases, preferred).coerceAtLeast(0)
                        }
                        val release = releases[releaseIndex]
                        if (preferred == null) preferred = release
                        val source = repository.resolveDownload(release)
                        val captions = try {
                            if (release.provider == "moviebox" && !release.resourceId.isNullOrBlank()) {
                                repository.captions(
                                    subjectId = loaded.id.value,
                                    resourceId = release.resourceId,
                                    siblingIds = loaded.siblingIds(),
                                    season = season.number,
                                    episode = episode.number,
                                )
                            } else {
                                emptyList()
                            }
                        } catch (e: CancellationException) {
                            throw e
                        } catch (_: Exception) {
                            emptyList()
                        }
                        val outcome = enqueueDownload(
                            title = loaded.title,
                            posterUrl = loaded.posterUrl,
                            release = release,
                            source = source,
                            caption = captions.firstOrNull(),
                            seasonNumber = season.number,
                            episodeNumber = episode.number,
                            episodeTitle = episode.title,
                            notify = false,
                        )
                        when (outcome) {
                            DownloadEnqueueOutcome.ADDED -> added += 1
                            DownloadEnqueueOutcome.SKIPPED -> skipped += 1
                            DownloadEnqueueOutcome.FAILED -> failed += 1
                        }
                    } catch (e: CancellationException) {
                        throw e
                    } catch (_: Exception) {
                        failed += 1
                    }
                }
            } finally {
                val current = details.value
                if (current.details?.id == loaded.id) {
                    details.value = current.copy(
                        batchBusy = false,
                        batchProgress = null,
                        selectingEpisodes = false,
                        selectedEpisodes = emptySet(),
                    )
                }
            }
            val parts = mutableListOf<String>()
            if (added > 0) {
                parts += "Added $added ${if (added == 1) "episode" else "episodes"} to Downloads"
            }
            if (skipped > 0) parts += "$skipped already in Downloads"
            if (failed > 0) parts += "$failed failed"
            emit(parts.joinToString(" · ").ifBlank { "No episodes were added." })
        }
    }

    fun pauseAllDownloads() {
        val active = DownloadStore.items.value.filter {
            it.state == DownloadState.QUEUED ||
                it.state == DownloadState.DOWNLOADING ||
                it.state == DownloadState.PAUSING
        }
        if (active.isEmpty()) {
            emit("No active downloads to pause.")
            return
        }
        val app = getApplication<Application>()
        active.forEach { item ->
            when (item.state) {
                DownloadState.QUEUED -> DownloadStore.markPaused(item.id)
                DownloadState.DOWNLOADING, DownloadState.PAUSING -> DownloadService.pause(app, item.id)
                else -> Unit
            }
        }
        emit("Paused ${active.size} ${if (active.size == 1) "download" else "downloads"}")
    }

    fun resumeAllDownloads() {
        val paused = DownloadStore.items.value.filter { it.state == DownloadState.PAUSED }
        if (paused.isEmpty()) {
            emit("No paused downloads to resume.")
            return
        }
        paused.forEach { resumeDownload(it) }
        emit("Resumed ${paused.size} ${if (paused.size == 1) "download" else "downloads"}")
    }

    fun retryFailedDownloads() {
        val failed = DownloadStore.items.value.filter { it.state == DownloadState.FAILED }
        if (failed.isEmpty()) {
            emit("No failed downloads to retry.")
            return
        }
        failed.forEach { resumeDownload(it) }
        emit("Retrying ${failed.size} failed ${if (failed.size == 1) "download" else "downloads"}")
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

    private fun isActiveDownload(item: DownloadItem): Boolean =
        item.state == DownloadState.DOWNLOADING ||
            item.state == DownloadState.PAUSING ||
            item.state == DownloadState.QUEUED

    fun cancelDownload(item: DownloadItem) {
        if (!isActiveDownload(item)) {
            deleteDownload(item)
            return
        }
        val current = DownloadStore.find(item.id) ?: item
        askConfirmation(
            title = "Cancel this download?",
            message = "\"${current.title}\" will stop downloading and its partial file will be removed. You can undo for 3 seconds.",
            confirmLabel = "Cancel download",
            dismissLabel = "Keep",
        ) {
            stageDownloadRemoval(current, cancelled = true)
        }
    }

    fun deleteDownload(item: DownloadItem) {
        if (isActiveDownload(item)) {
            cancelDownload(item)
            return
        }
        val current = DownloadStore.find(item.id) ?: return
        askConfirmation(
            title = "Delete this download?",
            message = "\"${current.title}\" will be removed from this device. You can undo for 3 seconds.",
            confirmLabel = "Delete",
            dismissLabel = "Keep",
        ) {
            stageDownloadRemoval(current, cancelled = false)
        }
    }

    fun deleteDownloads(items: List<DownloadItem>) {
        val current = items.mapNotNull { DownloadStore.find(it.id) }.distinctBy { it.id }
        if (current.isEmpty()) return
        val active = current.count { isActiveDownload(it) }
        val message = if (current.size == 1) {
            "\"${current.single().title}\" will be removed from this device. You can undo for 3 seconds."
        } else if (active > 0) {
            "${current.size} downloads will be removed, including $active still active. You can undo for 3 seconds."
        } else {
            "${current.size} downloads will be removed from this device. You can undo for 3 seconds."
        }
        askConfirmation(
            title = if (current.size == 1) "Delete this download?" else "Delete ${current.size} downloads?",
            message = message,
            confirmLabel = "Delete",
            dismissLabel = "Keep",
        ) {
            stageDownloadRemovals(current, cancelled = false)
        }
    }

    private fun stageDownloadRemoval(item: DownloadItem, cancelled: Boolean) {
        stageDownloadRemovals(listOf(item), cancelled)
    }

    private fun stageDownloadRemovals(items: List<DownloadItem>, cancelled: Boolean) {
        val present = items.mapNotNull { DownloadStore.find(it.id) }.distinctBy { it.id }
        if (present.isEmpty()) return
        val ids = present.map { it.id }.toSet()
        present.forEach { pendingDownloadJobs.remove(it.id)?.cancel() }
        pendingDownloadRemovals.value = pendingDownloadRemovals.value + ids
        val message = when {
            cancelled -> "Download cancelled"
            present.size == 1 -> "Download deleted"
            else -> "${present.size} downloads deleted"
        }
        emitUndo(message) {
            present.forEach { pendingDownloadJobs.remove(it.id)?.cancel() }
            pendingDownloadRemovals.value = pendingDownloadRemovals.value - ids
            present.forEach { item ->
                val latest = DownloadStore.find(item.id)
                if (latest != null && latest.state == DownloadState.QUEUED) {
                    DownloadService.start(getApplication(), item.id)
                }
            }
        }
        present.forEach { item ->
            val id = item.id
            pendingDownloadJobs[id] = viewModelScope.launch {
                delay(3_500L)
                finalizeDownloadRemoval(id)
            }
        }
    }

    private suspend fun finalizeDownloadRemoval(id: String) {
        pendingDownloadJobs.remove(id)
        val item = DownloadStore.find(id)
        if (item != null) {
            if (isActiveDownload(item)) {
                withContext(Dispatchers.IO) { runCatching { repository.cancelDownload(id) } }
                withContext(Dispatchers.IO) { deleteDownloadFiles(item) }
            } else {
                withContext(Dispatchers.IO) {
                    runCatching { repository.removeDownload(id) }
                    deleteDownloadFiles(item)
                }
            }
        }
        DownloadStore.remove(id)
        WatchHistoryStore.removeOffline(id)
        pendingDownloadRemovals.value = pendingDownloadRemovals.value - id
    }

    fun playDownloaded(item: DownloadItem) {
        startOfflinePlayback(item, PlayerOrigin.DOWNLOADS)
    }

    fun playDownloadedGroup(title: String) {
        val candidates = completedOfflineItems(title)
        if (candidates.isEmpty()) {
            emit("No saved videos for that title are on this device.")
            return
        }
        val inProgress = if (incognito.value) {
            null
        } else {
            candidates
                .mapNotNull { item ->
                    val entry = WatchHistoryStore.find(WatchHistoryEntry.offlineKey(item.id)) ?: return@mapNotNull null
                    if (resumePositionMs(entry.positionMs, entry.durationMs, entry.completed) > 0L) entry else null
                }
                .maxByOrNull { it.updatedAt }
        }
        val pick = inProgress?.offlineDownloadId?.let { id -> candidates.firstOrNull { it.id == id } }
            ?: candidates.first()
        startOfflinePlayback(pick, PlayerOrigin.DOWNLOADS)
    }

    private fun completedOfflineItems(title: String): List<DownloadItem> =
        DownloadStore.items.value
            .filter { item ->
                item.state == DownloadState.COMPLETED &&
                    downloadGroupTitle(item) == title &&
                    File(item.filePath).isFile
            }
            .sortedWith(
                compareBy<DownloadItem> { it.seasonNumber ?: Int.MAX_VALUE }
                    .thenBy { it.episodeNumber ?: Int.MAX_VALUE }
                    .thenBy { it.createdAt },
            )

    private fun offlineQueueFor(item: DownloadItem): OfflineQueue {
        val title = downloadGroupTitle(item)
        val group = completedOfflineItems(title).let { items ->
            if (items.any { it.id == item.id }) items else (items + item).sortedWith(
                compareBy<DownloadItem> { it.seasonNumber ?: Int.MAX_VALUE }
                    .thenBy { it.episodeNumber ?: Int.MAX_VALUE }
                    .thenBy { it.createdAt },
            )
        }
        val index = group.indexOfFirst { it.id == item.id }.coerceAtLeast(0)
        return OfflineQueue(items = group, index = index)
    }

    private fun startOfflinePlayback(item: DownloadItem, origin: PlayerOrigin) {
        val file = File(item.filePath)
        if (!file.isFile) {
            emit("That offline file is no longer on this device.")
            return
        }
        val queue = offlineQueueFor(item)
        startOfflineQueueItem(queue, resetOrigin = true, origin = origin)
    }

    private fun startOfflineQueueItem(
        queue: OfflineQueue,
        resetOrigin: Boolean,
        origin: PlayerOrigin? = null,
    ) {
        val item = queue.current ?: return
        val file = File(item.filePath)
        if (!file.isFile) {
            emit("That offline file is no longer on this device.")
            return
        }
        val subtitleFile = item.subtitlePath?.let(::File)?.takeIf { it.isFile }
        flushActiveProgress()
        val oldSession = previousRelay()
        currentRelaySession = null
        if (oldSession != null) {
            viewModelScope.launch { runCatching { repository.stopRelay(oldSession) } }
        }
        ExternalPlaybackService.stop(getApplication())
        val fresh = offlineHistoryEntry(item, queue)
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
        activePlayback = ActivePlayback(
            queue = null,
            release = null,
            captionName = null,
            offlineQueue = queue,
        )
        if (resetOrigin) {
            playerOrigin = origin ?: playerOrigin
            playerReturnScreen = null
            playerReturnPlaylistId = null
        }
        playerNavigation.value = PlayerNavigation()
        val episodeLabel = if (item.seasonNumber != null && item.episodeNumber != null) {
            listOfNotNull(
                "S${item.seasonNumber} E${item.episodeNumber}",
                item.episodeTitle?.trim()?.takeIf { it.isNotEmpty() },
            ).joinToString(" · ")
        } else {
            null
        }
        startEngine(
            PlayerRequest(
                title = item.title,
                streamUrl = Uri.fromFile(file).toString(),
                subtitleUrl = subtitleFile?.let { Uri.fromFile(it).toString() },
                subtitleMimeType = DownloadPaths.subtitleMimeForPath(subtitleFile?.absolutePath),
                subtitleName = subtitleFile?.name,
                sourceLabel = "Offline · ${item.quality}",
                episodeLabel = episodeLabel,
                hasPrevious = queue.hasPrevious,
                hasNext = queue.hasNext,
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
                    val folders = DownloadPaths.relativeDirectory(
                        downloadGroupTitle(item),
                        item.seasonNumber,
                    )
                    DownloadExporter.exportToMovies(app, File(item.filePath), item.fileName, folders)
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
        runCatching {
            DownloadPaths.cleanupEmptyFolders(
                filePath = item.filePath,
                libraryRoot = DownloadPaths.libraryDir(getApplication()),
            )
        }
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
