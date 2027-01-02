package com.reelweft.ui.screens

import android.content.Intent
import android.net.Uri
import android.os.Build
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Gesture
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.OpenInNew
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.SystemUpdate
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.reelweft.BuildConfig
import com.reelweft.data.CustomProvider
import com.reelweft.data.providerLabel
import com.reelweft.data.providerOptions
import com.reelweft.ui.AppViewModel
import com.reelweft.ui.HomeTab
import com.reelweft.ui.WidthSize
import com.reelweft.ui.LocalNavDockClearance
import com.reelweft.ui.Motion
import com.reelweft.ui.rememberAdaptiveSpacing
import com.reelweft.ui.rememberInteractionMotion
import com.reelweft.ui.rememberIsTelevision
import com.reelweft.ui.rememberScreenTitleStyle
import com.reelweft.ui.rememberWindowLayout
import com.reelweft.ui.UpdateUi
import com.reelweft.ui.components.CreditsFooter
import com.reelweft.ui.components.FocusButton
import com.reelweft.ui.components.FocusOutlinedButton
import com.reelweft.ui.components.FocusSegmentedButton
import com.reelweft.ui.components.FocusSurface
import com.reelweft.ui.components.FocusSwitch
import com.reelweft.ui.components.FocusTextButton
import com.reelweft.ui.components.PreferenceSwitchRow
import com.reelweft.ui.components.ProviderPickerDialog
import com.reelweft.ui.components.formatBytes
import com.reelweft.ui.theme.AppearanceSettings
import com.reelweft.ui.theme.MiniPlayerStyle
import com.reelweft.ui.theme.ThemeMode
import com.reelweft.update.UpdateChannel

