package com.nourddinak.bandlock.ui

import com.nourddinak.bandlock.data.Store
import com.nourddinak.bandlock.Engine
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Build
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.LockOpen
import androidx.compose.material.icons.rounded.PowerSettingsNew
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material.icons.rounded.Wifi
import androidx.compose.material.icons.rounded.WifiFind
import androidx.compose.material.icons.rounded.WifiLock
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import com.nourddinak.bandlock.R
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.nourddinak.bandlock.Fixer
import com.nourddinak.bandlock.Lock
import com.nourddinak.bandlock.res
import com.nourddinak.bandlock.core.Connection
import com.nourddinak.bandlock.core.Issue
import com.nourddinak.bandlock.core.LockedNetwork
import com.nourddinak.bandlock.core.Status
import com.nourddinak.bandlock.core.Band
import com.nourddinak.bandlock.core.Target
import com.nourddinak.bandlock.core.bandOf
import com.nourddinak.bandlock.core.isMloLocked
import com.nourddinak.bandlock.core.statusOf
import com.nourddinak.bandlock.data.Snapshot
import com.nourddinak.bandlock.wifi.WifiReader
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

@Composable
fun statusColor(s: Status): Color = when (s) {
    Status.LOCKED -> tones.good
    Status.OFF -> MaterialTheme.colorScheme.onSurfaceVariant
    Status.WRONG_PASSWORD -> tones.bad
    Status.FALLBACK, Status.WAITING -> tones.warn
    else -> MaterialTheme.colorScheme.primary
}

/** Live list of Fix it problems, re-checked every few seconds. */
@Composable
fun liveIssues(): List<Issue> {
    val ctx = LocalContext.current
    val tick = ticker(4000)
    val issues by produceState(emptyList<Issue>(), tick) { value = withContext(Dispatchers.IO) { Fixer.check(ctx) } }
    return issues
}

@Composable
fun Home(snap: Snapshot, nav: Nav) {
    val ctx = LocalContext.current
    val tick = ticker()
    val conn = remember(tick) { WifiReader.connection(ctx) }
    val issues = liveIssues()
    // The network the phone is on leads; else the first one.
    val lead = snap.networks.find { it.ssid == conn?.ssid } ?: snap.networks.firstOrNull()

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp)) {
        Header("BandLock", onBack = null) {
            LanguageButton()
            IconButton(onClick = { nav.go(Route.FIX) }) {
                BadgedBox(badge = { if (issues.isNotEmpty()) androidx.compose.material3.Badge { Text("${issues.size}") } }) {
                    Icon(Icons.Rounded.Build, stringResource(R.string.fix_it))
                }
            }
            IconButton(onClick = { nav.go(Route.SETTINGS) }) { Icon(Icons.Rounded.Settings, stringResource(R.string.settings)) }
        }

        if (snap.networks.isEmpty()) { Empty(nav); return@Column }

        Gap(8.dp)
        Hero(snap, lead!!, conn)
        Gap(20.dp)
        PowerButton(snap.lockOn) { Lock.setEnabled(ctx, !snap.lockOn) }

        if (issues.isNotEmpty()) {
            Gap(16.dp)
            Panel(onClick = { nav.go(Route.FIX) }, color = tones.warn.copy(alpha = 0.12f)) {
                Row2(Icons.Rounded.Warning, stringResource(R.string.things_to_fix, issues.size),
                    stringResource(R.string.tap_to_fix), tint = tones.warn) { Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, null) }
            }
        }

        Gap(24.dp)
        Text(stringResource(R.string.networks), style = MaterialTheme.typography.titleLarge)
        Gap(8.dp)
        snap.networks.forEach { n ->
            NetworkCard(n, statusOf(snap.lockOn, n.ssid, n.state, n.authFailed, conn, n.target), conn?.takeIf { it.ssid == n.ssid }) {
                nav.go(Route.net(n.ssid))
            }
            Gap(10.dp)
        }
        OutlinedButton(onClick = { nav.go(Route.NETWORKS) }, Modifier.fillMaxWidth().padding(vertical = 4.dp), shape = RoundedCornerShape(20.dp)) {
            Icon(Icons.Rounded.Add, null); Spacer(Modifier.width(8.dp)); Text(stringResource(R.string.add_network))
        }
        val stats = remember(tick) { Store.get(ctx).stats(Engine.today()) }
        if (snap.lockOn) { Gap(16.dp); TodayStats(stats.lockedMs, stats.switches, stats.fallbacks) { nav.go(Route.LOG) } }
        Gap(24.dp)
    }
}

