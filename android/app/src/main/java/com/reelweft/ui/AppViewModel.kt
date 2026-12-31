package com.reelweft.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.reelweft.BuildConfig
import com.reelweft.data.CatalogItem
import com.reelweft.data.MediaDetails
import com.reelweft.data.ReelweftRepository
import com.reelweft.data.NativeReelweftRepository
import com.reelweft.data.PlaybackSource
import com.reelweft.data.Release
import com.reelweft.data.SubtitleOption
import com.reelweft.player.ExternalPlaybackService
import com.reelweft.update.UpdateInfo
import com.reelweft.update.UpdateManager
import com.reelweft.ui.theme.AppearanceSettings
import com.reelweft.ui.theme.AppearanceStore
import com.reelweft.ui.theme.ThemeMode
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.io.File

enum class HomeTab(val label: String) {
    HOME("Home"),
    SEARCH("Search"),
    SETTINGS("Settings"),
}

sealed interface Screen {
    data object Home : Screen
    data object Search : Screen
    data class Details(val item: CatalogItem) : Screen
    data class Player(val request: PlayerRequest) : Screen
    data object Settings : Screen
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
)

data class ExternalPlaybackRequest(
    val title: String,
    val url: String,
    val sourceLabel: String,
)

data class UpdateUi(
    val info: UpdateInfo? = null,
    val checking: Boolean = false,
    val downloading: Boolean = false,
    val progress: Float = 0f,
    val downloadedApk: File? = null,
    val message: String? = null,
)

class AppViewModel(application: Application) : AndroidViewModel(application) {
    private val repository: ReelweftRepository = NativeReelweftRepository(application)
    private val updates = UpdateManager(application)
    private val appearanceStore = AppearanceStore(application)

    val appearance = MutableStateFlow(appearanceStore.load())
    val screen = MutableStateFlow<Screen>(Screen.Home)
    val activeTab = MutableStateFlow(HomeTab.HOME)
    val home = MutableStateFlow(LoadState<List<CatalogItem>>(emptyList()))
    val search = MutableStateFlow(LoadState<List<CatalogItem>>(emptyList()))
    val searchQuery = MutableStateFlow("")
    val details = MutableStateFlow(DetailsUi())
    val pendingPlayback = MutableStateFlow<PendingPlayback?>(null)
    val updateUi = MutableStateFlow(UpdateUi())
    val searchProvider = MutableStateFlow("moviebox")

    private val _events = MutableSharedFlow<String>(extraBufferCapacity = 4)
    val events = _events.asSharedFlow()

    private val _externalPlayback = MutableSharedFlow<ExternalPlaybackRequest>(extraBufferCapacity = 2)
    val externalPlayback = _externalPlayback.asSharedFlow()

    private var currentRelaySession: String? = null
    private var searchJob: kotlinx.coroutines.Job? = null
    private var detailJob: kotlinx.coroutines.Job? = null

    init {
        loadHome()
        checkForUpdates(manual = false)
    }

    fun setThemeMode(mode: ThemeMode) {
        appearanceStore.setThemeMode(mode)
        appearance.value = appearance.value.copy(themeMode = mode)
    }

    fun setDynamicColor(enabled: Boolean) {
        appearanceStore.setDynamicColor(enabled)
        appearance.value = appearance.value.copy(useDynamicColor = enabled)
    }

    fun emit(message: String) {
        _events.tryEmit(message)
    }

    fun selectTab(tab: HomeTab) {
        activeTab.value = tab
        screen.value = when (tab) {
            HomeTab.HOME -> Screen.Home
            HomeTab.SEARCH -> Screen.Search
            HomeTab.SETTINGS -> Screen.Settings
        }
    }

    fun loadHome() {
        if (home.value.loading) return
        home.value = home.value.copy(loading = true, error = null)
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
        viewModelScope.launch {
            try {
                val releases = repository.releases(loaded.id.provider, loaded.id.value, seasonNumber, episodeNumber)
                val current = details.value
                if (current.details?.id != loaded.id) return@launch
                details.value = current.copy(releases = releases, releasesLoading = false)
            } catch (e: Exception) {
                val current = details.value
                if (current.details?.id != loaded.id) return@launch
                details.value = current.copy(
                    releasesLoading = false,
                    releasesError = friendly(e),
                )
            }
        }
    }

