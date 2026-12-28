package com.nourddinak.bandlock.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.LocationOff
import androidx.compose.material.icons.rounded.QrCodeScanner
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.WifiFind
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import com.nourddinak.bandlock.R
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.nourddinak.bandlock.Perms
import com.nourddinak.bandlock.core.ScannedNetwork
import com.nourddinak.bandlock.core.Security
import com.nourddinak.bandlock.core.Target
import com.nourddinak.bandlock.core.groupScan
import com.nourddinak.bandlock.data.Snapshot
import com.nourddinak.bandlock.wifi.WifiReader

/** Every network in range; tap one to lock it. */
@Composable
fun Networks(snap: Snapshot, nav: Nav) {
    val ctx = LocalContext.current
    val tick = ticker(3000)
    var scanned by remember { mutableLongStateOf(0L) }
    val canSee = remember(tick) { Perms.location(ctx) && Perms.locationOn(ctx) }
    val nets = remember(tick, scanned) { groupScan(WifiReader.accessPoints(ctx)).filter { it.security != Security.UNSUPPORTED } }
    val connected = remember(tick) { WifiReader.connection(ctx)?.ssid }
    LaunchedEffect(scanned) { WifiReader.requestScan(ctx) }

    Column(Modifier.fillMaxSize().padding(horizontal = 20.dp)) {
        Header(stringResource(R.string.networks), nav::back) {
            IconButton(onClick = { scanWifiQr(ctx, nav) }) { Icon(Icons.Rounded.QrCodeScanner, stringResource(R.string.scan_qr)) }
            IconButton(onClick = { scanned = System.currentTimeMillis() }) { Icon(Icons.Rounded.Refresh, stringResource(R.string.scan_again)) }
        }
        if (!canSee) {
            Panel(onClick = { nav.go(Route.FIX) }, color = tones.warn.copy(alpha = 0.12f)) {
                Row2(Icons.Rounded.LocationOff, stringResource(R.string.cant_see_wifi), stringResource(R.string.location_needed_tap), tint = tones.warn)
            }
            return@Column
        }
        if (nets.isEmpty()) {
            LinearProgressIndicator(Modifier.fillMaxWidth().padding(vertical = 12.dp))
            Row2(Icons.Rounded.WifiFind, stringResource(R.string.looking))
            return@Column
        }
        LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            items(nets, key = { it.ssid }) { n ->
                ScanCard(n, locked = snap.networks.any { it.ssid == n.ssid }, connected = n.ssid == connected) {
                    nav.go(Route.net(n.ssid))
                }
            }
            item { Gap(24.dp) }
        }
    }
}

@Composable
private fun ScanCard(n: ScannedNetwork, locked: Boolean, connected: Boolean, onClick: () -> Unit) {
    Panel(onClick = onClick, border = if (locked) MaterialTheme.colorScheme.primary else null) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Badge(signalIcon(n.rssi))
            Spacer(Modifier.width(14.dp))
            Column(Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(n.ssid, style = MaterialTheme.typography.titleMedium, maxLines = 1, modifier = Modifier.weight(1f, fill = false))
                    if (n.security.needsPassword) {
                        Spacer(Modifier.width(6.dp))
                        Icon(Icons.Rounded.Lock, stringResource(R.string.password), Modifier.padding(top = 2.dp).width(16.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
                Gap(6.dp)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    val g5 = n.has(Target.G5); val g24 = n.has(Target.G24); val g6 = n.has(Target.G6)
                    if (g5) Chip(if (g24 || g6) "5G" else stringResource(R.string.only_5))
                    if (g6) Chip("6G")
                    if (g24) Chip(if (g5 || g6) "2.4G" else stringResource(R.string.only_24), MaterialTheme.colorScheme.onSurfaceVariant)
                    if (connected) Chip(stringResource(R.string.connected), tones.good)
                }
            }
            if (locked) Icon(Icons.Rounded.CheckCircle, stringResource(R.string.locked), tint = MaterialTheme.colorScheme.primary)
        }
    }
}

/** A scanned Wi-Fi QR, waiting for its network page to open and connect. */
object QrHandoff { @Volatile var pending: Pair<String, String?>? = null }

/** Google's code scanner: no camera permission needed; Play services shows the camera. */
private fun scanWifiQr(ctx: android.content.Context, nav: Nav) {
    val opts = com.google.mlkit.vision.codescanner.GmsBarcodeScannerOptions.Builder()
        .setBarcodeFormats(com.google.mlkit.vision.barcode.common.Barcode.FORMAT_QR_CODE).build()
    com.google.mlkit.vision.codescanner.GmsBarcodeScanning.getClient(ctx, opts).startScan()
        .addOnSuccessListener { b ->
            val ssid = b.wifi?.ssid?.takeIf { it.isNotEmpty() }
            if (ssid == null) return@addOnSuccessListener toast(ctx, com.nourddinak.bandlock.Loc.ctx(ctx).getString(R.string.qr_not_wifi))
            QrHandoff.pending = ssid to b.wifi?.password?.takeIf { it.isNotEmpty() }
            nav.go(Route.net(ssid))
        }
        .addOnFailureListener { toast(ctx, com.nourddinak.bandlock.Loc.ctx(ctx).getString(R.string.qr_no_scanner)) }
}

private fun toast(ctx: android.content.Context, text: String) = android.widget.Toast.makeText(ctx, text, android.widget.Toast.LENGTH_LONG).show()
