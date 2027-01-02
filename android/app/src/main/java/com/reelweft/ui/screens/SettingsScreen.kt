package com.reelweft.ui.screens

import android.content.Intent
import android.net.Uri
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Gesture
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.OpenInNew
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Storage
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
import androidx.compose.ui.platform.LocalClipboardManager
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
import com.reelweft.download.DownloadPreferences
import com.reelweft.player.PlayerPreferences
import com.reelweft.player.PlayerPreferencesStore
import com.reelweft.download.DownloadPreferencesStore
import com.reelweft.ui.theme.AppearanceSettings
import com.reelweft.ui.theme.MiniPlayerStyle
import com.reelweft.ui.theme.ThemeMode
import com.reelweft.update.UpdateChannel

@Composable
fun SettingsScreen(viewModel: AppViewModel) {
    val appearance by viewModel.appearance.collectAsStateWithLifecycle()
    val downloadPreferences by viewModel.downloadPreferences.collectAsStateWithLifecycle()
    val playerPreferences by viewModel.playerPreferences.collectAsStateWithLifecycle()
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
    var showProviderPicker by remember { mutableStateOf(false) }
    var infoGuide by remember { mutableStateOf<SettingsGuide?>(null) }
    var netMirrorText by remember { mutableStateOf(netMirrorUrl) }
    var showProviderEditor by remember { mutableStateOf(false) }
    var editingProvider by remember { mutableStateOf<CustomProvider?>(null) }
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
                                scaleX = backMotion.scale.value
                                scaleY = backMotion.scale.value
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
                    PlaybackCard(appearance, playerPreferences, viewModel) { infoGuide = SettingsGuide.Player }
                }
            }
            item(key = "downloads", contentType = "card") {
                SettingsReveal(3) {
                    DownloadSettingsCard(downloadPreferences, viewModel) {
                        infoGuide = SettingsGuide.Downloads
                    }
                }
            }
            item(key = "default-provider", contentType = "card") {
                SettingsReveal(4) {
                    DefaultProviderCard(defaultProvider, customProviders, { showProviderPicker = true }) {
                        infoGuide = SettingsGuide.DefaultProvider
                    }
                }
            }
            item(key = "search-history", contentType = "card") {
                SettingsReveal(5) {
                    SearchHistoryCard(
                        historyCount = history.size,
                        incognito = incognito,
                        onToggleIncognito = viewModel::setIncognito,
                        onClear = viewModel::clearSearchHistory,
                        onInfo = { infoGuide = SettingsGuide.SearchHistory },
                    )
                }
            }
            item(key = "advanced", span = { GridItemSpan(maxLineSpan) }, contentType = "card") {
                SettingsReveal(6) {
                    AdvancedSection(
                        savedNetMirrorUrl = netMirrorUrl,
                        netMirrorText = netMirrorText,
                        onNetMirrorTextChange = { netMirrorText = it },
                        onSaveNetMirror = { viewModel.setNetMirrorBaseUrl(netMirrorText.trim()) },
                        onResetNetMirror = {
                            viewModel.resetNetMirrorBaseUrl()
                        },
                        onNetMirrorInfo = { infoGuide = SettingsGuide.NetMirror },
                        providers = customProviders,
                        providerBusy = customProviderBusy,
                        onAddProvider = {
                            editingProvider = null
                            showProviderEditor = true
                        },
                        onEditProvider = { provider ->
                            editingProvider = provider
                            showProviderEditor = true
                        },
                        onToggleProvider = { provider, enabled ->
                            viewModel.setCustomProviderEnabled(provider.id, provider.manifestUrl, enabled)
                        },
                        onRemoveProvider = { provider ->
                            viewModel.removeCustomProvider(provider.id, provider.manifestUrl)
                        },
                        onAdvancedInfo = { infoGuide = SettingsGuide.Advanced },
                        onCustomProvidersInfo = { infoGuide = SettingsGuide.CustomProviders },
                    )
                }
            }

            item(key = "tools", span = { GridItemSpan(maxLineSpan) }, contentType = "card") {
                SettingsReveal(7) {
                    ToolsCard(viewModel)
                }
            }

            item(key = "about", contentType = "card") {
                SettingsReveal(7) {
                Card(
                    shape = MaterialTheme.shapes.extraLarge,
                    colors = CardDefaults.cardColors(containerColor = colors.surfaceContainerLow),
                    elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
                ) {
                    Column(Modifier.fillMaxWidth().padding(20.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                "About Reelweft",
                                color = colors.onSurface,
                                style = MaterialTheme.typography.titleLarge,
                                modifier = Modifier.weight(1f),
                            )
                            Spacer(Modifier.width(8.dp))
                            OptionInfoButton(
                                label = "About Reelweft",
                                onClick = { infoGuide = SettingsGuide.About },
                            )
                        }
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
                        FocusOutlinedButton(
                            onClick = viewModel::openTutorial,
                            modifier = Modifier.fillMaxWidth().heightIn(min = 46.dp),
                        ) {
                            Text("Replay app tour", fontWeight = FontWeight.SemiBold)
                        }
                        Spacer(Modifier.height(10.dp))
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
                SettingsReveal(8) {
                Card(
                    shape = MaterialTheme.shapes.extraLarge,
                    colors = CardDefaults.cardColors(containerColor = colors.tertiaryContainer, contentColor = colors.onTertiaryContainer),
                    elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
                ) {
                    Column(Modifier.fillMaxWidth().padding(20.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                "Channels and signing",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.weight(1f),
                            )
                            Spacer(Modifier.width(8.dp))
                            OptionInfoButton(
                                label = "About update channels and signing",
                                onClick = { infoGuide = SettingsGuide.Development },
                            )
                        }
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
                SettingsReveal(9) {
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

    if (showProviderPicker) {
        ProviderPickerDialog(
            selectedId = defaultProvider,
            options = providerOptions(customProviders),
            onSelect = { provider ->
                viewModel.setDefaultSearchProvider(provider)
                showProviderPicker = false
            },
            onDismiss = { showProviderPicker = false },
        )
    }

    if (showProviderEditor) {
        CustomProviderEditorDialog(
            editing = editingProvider,
            providers = customProviders,
            busy = customProviderBusy,
            onSave = { url, name, onDone ->
                viewModel.saveCustomProvider(editingProvider?.id, url, name) { error ->
                    onDone(error)
                    if (error == null) {
                        showProviderEditor = false
                        editingProvider = null
                    }
                }
            },
            onDismiss = {
                if (!customProviderBusy) {
                    showProviderEditor = false
                    editingProvider = null
                }
            },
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
private fun DefaultProviderCard(
    provider: String,
    customProviders: List<CustomProvider>,
    onChange: () -> Unit,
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
                        "Search opens with ${providerLabel(provider, customProviders)} selected. You can still switch chips for a single search.",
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
                Text("Change provider · ${providerLabel(provider, customProviders)}", fontWeight = FontWeight.SemiBold)
            }
        }
    }
}

@Composable
private fun ToolsCard(viewModel: AppViewModel) {
    val colors = MaterialTheme.colorScheme
    val health by viewModel.providerHealth.collectAsStateWithLifecycle()
    val checking by viewModel.providerHealthChecking.collectAsStateWithLifecycle()
    val exportLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json"),
    ) { uri ->
        if (uri != null) viewModel.saveBackupToUri(uri)
    }
    val restoreLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument(),
    ) { uri ->
        if (uri != null) viewModel.restoreBackupFromUri(uri)
    }
    Card(
        shape = MaterialTheme.shapes.extraLarge,
        colors = CardDefaults.cardColors(containerColor = colors.surfaceContainerLow),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
    ) {
        Column(Modifier.fillMaxWidth().padding(20.dp)) {
            Text("Backup and tools", color = colors.onSurface, style = MaterialTheme.typography.titleLarge)
            Spacer(Modifier.height(4.dp))
            Text(
                "Your library and preferences stay local. Export a JSON backup whenever you want, or restore one on another install.",
                color = colors.onSurfaceVariant,
                style = MaterialTheme.typography.bodySmall,
            )
            Spacer(Modifier.height(14.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                FocusButton(
                    onClick = {
                        exportLauncher.launch("reelweft-backup-${BuildConfig.VERSION_NAME}.json")
                    },
                    modifier = Modifier.weight(1f).heightIn(min = 46.dp),
                ) {
                    Text("Export backup", fontWeight = FontWeight.SemiBold, maxLines = 1)
                }
                FocusOutlinedButton(
                    onClick = { restoreLauncher.launch(arrayOf("application/json", "text/plain", "*/*")) },
                    modifier = Modifier.weight(1f).heightIn(min = 46.dp),
                ) {
                    Text("Restore backup", maxLines = 1)
                }
            }
            Spacer(Modifier.height(10.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                FocusOutlinedButton(
                    onClick = viewModel::openStorage,
                    modifier = Modifier.weight(1f).heightIn(min = 46.dp),
                ) {
                    Icon(Icons.Rounded.Storage, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Storage", maxLines = 1)
                }
                FocusOutlinedButton(
                    onClick = viewModel::openWhatsNew,
                    modifier = Modifier.weight(1f).heightIn(min = 46.dp),
                ) {
                    Text("What's new", maxLines = 1)
                }
            }
            Spacer(Modifier.height(18.dp))
            Text("Provider health", color = colors.onSurface, style = MaterialTheme.typography.titleMedium)
            Spacer(Modifier.height(4.dp))
            Text(
                "Test every built-in and enabled custom provider with a quick search. Results appear as each source answers.",
                color = colors.onSurfaceVariant,
                style = MaterialTheme.typography.bodySmall,
            )
            Spacer(Modifier.height(10.dp))
            FocusOutlinedButton(
                onClick = viewModel::runProviderHealthCheck,
                enabled = !checking,
                modifier = Modifier.fillMaxWidth().heightIn(min = 46.dp),
            ) {
                if (checking) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(18.dp),
                        strokeWidth = 2.dp,
                    )
                    Spacer(Modifier.width(8.dp))
                }
                Text(if (checking) "Testing providers…" else "Test providers", fontWeight = FontWeight.SemiBold)
            }
            if (health.isNotEmpty()) {
                Spacer(Modifier.height(10.dp))
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    health.forEach { result ->
                        Surface(
                            shape = MaterialTheme.shapes.medium,
                            color = if (result.ok) colors.secondaryContainer else colors.errorContainer,
                            contentColor = if (result.ok) colors.onSecondaryContainer else colors.onErrorContainer,
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Icon(
                                    if (result.ok) Icons.Rounded.CheckCircle else Icons.Rounded.ErrorOutline,
                                    contentDescription = if (result.ok) "Healthy" else "Failed",
                                    modifier = Modifier.size(18.dp),
                                )
                                Spacer(Modifier.width(8.dp))
                                Text(
                                    result.label,
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.SemiBold,
                                    modifier = Modifier.weight(1f),
                                )
                                Spacer(Modifier.width(8.dp))
                                Text(
                                    result.detail,
                                    style = MaterialTheme.typography.labelSmall,
                                    maxLines = 2,
                                )
                            }
                        }
                    }
                }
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
private fun PlaybackCard(
    appearance: AppearanceSettings,
    playerPreferences: PlayerPreferences,
    viewModel: AppViewModel,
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
            Spacer(Modifier.height(16.dp))
            PreferenceSwitchRow(
                title = "Autoplay next episode",
                detail = "When an episode ends, show a 5-second countdown with Play now and Cancel. Turn this off to always stop at the end.",
                checked = playerPreferences.autoplayNext,
                enabled = true,
                onCheckedChange = viewModel::setAutoplayNext,
            )
            Spacer(Modifier.height(16.dp))
            Text("Subtitle size", color = colors.onSurface, style = MaterialTheme.typography.titleMedium)
            Spacer(Modifier.height(8.dp))
            val sizes = PlayerPreferencesStore.SUBTITLE_SIZES
            SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
                sizes.forEachIndexed { index, value ->
                    FocusSegmentedButton(
                        selected = playerPreferences.subtitleSize == value,
                        onClick = { viewModel.setSubtitleSize(value) },
                        shape = SegmentedButtonDefaults.itemShape(index = index, count = sizes.size),
                        label = PlayerPreferencesStore.subtitleSizeLabel(value),
                    )
                }
            }
            Spacer(Modifier.height(14.dp))
            Text("Subtitle background", color = colors.onSurface, style = MaterialTheme.typography.titleMedium)
            Spacer(Modifier.height(8.dp))
            val backgrounds = PlayerPreferencesStore.SUBTITLE_BACKGROUNDS
            SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
                backgrounds.forEachIndexed { index, value ->
                    FocusSegmentedButton(
                        selected = playerPreferences.subtitleBackground == value,
                        onClick = { viewModel.setSubtitleBackground(value) },
                        shape = SegmentedButtonDefaults.itemShape(index = index, count = backgrounds.size),
                        label = PlayerPreferencesStore.subtitleBackgroundLabel(value),
                    )
                }
            }
            Spacer(Modifier.height(14.dp))
            Text("Subtitle position", color = colors.onSurface, style = MaterialTheme.typography.titleMedium)
            Spacer(Modifier.height(8.dp))
            val positions = PlayerPreferencesStore.SUBTITLE_POSITIONS
            SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
                positions.forEachIndexed { index, value ->
                    FocusSegmentedButton(
                        selected = playerPreferences.subtitlePosition == value,
                        onClick = { viewModel.setSubtitlePosition(value) },
                        shape = SegmentedButtonDefaults.itemShape(index = index, count = positions.size),
                        label = PlayerPreferencesStore.subtitlePositionLabel(value),
                    )
                }
            }
            Spacer(Modifier.height(8.dp))
            Text(
                "Playback speed and your last chosen quality are remembered for future titles. Subtitles use these size, background and position settings in the player.",
                color = colors.onSurfaceVariant,
                style = MaterialTheme.typography.bodySmall,
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun DownloadSettingsCard(
    preferences: DownloadPreferences,
    viewModel: AppViewModel,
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
                        Icons.Rounded.Download,
                        contentDescription = null,
                        tint = colors.onSecondaryContainer,
                        modifier = Modifier.padding(10.dp).size(22.dp),
                    )
                }
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text("Downloads", color = colors.onSurface, style = MaterialTheme.typography.titleLarge)
                    Text("Wi-Fi, queue size and default quality", color = colors.onSurfaceVariant, style = MaterialTheme.typography.bodySmall)
                }
                Spacer(Modifier.width(8.dp))
                OptionInfoButton(
                    label = "About download settings",
                    onClick = onInfo,
                )
            }
            Spacer(Modifier.height(14.dp))
            PreferenceSwitchRow(
                title = "Download only on Wi-Fi",
                detail = "New downloads wait in the queue until Wi-Fi or Ethernet is connected. Already running downloads finish their current item.",
                checked = preferences.wifiOnly,
                enabled = true,
                onCheckedChange = viewModel::setDownloadWifiOnly,
            )
            Spacer(Modifier.height(16.dp))
            Text("At the same time", color = colors.onSurface, style = MaterialTheme.typography.titleMedium)
            Spacer(Modifier.height(8.dp))
            SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
                listOf(1, 2, 3).forEachIndexed { index, count ->
                    FocusSegmentedButton(
                        selected = preferences.maxConcurrent == count,
                        onClick = { viewModel.setDownloadMaxConcurrent(count) },
                        shape = SegmentedButtonDefaults.itemShape(index = index, count = 3),
                        label = "$count",
                    )
                }
            }
            Spacer(Modifier.height(4.dp))
            Text(
                "How many downloads can run together. One is the gentlest on data and storage.",
                color = colors.onSurfaceVariant,
                style = MaterialTheme.typography.bodySmall,
            )
            Spacer(Modifier.height(16.dp))
            Text("Default quality for batches", color = colors.onSurface, style = MaterialTheme.typography.titleMedium)
            Spacer(Modifier.height(8.dp))
            val options = DownloadPreferencesStore.QUALITY_OPTIONS
            SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
                options.forEachIndexed { index, (value, label) ->
                    FocusSegmentedButton(
                        selected = preferences.defaultQuality == value,
                        onClick = { viewModel.setDownloadDefaultQuality(value) },
                        shape = SegmentedButtonDefaults.itemShape(index = index, count = options.size),
                        label = label,
                    )
                }
            }
            Spacer(Modifier.height(4.dp))
            Text(
                "Auto picks the first available source. A specific quality tries to match that quality first when selecting multiple episodes or seasons.",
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
    onAddProvider: () -> Unit,
    onEditProvider: (CustomProvider) -> Unit,
    onToggleProvider: (CustomProvider, Boolean) -> Unit,
    onRemoveProvider: (CustomProvider) -> Unit,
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
            onEdit = onEditProvider,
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
    onAdd: () -> Unit,
    onEdit: (CustomProvider) -> Unit,
    onToggle: (CustomProvider, Boolean) -> Unit,
    onRemove: (CustomProvider) -> Unit,
    onInfo: () -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    val custom = providers.filter { !it.isCore }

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
                        "Add Stremio-compatible add-ons for search, catalogs and streams.",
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
            Spacer(Modifier.height(14.dp))
            Surface(
                shape = MaterialTheme.shapes.large,
                color = colors.surfaceContainerHigh,
            ) {
                Column(
                    modifier = Modifier.fillMaxWidth().padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Text(
                        "How it works",
                        color = colors.onSurface,
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.SemiBold,
                    )
                    Text(
                        "1. Tap Add provider and paste the add-on link (it usually ends in /manifest.json).\n" +
                            "2. Give it a name to show in Search, or leave the name empty to show as Custom providers.\n" +
                            "3. Turn it on. It gets its own chip in Search and the All search includes it too.",
                        color = colors.onSurfaceVariant,
                        style = MaterialTheme.typography.bodySmall,
                    )
                }
            }
            Spacer(Modifier.height(12.dp))
            FocusButton(
                onClick = onAdd,
                enabled = !busy,
                modifier = Modifier.fillMaxWidth().heightIn(min = 46.dp),
            ) {
                Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text("Add provider", fontWeight = FontWeight.SemiBold)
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
                                            provider.displayLabel.ifBlank { "Custom providers" },
                                            color = if (provider.enabled) colors.onSurface else colors.onSurfaceVariant,
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.SemiBold,
                                            maxLines = 2,
                                            overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
                                        )
                                        if (!provider.displayName.isNullOrBlank() &&
                                            provider.name.isNotBlank() &&
                                            provider.name != provider.displayLabel
                                        ) {
                                            Text(
                                                "Add-on: ${provider.name}",
                                                color = colors.onSurfaceVariant,
                                                style = MaterialTheme.typography.labelSmall,
                                                maxLines = 1,
                                                overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
                                            )
                                        }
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
                                        onCheckedChange = { onToggle(provider, it) },
                                        enabled = !busy,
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
                                Text(
                                    provider.manifestUrl,
                                    color = colors.onSurfaceVariant,
                                    style = MaterialTheme.typography.labelSmall,
                                    maxLines = 1,
                                    overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
                                )
                                Spacer(Modifier.height(10.dp))
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    FocusOutlinedButton(
                                        onClick = { onEdit(provider) },
                                        enabled = !busy,
                                        modifier = Modifier.weight(1f).heightIn(min = 42.dp),
                                    ) {
                                        Icon(Icons.Rounded.Edit, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(6.dp))
                                        Text("Edit")
                                    }
                                    FocusOutlinedButton(
                                        onClick = { onRemove(provider) },
                                        enabled = !busy,
                                        modifier = Modifier.weight(1f).heightIn(min = 42.dp),
                                    ) {
                                        Icon(Icons.Rounded.Delete, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(6.dp))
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
                        "No custom providers yet. Tap Add provider to add one. Its name becomes a chip in Search, and catalog providers also appear as a Home chip. The All search includes enabled add-ons too. Cinemeta metadata is built in and stays enabled.",
                        color = colors.onSurfaceVariant,
                        style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.fillMaxWidth().padding(12.dp),
                    )
                }
            }
        }
    }
}

