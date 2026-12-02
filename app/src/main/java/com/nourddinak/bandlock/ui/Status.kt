package com.nourddinak.bandlock.ui

import android.Manifest
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.LockOpen
import androidx.compose.material.icons.rounded.Wifi
import androidx.compose.material.icons.rounded.WifiOff
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import com.nourddinak.bandlock.Lock
import com.nourddinak.bandlock.core.Band
import com.nourddinak.bandlock.core.TargetBand
import com.nourddinak.bandlock.core.bandOf
import com.nourddinak.bandlock.core.channelOf
import com.nourddinak.bandlock.data.Snapshot
import com.nourddinak.bandlock.wifi.SuggestionPinner
import com.nourddinak.bandlock.wifi.WifiReader

private fun statesInfo(band: String) =
    "Locked: pinned to the strongest $band access point of this network.\n\n" +
        "Fallback: no usable $band access point, so Android picks normally (any band is fine then). " +
        "BandLock re-locks by itself when one is back.\n\n" +
        "Off: Android chooses access points by itself."

/** Live connection details plus the lock state of the network the phone is on. */
@Composable
fun StatusCard(snap: Snapshot) {
    val ctx = LocalContext.current
    val tick = ticker()
    val info = remember(tick) { WifiReader.info(ctx) }
    val conn = remember(tick) { WifiReader.connection(ctx) }
    val net = snap.networks.find { it.ssid == conn?.ssid }
    val s = net?.state
    val onPin = s?.pinned != null && conn?.bssid.equals(s.pinned, ignoreCase = true)
    val c = MaterialTheme.colorScheme
    val (icon, tint, title) = when {
        !snap.lockOn || net == null -> Triple(Icons.Rounded.LockOpen, c.onSurfaceVariant, if (snap.lockOn) "Not a locked network" else "Lock off")
        onPin -> Triple(Icons.Rounded.Lock, c.primary, "Locked")
        s?.pinned != null -> Triple(Icons.Rounded.Wifi, c.tertiary, "Switching…")
        else -> Triple(Icons.Rounded.WifiOff, c.tertiary, "Fallback")
    }

    Card(
        Modifier.fillMaxWidth(), shape = RoundedCornerShape(28.dp),
        colors = CardDefaults.cardColors(containerColor = c.surfaceContainerHigh),
    ) {
        Column(Modifier.padding(start = 20.dp, end = 8.dp, top = 20.dp, bottom = 20.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                StatusIcon(icon, tint)
                Column(Modifier.weight(1f)) {
                    Text(title, style = MaterialTheme.typography.headlineSmall)
                    Text(conn?.ssid ?: "Not connected", style = MaterialTheme.typography.bodyLarge, color = c.onSurfaceVariant)
                }
                InfoIcon("Lock states", statesInfo((net?.target ?: snap.target).label))
            }
            if (conn != null && info != null) {
                val band = bandOf(conn.freqMhz)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Pill(band.label, if ((band == Band.GHZ_2_4) == ((net?.target ?: snap.target) == TargetBand.SLOW)) c.primaryContainer else c.tertiaryContainer)
                    Pill("ch ${channelOf(conn.freqMhz)}")
                    Pill(if (conn.validated) "Internet ✓" else "No internet", if (conn.validated) c.secondaryContainer else c.errorContainer)
                }
                Row(Modifier.padding(end = 12.dp)) {
                    Stat("Signal", "${conn.rssi} dBm", Modifier.weight(1f))
                    Stat("Link ↓ / ↑", "${info.rxLinkSpeedMbps} / ${info.txLinkSpeedMbps} Mbit/s", Modifier.weight(1.6f))
                }
                Text(conn.bssid, style = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace), color = c.onSurfaceVariant)
            }
        }
    }
}

