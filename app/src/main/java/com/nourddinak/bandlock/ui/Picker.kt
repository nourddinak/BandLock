package com.nourddinak.bandlock.ui

import android.content.Intent
import android.net.wifi.WifiNetworkSuggestion
import android.provider.Settings
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.NetworkWifi1Bar
import androidx.compose.material.icons.rounded.NetworkWifi2Bar
import androidx.compose.material.icons.rounded.NetworkWifi3Bar
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.SignalWifi4Bar
import androidx.compose.material.icons.rounded.Wifi
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.nourddinak.bandlock.Lock
import com.nourddinak.bandlock.core.AccessPoint
import com.nourddinak.bandlock.core.Band
import com.nourddinak.bandlock.core.Security
import com.nourddinak.bandlock.core.TargetBand
import com.nourddinak.bandlock.data.Snapshot
import com.nourddinak.bandlock.wifi.WifiReader

fun signalIcon(rssi: Int): ImageVector = when {
    rssi >= -55 -> Icons.Rounded.SignalWifi4Bar
    rssi >= -67 -> Icons.Rounded.NetworkWifi3Bar
    rssi >= -78 -> Icons.Rounded.NetworkWifi2Bar
    else -> Icons.Rounded.NetworkWifi1Bar
}

/** "5 GHz · 2.4 GHz": the bands a network was seen on, fastest first. */
fun bandsText(aps: List<AccessPoint>) =
    aps.map { if (it.band == Band.GHZ_2_4) "2.4 GHz" else "5 GHz" }.distinct().sortedDescending().joinToString(" · ")

/** Nearby Wi-Fi, one row per network name, like Android's own list. Tap one to set it up. */
@Composable
fun NetworkPicker(snap: Snapshot, onPick: (String) -> Unit) {
    val ctx = LocalContext.current
    val tick = ticker(3000)
    LaunchedEffect(Unit) { WifiReader.requestScan(ctx) }
    val aps = remember(tick) { WifiReader.accessPoints(ctx) }
    val conn = remember(tick) { WifiReader.connection(ctx) }
    val saved = snap.networks.map { it.ssid }.toSet()
    val groups = aps.groupBy { it.ssid }.values.sortedByDescending { g -> g.maxOf { it.rssi } }

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        if (!Perms.location(ctx) || !Perms.locationOn(ctx))
            Warning("Location is off", "Android only shows nearby Wi-Fi networks when location is allowed and turned on.")
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("Tap the Wi-Fi you know the password for", style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.weight(1f))
            TextButton(onClick = { WifiReader.requestScan(ctx) }) { Icon(Icons.Rounded.Refresh, null); Text(" Refresh") }
        }
        Card(Modifier.fillMaxWidth(), shape = RoundedCornerShape(24.dp)) {
            if (groups.isEmpty()) Text("Looking for networks…", Modifier.padding(20.dp),
                color = MaterialTheme.colorScheme.onSurfaceVariant)
            groups.forEachIndexed { i, g ->
                if (i > 0) HorizontalDivider(Modifier.padding(start = 64.dp))
                val ssid = g.first().ssid
                val sub = buildList {
                    if (ssid == conn?.ssid) add("Connected")
                    if (ssid in saved) add("Added")
                    add(bandsText(g))
                }.joinToString(" · ")
                NetworkRow(ssid, sub, signalIcon(g.maxOf { it.rssi }), g.first().security != Security.OPEN && g.first().security != Security.OWE) { onPick(ssid) }
            }
        }
    }
}

