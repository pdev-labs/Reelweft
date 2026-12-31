package com.pdevlabs.moviebox.ui.screens

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.OpenInNew
import androidx.compose.material.icons.rounded.SystemUpdate
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.pdevlabs.moviebox.BuildConfig
import com.pdevlabs.moviebox.ui.AppViewModel
import com.pdevlabs.moviebox.ui.UpdateUi
import com.pdevlabs.moviebox.ui.components.formatBytes
import com.pdevlabs.moviebox.ui.theme.Amber
import com.pdevlabs.moviebox.ui.theme.InkCard
import com.pdevlabs.moviebox.ui.theme.Mist
import com.pdevlabs.moviebox.ui.theme.Muted
import com.pdevlabs.moviebox.ui.theme.OutlineSoft

@Composable
fun SettingsScreen(viewModel: AppViewModel) {
    val update by viewModel.updateUi.collectAsStateWithLifecycle()
    val context = LocalContext.current

    LazyColumn(
        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 20.dp, bottom = 32.dp),
        verticalArrangement = Arrangement.spacedBy(18.dp),
    ) {
        item {
            Column {
                Text("Settings", color = Mist, style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.ExtraBold)
                Spacer(Modifier.height(4.dp))
                Text("Updates, build information and legal notes.", color = Muted, style = MaterialTheme.typography.bodyMedium)
            }
        }

        item { UpdatesCard(update, viewModel) }

        item {
            Column(
                Modifier
                    .fillMaxWidth()
                    .background(InkCard, RoundedCornerShape(18.dp))
                    .border(1.dp, OutlineSoft, RoundedCornerShape(18.dp))
                    .padding(18.dp),
            ) {
                Text("About MovieBox", color = Mist, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(10.dp))
                InfoRow("Version", "${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE})")
                InfoRow("Commit", BuildConfig.GIT_SHA.take(12))
                InfoRow("Licence", "GPL-3.0-only")
                InfoRow("Engine", "moviebox-core (Rust)")
                Spacer(Modifier.height(10.dp))
                Text(
                    "A free software Android client for finding and streaming media from public providers. This app hosts no media and collects no telemetry.",
                    color = Muted,
                    style = MaterialTheme.typography.bodySmall,
                )
                Spacer(Modifier.height(10.dp))
                Row(
                    Modifier.clickable {
                        context.startActivity(
                            Intent(Intent.ACTION_VIEW, Uri.parse("https://github.com/pdev-labs/MovieBox-GUI")),
                        )
                    },
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text("Source code", color = Amber, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
                    Spacer(Modifier.width(4.dp))
                    Icon(Icons.Rounded.OpenInNew, contentDescription = null, tint = Amber, modifier = Modifier.size(16.dp))
                }
            }
        }

        item {
            Column(
                Modifier
                    .fillMaxWidth()
                    .background(Color(0x14FFC857), RoundedCornerShape(18.dp))
                    .padding(18.dp),
            ) {
                Text("Development builds", color = Amber, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(6.dp))
                Text(
                    "This build is delivered from the development channel on GitHub Releases. Updates are signed with the project key and verified before Android opens the installer. Android always asks for your confirmation; silent self-updates are not possible.",
                    color = Muted,
                    style = MaterialTheme.typography.bodySmall,
                )
            }
        }
    }
}

@Composable
private fun UpdatesCard(update: UpdateUi, viewModel: AppViewModel) {
    Column(
        Modifier
            .fillMaxWidth()
            .background(InkCard, RoundedCornerShape(18.dp))
            .border(1.dp, OutlineSoft, RoundedCornerShape(18.dp))
            .padding(18.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Rounded.SystemUpdate, contentDescription = null, tint = Amber)
            Spacer(Modifier.width(10.dp))
            Column(Modifier.weight(1f)) {
                Text("App updates", color = Mist, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                Text("Development channel · CI signed", color = Muted, style = MaterialTheme.typography.bodySmall)
            }
        }
        Spacer(Modifier.height(14.dp))
        InfoRow("Installed", "${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE})")

        val info = update.info
        if (info != null) {
            Spacer(Modifier.height(12.dp))
            Column(
                Modifier
                    .fillMaxWidth()
                    .background(Color(0x1AFFC857), RoundedCornerShape(14.dp))
                    .padding(14.dp),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Rounded.CheckCircle, contentDescription = null, tint = Amber, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Update available", color = Amber, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                }
                Spacer(Modifier.height(6.dp))
                Text(info.versionName, color = Mist, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                val meta = listOfNotNull(
                    info.tag.takeIf { it.isNotBlank() },
                    formatBytes(info.sizeBytes).takeIf { it.isNotBlank() },
                    info.commit.take(8).takeIf { it.isNotBlank() },
                ).joinToString(" · ")
                if (meta.isNotBlank()) {
                    Text(meta, color = Muted, style = MaterialTheme.typography.labelSmall)
                }
                if (info.notes.isNotBlank()) {
                    Spacer(Modifier.height(8.dp))
                    Text(info.notes, color = Mist.copy(alpha = 0.85f), style = MaterialTheme.typography.bodySmall, maxLines = 8)
                }
            }
        }

        if (update.downloading) {
            Spacer(Modifier.height(14.dp))
            LinearProgressIndicator(
                progress = { update.progress },
                modifier = Modifier.fillMaxWidth().height(6.dp),
                color = Amber,
                trackColor = OutlineSoft,
            )
            Spacer(Modifier.height(6.dp))
            Text("Downloading update… ${(update.progress * 100).toInt()}%", color = Muted, style = MaterialTheme.typography.bodySmall)
        }

        Spacer(Modifier.height(14.dp))
        Button(
            onClick = {
                if (update.info == null) viewModel.checkForUpdates(manual = true) else viewModel.downloadOrInstallUpdate()
            },
            enabled = !update.checking && !update.downloading,
            modifier = Modifier.fillMaxWidth().height(48.dp),
            shape = RoundedCornerShape(12.dp),
            colors = ButtonDefaults.buttonColors(containerColor = Amber, contentColor = Color(0xFF1B1400)),
        ) {
            if (update.checking) {
                CircularProgressIndicator(color = Color(0xFF1B1400), strokeWidth = 2.dp, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text("Checking GitHub Releases…", fontWeight = FontWeight.Bold)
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

        if (info != null && update.downloadedApk == null && !update.downloading) {
            TextButton(onClick = { viewModel.checkForUpdates(manual = true) }, enabled = !update.checking) {
                Text("Check again", color = Amber)
            }
        }
        update.message?.let { message ->
            Spacer(Modifier.height(8.dp))
            Text(message, color = Muted, style = MaterialTheme.typography.bodySmall)
        }
    }
}

@Composable
private fun InfoRow(label: String, value: String) {
    Row(Modifier.fillMaxWidth().padding(vertical = 3.dp)) {
        Text(label, color = Muted, style = MaterialTheme.typography.bodySmall, modifier = Modifier.width(84.dp))
        Text(value, color = Mist, style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Medium)
    }
}
