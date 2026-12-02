package com.nourddinak.bandlock.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.TouchApp
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.platform.LocalContext
import com.nourddinak.bandlock.Lock
import com.nourddinak.bandlock.core.AccessPoint
import com.nourddinak.bandlock.core.Connection
import com.nourddinak.bandlock.core.bandOf
import com.nourddinak.bandlock.data.LockedNetwork
import com.nourddinak.bandlock.data.Snapshot
import com.nourddinak.bandlock.wifi.ShizukuShell
import com.nourddinak.bandlock.wifi.SuggestionPinner

/** How long to just wait for Android before telling the user to step in. */
private const val PATIENCE_MS = 25_000L

/** What the user should see (and do) right now to get [ssid] connected through BandLock. */
sealed interface ConnectStep {
    data object Waiting : ConnectStep
    data object WrongPassword : ConnectStep
    data object LockOff : ConnectStep
    data object AllowSuggestion : ConnectStep
    data object SuggestionRejected : ConnectStep
    data class Connected(val band: String) : ConnectStep
    data object NoTargetBandNearby : ConnectStep
    /** On the right SSID, but through the user's own saved copy on a different access point. */
    data object ForgetSavedCopy : ConnectStep
    /** On another network or not connected. [other]: the user's own saved network holding the phone. */
    data class TapNetwork(val other: String?) : ConnectStep
    data object Switching : ConnectStep
}

fun connectStep(
    net: LockedNetwork?, lockOn: Boolean, conn: Connection?, approval: SuggestionPinner.Approval?,
    shizuku: Boolean, waitedMs: Long,
): ConnectStep {
    if (net == null) return ConnectStep.Waiting
    val s = net.state
    val onPin = s.pinned != null && conn?.bssid.equals(s.pinned, ignoreCase = true)
    return when {
        net.authFailed -> ConnectStep.WrongPassword
        !lockOn -> ConnectStep.LockOff
        onPin -> ConnectStep.Connected(bandOf(conn!!.freqMhz).label)
        approval == SuggestionPinner.Approval.REJECTED -> ConnectStep.SuggestionRejected
        approval == SuggestionPinner.Approval.PENDING -> ConnectStep.AllowSuggestion
        s.pinned == null && s.fallbackSince != null -> ConnectStep.NoTargetBandNearby
        s.pinned == null -> ConnectStep.Waiting
        shizuku -> ConnectStep.Switching
        waitedMs < PATIENCE_MS -> ConnectStep.Waiting
        conn?.ssid == net.ssid -> ConnectStep.ForgetSavedCopy
        else -> ConnectStep.TapNetwork(conn?.takeIf { it.viaBandLock != true }?.ssid)
    }
}

/**
 * The user's own saved network that keeps the phone off BandLock's network, or null. Android always
 * prefers networks the user saved over an app's, and apps can't forget them, so the user must.
 */
fun savedCopyInTheWay(
    lockOn: Boolean, nets: List<LockedNetwork>, conn: Connection?, aps: List<AccessPoint>,
    deviceMac: Boolean = false, minRssi: Int = -80,
): String? {
    if (!lockOn || conn == null || conn.viaBandLock != false) return null
    val same = nets.find { it.ssid == conn.ssid }
    // Device MAC: BandLock itself keeps this network in Android's saved list.
    if (same != null && deviceMac && same.shizukuTouched) return null
    if (same != null)
        return conn.ssid.takeIf { same.state.pinned != null && !conn.bssid.equals(same.state.pinned, ignoreCase = true) }
    val wanted = nets.any { n -> aps.any { it.ssid == n.ssid && n.target.matches(it) && it.rssi >= minRssi } }
    return conn.ssid.takeIf { wanted }
}

