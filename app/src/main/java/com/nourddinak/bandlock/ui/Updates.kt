package com.nourddinak.bandlock.ui

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.SystemUpdate
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.nourddinak.bandlock.Updater
import com.nourddinak.bandlock.data.Snapshot
import com.nourddinak.bandlock.data.Store
import kotlinx.coroutines.launch

/**
 * Checks for updates when the app opens and shows a bottom sheet when a newer version exists.
 * "Later" hides it until the next time the app is opened.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun UpdateSheet() {
    val ctx = LocalContext.current
    val available by Updater.available.collectAsState()
    var dismissed by rememberSaveable { mutableStateOf<String?>(null) }
    LaunchedEffect(Unit) { Updater.checkOnOpen(ctx) }

    val r = available ?: return
    if (dismissed == r.version) return
    val sheet = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val scope = rememberCoroutineScope()
    val close = { scope.launch { sheet.hide() }.invokeOnCompletion { dismissed = r.version } }

    ModalBottomSheet(onDismissRequest = { dismissed = r.version }, sheetState = sheet) {
        Column(
            Modifier.fillMaxWidth().padding(horizontal = 24.dp).padding(bottom = 24.dp).navigationBarsPadding(),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Icon(Icons.Rounded.SystemUpdate, null, Modifier.size(48.dp), tint = MaterialTheme.colorScheme.primary)
            Text("Update available", style = MaterialTheme.typography.headlineSmall)
            Text("BandLock ${r.version} is out. You have ${Updater.installed(ctx)}.",
                style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
            if (r.notes.isNotBlank()) Text(
                plainNotes(r.notes),
                Modifier.fillMaxWidth().heightIn(max = 220.dp).verticalScroll(rememberScrollState()),
                style = MaterialTheme.typography.bodyMedium,
            )
            Text("Update downloads the new APK from GitHub. Android then asks you to install it; your networks and settings stay.",
                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedButton(onClick = { close() }, Modifier.weight(1f)) { Text("Later") }
                Button(onClick = { open(ctx, r.apkUrl); close() }, Modifier.weight(1f)) { Text("Update now") }
            }
            TextButton(onClick = { open(ctx, r.pageUrl) }, Modifier.align(Alignment.CenterHorizontally)) { Text("See what's new on GitHub") }
        }
    }
}

/** Advanced section: the automatic-check switch and a manual "Check now". */
@Composable
fun UpdatesSection(snap: Snapshot) {
    val ctx = LocalContext.current
    val store = Store.get(ctx)
    val scope = rememberCoroutineScope()
    val available by Updater.available.collectAsState()
    var busy by remember { mutableStateOf(false) }
    var result by remember { mutableStateOf<String?>(null) }

    Section(
        "Updates",
        "BandLock asks GitHub (api.github.com) for the latest release when you open it and every 12 hours in the background. " +
            "Nothing about you or your networks is sent. When there's a new version you get a notification and a prompt to install it.",
    ) {
        SwitchRow("Check automatically", "On by default. Turn off to stop all automatic update checks.", snap.autoUpdateCheck) { on ->
            store.update { it.copy(autoUpdateCheck = on) }
            Updater.schedule(ctx)
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                available?.let { "Version ${it.version} is available" } ?: result ?: "Installed: ${Updater.installed(ctx)}",
                Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium,
                color = if (available != null) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
            )
            if (busy) CircularProgressIndicator(Modifier.size(24.dp), strokeWidth = 2.dp)
            else FilledTonalButton(onClick = {
                busy = true; result = null
                scope.launch {
                    runCatching { Updater.check(ctx) }
                        .onSuccess { if (it == null) result = "Up to date (${Updater.installed(ctx)})" }
                        .onFailure { result = "Couldn't reach GitHub" }
                    busy = false
                }
            }) { Text("Check now") }
        }
    }
}

private val mdMarks = Regex("""\*\*|__|`""")
private val mdLink = Regex("""\[([^\]]+)]\([^)]*\)""")

/** GitHub release notes are Markdown; show them as plain text with bullets. */
fun plainNotes(md: String): String = md.lines().map { it.trim() }.filter { it.isNotBlank() }.take(40).joinToString("\n") { line ->
    val l = line.trimStart('#', ' ').replace(mdMarks, "").replace(mdLink, "\$1")
    if (l.startsWith("- ") || l.startsWith("* ")) "•  " + l.drop(2) else l
}

private fun open(ctx: Context, url: String) =
    runCatching { ctx.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url))) }