@Composable
fun SettingsScreen(viewModel: AppViewModel) {
    val appearance by viewModel.appearance.collectAsStateWithLifecycle()
    val history by viewModel.searchHistory.collectAsStateWithLifecycle()
    val defaultProvider by viewModel.defaultSearchProvider.collectAsStateWithLifecycle()
    val netMirrorUrl by viewModel.netMirrorUrl.collectAsStateWithLifecycle()
    val incognito by viewModel.incognito.collectAsStateWithLifecycle()
    val customProviders by viewModel.customProviders.collectAsStateWithLifecycle()
    val customProviderBusy by viewModel.customProviderBusy.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val colors = MaterialTheme.colorScheme
    val spacing = rememberAdaptiveSpacing()
    val titleStyle = rememberScreenTitleStyle()
    val layout = rememberWindowLayout()
    val twoPane = layout.widthSize == WidthSize.Expanded
    val dockClearance = LocalNavDockClearance.current
    var confirmClearHistory by remember { mutableStateOf(false) }
    var showProviderPicker by remember { mutableStateOf(false) }
    var infoGuide by remember { mutableStateOf<SettingsGuide?>(null) }
    var netMirrorText by remember { mutableStateOf(netMirrorUrl) }
    val isTv = rememberIsTelevision()
    val initialFocus = remember { FocusRequester() }
    LaunchedEffect(netMirrorUrl) {
        netMirrorText = netMirrorUrl
    }
    LaunchedEffect(isTv) {
        if (isTv) runCatching { initialFocus.requestFocus() }
    }

    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        LazyVerticalGrid(
            columns = GridCells.Fixed(if (twoPane) 2 else 1),
            modifier = Modifier
                .widthIn(max = 1120.dp)
                .fillMaxSize(),
            contentPadding = spacing.padding(bottomExtra = dockClearance),
            horizontalArrangement = Arrangement.spacedBy(spacing.section),
            verticalArrangement = Arrangement.spacedBy(18.dp),
        ) {
            item(key = "header", span = { GridItemSpan(maxLineSpan) }, contentType = "header") {
                SettingsReveal(0) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    val backInteraction = remember { MutableInteractionSource() }
                    val backMotion = rememberInteractionMotion(
                        interactionSource = backInteraction,
                        pressedScale = 0.92f,
                        focusedScale = 1.08f,
                    )
                    Surface(
                        onClick = { viewModel.selectTab(HomeTab.YOU) },
                        modifier = Modifier
                            .graphicsLayer {
                                scaleX = backMotion.scale
                                scaleY = backMotion.scale
                            }
                            .then(if (isTv) Modifier.focusRequester(initialFocus) else Modifier),
                        shape = CircleShape,
                        color = colors.surfaceContainerHigh,
                        border = if (backMotion.focused) BorderStroke(3.dp, colors.primary) else null,
                        interactionSource = backInteraction,
                    ) {
                        Icon(
                            Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = "Back to You",
                            tint = colors.onSurface,
                            modifier = Modifier.padding(12.dp).size(24.dp),
                        )
                    }
                    Spacer(Modifier.width(14.dp))
                    Column(Modifier.weight(1f)) {
                        Text("Settings", color = colors.onBackground, style = titleStyle)
                        Spacer(Modifier.height(2.dp))
                        Text("Theme, playback, search, providers and advanced options.", color = colors.onSurfaceVariant, style = MaterialTheme.typography.bodyLarge)
                    }
                }
                }
            }

            item(key = "appearance", contentType = "card") {
                SettingsReveal(1) {
                    AppearanceCard(appearance, viewModel) { infoGuide = SettingsGuide.Appearance }
                }
            }
            item(key = "playback", contentType = "card") {
                SettingsReveal(2) {
                    PlaybackCard(appearance, viewModel) { infoGuide = SettingsGuide.Player }
                }
            }
            item(key = "default-provider", contentType = "card") {
                SettingsReveal(3) {
                    DefaultProviderCard(defaultProvider, { showProviderPicker = true }) {
                        infoGuide = SettingsGuide.DefaultProvider
                    }
                }
            }
            item(key = "search-history", contentType = "card") {
                SettingsReveal(4) {
                    SearchHistoryCard(
                        historyCount = history.size,
                        incognito = incognito,
                        onToggleIncognito = viewModel::setIncognito,
                        onClear = { confirmClearHistory = true },
                        onInfo = { infoGuide = SettingsGuide.SearchHistory },
                    )
                }
            }
            item(key = "advanced", span = { GridItemSpan(maxLineSpan) }, contentType = "card") {
                SettingsReveal(5) {
                    AdvancedSection(
                        savedNetMirrorUrl = netMirrorUrl,
                        netMirrorText = netMirrorText,
                        onNetMirrorTextChange = { netMirrorText = it },
                        onSaveNetMirror = { viewModel.setNetMirrorBaseUrl(netMirrorText.trim()) },
                        onResetNetMirror = {
                            netMirrorText = ""
                            viewModel.setNetMirrorBaseUrl("")
                        },
                        onNetMirrorInfo = { infoGuide = SettingsGuide.NetMirror },
                        providers = customProviders,
                        providerBusy = customProviderBusy,
                        onAddProvider = viewModel::addCustomProvider,
                        onToggleProvider = viewModel::setCustomProviderEnabled,
                        onRemoveProvider = viewModel::removeCustomProvider,
                        onAdvancedInfo = { infoGuide = SettingsGuide.Advanced },
                        onCustomProvidersInfo = { infoGuide = SettingsGuide.CustomProviders },
                    )
                }
            }

            item(key = "about", contentType = "card") {
                SettingsReveal(6) {
                Card(
                    shape = MaterialTheme.shapes.extraLarge,
                    colors = CardDefaults.cardColors(containerColor = colors.surfaceContainerLow),
                    elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
                ) {
                    Column(Modifier.fillMaxWidth().padding(20.dp)) {
                        Text("About Reelweft", color = colors.onSurface, style = MaterialTheme.typography.titleLarge)
                        Spacer(Modifier.height(12.dp))
                        InfoRow("Version", "${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE})")
                        InfoRow("Commit", BuildConfig.GIT_SHA.take(12))
                        InfoRow("Licence", "GPL-3.0-only")
                        InfoRow("Engine", "reelweft-core (Rust)")
                        InfoRow("Converter", "FFmpeg (GPLv3)")
                        Spacer(Modifier.height(10.dp))
                        Text(
                            "Every story, woven in. Reelweft hosts no media and sends no analytics.",
                            color = colors.onSurfaceVariant,
                            style = MaterialTheme.typography.bodyMedium,
                        )
                        Spacer(Modifier.height(12.dp))
                        FocusSurface(
                            onClick = {
                                context.startActivity(
                                    Intent(Intent.ACTION_VIEW, Uri.parse("https://github.com/pdev-labs/Reelweft")),
                                )
                            },
                            shape = MaterialTheme.shapes.large,
                            color = colors.secondaryContainer,
                            contentColor = colors.onSecondaryContainer,
                            pressedScale = 0.98f,
                            focusedScale = 1.02f,
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text("Source code", color = colors.onSecondaryContainer, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
                                Spacer(Modifier.width(6.dp))
                                Icon(Icons.Rounded.OpenInNew, contentDescription = null, tint = colors.onSecondaryContainer, modifier = Modifier.size(16.dp))
                            }
                        }
                    }
                }
                }
            }

            item(key = "development", span = { GridItemSpan(maxLineSpan) }, contentType = "card") {
                SettingsReveal(7) {
                Card(
                    shape = MaterialTheme.shapes.extraLarge,
                    colors = CardDefaults.cardColors(containerColor = colors.tertiaryContainer, contentColor = colors.onTertiaryContainer),
                    elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
                ) {
                    Column(Modifier.fillMaxWidth().padding(20.dp)) {
                        Text("Channels and signing", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        Spacer(Modifier.height(6.dp))
                        Text(
                            "Dev builds follow every push to dev. Stable builds come from versioned releases on stable. Both use the same signing key, so they install over each other when the version is newer. Reelweft verifies each package before Android's installer opens, and Android asks before installing.",
                            style = MaterialTheme.typography.bodyMedium,
                        )
                    }
                }
                }
            }

            item(key = "credits", span = { GridItemSpan(maxLineSpan) }, contentType = "credits") {
                SettingsReveal(8) {
                CreditsFooter(
                    onOpenProfile = {
                        runCatching {
                            context.startActivity(
                                Intent(Intent.ACTION_VIEW, Uri.parse("https://github.com/pdev-labs")),
                            )
                        }
                    },
                )
                }
            }
        }
    }

    if (confirmClearHistory) {
        AlertDialog(
            onDismissRequest = { confirmClearHistory = false },
            title = { Text("Clear search history?") },
            text = { Text("All recent searches on this device will be removed.") },
            confirmButton = {
                FocusTextButton(
                    onClick = {
                        viewModel.clearSearchHistory()
                        confirmClearHistory = false
                    },
                ) {
                    Text("Clear all")
                }
            },
            dismissButton = {
                FocusTextButton(onClick = { confirmClearHistory = false }) {
                    Text("Cancel")
                }
            },
        )
    }

    if (showProviderPicker) {
        ProviderPickerDialog(
            selectedId = defaultProvider,
            options = providerOptions(customProviders.any { !it.isCore && it.enabled }),
            onSelect = { provider ->
                viewModel.setDefaultSearchProvider(provider)
                showProviderPicker = false
            },
            onDismiss = { showProviderPicker = false },
        )
    }

    infoGuide?.let { guide ->
        SettingsGuideDialog(
            guide = guide,
            onDismiss = { infoGuide = null },
        )
    }
}

