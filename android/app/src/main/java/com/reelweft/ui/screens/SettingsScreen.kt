package com.reelweft.ui.screens

import android.content.Intent
import android.net.Uri
import android.os.Build
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Gesture
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Info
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.reelweft.BuildConfig
import com.reelweft.data.providerLabel
import com.reelweft.ui.AppViewModel
import com.reelweft.ui.HomeTab
import com.reelweft.ui.LocalNavDockClearance
import com.reelweft.ui.UpdateUi
import com.reelweft.ui.components.CreditsFooter
import com.reelweft.ui.components.ProviderPickerDialog
import com.reelweft.ui.components.WavyProgressIndicator
import com.reelweft.ui.components.formatBytes
import com.reelweft.ui.theme.AppearanceSettings
import com.reelweft.ui.theme.ThemeMode
import com.reelweft.update.UpdateChannel

@Composable
fun SettingsScreen(viewModel: AppViewModel) {
    val update by viewModel.updateUi.collectAsStateWithLifecycle()
    val updateChannel by viewModel.updateChannel.collectAsStateWithLifecycle()
    val appearance by viewModel.appearance.collectAsStateWithLifecycle()
    val history by viewModel.searchHistory.collectAsStateWithLifecycle()
    val defaultProvider by viewModel.defaultSearchProvider.collectAsStateWithLifecycle()
    val netMirrorUrl by viewModel.netMirrorUrl.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val colors = MaterialTheme.colorScheme
    val dockClearance = LocalNavDockClearance.current
    var confirmClearHistory by remember { mutableStateOf(false) }
    var showProviderPicker by remember { mutableStateOf(false) }
    var showNetMirrorInfo by remember { mutableStateOf(false) }
    var netMirrorText by remember { mutableStateOf(netMirrorUrl) }
    LaunchedEffect(netMirrorUrl) {
        netMirrorText = netMirrorUrl
    }

    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        LazyColumn(
            modifier = Modifier
                .widthIn(max = 840.dp)
                .fillMaxSize(),
            contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 24.dp, bottom = 40.dp + dockClearance),
            verticalArrangement = Arrangement.spacedBy(18.dp),
        ) {
            item(key = "header", contentType = "header") {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Surface(
                        onClick = { viewModel.selectTab(HomeTab.YOU) },
                        shape = CircleShape,
                        color = colors.surfaceContainerHigh,
                    ) {
                        Icon(
                            Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = "Back to You",
                            tint = colors.onSurface,
                            modifier = Modifier.padding(12.dp).size(24.dp),
                        )
                    }
                    Spacer(Modifier.width(14.dp))
                    Column {
                        Text("Settings", color = colors.onBackground, style = MaterialTheme.typography.displaySmall)
                        Spacer(Modifier.height(2.dp))
                        Text("Theme, playback, search and app updates.", color = colors.onSurfaceVariant, style = MaterialTheme.typography.bodyLarge)
                    }
                }
            }

            item(key = "appearance", contentType = "card") { AppearanceCard(appearance, viewModel) }
            item(key = "playback", contentType = "card") { PlaybackCard(appearance, viewModel) }
            item(key = "default-provider", contentType = "card") {
                DefaultProviderCard(defaultProvider) { showProviderPicker = true }
            }
            item(key = "netmirror", contentType = "card") {
                NetMirrorCard(
                    savedUrl = netMirrorUrl,
                    text = netMirrorText,
                    onTextChange = { netMirrorText = it },
                    onSave = { viewModel.setNetMirrorBaseUrl(netMirrorText.trim()) },
                    onReset = {
                        netMirrorText = ""
                        viewModel.setNetMirrorBaseUrl("")
                    },
                    onInfo = { showNetMirrorInfo = true },
                )
            }
            item(key = "search-history", contentType = "card") {
                SearchHistoryCard(
                    historyCount = history.size,
                    onClear = { confirmClearHistory = true },
                )
            }
            item(key = "updates", contentType = "card") { UpdatesCard(update, updateChannel, viewModel) }

            item(key = "about", contentType = "card") {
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
                        Surface(
                            onClick = {
                                context.startActivity(
                                    Intent(Intent.ACTION_VIEW, Uri.parse("https://github.com/pdev-labs/Reelweft")),
                                )
                            },
                            shape = MaterialTheme.shapes.large,
                            color = colors.secondaryContainer,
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

            item(key = "development", contentType = "card") {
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

            item(key = "credits", contentType = "credits") {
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

    if (confirmClearHistory) {
        AlertDialog(
            onDismissRequest = { confirmClearHistory = false },
            title = { Text("Clear search history?") },
            text = { Text("All recent searches on this device will be removed.") },
            confirmButton = {
                TextButton(
                    onClick = {
                        viewModel.clearSearchHistory()
                        confirmClearHistory = false
                    },
                ) {
                    Text("Clear all")
                }
            },
            dismissButton = {
                TextButton(onClick = { confirmClearHistory = false }) {
                    Text("Cancel")
                }
            },
        )
    }

    if (showProviderPicker) {
        ProviderPickerDialog(
            selectedId = defaultProvider,
            onSelect = { provider ->
                viewModel.setDefaultSearchProvider(provider)
                showProviderPicker = false
            },
            onDismiss = { showProviderPicker = false },
        )
    }

    if (showNetMirrorInfo) {
        AlertDialog(
            onDismissRequest = { showNetMirrorInfo = false },
            icon = { Icon(Icons.Rounded.Info, contentDescription = null) },
            title = { Text("Custom NetMirror server") },
            text = {
                Column {
                    Text(
                        "Reelweft normally discovers a working NetMirror/NewTV server automatically. If that fails, you can point it at a server you trust.",
                        style = MaterialTheme.typography.bodyMedium,
                    )
                    Spacer(Modifier.height(12.dp))
                    Text("How to find a usable base URL", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                    Spacer(Modifier.height(6.dp))
                    Text(
                        "1. Open a working NetMirror/NewTV site in your browser.\n" +
                            "2. Copy the site address only, such as https://tv.imgcdn.kim — not a page with a path, query or #fragment.\n" +
                            "3. Paste that address here and tap Save. Reelweft adds the /newtv/ API paths itself.",
                        style = MaterialTheme.typography.bodyMedium,
                    )
                    Spacer(Modifier.height(12.dp))
                    Text(
                        "Only use an https:// address you trust. Third-party mirrors can change or disappear, and Reelweft cannot guarantee their content or availability. Reset to automatic at any time.",
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        style = MaterialTheme.typography.bodySmall,
                    )
                }
            },
            confirmButton = {
                TextButton(onClick = { showNetMirrorInfo = false }) { Text("Got it") }
            },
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
                Surface(
                    onClick = onInfo,
                    shape = CircleShape,
                    color = colors.surfaceContainerHigh,
                    contentColor = colors.onSurface,
                ) {
                    Icon(
                        Icons.Rounded.Info,
                        contentDescription = "How to find a NetMirror URL",
                        modifier = Modifier.padding(10.dp).size(20.dp),
                    )
                }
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
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Button(
                    onClick = onSave,
                    enabled = text.isNotBlank() && text.trim() != savedUrl,
                    modifier = Modifier.weight(1f).height(46.dp),
                    shape = MaterialTheme.shapes.large,
                ) {
                    Text("Save server", fontWeight = FontWeight.SemiBold)
                }
                OutlinedButton(
                    onClick = onReset,
                    enabled = savedUrl.isNotBlank(),
                    modifier = Modifier.weight(1f).height(46.dp),
                    shape = MaterialTheme.shapes.large,
                ) {
                    Text("Use automatic")
                }
            }
        }
    }
}

@Composable
private fun DefaultProviderCard(provider: String, onChange: () -> Unit) {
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
            }
            Spacer(Modifier.height(14.dp))
            OutlinedButton(
                onClick = onChange,
                modifier = Modifier.fillMaxWidth().height(48.dp),
                shape = MaterialTheme.shapes.large,
            ) {
                Text("Change provider · ${providerLabel(provider)}", fontWeight = FontWeight.SemiBold)
            }
        }
    }
}

