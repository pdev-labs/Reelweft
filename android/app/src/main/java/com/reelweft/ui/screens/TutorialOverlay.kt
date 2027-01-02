package com.reelweft.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.reelweft.ui.AppViewModel
import com.reelweft.ui.Motion
import com.reelweft.ui.components.FocusButton
import com.reelweft.ui.components.FocusOutlinedButton
import com.reelweft.ui.components.FocusSegmentedButton
import com.reelweft.ui.components.FocusTextButton
import com.reelweft.ui.components.PreferenceSwitchRow
import com.reelweft.ui.rememberAdaptiveSpacing
import com.reelweft.ui.theme.ThemeMode
import kotlinx.coroutines.delay

private data class TutorialStep(
    val icon: ImageVector,
    val title: String,
    val body: String,
    val highlights: List<String>,
)

private val tutorialSteps = listOf(
    TutorialStep(
        icon = Icons.Rounded.Star,
        title = "Welcome to Reelweft",
        body = "Every story, woven in. Reelweft brings your providers and add-ons together into one calm place to browse, search, watch and download.",
        highlights = listOf(
            "Home mixes fresh picks from every available source and shuffles again on refresh.",
            "Search and Home share the same provider chips, including your enabled custom add-ons.",
            "Everything stays on this device: watch history, watchlist, playlists and preferences.",
        ),
    ),
    TutorialStep(
        icon = Icons.Rounded.Home,
        title = "Home",
        body = "Home starts with a featured carousel and a mixed feed that keeps loading as you scroll. Pick a chip to focus on one provider or one add-on, or stay on All.",
        highlights = listOf(
            "Continue watching shows your progress and the next episode.",
            "The refresh indicator sits under the search bar while a new shuffle loads.",
            "Pull down or tap refresh to weave a new mix; Home reshuffles automatically if sources run out.",
        ),
    ),
    TutorialStep(
        icon = Icons.Rounded.Search,
        title = "Search",
        body = "Find movies and series across All providers or a single source. Results show a count and can be filtered or sorted without losing your place.",
        highlights = listOf(
            "Filter by All types, Movies or Series and sort by Relevance, Newest or Title.",
            "Provider chips stay pinned above results and include your custom providers.",
            "Recent searches become quick chips you can tap again or remove.",
        ),
    ),
    TutorialStep(
        icon = Icons.Rounded.PlayArrow,
        title = "Details and player",
        body = "Pick a quality and source, then watch in the player with gestures, tracks and a countdown between episodes.",
        highlights = listOf(
            "Choose subtitles before playback; switch audio or subtitles inside the player.",
            "Double-tap to seek or pause, drag for brightness or volume, pinch to zoom and hold for 2× speed.",
            "Subtitle size, background, position, playback speed and quality are remembered.",
            "When an episode ends, Play now and Cancel appear with a 5-second countdown and an autoplay toggle.",
        ),
    ),
    TutorialStep(
        icon = Icons.Rounded.Download,
        title = "Downloads and offline",
        body = "Downloads are organised by title, then season, then episode. Tap a title card to open its seasons. Play all or Resume next plays your saved episodes in order.",
        highlights = listOf(
            "Pause all, Resume all and Retry failed manage the queue from Downloads.",
            "Download a single episode, a season, all seasons or only remaining episodes.",
            "Wi-Fi-only, simultaneous downloads and default batch quality live in Settings.",
            "Storage shows per-title sizes and cleanup; deleting asks yes/no and offers Undo for 3 seconds.",
        ),
    ),
    TutorialStep(
        icon = Icons.Rounded.Person,
        title = "You, settings and backup",
        body = "You keeps your Continue watching, watchlist, playlists and history together. Settings holds playback, provider guides and a local JSON backup.",
        highlights = listOf(
            "Back up or restore your local library and preferences as JSON.",
            "Storage, provider health and What's new are available from Settings.",
            "Guide buttons marked with i explain each area without leaving the screen.",
        ),
    ),
)