@Composable
private fun NetMirrorCard(
    savedUrl: String,
    text: String,
    onTextChange: (String) -> Unit,
    onSave: () -> Unit,
    onReset: () -> Unit,
    onInfo: () -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    val narrow = rememberWindowLayout().widthDp < 420
    Card(
        shape = MaterialTheme.shapes.extraLarge,
        colors = CardDefaults.cardColors(containerColor = colors.surfaceContainerLow),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
    ) {
        Column(Modifier.fillMaxWidth().padding(20.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Surface(shape = CircleShape, color = colors.tertiaryContainer) {
                    Icon(
                        Icons.Rounded.Info,
                        contentDescription = null,
                        tint = colors.onTertiaryContainer,
                        modifier = Modifier.padding(10.dp).size(22.dp),
                    )
                }
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text("NetMirror server", color = colors.onSurface, style = MaterialTheme.typography.titleLarge)
                    Text(
                        if (savedUrl.isBlank()) "Automatic discovery" else "Custom · $savedUrl",
                        color = colors.onSurfaceVariant,
                        style = MaterialTheme.typography.bodySmall,
                        maxLines = 1,
                        overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
                    )
                }
                Spacer(Modifier.width(8.dp))
                OptionInfoButton(
                    label = "About the NetMirror server",
                    onClick = onInfo,
                )
            }
            Spacer(Modifier.height(14.dp))
            Surface(
                shape = MaterialTheme.shapes.large,
                color = colors.errorContainer.copy(alpha = 0.55f),
                contentColor = colors.onErrorContainer,
            ) {
                Text(
                    "Warning: a custom server is controlled by a third party. Choosing the wrong URL can break search results, playback and downloads, and the server can see your requests. Only use a server you trust.",
                    style = MaterialTheme.typography.bodySmall,
                    modifier = Modifier.fillMaxWidth().padding(12.dp),
                )
            }
            Spacer(Modifier.height(12.dp))
            OutlinedTextField(
                value = text,
                onValueChange = onTextChange,
                label = { Text("Base URL") },
                placeholder = { Text("https://tv.imgcdn.kim") },
                singleLine = true,
                shape = MaterialTheme.shapes.large,
                modifier = Modifier.fillMaxWidth(),
            )
            Spacer(Modifier.height(6.dp))
            Text(
                "Use only the scheme and host. Reelweft appends /newtv/ endpoints automatically; paths, query strings and fragments are rejected.",
                color = colors.onSurfaceVariant,
                style = MaterialTheme.typography.bodySmall,
            )
            Spacer(Modifier.height(12.dp))
            if (narrow) {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    FocusButton(
                        onClick = onSave,
                        enabled = text.isNotBlank() && text.trim() != savedUrl,
                        modifier = Modifier.fillMaxWidth().heightIn(min = 46.dp),
                    ) {
                        Text("Save server", fontWeight = FontWeight.SemiBold)
                    }
                    FocusOutlinedButton(
                        onClick = onReset,
                        enabled = savedUrl.isNotBlank(),
                        modifier = Modifier.fillMaxWidth().heightIn(min = 46.dp),
                    ) {
                        Text("Use automatic")
                    }
                }
            } else {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    FocusButton(
                        onClick = onSave,
                        enabled = text.isNotBlank() && text.trim() != savedUrl,
                        modifier = Modifier.weight(1f).heightIn(min = 46.dp),
                    ) {
                        Text("Save server", fontWeight = FontWeight.SemiBold)
                    }
                    FocusOutlinedButton(
                        onClick = onReset,
                        enabled = savedUrl.isNotBlank(),
                        modifier = Modifier.weight(1f).heightIn(min = 46.dp),
                    ) {
                        Text("Use automatic")
                    }
                }
            }
        }
    }
}

