package com.nourddinak.bandlock.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.SystemUpdate
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.LinearProgressIndicator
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
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import com.nourddinak.bandlock.R
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.nourddinak.bandlock.SelfUpdate
import com.nourddinak.bandlock.Updater
import com.nourddinak.bandlock.core.plainNotes
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.net.HttpURLConnection

/** Shows a bottom sheet when a newer version is out. "Later" hides it until the app opens again. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun UpdateSheet() {
    val ctx = LocalContext.current
    val available by Updater.available.collectAsState()
    var dismissed by rememberSaveable { mutableStateOf<String?>(null) }
    LaunchedEffect(Unit) { withContext(Dispatchers.IO) { Updater.checkOnOpen(ctx) } }

    val r = available ?: return
    if (dismissed == r.version) return
    val sheet = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val scope = rememberCoroutineScope()
    val close = { scope.launch { sheet.hide() }.invokeOnCompletion { dismissed = r.version } }

    ModalBottomSheet(onDismissRequest = { if (SelfUpdate.state.value !is SelfUpdate.State.Downloading) dismissed = r.version }, sheetState = sheet) {
        Column(
            Modifier.fillMaxWidth().padding(horizontal = 24.dp).padding(bottom = 24.dp).navigationBarsPadding(),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Badge(Icons.Rounded.SystemUpdate, size = 64.dp)
            Text(stringResource(R.string.update_ready), style = MaterialTheme.typography.headlineSmall)
            Text(stringResource(R.string.update_versions, r.version, Updater.installed(ctx)),
                style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
            if (r.notes.isNotBlank()) Text(
                plainNotes(r.notes),
                Modifier.fillMaxWidth().heightIn(max = 220.dp).verticalScroll(rememberScrollState()),
                style = MaterialTheme.typography.bodyMedium,
            )
            val st by SelfUpdate.state.collectAsState()
            var askedPermission by rememberSaveable { mutableStateOf(false) }
            val start = {
                if (r.sha256 == null) openUrl(ctx, r.apkUrl)
                else if (!SelfUpdate.canInstall(ctx)) { askedPermission = true; SelfUpdate.openInstallSetting(ctx) }
                else { askedPermission = false; scope.launch { SelfUpdate.run(ctx, r) } }
            }
            when (val s = st) {
                is SelfUpdate.State.Downloading -> {
                    val pct = if (s.total > 0) (s.done * 100 / s.total).toInt() else 0
                    LinearProgressIndicator({ pct / 100f }, Modifier.fillMaxWidth())
                    Text(stringResource(R.string.update_downloading, pct, s.done / 1e6, s.total / 1e6),
                        style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                SelfUpdate.State.Installing -> {
                    LinearProgressIndicator(Modifier.fillMaxWidth())
                    Text(stringResource(R.string.update_installing), style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                else -> {
                    if (s is SelfUpdate.State.Failed) Text(s.message, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodyMedium)
                    if (askedPermission && !SelfUpdate.canInstall(ctx)) Text(stringResource(R.string.update_permission),
                        style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        OutlinedButton(onClick = { SelfUpdate.reset(); close() }, Modifier.weight(1f), shape = RoundedCornerShape(18.dp)) { Text(stringResource(R.string.later)) }
                        androidx.compose.material3.Button(onClick = { start() }, Modifier.weight(1f), shape = RoundedCornerShape(18.dp)) {
                            Text(stringResource(if (s is SelfUpdate.State.Failed) R.string.try_again else R.string.update))
                        }
                    }
                }
            }
            TextButton(onClick = { openUrl(ctx, r.pageUrl) }, Modifier.align(Alignment.CenterHorizontally)) { Text(stringResource(R.string.whats_new)) }
        }
    }
}

private const val TEST_URL = "https://speed.cloudflare.com/__down?bytes=25000000"
private const val MAX_MS = 15_000L

/** Downloads up to 25 MB (stops after 15 s). Returns bytes per second. */
suspend fun runSpeedTest(): Double = withContext(Dispatchers.IO) {
    val c = java.net.URL(TEST_URL).openConnection() as HttpURLConnection
    c.connectTimeout = 10_000; c.readTimeout = 10_000; c.useCaches = false
    try {
        c.inputStream.use { input ->
            val buf = ByteArray(64 * 1024)
            var total = 0L
            val t0 = System.nanoTime()
            while (true) {
                val n = input.read(buf)
                if (n < 0 || (System.nanoTime() - t0) / 1_000_000 > MAX_MS) break
                total += n
            }
            total / ((System.nanoTime() - t0) / 1e9)
        }
    } finally { c.disconnect() }
}