/** Things the user must fix themselves: one line each, details behind ⓘ. */
@Composable
fun Warnings(snap: Snapshot) {
    val ctx = LocalContext.current
    val tick = ticker(3000)
    val approval = remember(tick) { runCatching { SuggestionPinner(ctx).approval() }.getOrNull() }
    val conn = remember(tick) { WifiReader.connection(ctx) }
    val locAllowed = remember(tick) { Perms.location(ctx) }
    val locOn = remember(tick) { Perms.locationOn(ctx) }
    val locLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) {}
    val here = snap.networks.find { it.ssid == conn?.ssid }

    // Wrong password: offer to retype it here, and open the box by itself once per app visit.
    val failed = snap.networks.filter { it.authFailed }.map { it.ssid }
    var retype by remember { mutableStateOf<String?>(null) }
    var autoShown by rememberSaveable { mutableStateOf(emptyList<String>()) }
    LaunchedEffect(failed) {
        val next = failed.firstOrNull { it !in autoShown }
        if (retype == null && next != null) { retype = next; autoShown = autoShown + next }
    }
    failed.forEach { ssid ->
        Warning("Wrong password for $ssid",
            "The network rejected the password you entered, so BandLock can't connect to it. Retype it; passwords are case-sensitive.",
            "Retype") { retype = ssid }
    }
    retype?.let { ssid ->
        RetypePasswordDialog(ssid, onDismiss = { retype = null }) { pw ->
            Lock.retypePassword(ctx, ssid, pw)
            retype = null
        }
    }
    if (snap.networks.any { it.target == TargetBand.FAST } && !WifiReader.supports5GHz(ctx))
        Warning("This phone has no 5 GHz Wi-Fi", "BandLock can't help on a 2.4 GHz-only phone.")
    if (!locAllowed)
        Warning("Location permission needed",
            "Android hides Wi-Fi scan results from apps without location access, so the lock can't run. " +
                "Choose \"While using the app\": \"Only this time\" expires as soon as BandLock closes.",
            "Allow") {
            locLauncher.launch(arrayOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION))
        }
    else if (!locOn)
        Warning("Location is off", "Android returns no Wi-Fi scan results while location is off, so the lock falls back to normal Wi-Fi.",
            "Turn on") { Perms.openLocationSettings(ctx) }
    if (snap.networks.isNotEmpty() && approval == SuggestionPinner.Approval.PENDING)
        Warning("Allow BandLock's suggestions", "Android shows a notification asking whether BandLock may suggest Wi-Fi networks. Tap Allow there.")
    if (approval == SuggestionPinner.Approval.REJECTED)
        Warning("Suggestions declined", "You declined BandLock's Wi-Fi suggestions, so it can't pin access points. Re-allow it in Android's Wi-Fi settings, or reinstall BandLock.")
    val aps = remember(tick) { WifiReader.accessPoints(ctx) }
    val inTheWay = savedCopyInTheWay(snap.lockOn, snap.networks, conn, aps, snap.deviceMac)
    if (inTheWay != null) {
        val locked = snap.networks.any { it.ssid == inTheWay }
        val want = snap.networks.filter { it.ssid != inTheWay }.joinToString(" or ") { it.ssid }
        Warning(
            "Forget \"$inTheWay\" in Wi-Fi settings",
            if (locked) "Your phone joined your own saved copy of $inTheWay, and Android always prefers networks you saved yourself over BandLock's. " +
                "Forget it once (Wi-Fi settings › $inTheWay › Forget). BandLock reconnects with the password you gave it."
            else "Your phone joined your own saved network $inTheWay instead of $want through BandLock. Android always prefers networks you saved yourself. " +
                "Forget $inTheWay in Wi-Fi settings (or add it to BandLock too) and the phone moves over by itself.",
            "Wi-Fi",
        ) { Perms.openWifiSettings(ctx) }
    } else if (snap.lockOn && here?.state?.stuck == true)
        Warning(
            "Your saved copy is in the way",
            "The phone is on another access point of ${here.ssid}, usually because Android prefers your own saved copy of the network. " +
                "In Wi-Fi settings tap ${here.ssid} › Forget; BandLock then reconnects on ${here.target.label} with the password you entered. Shizuku can also switch instantly.",
            "Wi-Fi",
        ) { Perms.openWifiSettings(ctx) }
}