@Composable
private fun DefaultProviderCard(provider: String, onChange: () -> Unit, onInfo: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    Card(
        shape = MaterialTheme.shapes.extraLarge,
        colors = CardDefaults.cardColors(containerColor = colors.surfaceContainerLow),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
    ) {
        Column(Modifier.fillMaxWidth().padding(20.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Surface(shape = CircleShape, color = colors.primaryContainer) {
                    Icon(
                        Icons.Rounded.Tune,
                        contentDescription = null,
                        tint = colors.onPrimaryContainer,
                        modifier = Modifier.padding(10.dp).size(22.dp),
                    )
                }
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text("Default search provider", color = colors.onSurface, style = MaterialTheme.typography.titleLarge)
                    Text(
                        "Search opens with ${providerLabel(provider)} selected. You can still switch chips for a single search.",
                        color = colors.onSurfaceVariant,
                        style = MaterialTheme.typography.bodySmall,
                    )
                }
                Spacer(Modifier.width(8.dp))
                OptionInfoButton(
                    label = "About the default search provider",
                    onClick = onInfo,
                )
            }
            Spacer(Modifier.height(14.dp))
            FocusOutlinedButton(
                onClick = onChange,
                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
            ) {
                Text("Change provider · ${providerLabel(provider)}", fontWeight = FontWeight.SemiBold)
            }
        }
    }
}