@Composable
fun NetworkRow(title: String, subtitle: String, icon: ImageVector, secured: Boolean, subtitleColor: androidx.compose.ui.graphics.Color? = null, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().clickable(onClick = onClick).padding(horizontal = 20.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Icon(icon, null, tint = MaterialTheme.colorScheme.primary)
        Column(Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(title, style = MaterialTheme.typography.titleMedium)
                if (secured) Icon(Icons.Rounded.Lock, "Password protected", Modifier.size(14.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = subtitleColor ?: MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

/**
 * One network's page: pick its band, type (or change) its password, Connect. Works for a new
 * network from the scan and for one already added.
 */
@Composable
fun NetworkEditor(snap: Snapshot, ssid: String, onConnect: (String) -> Unit, onRemoved: () -> Unit) {
    val ctx = LocalContext.current
    val tick = ticker(3000)
    val aps = remember(tick) { WifiReader.accessPoints(ctx).filter { it.ssid == ssid } }
    val saved = snap.networks.find { it.ssid == ssid }
    val security = saved?.security ?: aps.firstOrNull()?.security
    var target by rememberSaveable { mutableStateOf(saved?.target ?: defaultBand(aps, snap.target)) }
    var pw by rememberSaveable { mutableStateOf("") }
    var changePw by rememberSaveable { mutableStateOf(saved == null || saved.authFailed) }
    var details by rememberSaveable { mutableStateOf(false) }
    var handBack by remember { mutableStateOf<WifiNetworkSuggestion?>(null) }
    var confirmRemove by remember { mutableStateOf(false) }
    val c = MaterialTheme.colorScheme

    Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(16.dp)) {
            StatusIcon(aps.maxOfOrNull { it.rssi }?.let(::signalIcon) ?: Icons.Rounded.Wifi, c.primary)
            Column(Modifier.weight(1f)) {
                Text(ssid, style = MaterialTheme.typography.headlineSmall)
                Text(listOfNotNull(security?.label, aps.takeIf { it.isNotEmpty() }?.let(::bandsText) ?: "Not in range right now")
                    .joinToString(" · "), style = MaterialTheme.typography.bodyMedium, color = c.onSurfaceVariant)
            }
        }

        if (security == null || security == Security.UNSUPPORTED) {
            Warning("This network can't be used", "BandLock supports open, WPA2 and WPA3 networks. Enterprise (work/school login) and WEP networks aren't supported.")
            return@Column
        }

        Section("Band", "BandLock keeps this network on the band you pick. If that band isn't usable, your phone uses normal Wi-Fi until it's back, so you're never offline.") {
            BandChoice(target) { target = it }
            val seen = aps.any { target.matches(it) }
            Text(
                if (aps.isEmpty() || seen) bandHint(target) else "${target.label} isn't in range right now. Your phone uses normal Wi-Fi until it is.",
                style = MaterialTheme.typography.bodySmall, color = if (aps.isEmpty() || seen) c.onSurfaceVariant else c.error,
            )
        }

        if (security.needsPassword) Section("Password") {
            if (saved?.authFailed == true) Text("The network rejected the saved password. Type it again.", color = c.error,
                style = MaterialTheme.typography.bodyMedium)
            if (changePw) {
                PasswordField(pw, { pw = it })
                Text("Stays encrypted on this phone. Android doesn't let apps read the password you saved in Settings, so type it once here.",
                    style = MaterialTheme.typography.bodySmall, color = c.onSurfaceVariant)
            } else Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Rounded.CheckCircle, null, tint = c.primary)
                Text("  Saved", Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge)
                TextButton(onClick = { changePw = true }) { Text("Change") }
            }
        }

        val newPw = pw.takeIf { changePw && security.needsPassword }
        val pwReady = !security.needsPassword || !changePw || passwordOk(pw)
        val changed = saved == null || saved.target != target || newPw != null
        Button(
            onClick = {
                if (saved == null) Lock.addNetwork(ctx, ssid, security, newPw, target)
                else {
                    Lock.editNetwork(ctx, ssid, target, newPw)
                    if (!snap.lockOn) Lock.setEnabled(ctx, true)
                }
                onConnect(ssid)
            },
            enabled = pwReady,
            modifier = Modifier.fillMaxWidth(),
        ) { Text(if (saved == null) "Connect" else if (changed) "Save and connect" else "Connect") }

        if (aps.isNotEmpty()) {
            TextButton(onClick = { details = !details }) {
                Icon(if (details) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore, null)
                Text(" Access points (${aps.size})")
            }
            if (details) Card(Modifier.fillMaxWidth(), shape = RoundedCornerShape(24.dp)) {
                Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    aps.sortedByDescending { it.rssi }.forEach { ApRow(it, target, here = false) }
                }
            }
        }

        if (saved != null) TextButton(
            onClick = { confirmRemove = true },
            colors = ButtonDefaults.textButtonColors(contentColor = c.error),
        ) { Text("Remove $ssid from BandLock") }
    }

    if (confirmRemove) AlertDialog(
        onDismissRequest = { confirmRemove = false },
        title = { Text("Remove $ssid?") },
        text = { Text("BandLock stops managing it and forgets the password it stored. Your phone goes back to normal Wi-Fi for this network.") },
        confirmButton = {
            TextButton(onClick = {
                confirmRemove = false
                handBack = Lock.remove(ctx, ssid)
                if (handBack == null) onRemoved()
            }) { Text("Remove") }
        },
        dismissButton = { TextButton(onClick = { confirmRemove = false }) { Text("Cancel") } },
    )

    handBack?.let { s ->
        AlertDialog(
            onDismissRequest = { handBack = null; onRemoved() },
            title = { Text("Save $ssid to Android Wi-Fi?") },
            text = { Text("If you removed your own saved copy during setup, save it back so the phone keeps joining without BandLock.") },
            confirmButton = {
                TextButton(onClick = {
                    ctx.startActivity(Intent(Settings.ACTION_WIFI_ADD_NETWORKS)
                        .putParcelableArrayListExtra(Settings.EXTRA_WIFI_NETWORK_LIST, arrayListOf(s)))
                    handBack = null; onRemoved()
                }) { Text("Save") }
            },
            dismissButton = { TextButton(onClick = { handBack = null; onRemoved() }) { Text("No thanks") } },
        )
    }
}

/** New networks default to the last band picked, unless that band isn't there at all. */
private fun defaultBand(aps: List<AccessPoint>, last: TargetBand) = when {
    aps.isEmpty() || aps.any { last.matches(it) } -> last
    else -> TargetBand.entries.first { t -> aps.any { t.matches(it) } }
}

private fun bandHint(t: TargetBand) = when (t) {
    TargetBand.FAST -> "Fastest. Best near the router."
    TargetBand.SLOW -> "Longer range, slower. Good for far rooms or phones that drop 5 GHz."
}

@Composable
fun BandChoice(target: TargetBand, onChange: (TargetBand) -> Unit) {
    SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
        TargetBand.entries.forEachIndexed { i, t ->
            SegmentedButton(
                selected = t == target, onClick = { onChange(t) },
                shape = SegmentedButtonDefaults.itemShape(i, TargetBand.entries.size),
            ) { Text(t.label) }
        }
    }
}

@Composable
private fun ApRow(ap: AccessPoint, target: TargetBand, here: Boolean) {
    val c = MaterialTheme.colorScheme
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Pill(ap.band.label, if (target.matches(ap)) c.primaryContainer else c.tertiaryContainer)
        Column(Modifier.weight(1f)) {
            Text("ch ${ap.channel} · ${ap.rssi} dBm", style = MaterialTheme.typography.bodyMedium,
                fontWeight = if (here) FontWeight.Bold else null)
            Text(ap.bssid, style = MaterialTheme.typography.bodySmall, fontFamily = FontFamily.Monospace, color = c.onSurfaceVariant)
        }
    }
}
