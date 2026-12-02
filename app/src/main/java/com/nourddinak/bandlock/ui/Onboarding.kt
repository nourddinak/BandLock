package com.nourddinak.bandlock.ui

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Wifi
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.nourddinak.bandlock.data.Snapshot
import com.nourddinak.bandlock.data.Store

private const val STEPS = 3

@Composable
fun Onboarding(snap: Snapshot, onDone: () -> Unit) {
    val ctx = LocalContext.current
    var step by rememberSaveable { mutableIntStateOf(0) }
    var locked by rememberSaveable { mutableStateOf<String?>(null) }
    var picked by rememberSaveable { mutableStateOf<String?>(null) }
    val finish = { Store.get(ctx).update { it.copy(onboarded = true) }; onDone() }
    val tick = ticker()
    val ready = remember(tick) { Perms.location(ctx) && Perms.locationOn(ctx) }

    Column(verticalArrangement = Arrangement.spacedBy(24.dp)) {
        LinearProgressIndicator(progress = { (step + 1f) / STEPS }, Modifier.fillMaxWidth())
        when (step) {
            0 -> Column(verticalArrangement = Arrangement.spacedBy(24.dp)) {
                Intro(snap)
                PermissionsStep()
            }
            1 -> Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
                val p = picked
                if (p == null) {
                    Header("Pick your Wi-Fi", "Tap the network you know the password for.")
                    NetworkPicker(snap) { picked = it }
                } else {
                    NetworkEditor(snap, p, onConnect = { locked = it; step = 2 }, onRemoved = { picked = null })
                }
            }
            else -> Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
                Header("Connect", "BandLock checks your connection live and tells you if anything's needed.")
                locked?.let { ConnectGuide(snap, it, onDone = finish) } ?: Button(onClick = finish) { Text("Done") }
            }
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            if (step > 0) TextButton(onClick = { if (step == 1 && picked != null) picked = null else step-- }) { Text("Back") }
            Spacer(Modifier.weight(1f))
            when (step) {
                0 -> Button(onClick = { step++ }, enabled = ready) { Text(if (ready) "Next" else "Allow location first") }
                1 -> TextButton(onClick = finish) { Text("Skip for now") }
                else -> Unit // the guide has its own Done button
            }
        }
    }
}

@Composable
private fun Header(title: String, subtitle: String) = Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
    Text(title, style = MaterialTheme.typography.headlineMedium)
    Text(subtitle, style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
}

@Composable
private fun Intro(snap: Snapshot) = Column(verticalArrangement = Arrangement.spacedBy(20.dp)) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Header("Welcome to BandLock", "Keep your phone on the Wi-Fi band you want.")
        Spacer(Modifier.weight(1f))
        InfoIcon(
            "What BandLock doesn't do",
            "No ads, no analytics, no accounts. The only internet traffic is the speed test you start and a small update check against GitHub (you can turn it off).\n\n" +
                "Android doesn't let apps read saved Wi-Fi passwords, so you type each one once. It stays encrypted on this phone.\n\n" +
                "It never changes your router and never forgets your saved networks without asking.",
        )
    }
    Feature(Icons.Rounded.Lock, "Locks your band", "5 GHz for speed, or 2.4 GHz for range.")
    Feature(Icons.Rounded.Wifi, "Never strands you", "Falls back to normal Wi-Fi, re-locks later.")
}

@Composable
private fun Feature(icon: ImageVector, title: String, text: String) =
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(16.dp)) {
        StatusIcon(icon, MaterialTheme.colorScheme.primary)
        Column {
            Text(title, style = MaterialTheme.typography.titleMedium)
            Text(text, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }

@Composable
private fun PermissionsStep() {
    val ctx = LocalContext.current
    val tick = ticker()
    var refresh by remember { mutableIntStateOf(0) }
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { refresh++ }
    val locLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { refresh++ }
    val loc = remember(tick, refresh) { Perms.location(ctx) }
    val locOn = remember(tick, refresh) { Perms.locationOn(ctx) }
    val notif = remember(tick, refresh) { Perms.notifications(ctx) }

    Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
        Section("Needed to see Wi-Fi networks") {
            PermRow("Location", "Android only shows Wi-Fi scan results to apps with location access. BandLock never records where you are. Pick \"While using the app\" — \"Only this time\" stops the lock when the app closes.", loc) {
                locLauncher.launch(arrayOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION))
            }
            PermRow("Location services", "Without location turned on, Android returns no Wi-Fi scan results at all.", locOn, "Turn on") {
                Perms.openLocationSettings(ctx)
            }
            if (Build.VERSION.SDK_INT >= 33) PermRow("Notifications", "For the lock status and the \"5 GHz not available\" notice.", notif) {
                launcher.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
        }
        Text("Background location is only asked for if you turn on Auto mode.",
            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = 4.dp))
    }
}

@Composable
private fun PermRow(title: String, why: String, granted: Boolean, action: String = "Allow", onClick: () -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(title, style = MaterialTheme.typography.bodyLarge)
        InfoIcon(title, why)
        Spacer(Modifier.weight(1f))
        if (granted) Icon(Icons.Rounded.CheckCircle, "Granted", tint = MaterialTheme.colorScheme.primary)
        else OutlinedButton(onClick = onClick) { Text(action) }
    }
}
