package com.nourddinak.bandlock.ui

import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.MonitorHeart
import androidx.compose.material.icons.rounded.SaveAlt
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.nourddinak.bandlock.Loc
import com.nourddinak.bandlock.Lock
import com.nourddinak.bandlock.R
import com.nourddinak.bandlock.core.Backup
import com.nourddinak.bandlock.core.BackupNetwork
import com.nourddinak.bandlock.core.Health
import com.nourddinak.bandlock.core.LockState
import com.nourddinak.bandlock.core.Verdict
import com.nourddinak.bandlock.core.backupJson
import com.nourddinak.bandlock.core.duration
import com.nourddinak.bandlock.core.mbits
import com.nourddinak.bandlock.core.parseBackup
import com.nourddinak.bandlock.core.verdict
import com.nourddinak.bandlock.data.Store
import com.nourddinak.bandlock.wifi.HealthCheck
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** The last speed test on each band, side by side. [key] changes after a new test. */
@Composable
fun SpeedByBand(key: Any?) {
    val ctx = LocalContext.current
    val speeds = remember(key) { Store.get(ctx).speeds() }
    if (speeds.isEmpty()) return
    val bands = listOf("5G", "2.4G", "6G").filter { it in speeds || it != "6G" }
    val max = speeds.values.max()
    Gap(10.dp)
    Panel {
        Text(stringResource(R.string.speed_by_band), style = MaterialTheme.typography.titleMedium)
        bands.forEach { b ->
            val v = speeds[b]
            Gap(10.dp)
            Row(Modifier.fillMaxWidth()) {
                Text(b, Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
                Text(v?.let { "${mbits(it)} Mbit/s" } ?: stringResource(R.string.not_tested), style = MaterialTheme.typography.bodyMedium,
                    color = if (v == null) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurface)
            }
            if (v != null) {
                Gap(4.dp)
                Box(Modifier.fillMaxWidth((v / max).toFloat().coerceIn(0.03f, 1f)).height(8.dp).clip(RoundedCornerShape(4.dp))
                    .background(if (b == "2.4G") MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.primary))
            }
        }
        val fast = listOf("6G", "5G").firstOrNull { it in speeds }
        val slow = speeds["2.4G"]
        if (fast != null && slow != null && slow > 0 && speeds[fast]!! / slow >= 2) {
            Gap(12.dp)
            Row2(Icons.Rounded.Bolt, stringResource(R.string.times_faster, fast, (speeds[fast]!! / slow).toInt()), tint = tones.good)
        }
    }
}

/** Router, internet and DNS times, and what they mean. */
@Composable
fun HealthPanel() {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    var running by remember { mutableStateOf(false) }
    var h by remember { mutableStateOf<Health?>(null) }
    Panel {
        Row2(Icons.Rounded.MonitorHeart, stringResource(R.string.health), stringResource(R.string.health_sub)) {
            if (running) CircularProgressIndicator(Modifier.size(28.dp), strokeWidth = 3.dp)
            else SmallButton(if (h == null) stringResource(R.string.check) else stringResource(R.string.again)) {
                running = true
                scope.launch { h = HealthCheck.run(ctx); running = false }
            }
        }
        h?.let { r ->
            Gap(8.dp)
            listOf(R.string.h_router to r.routerMs, R.string.h_internet to r.internetMs, R.string.h_dns to r.dnsMs).forEach { (label, ms) ->
                Row(Modifier.fillMaxWidth().padding(vertical = 3.dp)) {
                    Text(stringResource(label), Modifier.weight(1f), color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text(ms?.let { "$it ms" } ?: "—", color = when {
                        ms == null -> tones.bad
                        ms > 200 -> tones.warn
                        else -> tones.good
                    })
                }
            }
            val v = verdict(r)
            Gap(8.dp)
            Row2(if (v == Verdict.OK) Icons.Rounded.CheckCircle else Icons.Rounded.Warning, stringResource(when (v) {
                Verdict.OK -> R.string.h_ok
                Verdict.SLOW_ROUTER -> R.string.h_slow_router
                Verdict.SLOW_INTERNET -> R.string.h_slow_net
                Verdict.SLOW_DNS -> R.string.h_slow_dns
            }), tint = if (v == Verdict.OK) tones.good else tones.warn)
        }
    }
}

/** Save networks and settings to a file, or bring them back from one. */
@Composable
fun BackupPanel() {
    val ctx = LocalContext.current
    val store = Store.get(ctx)
    val scope = rememberCoroutineScope()
    val saved = stringResource(R.string.backup_saved)
    val bad = stringResource(R.string.bad_backup)
    val save = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            val ok = withContext(Dispatchers.IO) {
                runCatching {
                    val s = store.now
                    val json = backupJson(Backup(s.fallback, s.networks.map { BackupNetwork(it, store.password(it.ssid)) }, s.activeLimits))
                    ctx.contentResolver.openOutputStream(uri, "wt")!!.use { it.write(json.toByteArray()) }
                }.isSuccess
            }
            Toast.makeText(ctx, if (ok) saved else bad, Toast.LENGTH_SHORT).show()
        }
    }
    val open = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            val b = withContext(Dispatchers.IO) {
                runCatching { ctx.contentResolver.openInputStream(uri)!!.use { it.readBytes().decodeToString() } }.getOrNull()?.let(::parseBackup)
            }
            if (b == null) { Toast.makeText(ctx, bad, Toast.LENGTH_SHORT).show(); return@launch }
            withContext(Dispatchers.IO) {
                b.networks.forEach { store.setPassword(it.net.ssid, it.password) }
                val ssids = b.networks.map { it.net.ssid }.toSet()
                store.update { s ->
                    s.copy(fallback = b.fallback, customLimits = b.limits != null || s.customLimits, limits = b.limits ?: s.limits, networks = s.networks.filter { it.ssid !in ssids } + b.networks.map { it.net.copy(state = LockState()) })
                }
                Lock.refresh(ctx)
            }
            Toast.makeText(ctx, Loc.ctx(ctx).getString(R.string.restored, b.networks.size), Toast.LENGTH_SHORT).show()
        }
    }
    Panel {
        Row2(Icons.Rounded.SaveAlt, stringResource(R.string.backup), stringResource(R.string.backup_sub))
        Gap(8.dp)
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp, Alignment.End)) {
            SmallButton(stringResource(R.string.restore)) { open.launch(arrayOf("application/json", "text/plain", "application/octet-stream")) }
            SmallButton(stringResource(R.string.save)) { save.launch("bandlock-backup.json") }
        }
    }
}

/** Today on Home: time locked, switches, fallbacks. Opens the switch log. */
@Composable
fun TodayStats(lockedMs: Long, switches: Int, fallbacks: Int, onClick: () -> Unit) {
    if (lockedMs < 60_000 && switches == 0 && fallbacks == 0) return
    Panel(onClick = onClick) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(stringResource(R.string.today), Modifier.weight(1f), style = MaterialTheme.typography.titleMedium)
            Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, stringResource(R.string.switch_log), tint = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Gap(10.dp)
        Row(Modifier.fillMaxWidth()) {
            Stat(duration(lockedMs), stringResource(R.string.locked), Modifier.weight(1f))
            Stat("$switches", stringResource(R.string.switches), Modifier.weight(1f))
            Stat("$fallbacks", stringResource(R.string.fallbacks), Modifier.weight(1f))
        }
    }
}

@Composable
private fun Stat(value: String, label: String, modifier: Modifier) = Column(modifier) {
    Text(value, style = MaterialTheme.typography.headlineSmall)
    Text(label, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
}