@Composable
private fun SearchHistoryCard(
    historyCount: Int,
    incognito: Boolean,
    onToggleIncognito: (Boolean) -> Unit,
    onClear: () -> Unit,
    onInfo: () -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    Card(
        shape = MaterialTheme.shapes.extraLarge,
        colors = CardDefaults.cardColors(containerColor = colors.surfaceContainerLow),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
    ) {
        Column(Modifier.fillMaxWidth().padding(20.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Surface(shape = CircleShape, color = colors.secondaryContainer) {
                    Icon(
                        Icons.Rounded.History,
                        contentDescription = null,
                        tint = colors.onSecondaryContainer,
                        modifier = Modifier.padding(10.dp).size(22.dp),
                    )
                }
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text("Search and history", color = colors.onSurface, style = MaterialTheme.typography.titleLarge)
                    Text(
                        if (historyCount == 0) {
                            "No recent searches yet."
                        } else {
                            "$historyCount recent ${if (historyCount == 1) "search" else "searches"} saved on this device."
                        },
                        color = colors.onSurfaceVariant,
                        style = MaterialTheme.typography.bodySmall,
                    )
                }
                Spacer(Modifier.width(8.dp))
                OptionInfoButton(
                    label = "About search and watch history",
                    onClick = onInfo,
                )
            }
            Spacer(Modifier.height(12.dp))
            PreferenceSwitchRow(
                title = "Incognito mode",
                detail = "Hide recent searches and stop saving searches, watch history and resume points.",
                checked = incognito,
                enabled = true,
                onCheckedChange = onToggleIncognito,
            )
            Spacer(Modifier.height(8.dp))
            FocusOutlinedButton(
                onClick = onClear,
                enabled = historyCount > 0,
                modifier = Modifier.fillMaxWidth().heightIn(min = 44.dp),
            ) {
                Text("Clear search history")
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun PlaybackCard(appearance: AppearanceSettings, viewModel: AppViewModel, onInfo: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    Card(
        shape = MaterialTheme.shapes.extraLarge,
        colors = CardDefaults.cardColors(containerColor = colors.surfaceContainerLow),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
    ) {
        Column(Modifier.fillMaxWidth().padding(20.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Surface(shape = CircleShape, color = colors.tertiaryContainer) {
                    Icon(
                        Icons.Rounded.Gesture,
                        contentDescription = null,
                        tint = colors.onTertiaryContainer,
                        modifier = Modifier.padding(10.dp).size(22.dp),
                    )
                }
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text("Player", color = colors.onSurface, style = MaterialTheme.typography.titleLarge)
                    Text("Touch gestures and remote controls", color = colors.onSurfaceVariant, style = MaterialTheme.typography.bodySmall)
                }
                Spacer(Modifier.width(8.dp))
                OptionInfoButton(
                    label = "About player settings",
                    onClick = onInfo,
                )
            }
            Spacer(Modifier.height(16.dp))
            PreferenceSwitchRow(
                title = "Player gestures",
                detail = "Double-tap to seek or pause. Drag on the left for brightness or on the right for volume. Pinch to zoom and hold for 2× speed. Turn this off to use only the buttons.",
                checked = appearance.playerGestures,
                enabled = true,
                onCheckedChange = viewModel::setPlayerGestures,
            )
            Spacer(Modifier.height(18.dp))
            Text("Mini-player style", color = colors.onSurface, style = MaterialTheme.typography.titleMedium)
            Spacer(Modifier.height(8.dp))
            SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
                MiniPlayerStyle.entries.forEachIndexed { index, style ->
                    FocusSegmentedButton(
                        selected = appearance.miniPlayerStyle == style,
                        onClick = { viewModel.setMiniPlayerStyle(style) },
                        shape = SegmentedButtonDefaults.itemShape(index = index, count = MiniPlayerStyle.entries.size),
                        label = style.label,
                    )
                }
            }
            Spacer(Modifier.height(8.dp))
            Text(
                "Video only shows a small floating video like YouTube. Video with title keeps the title, episode and source next to the video.",
                color = colors.onSurfaceVariant,
                style = MaterialTheme.typography.bodySmall,
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AppearanceCard(appearance: AppearanceSettings, viewModel: AppViewModel, onInfo: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    val dynamicSupported = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S
    val modes = listOf(ThemeMode.SYSTEM to "System", ThemeMode.LIGHT to "Light", ThemeMode.DARK to "Dark")

    Card(
        shape = MaterialTheme.shapes.extraLarge,
        colors = CardDefaults.cardColors(containerColor = colors.surfaceContainerLow),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
    ) {
        Column(Modifier.fillMaxWidth().padding(20.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Surface(shape = CircleShape, color = colors.primaryContainer) {
                    Icon(
                        Icons.Rounded.Palette,
                        contentDescription = null,
                        tint = colors.onPrimaryContainer,
                        modifier = Modifier.padding(10.dp).size(22.dp),
                    )
                }
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text("Material You", color = colors.onSurface, style = MaterialTheme.typography.titleLarge)
                    Text("Colour, shape and tone throughout the app", color = colors.onSurfaceVariant, style = MaterialTheme.typography.bodySmall)
                }
                Spacer(Modifier.width(8.dp))
                OptionInfoButton(
                    label = "About appearance settings",
                    onClick = onInfo,
                )
            }
            Spacer(Modifier.height(18.dp))
            Text("Theme", color = colors.onSurfaceVariant, style = MaterialTheme.typography.labelLarge)
            Spacer(Modifier.height(8.dp))
            SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
                modes.forEachIndexed { index, (mode, label) ->
                    FocusSegmentedButton(
                        selected = appearance.themeMode == mode,
                        onClick = { viewModel.setThemeMode(mode) },
                        shape = SegmentedButtonDefaults.itemShape(index = index, count = modes.size),
                        label = label,
                    )
                }
            }
            Spacer(Modifier.height(18.dp))
            PreferenceSwitchRow(
                title = "Wallpaper colours",
                detail = if (dynamicSupported) {
                    "Use colours from your wallpaper on Android 12 and newer. When off, Reelweft uses its blue palette."
                } else {
                    "Wallpaper colours require Android 12 or newer. This device uses Reelweft blue."
                },
                checked = appearance.useDynamicColor && dynamicSupported,
                enabled = dynamicSupported,
                onCheckedChange = viewModel::setDynamicColor,
            )
        }
    }
}

@Composable
private fun OptionInfoButton(
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = MaterialTheme.colorScheme
    FocusSurface(
        onClick = onClick,
        modifier = modifier,
        shape = CircleShape,
        color = colors.surfaceContainerHigh,
        contentColor = colors.onSurface,
        pressedScale = 0.9f,
        focusedScale = 1.08f,
    ) {
        Icon(
            Icons.Rounded.Info,
            contentDescription = label,
            modifier = Modifier.padding(10.dp).size(20.dp),
        )
    }
}

@Composable
private fun AdvancedSection(
    savedNetMirrorUrl: String,
    netMirrorText: String,
    onNetMirrorTextChange: (String) -> Unit,
    onSaveNetMirror: () -> Unit,
    onResetNetMirror: () -> Unit,
    onNetMirrorInfo: () -> Unit,
    providers: List<CustomProvider>,
    providerBusy: Boolean,
    onAddProvider: (String, String, (Boolean) -> Unit) -> Unit,
    onToggleProvider: (String, Boolean) -> Unit,
    onRemoveProvider: (String) -> Unit,
    onAdvancedInfo: () -> Unit,
    onCustomProvidersInfo: () -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Card(
            shape = MaterialTheme.shapes.extraLarge,
            colors = CardDefaults.cardColors(containerColor = colors.surfaceContainerLow),
            elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
        ) {
            Column(Modifier.fillMaxWidth().padding(20.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Surface(shape = CircleShape, color = colors.tertiaryContainer) {
                        Icon(
                            Icons.Rounded.Lock,
                            contentDescription = null,
                            tint = colors.onTertiaryContainer,
                            modifier = Modifier.padding(10.dp).size(22.dp),
                        )
                    }
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        Text("Advanced", color = colors.onSurface, style = MaterialTheme.typography.titleLarge)
                        Text(
                            "Custom servers and providers for power users.",
                            color = colors.onSurfaceVariant,
                            style = MaterialTheme.typography.bodySmall,
                        )
                    }
                    Spacer(Modifier.width(8.dp))
                    OptionInfoButton(
                        label = "About advanced settings",
                        onClick = onAdvancedInfo,
                    )
                }
                Spacer(Modifier.height(14.dp))
                Surface(
                    shape = MaterialTheme.shapes.large,
                    color = colors.errorContainer.copy(alpha = 0.55f),
                    contentColor = colors.onErrorContainer,
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(12.dp),
                        verticalAlignment = Alignment.Top,
                    ) {
                        Icon(
                            Icons.Rounded.Lock,
                            contentDescription = null,
                            modifier = Modifier.padding(top = 1.dp).size(18.dp),
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            "Warning: advanced controls can break search, playback and downloads, and a third-party server can see your requests. Only change these if you trust the address and understand the risk.",
                            style = MaterialTheme.typography.bodySmall,
                        )
                    }
                }
            }
        }
        NetMirrorCard(
            savedUrl = savedNetMirrorUrl,
            text = netMirrorText,
            onTextChange = onNetMirrorTextChange,
            onSave = onSaveNetMirror,
            onReset = onResetNetMirror,
            onInfo = onNetMirrorInfo,
        )
        CustomProvidersCard(
            providers = providers,
            busy = providerBusy,
            onAdd = onAddProvider,
            onToggle = onToggleProvider,
            onRemove = onRemoveProvider,
            onInfo = onCustomProvidersInfo,
        )
    }
}