@Composable
private fun Hero(snap: Snapshot, net: LockedNetwork, conn: Connection?) {
    val status = statusOf(snap.lockOn, net.ssid, net.state, net.authFailed, conn, net.target)
    val color = statusColor(status)
    val onIt = conn?.ssid == net.ssid
    val mloLocked = onIt && snap.lockOn && status == Status.LOCKED &&
        net.target != Target.AUTO && isMloLocked(conn, net.ssid, net.target, net.state.pinned, net.ap)
    Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
        StatusRing(
            color = color,
            progress = if (status == Status.OFF) 0f else 1f,
            spinning = status == Status.SWITCHING || status == Status.STARTING,
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Icon(if (snap.lockOn) Icons.Rounded.Lock else Icons.Rounded.LockOpen, null, Modifier.size(34.dp), tint = color)
                Text(
                    when {
                        mloLocked -> net.target.short
                        onIt -> when (bandOf(conn!!.freqMhz)) { Band.GHZ_2_4 -> "2.4G"; Band.GHZ_6 -> "6G"; else -> "5G" }
                        else -> net.target.short
                    },
                    style = MaterialTheme.typography.displaySmall, color = color,
                )
                Text(stringResource(status.res), style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        Gap(14.dp)
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(if (onIt) signalIcon(conn!!.rssi) else Icons.Rounded.Wifi, null, Modifier.size(20.dp),
                tint = MaterialTheme.colorScheme.onSurfaceVariant)
            Spacer(Modifier.width(6.dp))
            Text(net.ssid, style = MaterialTheme.typography.titleLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        if (onIt) Text("${conn!!.rssi} dBm", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        if (onIt && snap.lockOn) {
            // Android only labels app networks "via BandLock"; in phone-MAC mode BandLock holds a
            // saved network instead (Android forces app networks to a random MAC), so say it here.
            val phoneMac = snap.phoneMac && net.realMac && conn!!.viaBandLock == false
            Gap(8.dp)
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                when {
                    phoneMac -> { Chip("BandLock", tones.good); Chip(stringResource(R.string.phone_mac)) }
                    conn!!.viaBandLock == true -> { Chip(stringResource(R.string.via_bandlock), tones.good); Chip(stringResource(R.string.random_mac), MaterialTheme.colorScheme.onSurfaceVariant) }
                    conn.viaBandLock == false -> Chip(stringResource(R.string.your_saved_wifi), tones.warn)
                }
            }
        }
    }
}

@Composable
private fun PowerButton(on: Boolean, onClick: () -> Unit) {
    Button(
        onClick = onClick, modifier = Modifier.fillMaxWidth().padding(horizontal = 24.dp).height(60.dp),
        shape = RoundedCornerShape(30.dp),
        colors = if (on) ButtonDefaults.buttonColors(containerColor = tones.card, contentColor = MaterialTheme.colorScheme.onSurface)
        else ButtonDefaults.buttonColors(),
    ) {
        Icon(Icons.Rounded.PowerSettingsNew, null)
        Spacer(Modifier.width(10.dp))
        Text(if (on) stringResource(R.string.turn_off) else stringResource(R.string.turn_on), style = MaterialTheme.typography.titleMedium)
    }
}

@Composable
private fun NetworkCard(n: LockedNetwork, status: Status, conn: Connection?, onClick: () -> Unit) {
    val color = statusColor(status)
    Panel(onClick = onClick) {
        Row2(Icons.Rounded.WifiLock, n.ssid, stringResource(status.res), tint = color) {
            if (conn != null) Icon(signalIcon(conn.rssi), null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
            Spacer(Modifier.width(8.dp))
            Chip(n.target.short)
        }
    }
}

@Composable
private fun Empty(nav: Nav) {
    Column(Modifier.fillMaxWidth().padding(top = 64.dp), horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Box(contentAlignment = Alignment.Center) { Badge(Icons.Rounded.WifiFind, size = 120.dp) }
        Gap(8.dp)
        Text(stringResource(R.string.no_network_yet), style = MaterialTheme.typography.headlineSmall)
        Text(stringResource(R.string.pick_one), color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center)
        Gap(12.dp)
        BigButton(stringResource(R.string.pick_network), Icons.Rounded.Add) { nav.go(Route.NETWORKS) }
    }
}