private fun normalizeAddonLink(raw: String): String {
    var link = raw.trim()
    if (link.startsWith("stremio://", ignoreCase = true)) {
        link = "https://" + link.substring("stremio://".length)
    } else if (!link.startsWith("http://", ignoreCase = true) &&
        !link.startsWith("https://", ignoreCase = true)
    ) {
        link = "https://$link"
    }
    val cutIndex = link.indexOfFirst { it == '?' || it == '#' }
    val cut = if (cutIndex >= 0) cutIndex else link.length
    val base = link.substring(0, cut).trimEnd('/')
    val suffix = link.substring(cut)
    val withManifest = if (base.endsWith("/manifest.json", ignoreCase = true)) {
        base
    } else {
        "$base/manifest.json"
    }
    return withManifest + suffix
}

@Composable
private fun CustomProviderEditorDialog(
    editing: CustomProvider?,
    providers: List<CustomProvider>,
    busy: Boolean,
    onSave: (String, String, (String?) -> Unit) -> Unit,
    onDismiss: () -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    val clipboard = LocalClipboardManager.current
    val editingKey = editing?.id
    var name by remember(editingKey) { mutableStateOf(editing?.displayName.orEmpty()) }
    var link by remember(editingKey) { mutableStateOf(editing?.manifestUrl.orEmpty()) }
    var error by remember(editingKey) { mutableStateOf<String?>(null) }
    var saving by remember(editingKey) { mutableStateOf(false) }
    val working = saving || busy
    val pasteFromClipboard = {
        val pasted = clipboard.getText()?.text?.trim().orEmpty()
        if (pasted.isEmpty()) {
            error = "Clipboard is empty. Copy the add-on link first."
        } else {
            link = pasted
            error = null
        }
    }
    val submit = {
        if (!working) {
            val rawLink = link.trim()
            val duplicate = if (rawLink.isNotBlank()) {
                val normalized = normalizeAddonLink(rawLink)
                providers.firstOrNull { provider ->
                    !provider.isCore && provider.id != editing?.id &&
                        normalizeAddonLink(provider.manifestUrl) == normalized
                }
            } else {
                null
            }
            when {
                rawLink.isEmpty() -> error = "Paste the add-on link first."
                rawLink.any { it.isWhitespace() } -> error = "A link cannot contain spaces."
                !rawLink.startsWith("http://", true) &&
                    !rawLink.startsWith("https://", true) &&
                    !rawLink.startsWith("stremio://", true) &&
                    !rawLink.contains(".") ->
                    error = "Enter a valid add-on link, like https://addon.example.com/manifest.json"
                duplicate != null ->
                    error = "That link is already added as \"${duplicate.displayLabel}\". Use Edit on that provider instead."
                else -> {
                    error = null
                    saving = true
                    onSave(rawLink, name.trim()) { resultError ->
                        saving = false
                        error = resultError
                    }
                }
            }
        }
    }

    AlertDialog(
        onDismissRequest = { if (!working) onDismiss() },
        title = {
            Text(if (editing == null) "Add custom provider" else "Edit provider")
        },
        text = {
            Column(
                modifier = Modifier
                    .heightIn(max = 520.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                OutlinedTextField(
                    value = name,
                    onValueChange = {
                        name = it
                        error = null
                    },
                    label = { Text("Provider name (optional)") },
                    placeholder = { Text("Custom providers") },
                    singleLine = true,
                    enabled = !working,
                    shape = MaterialTheme.shapes.large,
                    modifier = Modifier.fillMaxWidth(),
                )
                Text(
                    "Leave this empty to show as Custom providers. Type a name to show that name in Search and the provider picker.",
                    color = colors.onSurfaceVariant,
                    style = MaterialTheme.typography.bodySmall,
                    modifier = Modifier.padding(horizontal = 4.dp),
                )
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(
                    value = link,
                    onValueChange = {
                        link = it
                        error = null
                    },
                    label = { Text("Add-on link") },
                    placeholder = { Text("https://addon.example.com/manifest.json") },
                    singleLine = true,
                    enabled = !working,
                    shape = MaterialTheme.shapes.large,
                    modifier = Modifier.fillMaxWidth(),
                )
                Spacer(Modifier.height(4.dp))
                FocusOutlinedButton(
                    onClick = pasteFromClipboard,
                    enabled = !working,
                    modifier = Modifier.fillMaxWidth().heightIn(min = 44.dp),
                ) {
                    Text("Paste from clipboard")
                }
                Spacer(Modifier.height(8.dp))
                Surface(
                    shape = MaterialTheme.shapes.large,
                    color = colors.surfaceContainerHigh,
                ) {
                    Text(
                        "1. Open the add-on page and choose Install or Copy link.\n" +
                            "2. Copy the link that ends in /manifest.json. stremio:// links work too.\n" +
                            "3. Paste it above and tap ${if (editing == null) "Add provider" else "Save changes"}. Reelweft checks the manifest before saving.",
                        color = colors.onSurfaceVariant,
                        style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.fillMaxWidth().padding(12.dp),
                    )
                }
                Text(
                    "Example: https://addon.example.com/manifest.json. Replace it with the link from the add-on you trust.",
                    color = colors.onSurfaceVariant,
                    style = MaterialTheme.typography.labelSmall,
                    modifier = Modifier.padding(horizontal = 4.dp, vertical = 4.dp),
                )
                if (error != null) {
                    Text(
                        error!!,
                        color = colors.error,
                        style = MaterialTheme.typography.bodySmall,
                        fontWeight = FontWeight.Medium,
                        modifier = Modifier.padding(horizontal = 4.dp),
                    )
                }
            }
        },
        confirmButton = {
            FocusButton(
                onClick = submit,
                enabled = !working && link.isNotBlank(),
            ) {
                if (working) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(16.dp),
                        strokeWidth = 2.dp,
                        color = colors.onPrimary,
                    )
                    Spacer(Modifier.width(8.dp))
                }
                Text(
                    when {
                        working && editing == null -> "Checking link…"
                        working -> "Saving…"
                        editing == null -> "Add provider"
                        else -> "Save changes"
                    },
                    fontWeight = FontWeight.SemiBold,
                )
            }
        },
        dismissButton = {
            FocusTextButton(
                onClick = onDismiss,
                enabled = !working,
            ) {
                Text("Cancel")
            }
        },
    )
}