@Composable
fun TutorialOverlay(
    viewModel: AppViewModel,
    onSkip: () -> Unit,
    onFinish: () -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    val spacing = rememberAdaptiveSpacing()
    val appearance by viewModel.appearance.collectAsStateWithLifecycle()
    val downloadPreferences by viewModel.downloadPreferences.collectAsStateWithLifecycle()
    val playerPreferences by viewModel.playerPreferences.collectAsStateWithLifecycle()
    val incognito by viewModel.incognito.collectAsStateWithLifecycle()
    var quickSetup by rememberSaveable { mutableStateOf(true) }
    val totalSteps = tutorialSteps.size + if (quickSetup) 1 else 0
    var step by rememberSaveable { mutableStateOf(0) }
    val isQuickSetupStep = quickSetup && step == tutorialSteps.size
    val isLast = step == totalSteps - 1
    val primaryFocus = remember { FocusRequester() }

    LaunchedEffect(step) {
        delay(120)
        runCatching { primaryFocus.requestFocus() }
    }

    Dialog(
        onDismissRequest = { onSkip() },
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            decorFitsSystemWindows = false,
            dismissOnBackPress = false,
            dismissOnClickOutside = false,
        ),
    ) {
        Surface(
            modifier = Modifier.fillMaxSize(),
            color = colors.background,
            contentColor = colors.onBackground,
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .windowInsetsPadding(WindowInsets.safeDrawing),
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = spacing.horizontal, vertical = 18.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(Modifier.weight(1f)) {
                            Text(
                                "Reelweft tour",
                                color = colors.onBackground,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                            )
                            Text(
                                "Step ${step + 1} of $totalSteps",
                                color = colors.onSurfaceVariant,
                                style = MaterialTheme.typography.bodySmall,
                            )
                        }
                        FocusTextButton(onClick = onSkip) {
                            Text("Skip", fontWeight = FontWeight.SemiBold)
                        }
                    }
                    Spacer(Modifier.height(10.dp))
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .semantics { contentDescription = "Step ${step + 1} of $totalSteps" },
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        repeat(totalSteps) { index ->
                            val selected = index == step
                            Box(
                                modifier = Modifier
                                    .padding(horizontal = 4.dp)
                                    .size(if (selected) 12.dp else 8.dp)
                                    .graphicsLayer { alpha = if (selected) 1f else 0.45f }
                                    .background(
                                        if (selected) colors.primary else colors.outlineVariant,
                                        CircleShape,
                                    ),
                            )
                        }
                    }
                    Spacer(Modifier.height(18.dp))
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f),
                        shape = MaterialTheme.shapes.extraLarge,
                        color = colors.surfaceContainerLow,
                        tonalElevation = 0.dp,
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .verticalScroll(rememberScrollState())
                                .padding(if (spacing.horizontal > 20.dp) 28.dp else 20.dp),
                        ) {
                            if (isQuickSetupStep) {
                                QuickSetupContent(
                                    appearanceMode = appearance.themeMode,
                                    onThemeMode = viewModel::setThemeMode,
                                    wifiOnly = downloadPreferences.wifiOnly,
                                    onWifiOnly = viewModel::setDownloadWifiOnly,
                                    autoplay = playerPreferences.autoplayNext,
                                    onAutoplay = viewModel::setAutoplayNext,
                                    incognito = incognito,
                                    onIncognito = viewModel::setIncognito,
                                )
                            } else {
                                val item = tutorialSteps[step]
                                Surface(shape = CircleShape, color = colors.primaryContainer) {
                                    Icon(
                                        item.icon,
                                        contentDescription = null,
                                        tint = colors.onPrimaryContainer,
                                        modifier = Modifier.padding(14.dp).size(30.dp),
                                    )
                                }
                                Spacer(Modifier.height(16.dp))
                                Text(
                                    item.title,
                                    color = colors.onSurface,
                                    style = MaterialTheme.typography.headlineSmall,
                                    fontWeight = FontWeight.Bold,
                                )
                                Spacer(Modifier.height(8.dp))
                                Text(
                                    item.body,
                                    color = colors.onSurfaceVariant,
                                    style = MaterialTheme.typography.bodyLarge,
                                )
                                Spacer(Modifier.height(18.dp))
                                item.highlights.forEach { highlight ->
                                    Row(
                                        modifier = Modifier.fillMaxWidth().padding(bottom = 12.dp),
                                        verticalAlignment = Alignment.Top,
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .padding(top = 7.dp)
                                                .size(7.dp)
                                                .background(colors.primary, CircleShape),
                                        )
                                        Spacer(Modifier.width(10.dp))
                                        Text(
                                            highlight,
                                            color = colors.onSurface,
                                            style = MaterialTheme.typography.bodyMedium,
                                            modifier = Modifier.weight(1f),
                                        )
                                    }
                                }
                            }
                        }
                    }
                    Spacer(Modifier.height(14.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        if (step > 0) {
                            FocusOutlinedButton(
                                onClick = { step -= 1 },
                                modifier = Modifier.height(50.dp),
                            ) {
                                Text("Back")
                            }
                        }
                        Spacer(Modifier.weight(1f))
                        if (isLast) {
                            FocusButton(
                                onClick = onFinish,
                                modifier = Modifier
                                    .focusRequester(primaryFocus)
                                    .height(50.dp),
                            ) {
                                Text("Get started", fontWeight = FontWeight.Bold)
                            }
                        } else {
                            FocusButton(
                                onClick = { step += 1 },
                                modifier = Modifier
                                    .focusRequester(primaryFocus)
                                    .height(50.dp),
                            ) {
                                Text("Next", fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun QuickSetupContent(
    appearanceMode: ThemeMode,
    onThemeMode: (ThemeMode) -> Unit,
    wifiOnly: Boolean,
    onWifiOnly: (Boolean) -> Unit,
    autoplay: Boolean,
    onAutoplay: (Boolean) -> Unit,
    incognito: Boolean,
    onIncognito: (Boolean) -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    Surface(shape = CircleShape, color = colors.primaryContainer) {
        Icon(
            Icons.Rounded.Settings,
            contentDescription = null,
            tint = colors.onPrimaryContainer,
            modifier = Modifier.padding(14.dp).size(30.dp),
        )
    }
    Spacer(Modifier.height(16.dp))
    Text(
        "Quick setup",
        color = colors.onSurface,
        style = MaterialTheme.typography.headlineSmall,
        fontWeight = FontWeight.Bold,
    )
    Spacer(Modifier.height(6.dp))
    Text(
        "Pick a few defaults now. You can change any of these later in Settings and the You tab.",
        color = colors.onSurfaceVariant,
        style = MaterialTheme.typography.bodyMedium,
    )
    Spacer(Modifier.height(18.dp))
    Text("Theme", color = colors.onSurface, style = MaterialTheme.typography.titleMedium)
    Spacer(Modifier.height(8.dp))
    val modes = listOf(ThemeMode.SYSTEM to "System", ThemeMode.LIGHT to "Light", ThemeMode.DARK to "Dark")
    SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
        modes.forEachIndexed { index, (mode, label) ->
            FocusSegmentedButton(
                selected = appearanceMode == mode,
                onClick = { onThemeMode(mode) },
                shape = SegmentedButtonDefaults.itemShape(index = index, count = modes.size),
                label = label,
            )
        }
    }
    Spacer(Modifier.height(16.dp))
    PreferenceSwitchRow(
        title = "Download only on Wi-Fi",
        detail = "Queued downloads wait for Wi-Fi or Ethernet.",
        checked = wifiOnly,
        enabled = true,
        onCheckedChange = onWifiOnly,
    )
    Spacer(Modifier.height(10.dp))
    PreferenceSwitchRow(
        title = "Autoplay next episode",
        detail = "Show a 5-second countdown with Play now and Cancel between episodes.",
        checked = autoplay,
        enabled = true,
        onCheckedChange = onAutoplay,
    )
    Spacer(Modifier.height(10.dp))
    PreferenceSwitchRow(
        title = "Incognito mode",
        detail = "Do not save searches, watch history or resume points.",
        checked = incognito,
        enabled = true,
        onCheckedChange = onIncognito,
    )
    Spacer(Modifier.height(12.dp))
    Text(
        "You can replay this tour any time from Settings or You quick preferences. Finishing or skipping it never changes your saved titles, history or downloads.",
        color = colors.onSurfaceVariant,
        style = MaterialTheme.typography.bodySmall,
    )
}
