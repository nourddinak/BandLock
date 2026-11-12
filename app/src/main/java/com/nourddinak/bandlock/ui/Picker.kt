package com.nourddinak.bandlock.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.Icon
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import com.nourddinak.bandlock.Lock
import com.nourddinak.bandlock.core.AccessPoint
import com.nourddinak.bandlock.core.Security
import com.nourddinak.bandlock.data.Store
import com.nourddinak.bandlock.wifi.WifiReader

/** Nearby networks grouped by SSID, every access point listed. Tap one to lock it. */
@Composable
fun NetworkPicker(onLocked: (String) -> Unit) {
    val ctx = LocalContext.current
    val tick = ticker(3000)
    LaunchedEffect(Unit) { WifiReader.requestScan(ctx) }
    val aps = remember(tick) { WifiReader.accessPoints(ctx) }
    val conn = remember(tick) { WifiReader.connection(ctx) }
    val locked = Store.get(ctx).now.networks.map { it.ssid }.toSet()
    var chosen by remember { mutableStateOf<List<AccessPoint>?>(null) }

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        if (!Perms.location(ctx) || !Perms.locationOn(ctx))
            Warning("Location is off", "Android only shows nearby Wi-Fi networks when location is allowed and turned on.")
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("${aps.size} access points nearby", style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.weight(1f))
            TextButton(onClick = { WifiReader.requestScan(ctx) }) { Icon(Icons.Rounded.Refresh, null); Text(" Scan") }
        }
        aps.groupBy { it.ssid }.values.sortedByDescending { g -> g.maxOf { it.rssi } }.forEach { group ->
            val ssid = group.first().ssid
            Card(Modifier.fillMaxWidth().clickable { chosen = group }, shape = RoundedCornerShape(24.dp)) {
                Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Column(Modifier.weight(1f)) {
                            Text(ssid, style = MaterialTheme.typography.titleMedium)
                            Text(group.first().security.label, style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        when {
                            ssid in locked -> Pill("Locked", MaterialTheme.colorScheme.primaryContainer)
                            group.none { it.fast } -> Pill("2.4 GHz only", MaterialTheme.colorScheme.surfaceVariant)
                        }
                    }
                    group.sortedByDescending { it.rssi }.forEach { ap -> ApRow(ap, here = conn?.bssid == ap.bssid) }
                }
            }
        }
    }

    chosen?.let { group ->
        LockDialog(group, onDismiss = { chosen = null }) { pw ->
            val first = group.first()
            Lock.addNetwork(ctx, first.ssid, first.security, pw)
            chosen = null
            onLocked(first.ssid)
        }
    }
}

@Composable
private fun LockDialog(group: List<AccessPoint>, onDismiss: () -> Unit, onLock: (String?) -> Unit) {
    val ap = group.first()
    var pw by remember { mutableStateOf("") }
    var show by remember { mutableStateOf(false) }
    val supported = ap.security != Security.UNSUPPORTED
    val ok = supported && (!ap.security.needsPassword || pw.length >= 8)
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Lock ${ap.ssid} to 5 GHz") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                when {
                    !supported -> Text("Enterprise and WEP networks are not supported.")
                    group.none { it.fast } -> Text("No 5 GHz access point in range right now. Normal Wi-Fi is used until one appears.")
                }
                if (supported && ap.security.needsPassword) {
                    Text("Enter it once. It's encrypted and never leaves this phone.",
                        style = MaterialTheme.typography.bodyMedium)
                    OutlinedTextField(
                        value = pw, onValueChange = { pw = it }, label = { Text("Wi-Fi password") }, singleLine = true,
                        visualTransformation = if (show) VisualTransformation.None else PasswordVisualTransformation(),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                        trailingIcon = { TextButton(onClick = { show = !show }) { Text(if (show) "Hide" else "Show") } },
                    )
                }
            }
        },
        confirmButton = { TextButton(enabled = ok, onClick = { onLock(pw.ifEmpty { null }) }) { Text("Lock") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}

@Composable
private fun ApRow(ap: AccessPoint, here: Boolean) {
    val c = MaterialTheme.colorScheme
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Pill(ap.band.label, if (ap.fast) c.primaryContainer else c.tertiaryContainer)
        Column(Modifier.weight(1f)) {
            Text("ch ${ap.channel} · ${ap.rssi} dBm", style = MaterialTheme.typography.bodyMedium,
                fontWeight = if (here) FontWeight.Bold else null)
            Text(ap.bssid, style = MaterialTheme.typography.bodySmall, fontFamily = FontFamily.Monospace, color = c.onSurfaceVariant)
        }
        if (here) Icon(Icons.Rounded.CheckCircle, "Connected here", tint = c.primary)
    }
}