@Composable
private fun CustomProvidersCard(
    providers: List<CustomProvider>,
    busy: Boolean,
    onAdd: (String, String, (Boolean) -> Unit) -> Unit,
    onToggle: (String, Boolean) -> Unit,
    onRemove: (String) -> Unit,
    onInfo: () -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    val custom = providers.filter { !it.isCore }
    var name by remember { mutableStateOf("") }
    var url by remember { mutableStateOf("") }
    var saving by remember { mutableStateOf(false) }
    val working = saving || busy

    Card(
        shape = MaterialTheme.shapes.extraLarge,
        colors = CardDefaults.cardColors(containerColor = colors.surfaceContainerLow),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
    ) {
        Column(Modifier.fillMaxWidth().padding(20.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Surface(shape = CircleShape, color = colors.primaryContainer) {
                    Icon(
                        Icons.Rounded.Add,
                        contentDescription = null,
                        tint = colors.onPrimaryContainer,
                        modifier = Modifier.padding(10.dp).size(22.dp),
                    )
                }
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text("Custom providers", color = colors.onSurface, style = MaterialTheme.typography.titleLarge)
                    Text(
                        "Add Stremio-compatible add-ons for search and streams.",
                        color = colors.onSurfaceVariant,
                        style = MaterialTheme.typography.bodySmall,
                    )
                }
                Spacer(Modifier.width(8.dp))
                OptionInfoButton(
                    label = "About custom providers",
                    onClick = onInfo,
                )
            }
            Spacer(Modifier.height(16.dp))
            OutlinedTextField(
                value = name,
                onValueChange = { name = it },
                label = { Text("Provider name (optional)") },
                placeholder = { Text("Uses the manifest name") },
                singleLine = true,
                shape = MaterialTheme.shapes.large,
                modifier = Modifier.fillMaxWidth(),
            )
            Spacer(Modifier.height(10.dp))
            OutlinedTextField(
                value = url,
                onValueChange = { url = it },
                label = { Text("Base URL or manifest URL") },
                placeholder = { Text("https://example.com/manifest.json") },
                singleLine = true,
                shape = MaterialTheme.shapes.large,
                modifier = Modifier.fillMaxWidth(),
            )
            Spacer(Modifier.height(6.dp))
            Text(
                "Paste a Stremio add-on address. Reelweft checks the manifest and reads the name, types and resources from it. A base URL is enough; /manifest.json is added for you.",
                color = colors.onSurfaceVariant,
                style = MaterialTheme.typography.bodySmall,
            )
            Spacer(Modifier.height(12.dp))
            FocusButton(
                onClick = {
                    if (!working) {
                        saving = true
                        onAdd(url.trim(), name.trim()) { ok ->
                            saving = false
                            if (ok) {
                                name = ""
                                url = ""
                            }
                        }
                    }
                },
                enabled = url.isNotBlank() && !working,
                modifier = Modifier.fillMaxWidth().heightIn(min = 46.dp),
            ) {
                if (working) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(18.dp),
                        strokeWidth = 2.dp,
                        color = MaterialTheme.colorScheme.onPrimary,
                    )
                    Spacer(Modifier.width(8.dp))
                }
                Text(
                    if (working) "Checking provider…" else "Add provider",
                    fontWeight = FontWeight.SemiBold,
                )
            }
            if (custom.isNotEmpty()) {
                Spacer(Modifier.height(18.dp))
                Text(
                    "Added providers",
                    color = colors.onSurfaceVariant,
                    style = MaterialTheme.typography.labelLarge,
                )
                Spacer(Modifier.height(8.dp))
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    custom.forEach { provider ->
                        Surface(
                            shape = MaterialTheme.shapes.large,
                            color = colors.surfaceContainerHigh,
                        ) {
                            Column(
                                modifier = Modifier.fillMaxWidth().padding(12.dp),
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Column(Modifier.weight(1f)) {
                                        Text(
                                            provider.name,
                                            color = if (provider.enabled) colors.onSurface else colors.onSurfaceVariant,
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.SemiBold,
                                            maxLines = 2,
                                            overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
                                        )
                                        val details = listOfNotNull(
                                            provider.version?.takeIf { it.isNotBlank() }?.let { "v$it" },
                                            provider.description?.takeIf { it.isNotBlank() },
                                        ).joinToString(" · ")
                                        if (details.isNotBlank()) {
                                            Text(
                                                details,
                                                color = colors.onSurfaceVariant,
                                                style = MaterialTheme.typography.bodySmall,
                                                maxLines = 2,
                                                overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
                                            )
                                        }
                                    }
                                    Spacer(Modifier.width(8.dp))
                                    FocusSwitch(
                                        checked = provider.enabled,
                                        onCheckedChange = { onToggle(provider.manifestUrl, it) },
                                    )
                                }
                                val capabilityLabels = buildList {
                                    if (provider.providesCatalog) add("catalog")
                                    if (provider.providesMeta) add("details")
                                    if (provider.providesStream) add("streams")
                                }
                                val summary = listOfNotNull(
                                    capabilityLabels.joinToString(" · ").takeIf { it.isNotBlank() },
                                    provider.types.takeIf { it.isNotEmpty() }?.joinToString(", "),
                                ).joinToString(" · ")
                                if (summary.isNotBlank()) {
                                    Spacer(Modifier.height(4.dp))
                                    Text(
                                        summary,
                                        color = colors.onSurfaceVariant,
                                        style = MaterialTheme.typography.labelSmall,
                                    )
                                }
                                Spacer(Modifier.height(6.dp))
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text(
                                        provider.manifestUrl,
                                        color = colors.onSurfaceVariant,
                                        style = MaterialTheme.typography.labelSmall,
                                        maxLines = 1,
                                        overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f),
                                    )
                                    Spacer(Modifier.width(8.dp))
                                    FocusTextButton(onClick = { onRemove(provider.manifestUrl) }) {
                                        Icon(
                                            Icons.Rounded.Delete,
                                            contentDescription = null,
                                            modifier = Modifier.size(16.dp),
                                        )
                                        Spacer(Modifier.width(4.dp))
                                        Text("Remove")
                                    }
                                }
                            }
                        }
                    }
                }
            } else {
                Spacer(Modifier.height(14.dp))
                Surface(
                    shape = MaterialTheme.shapes.large,
                    color = colors.surfaceContainerHigh,
                ) {
                    Text(
                        "No custom providers yet. Cinemeta metadata is built in and stays enabled. Added providers appear under Custom providers in Search after you turn one on.",
                        color = colors.onSurfaceVariant,
                        style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.fillMaxWidth().padding(12.dp),
                    )
                }
            }
        }
    }
}