    fun selectRelease(index: Int) {
        details.value = details.value.copy(selectedRelease = index)
    }

    fun onSearchQueryChange(value: String) {
        searchQuery.value = value
    }

    fun submitSearch(query: String = searchQuery.value) {
        val clean = query.trim()
        searchQuery.value = query
        if (clean.isEmpty()) return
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
        searchProvider.value = provider
        if (searchQuery.value.isNotBlank()) submitSearch()
    }

    fun playSelectedRelease() {
        val state = details.value
        if (state.resolving) return
        val loaded = state.details ?: return
        val release = state.releases.getOrNull(state.selectedRelease) ?: return
        val season = loaded.seasons.getOrNull(state.seasonIndex)
        val episode = season?.episodes?.getOrNull(state.episodeIndex)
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
                previousRelay()?.let { repository.stopRelay(it) }
                ExternalPlaybackService.stop(getApplication())
                val relay = repository.startRelay(pending.source, caption?.url)
                currentRelaySession = relay.sessionId
                screen.value = Screen.Player(
                    PlayerRequest(
                        title = pending.title,
                        streamUrl = relay.url,
                        subtitleUrl = relay.subtitleUrl,
                        subtitleMimeType = subtitleMimeType(caption),
                        subtitleName = caption?.name,
                        sourceLabel = pending.source.sourceLabel,
                    ),
                )
            } catch (e: Exception) {
                emit(friendly(e))
            }
        }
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

    private fun previousRelay(): String? = currentRelaySession

    fun closePlayer() {
        val session = currentRelaySession
        currentRelaySession = null
        screen.value = Screen.Details(details.value.item ?: return)
        viewModelScope.launch { repository.stopRelay(session) }
    }

    fun checkForUpdates(manual: Boolean = true) {
        val current = updateUi.value
        if (current.checking || current.downloading) return
        updateUi.value = current.copy(checking = true, message = null)
        viewModelScope.launch {
            try {
                val info = updates.checkForUpdate()
                val existing = if (info != null) updates.downloadedApk() else null
                updateUi.value = updateUi.value.copy(
                    info = info,
                    checking = false,
                    downloadedApk = existing,
                    message = when {
                        info != null -> null
                        manual -> "You are running the latest development build."
                        else -> null
                    },
                )
            } catch (e: Exception) {
                updateUi.value = updateUi.value.copy(
                    checking = false,
                    message = if (manual) "Update check failed: ${friendly(e)}" else null,
                )
            }
        }
    }

    fun downloadOrInstallUpdate() {
        val state = updateUi.value
        val info = state.info ?: return
        if (state.downloading) return
        val existing = state.downloadedApk ?: updates.downloadedApk()
        if (existing != null && existing.isFile) {
            updateUi.value = state.copy(downloadedApk = existing)
            installDownloaded(existing)
            return
        }
        updateUi.value = state.copy(downloading = true, progress = 0f, message = null)
        viewModelScope.launch {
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
                    message = "Update download failed: ${friendly(e)}",
                )
            }
        }
    }

    private fun installDownloaded(apk: File) {
        if (!updates.canInstallPackages()) {
            updateUi.value = updateUi.value.copy(
                message = "Allow “Install unknown apps” for Reelweft, then tap Install again.",
            )
            updates.openInstallPermissionSettings()
            return
        }
        runCatching { updates.launchInstaller(apk) }
            .onFailure { updateUi.value = updateUi.value.copy(message = "Could not open the installer: ${it.message}") }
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
        error.message?.takeIf { it.isNotBlank() } ?: "Something went wrong. Please try again."

    override fun onCleared() {
        currentRelaySession?.let { session ->
            CoroutineScope(Dispatchers.IO).launch { repository.stopRelay(session) }
        }
        super.onCleared()
    }
}