@Composable
private fun SearchHistoryCard(historyCount: Int, onClear: () -> Unit) {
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
                    Text("Search history", color = colors.onSurface, style = MaterialTheme.typography.titleLarge)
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
                TextButton(onClick = onClear, enabled = historyCount > 0) {
                    Text("Clear")
                }
            }
        }
    }
}

@Composable
private fun PlaybackCard(appearance: AppearanceSettings, viewModel: AppViewModel) {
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
                Column {
                    Text("Player", color = colors.onSurface, style = MaterialTheme.typography.titleLarge)
                    Text("Touch gestures and remote controls", color = colors.onSurfaceVariant, style = MaterialTheme.typography.bodySmall)
                }
            }
            Spacer(Modifier.height(16.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(Modifier.weight(1f)) {
                    Text("Player gestures", color = colors.onSurface, style = MaterialTheme.typography.titleMedium)
                    Text(
                        "Double-tap to seek or pause. Drag on the left for brightness or on the right for volume. Pinch to zoom and hold for 2× speed. Turn this off to use only the buttons.",
                        color = colors.onSurfaceVariant,
                        style = MaterialTheme.typography.bodySmall,
                    )
                }
                Spacer(Modifier.width(12.dp))
                Switch(
                    checked = appearance.playerGestures,
                    onCheckedChange = viewModel::setPlayerGestures,
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AppearanceCard(appearance: AppearanceSettings, viewModel: AppViewModel) {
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
                Column {
                    Text("Material You", color = colors.onSurface, style = MaterialTheme.typography.titleLarge)
                    Text("Colour, shape and tone throughout the app", color = colors.onSurfaceVariant, style = MaterialTheme.typography.bodySmall)
                }
            }
            Spacer(Modifier.height(18.dp))
            Text("Theme", color = colors.onSurfaceVariant, style = MaterialTheme.typography.labelLarge)
            Spacer(Modifier.height(8.dp))
            SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
                modes.forEachIndexed { index, (mode, label) ->
                    SegmentedButton(
                        selected = appearance.themeMode == mode,
                        onClick = { viewModel.setThemeMode(mode) },
                        shape = SegmentedButtonDefaults.itemShape(index = index, count = modes.size),
                        icon = {},
                    ) { Text(label, maxLines = 1) }
                }
            }
            Spacer(Modifier.height(18.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(Modifier.weight(1f)) {
                    Text("Wallpaper colours", color = colors.onSurface, style = MaterialTheme.typography.titleMedium)
                    Text(
                        if (dynamicSupported) {
                            "Use colours from your wallpaper on Android 12 and newer. When off, Reelweft uses its blue palette."
                        } else {
                            "Wallpaper colours require Android 12 or newer. This device uses Reelweft blue."
                        },
                        color = colors.onSurfaceVariant,
                        style = MaterialTheme.typography.bodySmall,
                    )
                }
                Spacer(Modifier.width(12.dp))
                Switch(
                    checked = appearance.useDynamicColor && dynamicSupported,
                    onCheckedChange = viewModel::setDynamicColor,
                    enabled = dynamicSupported,
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun UpdatesCard(update: UpdateUi, channel: UpdateChannel, viewModel: AppViewModel) {
    val colors = MaterialTheme.colorScheme
    val busy = update.checking || update.downloading || update.installing
    Card(
        shape = MaterialTheme.shapes.extraLarge,
        colors = CardDefaults.cardColors(containerColor = colors.surfaceContainerLow),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
    ) {
        Column(Modifier.fillMaxWidth().padding(20.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Surface(shape = CircleShape, color = colors.secondaryContainer) {
                    Icon(
                        Icons.Rounded.SystemUpdate,
                        contentDescription = null,
                        tint = colors.onSecondaryContainer,
                        modifier = Modifier.padding(10.dp).size(22.dp),
                    )
                }
                Spacer(Modifier.width(12.dp))
                Column {
                    Text("App updates", color = colors.onSurface, style = MaterialTheme.typography.titleLarge)
                    Text("${channel.label} channel · signed by CI", color = colors.onSurfaceVariant, style = MaterialTheme.typography.bodySmall)
                }
            }
            Spacer(Modifier.height(14.dp))
            InfoRow("Installed", "${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE})")

            Spacer(Modifier.height(14.dp))
            Text("Update channel", color = colors.onSurfaceVariant, style = MaterialTheme.typography.labelLarge)
            Spacer(Modifier.height(8.dp))
            SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
                UpdateChannel.entries.forEachIndexed { index, option ->
                    SegmentedButton(
                        selected = channel == option,
                        onClick = { viewModel.setUpdateChannel(option) },
                        enabled = !busy,
                        shape = SegmentedButtonDefaults.itemShape(index = index, count = UpdateChannel.entries.size),
                        icon = {},
                    ) { Text(option.label, maxLines = 1) }
                }
            }
            Spacer(Modifier.height(8.dp))
            Text(
                if (channel == UpdateChannel.STABLE) {
                    "Stable builds come from versioned releases on the stable branch. If this is a newer dev build, Reelweft waits for the next stable release because Android can't install an older version."
                } else {
                    "Dev builds follow every push to the dev branch. They can be newer than stable, and you can switch channels here at any time."
                },
                color = colors.onSurfaceVariant,
                style = MaterialTheme.typography.bodySmall,
            )

            val info = update.info
            if (info != null) {
                Spacer(Modifier.height(14.dp))
                Surface(
                    shape = MaterialTheme.shapes.large,
                    color = colors.secondaryContainer,
                    contentColor = colors.onSecondaryContainer,
                ) {
                    Column(Modifier.fillMaxWidth().padding(16.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Rounded.CheckCircle, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text("Update available", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                        }
                        Spacer(Modifier.height(8.dp))
                        Text(info.versionName, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                        val meta = listOfNotNull(
                            info.tag.takeIf { it.isNotBlank() },
                            formatBytes(info.sizeBytes).takeIf { it.isNotBlank() },
                            info.commit.take(8).takeIf { it.isNotBlank() },
                        ).joinToString(" · ")
                        if (meta.isNotBlank()) {
                            Text(meta, style = MaterialTheme.typography.labelSmall)
                        }
                        if (info.notes.isNotBlank()) {
                            Spacer(Modifier.height(8.dp))
                            Text(info.notes, style = MaterialTheme.typography.bodySmall, maxLines = 8)
                        }
                    }
                }
            }

            if (update.downloading) {
                Spacer(Modifier.height(16.dp))
                WavyProgressIndicator(
                    progress = update.progress,
                    modifier = Modifier.fillMaxWidth(),
                )
                Spacer(Modifier.height(8.dp))
                Text("Downloading update… ${(update.progress * 100).toInt()}%", color = colors.onSurfaceVariant, style = MaterialTheme.typography.bodySmall)
            }

            Spacer(Modifier.height(16.dp))
            Button(
                onClick = {
                    if (update.info == null) viewModel.checkForUpdates(manual = true) else viewModel.downloadOrInstallUpdate()
                },
                enabled = !update.checking && !update.downloading && !update.installing,
                modifier = Modifier.fillMaxWidth().height(52.dp),
                shape = MaterialTheme.shapes.large,
            ) {
                if (update.checking || update.installing) {
                    CircularProgressIndicator(color = colors.onPrimary, strokeWidth = 2.dp, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(10.dp))
                    Text(
                        if (update.checking) "Checking GitHub Releases…" else "Opening installer…",
                        fontWeight = FontWeight.Bold,
                    )
                } else {
                    Text(
                        when {
                            info == null -> "Check for updates"
                            update.downloadedApk != null -> "Install update"
                            else -> "Download update"
                        },
                        fontWeight = FontWeight.Bold,
                    )
                }
            }

            Spacer(Modifier.height(8.dp))
            OutlinedButton(
                onClick = { viewModel.checkForUpdates(manual = true) },
                enabled = !update.checking && !update.downloading && !update.installing,
                modifier = Modifier.fillMaxWidth().height(48.dp),
                shape = MaterialTheme.shapes.large,
            ) {
                Icon(
                    Icons.Rounded.Refresh,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp),
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    if (update.checking) "Checking again…" else "Recheck for updates",
                    fontWeight = FontWeight.SemiBold,
                )
            }
            update.message?.let { message ->
                Spacer(Modifier.height(8.dp))
                Text(message, color = colors.onSurfaceVariant, style = MaterialTheme.typography.bodySmall)
            }
        }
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