private enum class SettingsGuide {
    Appearance,
    Player,
    DefaultProvider,
    SearchHistory,
    Advanced,
    NetMirror,
    CustomProviders,
}

@Composable
private fun SettingsGuideDialog(
    guide: SettingsGuide,
    onDismiss: () -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    val title: String
    val paragraphs: List<String>
    when (guide) {
        SettingsGuide.Appearance -> {
            title = "Appearance and colours"
            paragraphs = listOf(
                "Theme controls the whole app. System follows your phone's light or dark setting, Light keeps a bright background, and Dark keeps a dim one.",
                "Wallpaper colours takes colours from your Android 12 or newer wallpaper. When it is off or your Android version is older, Reelweft uses its own blue palette.",
                "These choices only change how Reelweft looks. They do not change your searches, downloads or saved titles.",
            )
        }
        SettingsGuide.Player -> {
            title = "Player"
            paragraphs = listOf(
                "Player gestures add VLC-style touch shortcuts on the video. Double-tap the left or right side to skip 10 seconds, double-tap the middle to pause, drag sideways to scrub, drag on the left for brightness or on the right for volume, and pinch to zoom. Hold to play at 2× speed.",
                "Turn gestures off if you only want the on-screen buttons. TV remotes and keyboards always use the buttons.",
                "Mini-player style sets what stays on screen when you minimize a playing video. Video only shows a small video window. Video with title also shows the title, episode and source.",
            )
        }
        SettingsGuide.DefaultProvider -> {
            title = "Default search provider"
            paragraphs = listOf(
                "This picks the provider chip Search starts with each time you open it.",
                "All searches every built-in provider together, takes the first results from each, and still shows the rest if one provider is down. Picking one provider searches only that source.",
                "Changing a chip on the Search screen affects that visit only. Use this setting to change the starting choice. Custom providers appear in the list after you add one in Advanced settings.",
            )
        }
        SettingsGuide.SearchHistory -> {
            title = "Search and watch history"
            paragraphs = listOf(
                "Reelweft stores up to 20 recent searches on this device and shows them when the Search field is empty. Watch history and resume points are saved separately for titles you play.",
                "You can delete one search from the Search screen or clear the whole search list here. Incognito mode hides recent searches and stops new searches, watch progress and resume points from being saved.",
                "Downloads, watchlist items and playlists you add on purpose are still saved while incognito is on. Clearing search history does not remove downloads or saved lists.",
            )
        }
        SettingsGuide.Advanced -> {
            title = "Advanced settings"
            paragraphs = listOf(
                "Advanced settings are for custom servers and custom providers. They are kept in one place because a bad address can break search, details, playback or downloads.",
                "A custom server or provider is run by another person or service. It can see your IP address, search terms and playback requests. Only add an address you trust.",
                "Reelweft cannot check whether a custom source is legal, safe or still online. If things stop working, remove the custom entry or switch back to the built-in choice.",
            )
        }
        SettingsGuide.NetMirror -> {
            title = "Custom NetMirror server"
            paragraphs = listOf(
                "Reelweft normally discovers a working NetMirror/NewTV server automatically. If that fails, you can point it at a server you trust.",
                "How to find a usable base URL: open a working NetMirror/NewTV site in your browser, then copy the site address only, such as https://tv.imgcdn.kim. Do not include a page path, query string or fragment. Paste that address here and tap Save. Reelweft adds the /newtv/ API paths itself.",
                "Only use an https:// address you trust. Third-party mirrors can change or disappear, and Reelweft cannot guarantee their content or availability. Use automatic at any time to go back to discovery.",
            )
        }
        SettingsGuide.CustomProviders -> {
            title = "Custom providers"
            paragraphs = listOf(
                "Reelweft supports the Stremio add-on format for custom providers. Enter the add-on's base URL or manifest URL. A base URL is the site address without a path, such as https://addon.example.com. Reelweft looks for /manifest.json and adds it when it is missing. If you already copied a full manifest URL, paste that instead.",
                "When you tap Add provider, Reelweft fetches the manifest, reads its name, types and supported resources, and saves it on this device. The optional name field replaces the manifest name inside Reelweft.",
                "An add-on can supply search catalogs, title details, stream links, or any combination of them. Stream links must point to direct HTTP or HTTPS video files. Torrents, magnets and local file links are ignored.",
                "Cinemeta metadata is built in and stays enabled so titles from IMDb-style IDs can load details. Enabled custom providers appear under Custom providers in Search.",
                "Use the switch to turn a provider off without deleting it. Remove deletes the saved manifest from Reelweft. Reelweft checks the manifest address before saving, but it does not vouch for the provider or its content.",
            )
        }
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        icon = { Icon(Icons.Rounded.Info, contentDescription = null) },
        title = { Text(title) },
        text = {
            Column(
                modifier = Modifier.heightIn(max = 420.dp).verticalScroll(rememberScrollState()),
            ) {
                paragraphs.forEachIndexed { index, paragraph ->
                    if (index > 0) Spacer(Modifier.height(10.dp))
                    Text(
                        paragraph,
                        color = colors.onSurface,
                        style = MaterialTheme.typography.bodyMedium,
                    )
                }
            }
        },
        confirmButton = {
            FocusTextButton(onClick = onDismiss) { Text("Got it") }
        },
    )
}

@Composable
private fun SettingsReveal(
    index: Int,
    content: @Composable () -> Unit,
) {
    var shown by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { shown = true }
    val delay = index * 45
    val alpha by animateFloatAsState(
        targetValue = if (shown) 1f else 0f,
        animationSpec = tween(Motion.Medium, delayMillis = delay),
        label = "settings-reveal-alpha",
    )
    val offset by animateDpAsState(
        targetValue = if (shown) 0.dp else 22.dp,
        animationSpec = tween(Motion.Medium, delayMillis = delay),
        label = "settings-reveal-offset",
    )
    Box(
        modifier = Modifier.graphicsLayer {
            this.alpha = alpha
            translationY = offset.toPx()
        },
    ) {
        content()
    }
}

@Composable
private fun InfoRow(label: String, value: String) {
    val colors = MaterialTheme.colorScheme
    Row(Modifier.fillMaxWidth().padding(vertical = 3.dp)) {
        Text(label, color = colors.onSurfaceVariant, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.width(88.dp))
        Text(value, color = colors.onSurface, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
    }
}
