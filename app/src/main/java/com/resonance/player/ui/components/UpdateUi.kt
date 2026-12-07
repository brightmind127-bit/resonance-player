package com.resonance.player.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.NewReleases
import androidx.compose.material.icons.rounded.SystemUpdate
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.resonance.player.update.Updater
import kotlinx.coroutines.launch

/** Popup shown on every app start while a newer version exists (unless skipped for that version). */
@Composable
fun UpdatePopupHost() {
    val ctx = LocalContext.current
    val release by Updater.available.collectAsState()
    val closed by Updater.closedThisSession.collectAsState()
    val r = release ?: return
    if (!Updater.shouldShowPopup(ctx, r, closed)) return
    UpdateDialog(r, onClose = { Updater.closedThisSession.value = r.versionCode }) {
        Updater.skip(ctx, r)
        Updater.closedThisSession.value = r.versionCode
    }
}

@Composable
fun UpdateDialog(r: Updater.Release, onClose: () -> Unit, onNever: () -> Unit) {
    val ctx = LocalContext.current
    val dl by Updater.download.collectAsState()
    Dialog(onDismissRequest = onClose, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(
            Modifier.padding(24.dp).fillMaxWidth(),
            shape = RoundedCornerShape(28.dp),
            color = MaterialTheme.colorScheme.surfaceContainerHigh,
        ) {
            Column(Modifier.padding(24.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        Modifier.size(44.dp).clip(RoundedCornerShape(14.dp)).background(MaterialTheme.colorScheme.primaryContainer),
                        contentAlignment = Alignment.Center,
                    ) { Icon(Icons.Rounded.NewReleases, null, tint = MaterialTheme.colorScheme.onPrimaryContainer) }
                    Column(Modifier.padding(start = 14.dp)) {
                        Text("Update available", style = MaterialTheme.typography.titleLarge)
                        Text("Version ${r.versionName} · you have ${Updater.currentVersionName(ctx)}",
                            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
                ReleaseFacts(r)
                Text("What's new", style = MaterialTheme.typography.titleSmall, modifier = Modifier.padding(top = 18.dp, bottom = 6.dp))
                Box(
                    Modifier.fillMaxWidth().heightIn(max = 280.dp).clip(RoundedCornerShape(16.dp))
                        .background(MaterialTheme.colorScheme.surfaceContainerHighest).padding(14.dp)
                ) {
                    Text(
                        r.notes.ifBlank { "Bug fixes and improvements." },
                        style = MaterialTheme.typography.bodyMedium,
                        modifier = Modifier.verticalScroll(rememberScrollState()),
                    )
                }
                DownloadStatus(r)
                Spacer(Modifier.height(18.dp))
                Button(
                    onClick = { Updater.startDownload(ctx, r) },
                    modifier = Modifier.fillMaxWidth().height(50.dp),
                    enabled = dl !is Updater.DownloadState.Running,
                ) {
                    Icon(Icons.Rounded.SystemUpdate, null); Spacer(Modifier.width(8.dp))
                    Text(if (dl is Updater.DownloadState.Ready) "Install update" else "Update")
                }
                Row(Modifier.fillMaxWidth().padding(top = 6.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                    TextButton(onClick = onNever) { Text("Never show this update") }
                    TextButton(onClick = onClose) { Text("Close") }
                }
            }
        }
    }
}

@Composable
private fun DownloadStatus(r: Updater.Release) {
    val ctx = LocalContext.current
    val dl by Updater.download.collectAsState()
    AnimatedVisibility(dl != null) {
        Column(Modifier.padding(top = 14.dp)) {
            when (val s = dl) {
                is Updater.DownloadState.Running -> {
                    Text(
                        "Downloading… ${(s.progress * 100).toInt()}%" +
                            (if (r.sizeBytes > 0) "  ·  ${Updater.formatBytes((r.sizeBytes * s.progress).toLong())} of ${Updater.formatBytes(r.sizeBytes)}" else ""),
                        style = MaterialTheme.typography.labelLarge,
                    )
                    SmoothProgress(s.progress, Modifier.padding(top = 6.dp).fillMaxWidth().height(6.dp))
                }
                is Updater.DownloadState.Ready -> {
                    Text(
                        if (Updater.canInstall(ctx)) "Downloaded. The installer should open — tap Install there."
                        else "Downloaded. Allow Ripple to install apps in the screen that opened, then tap Install update.",
                        style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                is Updater.DownloadState.Failed -> {
                    Text(s.reason, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
                    OutlinedButton(onClick = { Updater.openReleasePage(ctx, r) }, Modifier.padding(top = 6.dp)) {
                        Text("Download in browser instead")
                    }
                }
                null -> {}
            }
        }
    }
}

/** Settings section: current version, latest release notes, check and update buttons. */
@Composable
fun UpdatesSettingsSection() {
    val ctx = LocalContext.current
    val ui = LocalUi.current
    val scope = rememberCoroutineScope()
    val release by Updater.available.collectAsState()
    val latest by Updater.latest.collectAsState()
    val dl by Updater.download.collectAsState()
    var checking by remember { mutableStateOf(false) }
    androidx.compose.runtime.LaunchedEffect(Unit) {
        if (Updater.latest.value == null) Updater.check(ctx, force = true, notify = false)
    }
    var auto by remember { mutableStateOf(Updater.autoCheckEnabled(ctx)) }
    var latestChecked by remember { mutableStateOf(false) }

    Column(Modifier.padding(horizontal = 20.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("Installed version", style = MaterialTheme.typography.bodyLarge)
                Text(Updater.currentVersionName(ctx), style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            OutlinedButton(enabled = !checking, onClick = {
                checking = true
                scope.launch {
                    val r = Updater.check(ctx, force = true, notify = false)
                    checking = false
                    latestChecked = true
                    if (r == null) ui.toast("You're on the latest version")
                }
            }) { Text(if (checking) "Checking…" else "Check now") }
        }

        val r = release
        if (r != null) {
            Column(
                Modifier.padding(top = 14.dp).fillMaxWidth().clip(RoundedCornerShape(18.dp))
                    .background(MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.6f)).padding(16.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Rounded.NewReleases, null, tint = MaterialTheme.colorScheme.primary)
                    Spacer(Modifier.width(8.dp))
                    Text("Version ${r.versionName} is available", style = MaterialTheme.typography.titleSmall)
                }
                ReleaseFacts(r)
                Text("Patch notes", style = MaterialTheme.typography.labelLarge, modifier = Modifier.padding(top = 10.dp, bottom = 4.dp))
                Text(r.notes.ifBlank { "Bug fixes and improvements." }, style = MaterialTheme.typography.bodySmall)
                DownloadStatus(r)
                Button(
                    onClick = { Updater.startDownload(ctx, r) },
                    enabled = dl !is Updater.DownloadState.Running,
                    modifier = Modifier.padding(top = 12.dp).fillMaxWidth(),
                ) {
                    Icon(Icons.Rounded.SystemUpdate, null); Spacer(Modifier.width(8.dp))
                    Text(if (dl is Updater.DownloadState.Ready) "Install update" else "Update now")
                }
                if (r.versionCode == Updater.skippedVersion(ctx)) {
                    Text("You chose not to be reminded about this version.", style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(top = 6.dp))
                }
            }
        } else {
            val l = latest
            if (latestChecked || l != null) {
                Row(Modifier.padding(top = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Rounded.CheckCircle, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("You're up to date", style = MaterialTheme.typography.bodyMedium)
                }
            }
            if (l != null) {
                Column(
                    Modifier.padding(top = 10.dp).fillMaxWidth().clip(RoundedCornerShape(18.dp))
                        .background(MaterialTheme.colorScheme.surfaceContainerHigh).padding(16.dp)
                ) {
                    Text("Latest release · ${l.versionName}", style = MaterialTheme.typography.titleSmall)
                    Text("Patch notes", style = MaterialTheme.typography.labelLarge, modifier = Modifier.padding(top = 8.dp, bottom = 4.dp))
                    Text(l.notes.ifBlank { "Bug fixes and improvements." }, style = MaterialTheme.typography.bodySmall)
                }
            }
        }

        Row(Modifier.padding(top = 10.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("Check for updates automatically", style = MaterialTheme.typography.bodyLarge)
                Text("Shows a notification and a popup with the patch notes when a new version is out",
                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Switch(auto, { auto = it; Updater.setAutoCheck(ctx, it) })
        }
    }
}


/** Release date/time and how much data the download uses. */
@Composable
private fun ReleaseFacts(r: Updater.Release) {
    val date = r.releasedText()
    val size = r.sizeText()
    if (date == null && size == null) return
    Column(
        Modifier.padding(top = 14.dp).fillMaxWidth().clip(RoundedCornerShape(14.dp))
            .background(MaterialTheme.colorScheme.surfaceContainerHighest).padding(horizontal = 14.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        if (date != null) Text("Released: $date", style = MaterialTheme.typography.bodyMedium)
        if (size != null) Text("Download: $size of data (free on Wi-Fi; uses your mobile data plan otherwise)",
            style = MaterialTheme.typography.bodyMedium)
    }
}