/** Live, one-thing-at-a-time guide shown right after a network is added. */
@Composable
fun ConnectGuide(snap: Snapshot, ssid: String, onDone: () -> Unit) {
    val ctx = LocalContext.current
    val tick = ticker()
    val started = rememberSaveable { System.currentTimeMillis() }
    val conn = remember(tick) { com.nourddinak.bandlock.wifi.WifiReader.connection(ctx) }
    val approval = remember(tick) { runCatching { SuggestionPinner(ctx).approval() }.getOrNull() }
    val shizuku = remember(tick) { ShizukuShell.state(ctx) == ShizukuShell.State.READY }
    val net = snap.networks.find { it.ssid == ssid }
    val step = connectStep(net, snap.lockOn, conn, approval, shizuku, System.currentTimeMillis() - started)
    val band = (net?.target ?: snap.target).label
    var retype by remember { mutableStateOf(false) }

    Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
        when (step) {
            is ConnectStep.Connected -> Big(Kind.Done, "Connected on ${step.band}",
                "$ssid is locked. BandLock keeps it there and falls back to normal Wi-Fi only if $band disappears.")
            ConnectStep.Waiting -> Big(Kind.Busy, "Connecting to $ssid…", "Android usually moves within a few seconds. Keep this screen open.")
            ConnectStep.Switching -> Big(Kind.Busy, "Switching with Shizuku…", "Moving your phone to the $band access point now.")
            ConnectStep.WrongPassword -> Big(Kind.Problem, "Wrong password", "$ssid rejected the password. Type it again; it's case-sensitive.",
                "Retype password") { retype = true }
            ConnectStep.LockOff -> Big(Kind.Problem, "The lock is off", "Turn it on to connect $ssid on $band.",
                "Turn on") { Lock.setEnabled(ctx, true) }
            ConnectStep.AllowSuggestion -> Big(Kind.Action, "Tap \"Allow\" in your notifications",
                "Android just asked whether BandLock may suggest Wi-Fi networks. Swipe down from the top of the screen and tap Allow on that notification.")
            ConnectStep.SuggestionRejected -> Big(Kind.Problem, "Suggestions are blocked",
                "Android was told not to accept BandLock's networks. Open Wi-Fi settings › Network preferences (or Saved networks) and allow BandLock again.",
                "Open Wi-Fi settings") { Perms.openWifiSettings(ctx) }
            ConnectStep.NoTargetBandNearby -> Big(Kind.Done, "Ready — no $band here right now",
                "$ssid has no usable $band access point in range, so your phone uses normal Wi-Fi. BandLock switches by itself as soon as one is in range.")
            ConnectStep.ForgetSavedCopy -> Guide(
                "One last step",
                "Your phone is still using its own saved copy of $ssid, and Android won't let BandLock replace it. Remove that copy once:",
                listOf("Tap Open Wi-Fi settings below", "Tap $ssid (or the ⚙ next to it)", "Tap Forget", "Come back here — your phone reconnects through BandLock by itself"),
                shizukuHint = true,
            )
            is ConnectStep.TapNetwork -> if (step.other != null) Guide(
                "Forget \"${step.other}\"",
                "Your phone is on your own saved network ${step.other}. Android always prefers networks you saved yourself, so it won't move to $ssid on its own.",
                listOf("Tap Open Wi-Fi settings below", "Tap ${step.other} (or the ⚙ next to it)", "Tap Forget", "Your phone joins $ssid through BandLock by itself. Come back here"),
                shizukuHint = false,
            ) else Guide(
                "Connect to $ssid",
                "Your phone isn't on $ssid yet.",
                listOf("Tap Open Wi-Fi settings below", "Tap $ssid", "If Android asks for the password, type it there too, then come back here"),
                shizukuHint = true,
            )
        }

        Row(horizontalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.fillMaxWidth()) {
            if (step is ConnectStep.ForgetSavedCopy || step is ConnectStep.TapNetwork)
                OutlinedButton(onClick = { Perms.openWifiSettings(ctx) }, Modifier.weight(1f)) { Text("Open Wi-Fi settings") }
            Button(onClick = onDone, Modifier.weight(1f)) {
                Text(if (step is ConnectStep.Connected || step is ConnectStep.NoTargetBandNearby) "Done" else "Finish later")
            }
        }
    }

    if (retype) RetypePasswordDialog(ssid, onDismiss = { retype = false }) { pw ->
        Lock.retypePassword(ctx, ssid, pw); retype = false
    }
}

private enum class Kind { Done, Busy, Action, Problem }

@Composable
private fun Big(kind: Kind, title: String, text: String, action: String? = null, onAction: () -> Unit = {}) {
    val c = MaterialTheme.colorScheme
    val (bg, fg) = when (kind) {
        Kind.Done -> c.primaryContainer to c.onPrimaryContainer
        Kind.Problem -> c.errorContainer to c.onErrorContainer
        else -> c.surfaceContainerHigh to c.onSurface
    }
    Card(Modifier.fillMaxWidth(), shape = RoundedCornerShape(28.dp), colors = CardDefaults.cardColors(containerColor = bg, contentColor = fg)) {
        Column(Modifier.padding(24.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            when (kind) {
                Kind.Busy -> CircularProgressIndicator(Modifier.size(40.dp))
                Kind.Done -> Icon(Icons.Rounded.CheckCircle, null, Modifier.size(48.dp))
                Kind.Action -> Icon(Icons.Rounded.TouchApp, null, Modifier.size(48.dp))
                Kind.Problem -> Icon(Icons.Rounded.ErrorOutline, null, Modifier.size(48.dp))
            }
            Text(title, style = MaterialTheme.typography.headlineSmall)
            Text(text, style = MaterialTheme.typography.bodyLarge)
            if (action != null) Button(onClick = onAction) { Text(action) }
        }
    }
}

@Composable
private fun Guide(title: String, intro: String, steps: List<String>, shizukuHint: Boolean) {
    Card(Modifier.fillMaxWidth(), shape = RoundedCornerShape(28.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerHigh)) {
        Column(Modifier.padding(24.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Icon(Icons.Rounded.TouchApp, null, Modifier.size(48.dp), tint = MaterialTheme.colorScheme.primary)
            Text(title, style = MaterialTheme.typography.headlineSmall)
            Text(intro, style = MaterialTheme.typography.bodyLarge)
            steps.forEachIndexed { i, s ->
                Row(verticalAlignment = Alignment.Top, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Pill("${i + 1}", MaterialTheme.colorScheme.primaryContainer)
                    Text(s, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
                }
            }
            if (shizukuHint) Text("Tip: with Shizuku running, BandLock does this switch for you.",
                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}
