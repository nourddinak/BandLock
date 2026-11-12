package com.nourddinak.bandlock.ui

import android.Manifest
import android.content.Intent
import android.net.Uri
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
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.nourddinak.bandlock.Lock
import com.nourddinak.bandlock.core.statusLabel
import com.nourddinak.bandlock.data.Snapshot
import com.nourddinak.bandlock.data.Store
import com.nourddinak.bandlock.wifi.ShizukuShell
import com.nourddinak.bandlock.wifi.WifiReader

@Composable
fun Home(snap: Snapshot, onAddNetwork: () -> Unit, onSetup: () -> Unit) {
    val ctx = LocalContext.current
    val store = Store.get(ctx)
    var handBack by remember { mutableStateOf<List<WifiNetworkSuggestion>>(emptyList()) }
    var confirmRemoveAll by remember { mutableStateOf(false) }
    val bgLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) store.update { it.copy(autoMode = true) }
    }
    val conn = remember(ticker()) { WifiReader.connection(ctx) }

    Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
        Warnings(snap)
        StatusCard(snap)

        Section("Lock") {
            SwitchRow("5 GHz lock", "Pins each network below to its strongest 5/6 GHz access point, roams between your router and repeaters, and falls back to normal Wi-Fi when no 5 GHz one is usable.",
                snap.lockOn, enabled = snap.networks.isNotEmpty()) { Lock.setEnabled(ctx, it) }
            SwitchRow("Auto mode", "Re-arms the lock after a reboot. Android requires location \"Allow all the time\" for that.", snap.autoMode) { on ->
                if (!on) store.update { it.copy(autoMode = false) }
                else if (Perms.background(ctx)) store.update { it.copy(autoMode = true) }
                else bgLauncher.launch(Manifest.permission.ACCESS_BACKGROUND_LOCATION)
            }
        }

        Section("Networks", actions = {
            TextButton(onClick = onAddNetwork) { Icon(Icons.Rounded.Add, null); Text(" Add") }
        }) {
            if (snap.networks.isEmpty()) Text("No networks yet.", color = MaterialTheme.colorScheme.onSurfaceVariant)
            snap.networks.forEach { n ->
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(n.ssid, style = MaterialTheme.typography.bodyLarge)
                        Text(statusLabel(snap.lockOn, n.state, conn), style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    IconButton(onClick = { handBack = listOfNotNull(Lock.remove(ctx, n.ssid)) }) {
                        Icon(Icons.Rounded.Close, contentDescription = "Unlock ${n.ssid}")
                    }
                }
            }
        }

        Section("Speed test", "Downloads up to 25 MB from speed.cloudflare.com. This is the only internet traffic BandLock makes, and only when you tap it.") {
            SpeedTestRow()
        }

        ShizukuCard()

        Row(Modifier.fillMaxWidth().padding(top = 8.dp), horizontalArrangement = Arrangement.SpaceBetween) {
            TextButton(onClick = onSetup) { Text("Run setup") }
            TextButton(
                onClick = { confirmRemoveAll = true },
                colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error),
            ) { Text("Remove everything") }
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

@Composable
fun ShizukuCard() {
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
    }
}
