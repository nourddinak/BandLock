package com.nourddinak.bandlock.ui

import com.nourddinak.bandlock.core.bandOf
import com.nourddinak.bandlock.wifi.WifiReader
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.BugReport
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Fingerprint
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.SystemUpdate
import androidx.compose.material.icons.rounded.Wifi
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import com.nourddinak.bandlock.R
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.nourddinak.bandlock.Crash
import com.nourddinak.bandlock.Lock
import com.nourddinak.bandlock.Updater
import com.nourddinak.bandlock.core.Fallback
import com.nourddinak.bandlock.core.speedLabel
import com.nourddinak.bandlock.data.Snapshot
import com.nourddinak.bandlock.data.Store
import com.nourddinak.bandlock.wifi.Shizuku
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
fun SettingsScreen(snap: Snapshot, nav: Nav) {
    val ctx = LocalContext.current
    val store = Store.get(ctx)
    val tick = ticker()
    val scope = rememberCoroutineScope()
    var shizuku by remember { mutableStateOf(Shizuku.state(ctx)) }
    shizuku = remember(tick) { Shizuku.state(ctx) }
    DisposableEffect(Unit) {
        val l = Shizuku.addPermissionListener { shizuku = Shizuku.state(ctx) }
        onDispose { Shizuku.removePermissionListener(l) }
    }
    val ready = shizuku == Shizuku.State.READY
    LaunchedEffect(ready) { if (ready && !snap.useShizuku) store.update { it.copy(useShizuku = true) } }

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp)) {
        Header(stringResource(R.string.settings), nav::back)

        Title(stringResource(R.string.language))
        Panel { LanguageRow() }

        Title(stringResource(R.string.mac_address))
        Panel {
            SwitchRow(
                if (snap.phoneMac) Icons.Rounded.Fingerprint else Icons.Rounded.Shuffle,
                stringResource(R.string.use_phone_mac),
                when {
                    !ready && snap.phoneMac -> stringResource(R.string.paused_shizuku)
                    !ready -> stringResource(R.string.needs_shizuku)
                    snap.phoneMac -> stringResource(R.string.real_mac_sub)
                    else -> stringResource(R.string.random_mac_sub)
                },
                snap.phoneMac, enabled = ready || snap.phoneMac,
            ) { on -> scope.launch(Dispatchers.IO) { Lock.setPhoneMac(ctx, on) } }
        }

        Title(stringResource(R.string.if_band_gone))
        FallbackChoice(snap.fallback) { m -> Lock.setFallback(ctx, m) }

        Title(stringResource(R.string.switches))
        SwitchesPanel(snap, nav)

        Title("Shizuku")
        Panel {
            Row2(
                Icons.Rounded.Bolt,
                when (shizuku) {
                    Shizuku.State.READY -> stringResource(R.string.ready)
                    Shizuku.State.NO_PERMISSION -> stringResource(R.string.needs_permission)
                    Shizuku.State.NOT_RUNNING -> stringResource(R.string.not_running)
                    Shizuku.State.NOT_INSTALLED -> stringResource(R.string.not_installed)
                },
                stringResource(R.string.optional_does_all),
                tint = if (ready) tones.good else MaterialTheme.colorScheme.primary,
            ) {
                when (shizuku) {
                    Shizuku.State.READY -> Icon(Icons.Rounded.CheckCircle, null, tint = tones.good)
                    Shizuku.State.NO_PERMISSION -> SmallButton(stringResource(R.string.allow)) { Shizuku.requestPermission() }
                    Shizuku.State.NOT_RUNNING -> SmallButton(stringResource(R.string.open)) { openShizuku(ctx) }
                    Shizuku.State.NOT_INSTALLED -> SmallButton(stringResource(R.string.get)) { openUrl(ctx, "https://shizuku.rikka.app/download/") }
                }
            }
        }

        Title(stringResource(R.string.speed_test))
        SpeedTest()

        Title(stringResource(R.string.health))
        HealthPanel()

        Title(stringResource(R.string.backup))
        BackupPanel()

        Title(stringResource(R.string.updates))
        Updates(snap)

        Title(stringResource(R.string.crash_reports))
        Panel {
            var crash by remember { mutableStateOf(Crash.enabled(ctx)) }
            SwitchRow(Icons.Rounded.BugReport, stringResource(R.string.send_crash_reports), stringResource(R.string.crash_reports_sub), crash) { on ->
                crash = on
                Crash.setEnabled(ctx, on)
            }
        }

        Title(stringResource(R.string.about))
        Panel {
            Row2(Icons.Rounded.Lock, "BandLock ${Updater.installed(ctx)}", stringResource(R.string.no_ads))
            Row2(Icons.Rounded.SystemUpdate, stringResource(R.string.releases), "github.com/nourddinak/BandLock", onClick = { openUrl(ctx, "https://github.com/nourddinak/BandLock/releases") })
        }
        Gap(32.dp)
    }
}

