package com.nourddinak.bandlock.ui

import android.Manifest
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.net.wifi.WifiNetworkSuggestion
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Wifi
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.nourddinak.bandlock.Lock
import com.nourddinak.bandlock.core.TargetBand
import com.nourddinak.bandlock.core.statusLabel
import com.nourddinak.bandlock.data.Snapshot
import com.nourddinak.bandlock.data.Store
import com.nourddinak.bandlock.wifi.ShizukuShell
import com.nourddinak.bandlock.wifi.WifiReader

@Composable
fun Home(snap: Snapshot, onAddNetwork: () -> Unit, onSetup: () -> Unit, onHelp: (String) -> Unit, onOpen: (String) -> Unit) {
    val ctx = LocalContext.current
    val store = Store.get(ctx)
    var handBack by remember { mutableStateOf<List<WifiNetworkSuggestion>>(emptyList()) }
    var confirmRemoveAll by remember { mutableStateOf(false) }
    var advanced by rememberSaveable { mutableStateOf(false) }
    val bgLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) store.update { it.copy(autoMode = true) }
    }
    val conn = remember(ticker()) { WifiReader.connection(ctx) }

    Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
        Warnings(snap)
        StatusCard(snap)

        Section("Lock") {
            SwitchRow("Band lock", "Keeps each network below on the band you picked for it, roams between your router and repeaters, and falls back to normal Wi-Fi when that band isn't usable.",
                snap.lockOn, enabled = snap.networks.isNotEmpty()) { Lock.setEnabled(ctx, it) }
        }

        if (snap.networks.isNotEmpty() && !snap.forgetTipDone) ForgetTip(snap.networks.map { it.ssid }) {
            store.update { it.copy(forgetTipDone = true) }
        }

        Section("My networks", actions = {
            TextButton(onClick = onAddNetwork) { Icon(Icons.Rounded.Add, null); Text(" Add") }
        }) {
            if (snap.networks.isEmpty()) FilledTonalButton(onClick = onAddNetwork, Modifier.fillMaxWidth()) {
                Icon(Icons.Rounded.Add, null); Text(" Add your Wi-Fi")
            }
            else Text("Tap a network to change its band or password.", style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        if (snap.networks.isNotEmpty()) Card(Modifier.fillMaxWidth(), shape = RoundedCornerShape(24.dp)) {
            snap.networks.forEachIndexed { i, n ->
                if (i > 0) HorizontalDivider(Modifier.padding(start = 64.dp))
                val ok = n.state.pinned != null && conn?.bssid.equals(n.state.pinned, ignoreCase = true)
                val needsHelp = snap.lockOn && n.state.pinned != null && !ok && (conn == null || conn.ssid == n.ssid)
                val sub = when {
                    n.authFailed -> "Wrong password, tap to fix"
                    needsHelp -> "${n.target.label} · not connected yet, tap to fix"
                    else -> "${n.target.label} · ${statusLabel(snap.lockOn, n.state, conn)}"
                }
                NetworkRow(n.ssid, sub, if (n.ssid == conn?.ssid) signalIcon(conn.rssi) else Icons.Rounded.Wifi,
                    n.security.needsPassword, subtitleColor = if (n.authFailed || needsHelp) MaterialTheme.colorScheme.error else null,
                ) { if (needsHelp && !n.authFailed) onHelp(n.ssid) else onOpen(n.ssid) }
            }
        }

        Section("Speed test", "Downloads up to 25 MB from speed.cloudflare.com. Only when you tap it. Apart from the update check, this is the only internet traffic BandLock makes.") {
            SpeedTestRow()
        }

        TextButton(onClick = { advanced = !advanced }, Modifier.fillMaxWidth()) {
            Icon(if (advanced) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore, null)
            Text(if (advanced) " Hide advanced" else " Advanced: Shizuku, device MAC, updates, auto mode")
        }
        if (advanced) {
        Section("Background") {
            SwitchRow("Auto mode", "Re-arms the lock after a reboot. Android requires location \"Allow all the time\" for that.", snap.autoMode) { on ->
                if (!on) store.update { it.copy(autoMode = false) }
                else if (Perms.background(ctx)) store.update { it.copy(autoMode = true) }
                else bgLauncher.launch(Manifest.permission.ACCESS_BACKGROUND_LOCATION)
            }
        }

        ShizukuCard(snap)

        UpdatesSection(snap)

        Row(Modifier.fillMaxWidth().padding(top = 8.dp), horizontalArrangement = Arrangement.SpaceBetween) {
            TextButton(onClick = onSetup) { Text("Run setup") }
            TextButton(
                onClick = { confirmRemoveAll = true },
                colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error),
            ) { Text("Remove everything") }
        }
        }
    }

    if (confirmRemoveAll) AlertDialog(
        onDismissRequest = { confirmRemoveAll = false },
        title = { Text("Remove everything?") },
        text = { Text("Deletes every network, password and suggestion BandLock added. Android goes back to normal.") },
        confirmButton = { TextButton(onClick = { confirmRemoveAll = false; handBack = Lock.removeAll(ctx) }) { Text("Remove") } },
        dismissButton = { TextButton(onClick = { confirmRemoveAll = false }) { Text("Cancel") } },
    )

    if (handBack.isNotEmpty()) AlertDialog(
        onDismissRequest = { handBack = emptyList() },
        title = { Text("Save to Android Wi-Fi?") },
        text = { Text("If you forgot your own copy during setup, save it back so the phone keeps joining without BandLock.") },
        confirmButton = {
            TextButton(onClick = {
                ctx.startActivity(Intent(Settings.ACTION_WIFI_ADD_NETWORKS)
                    .putParcelableArrayListExtra(Settings.EXTRA_WIFI_NETWORK_LIST, ArrayList(handBack)))
                handBack = emptyList()
            }) { Text("Save") }
        },
        dismissButton = { TextButton(onClick = { handBack = emptyList() }) { Text("No thanks") } },
    )
}