private enum class SettingsGuide {
    Appearance,
    Player,
    Downloads,
    DefaultProvider,
    SearchHistory,
    Advanced,
    NetMirror,
    CustomProviders,
    About,
    Development,
}

private data class GuideSection(
    val heading: String? = null,
    val body: String,
)

@Composable
private fun SettingsGuideDialog(
    guide: SettingsGuide,
    onDismiss: () -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    val title: String
    val sections: List<GuideSection>
    when (guide) {
        SettingsGuide.Appearance -> {
            title = "Appearance and colours"
            sections = listOf(
                GuideSection(
                    "Theme",
                    "System follows your phone's light or dark setting, Light keeps a bright background, and Dark keeps a dim one.",
                ),
                GuideSection(
                    "Wallpaper colours",
                    "On Android 12 and newer, this takes colours from your wallpaper and uses them across buttons, cards and the dock. Turn it off, or use an older Android version, and Reelweft uses its own blue palette.",
                ),
                GuideSection(
                    "What changes",
                    "These choices only change how Reelweft looks. They do not affect your searches, downloads, watch history or saved titles.",
                ),
            )
        }
        SettingsGuide.Player -> {
            title = "Player"
            sections = listOf(
                GuideSection(
                    "Touch gestures",
                    "Double-tap the left or right side of the video to skip 10 seconds. Double-tap the middle to pause or play. Drag sideways to scrub, drag on the left for brightness, or drag on the right for volume. Pinch to zoom. Hold to play at 2× speed.",
                ),
                GuideSection(
                    "When gestures are off",
                    "Turn gestures off if you only want the on-screen buttons. TV remotes and keyboards always use the buttons, even when gestures are on.",
                ),
                GuideSection(
                    "Mini-player",
                    "Mini-player style sets what stays on screen when you minimize a playing video. Video only shows a small video window. Video with title also shows the title, episode and source.",
                ),
            )
        }
        SettingsGuide.Downloads -> {
            title = "Download settings"
            sections = listOf(
                GuideSection(
                    "Wi-Fi only",
                    "When this is on, queued downloads wait until Wi-Fi or Ethernet is connected. The Downloads notification says it is waiting for Wi-Fi. You can still queue episodes on mobile data and they start when Wi-Fi returns.",
                ),
                GuideSection(
                    "At the same time",
                    "Choose one, two or three downloads running together. More downloads can finish faster but use more data, battery and storage at once.",
                ),
                GuideSection(
                    "Default quality for batches",
                    "When you download a season, all seasons or remaining episodes, Reelweft tries to match this quality for each episode. Auto takes the first source the provider returns. Single downloads still use the quality you pick on the title page.",
                ),
                GuideSection(
                    "Storage and retries",
                    "Before a batch starts Reelweft checks free space and warns you if it looks tight. Completed files are checked to make sure they exist and are not empty. Use Pause all, Resume all or Retry failed in Downloads to manage the queue.",
                ),
            )
        }
        SettingsGuide.DefaultProvider -> {
            title = "Default search provider"
            sections = listOf(
                GuideSection(
                    "Starting provider",
                    "This picks the provider chip Search starts with each time you open it. Changing a chip on the Search screen affects that visit only.",
                ),
                GuideSection(
                    "All and single providers",
                    "All searches the built-in providers and every enabled custom provider together, takes the first results from each, and still shows the rest if one source is down. Picking one provider searches only that source.",
                ),
                GuideSection(
                    "Custom providers",
                    "Every enabled custom provider appears in this list and as its own chip in Search. Catalog-capable providers also get a chip on Home. The chip shows the name you gave it, or Custom providers when the name is empty. If you turn off or remove the selected provider, Search and Home fall back to All.",
                ),
            )
        }
        SettingsGuide.SearchHistory -> {
            title = "Search and watch history"
            sections = listOf(
                GuideSection(
                    "What is saved",
                    "Reelweft stores up to 20 recent searches on this device and shows them when the Search field is empty. Watch history and resume points are saved separately for titles you play.",
                ),
                GuideSection(
                    "Incognito mode",
                    "Incognito hides recent searches and stops new searches, watch progress and resume points from being saved. Titles you play in incognito start without a saved resume point and do not update old entries. Searches saved before you turned it on come back when you turn it off.",
                ),
                GuideSection(
                    "Clearing and permanent saves",
                    "Delete one recent search from the Search screen, or clear the whole search list here. Each removal asks for confirmation first, then offers an Undo button for 3 seconds. Downloads, watchlist items and playlists you add on purpose are still saved while incognito is on. Clearing search history does not remove them.",
                ),
            )
        }
        SettingsGuide.Advanced -> {
            title = "Advanced settings"
            sections = listOf(
                GuideSection(
                    "What is here",
                    "Advanced holds two optional controls: NetMirror server and Custom providers. Built-in providers work without changing either one.",
                ),
                GuideSection(
                    "Why the warning matters",
                    "A bad address can break search, title details, playback and downloads. A custom server or provider can see your IP address, search terms and playback requests. Only add an address you trust.",
                ),
                GuideSection(
                    "Getting back to normal",
                    "Set NetMirror server to Use automatic, or turn off or remove a custom provider. A removed or disabled custom provider also disappears from the Search chips, and Search falls back to All if it was selected. Reelweft does not check whether a custom source is legal, safe or still online. Each card has its own info button with steps for finding an address.",
                ),
            )
        }
        SettingsGuide.NetMirror -> {
            title = "NetMirror server"
            sections = listOf(
                GuideSection(
                    null,
                    "Reelweft looks for a working NetMirror/NewTV server on its own. Set a base URL only when automatic discovery fails, or when you already use a mirror you trust.",
                ),
                GuideSection(
                    "How to get the URL",
                    "1. Open the NetMirror or NewTV site you normally use in your phone's browser. Reelweft does not provide mirrors, so the address has to come from a site that loads for you.\n\n" +
                        "2. Go to its home page and copy the address from the browser bar. Keep https:// and the domain name, then remove everything after the domain. A base URL looks like https://tv.imgcdn.kim. Do not include /newtv/, a page path, a query string or a #fragment.\n\n" +
                        "3. Come back to Reelweft, paste it into NetMirror server and tap Save server. Reelweft checks that it is a plain http or https address and stores only the server address. It adds the /newtv/ API paths on its own.",
                ),
                GuideSection(
                    "If it stops working",
                    "A mirror can move, go offline or change how it answers. Tap Use automatic first; it asks for confirmation and offers an Undo button for 3 seconds. If that does not help, open the site in your browser again and update the base URL, or leave it on automatic and use the built-in providers.",
                ),
                GuideSection(
                    "Safety",
                    "Only enter an address you trust. A custom server can see your IP address, search terms and playback requests. Reelweft cannot check who runs it or whether its content is legal or safe.",
                ),
            )
        }
        SettingsGuide.CustomProviders -> {
            title = "Custom providers"
            sections = listOf(
                GuideSection(
                    null,
                    "Custom providers use the Stremio add-on format. An add-on is a web service that publishes a manifest at /manifest.json. The manifest tells Reelweft its name, version, supported types (movie, series) and which resources it provides: catalogs for search, metadata for title details, streams for playback links.",
                ),
                GuideSection(
                    "How to get an add-on address",
                    "1. Open the add-on's own website, or a Stremio add-on directory, in your browser and choose an add-on you trust. If it has settings such as catalogs, languages or quality, configure them before copying the link.\n\n" +
                        "2. Look for an Install button, a Copy link option, or a manifest address. Many pages use a stremio://.../manifest.json install link. Reelweft accepts that format and changes stremio:// to https:// before checking the manifest. If the page shows a configured address, copy that full address, including any path or token.\n\n" +
                        "3. To test the link yourself, open it in the browser. A valid manifest shows JSON text with fields such as id, name, version, resources and types. A 404 page, an empty page or a download of another file type usually means the address is not a manifest.",
                ),
                GuideSection(
                    "Base URL or manifest URL",
                    "You can paste the full manifest URL, such as https://addon.example.com/manifest.json, or only the server base URL, such as https://addon.example.com. When the address does not end in /manifest.json, Reelweft adds it for you.\n\n" +
                        "If the add-on gives you a configured path, keep the whole path. For example, paste https://addon.example.com/abc123/manifest.json instead of shortening it to the domain.\n\n" +
                        "Use an https:// address your phone can reach. Android blocks plain http:// for remote addresses in Reelweft, so http:// only works for localhost add-ons running on the same device.",
                ),
                GuideSection(
                    "Add it in Reelweft",
                    "1. Under Advanced, open Custom providers and tap Add provider.\n\n" +
                        "2. Type a name if you want a shorter label for the Search chip. This is optional: leave it empty and the provider shows as Custom providers.\n\n" +
                        "3. Paste the add-on link into Add-on link. You can use the Paste from clipboard button instead of long-pressing the field. Tap Add provider. Reelweft downloads the manifest and reads what the add-on can do. If the address is unreachable, not valid JSON, or missing a manifest name, Reelweft shows an error and saves nothing.",
                ),
                GuideSection(
                    "Edit an existing provider",
                    "Tap Edit on any added provider. Changing only the name keeps the same provider and its on or off switch. Changing the link checks the new manifest again while keeping the provider in the same place. If the link is already used by another provider, Reelweft asks you to edit that one instead. Save changes to apply it.",
                ),
                GuideSection(
                    "Use it in Search",
                    "Each enabled custom provider gets its own chip in Search, labelled with the name you entered or Custom providers when the name is empty. Catalog-capable providers also get a Home chip so you can filter the mixed feed to that source. The All chip searches built-in providers and enabled custom providers together. You can also pick any enabled custom provider as your default search provider, and result cards show the provider's chosen name as the source.",
                ),
                GuideSection(
                    "What it can supply",
                    "Catalog resources supply search results and Home rows, metadata resources supply details and episodes, and stream resources supply playback links. Reelweft only plays direct HTTP or HTTPS video links. Torrents, magnet links and local file links are skipped. Cinemeta metadata is built in and stays enabled so IMDb-style titles can load details.",
                ),
                GuideSection(
                    "Remove, privacy and safety",
                    "Remove asks for confirmation, then deletes the saved address from Reelweft and offers an Undo button for 3 seconds. Use it if an add-on stops working or you no longer trust it. Turning a provider off keeps it saved but skips it in Search and Home; if it was the selected provider, Search and Home switch to All. Configured manifest links can contain personal settings or tokens, so treat them like a password and do not post them publicly. A custom provider can see your IP address, search terms and playback requests, and Reelweft cannot check its content or availability.",
                ),
            )
        }
        SettingsGuide.About -> {
            title = "About Reelweft"
            sections = listOf(
                GuideSection(
                    "Version and build",
                    "Version is the release number from version.properties, and Commit is the exact source revision this build was made from. Include both when you report a problem.",
                ),
                GuideSection(
                    "Licence and engine",
                    "Reelweft is GPL-3.0-only and keeps the upstream MIT and Apache notices for the libraries it uses. The engine is reelweft-core, written in Rust. FFmpeg handles downloads and stream conversion.",
                ),
                GuideSection(
                    "Privacy",
                    "Reelweft hosts no media and sends no analytics. Searches and playback requests go to the providers and add-ons you select. This source code button opens the public repository.",
                ),
            )
        }
        SettingsGuide.Development -> {
            title = "Channels and signing"
            sections = listOf(
                GuideSection(
                    "Dev and stable",
                    "Dev builds follow every push to the dev branch. Stable builds come from versioned releases on the stable branch. Pick a channel in You, under Quick preferences.",
                ),
                GuideSection(
                    "Updates and signing",
                    "Both channels use the same signing key, so a newer build installs over an older one. Reelweft verifies the package before Android's installer opens, and Android still asks you before installing.",
                ),
                GuideSection(
                    "What the app checks",
                    "An update is offered only when the channel manifest, size and checksum pass. If an update fails to download or verify, the installed app stays as it is.",
                ),
            )
        }
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        icon = { Icon(Icons.Rounded.Info, contentDescription = null) },
        title = { Text(title) },
        text = {
            Column(
                modifier = Modifier.heightIn(max = 460.dp).verticalScroll(rememberScrollState()),
            ) {
                sections.forEachIndexed { index, section ->
                    if (index > 0) Spacer(Modifier.height(16.dp))
                    if (section.heading != null) {
                        Text(
                            section.heading,
                            color = colors.primary,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold,
                        )
                        Spacer(Modifier.height(6.dp))
                    }
                    Text(
                        section.body,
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