@Composable
private fun Title(t: String) {
    Gap(20.dp)
    Text(t, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(start = 4.dp, bottom = 8.dp))
}

@Composable
fun SmallButton(text: String, onClick: () -> Unit) =
    FilledTonalButton(onClick = onClick, shape = RoundedCornerShape(14.dp)) { Text(text) }

/** Two big cards: Never lose Wi-Fi / Keep the lock. */
@Composable
fun FallbackChoice(current: Fallback, onPick: (Fallback) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Choice(Icons.Rounded.Wifi, stringResource(R.string.never_lose), stringResource(R.string.never_lose_sub), current == Fallback.NEVER_LOSE) { onPick(Fallback.NEVER_LOSE) }
        Choice(Icons.Rounded.Lock, stringResource(R.string.keep_lock), stringResource(R.string.keep_lock_sub), current == Fallback.KEEP_LOCK) { onPick(Fallback.KEEP_LOCK) }
    }
}

@Composable
private fun Choice(icon: ImageVector, title: String, sub: String, selected: Boolean, onClick: () -> Unit) {
    val primary = MaterialTheme.colorScheme.primary
    Panel(onClick = onClick, color = if (selected) primary.copy(alpha = 0.12f) else tones.card, border = if (selected) primary else null) {
        Row2(icon, title, sub, tint = if (selected) primary else MaterialTheme.colorScheme.onSurfaceVariant) {
            if (selected) Icon(Icons.Rounded.CheckCircle, stringResource(R.string.selected), tint = primary)
        }
    }
}

@Composable
private fun SpeedTest() {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    var running by remember { mutableStateOf(false) }
    val noConn = stringResource(R.string.no_connection)
    var result by remember { mutableStateOf<String?>(null) }
    Panel {
        Row2(Icons.Rounded.Speed, result ?: stringResource(R.string.test_speed), if (running) stringResource(R.string.testing) else stringResource(R.string.downloads_25mb)) {
            if (running) CircularProgressIndicator(Modifier.size(28.dp), strokeWidth = 3.dp)
            else SmallButton(if (result == null) stringResource(R.string.start) else stringResource(R.string.again)) {
                running = true
                scope.launch {
                    result = runCatching { runSpeedTest() }.fold({ bps ->
                        // Remember it per band for the speed-by-band card.
                        WifiReader.connection(ctx)?.let { Store.get(ctx).setSpeed(bandOf(it.freqMhz).short, bps) }
                        speedLabel(bps)
                    }, { noConn })
                    running = false
                }
            }
        }
    }
    SpeedByBand(result)
}

@Composable
private fun Updates(snap: Snapshot) {
    val ctx = LocalContext.current
    val store = Store.get(ctx)
    val scope = rememberCoroutineScope()
    val available by Updater.available.collectAsState()
    var busy by remember { mutableStateOf(false) }
    var result by remember { mutableStateOf<String?>(null) }
    val upToDate = stringResource(R.string.up_to_date)
    val noGithub = stringResource(R.string.cant_reach_github)
    Panel {
        SwitchRow(Icons.Rounded.SystemUpdate, stringResource(R.string.check_auto), stringResource(R.string.asks_github), snap.autoUpdateCheck) { on ->
            store.update { it.copy(autoUpdateCheck = on) }
            Updater.schedule(ctx)
        }
        Row(Modifier.fillMaxWidth().padding(top = 6.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(
                available?.let { stringResource(R.string.version_here, it.version) } ?: result ?: stringResource(R.string.you_have, Updater.installed(ctx)),
                Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium,
                color = if (available != null) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
            )
            if (busy) CircularProgressIndicator(Modifier.size(24.dp), strokeWidth = 2.dp)
            else SmallButton(stringResource(R.string.check_now)) {
                busy = true; result = null
                scope.launch {
                    runCatching { withContext(Dispatchers.IO) { Updater.check(ctx) } }
                        .onSuccess { if (it == null) result = upToDate }
                        .onFailure { result = noGithub }
                    busy = false
                }
            }
        }
    }
}