/** One-time heads-up: the user's own saved copies win over BandLock, and only they can forget them. */
@Composable
private fun ForgetTip(ssids: List<String>, onDone: () -> Unit) {
    val ctx = LocalContext.current
    val c = MaterialTheme.colorScheme
    Card(Modifier.fillMaxWidth(), shape = RoundedCornerShape(24.dp),
        colors = CardDefaults.cardColors(containerColor = c.secondaryContainer, contentColor = c.onSecondaryContainer)) {
        Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("Important: forget your own saved Wi-Fi", style = MaterialTheme.typography.titleMedium)
            Text("Android always picks networks you saved yourself over BandLock's. Open Wi-Fi settings and tap Forget on:",
                style = MaterialTheme.typography.bodyMedium)
            ssids.forEach { Text("•  $it", style = MaterialTheme.typography.bodyLarge) }
            Text("…and on any other saved network here you don't want the phone to jump to. BandLock connects with the passwords you gave it.",
                style = MaterialTheme.typography.bodySmall)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilledTonalButton(onClick = { Perms.openWifiSettings(ctx) }) { Text("Open Wi-Fi settings") }
                TextButton(onClick = onDone) { Text("Done") }
            }
        }
    }
}

@Composable
fun ShizukuCard(snap: Snapshot) {
    val ctx = LocalContext.current
    val state = remember(ticker(3000)) { ShizukuShell.state(ctx) }
    Section(
        "Shizuku",
        "Optional. With Shizuku running, BandLock switches access points instantly by updating Android's saved entry for the network (pinned, auto-join off); Unlock and Remove everything put it back.\n\n" +
            "Without it the lock still works, Android may just take longer to move. Non-root Shizuku stops when the phone restarts.",
        actions = {
            when (state) {
                ShizukuShell.State.NO_PERMISSION -> FilledTonalButton(onClick = { ShizukuShell.requestPermission() }) { Text("Allow") }
                ShizukuShell.State.NOT_INSTALLED -> TextButton(onClick = {
                    ctx.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://shizuku.rikka.app/")))
                }) { Text("Get it") }
                else -> Unit
            }
        },
    ) {
        Pill(state.label, if (state == ShizukuShell.State.READY) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant)
        // `cmd wifi ... -r none` exists from Android 12.
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) SwitchRow(
            "Use device MAC",
            "Connects with this phone's real MAC address instead of a randomized one, e.g. for MAC filtering or a fixed IP on your router.\n\n" +
                "Apps can only ask Android for randomized MACs, so this needs Shizuku: BandLock keeps each network as one entry in Android's saved list with the device MAC, and removes its own suggestion so Android can't pick the randomized one. " +
                "If Shizuku stops (e.g. after a reboot), BandLock brings its suggestion back so you stay connected, with a randomized MAC until Shizuku runs again.",
            snap.deviceMac,
            enabled = snap.deviceMac || state == ShizukuShell.State.READY,
        ) { Lock.setDeviceMac(ctx, it) }
    }
}
