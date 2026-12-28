package com.nourddinak.bandlock.ui

import android.content.Intent
import android.net.wifi.WifiNetworkSuggestion
import android.provider.Settings
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.HourglassTop
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.PowerSettingsNew
import androidx.compose.material.icons.rounded.QrCode2
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.TouchApp
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material.icons.rounded.WifiOff
import androidx.compose.material.icons.rounded.WifiTethering
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import com.nourddinak.bandlock.R
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.nourddinak.bandlock.Lock
import com.nourddinak.bandlock.Perms
import com.nourddinak.bandlock.core.AccessPoint
import com.nourddinak.bandlock.core.Connection
import com.nourddinak.bandlock.core.Hint
import com.nourddinak.bandlock.core.Target
import com.nourddinak.bandlock.core.groupScan
import com.nourddinak.bandlock.core.hint
import com.nourddinak.bandlock.core.onlyBand
import com.nourddinak.bandlock.core.bandOf
import com.nourddinak.bandlock.core.channelOf
import com.nourddinak.bandlock.core.validPassword
import com.nourddinak.bandlock.core.wifiQr
import androidx.compose.foundation.Image
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.FilterQuality
import com.nourddinak.bandlock.data.Snapshot
import com.nourddinak.bandlock.data.Store
import com.nourddinak.bandlock.wifi.Pinner
import com.nourddinak.bandlock.wifi.Shizuku
import com.nourddinak.bandlock.wifi.WifiReader
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** One network: pick the band, type the password, Connect. Then shows how it's going. */
@Composable
fun NetworkPage(snap: Snapshot, ssid: String, nav: Nav) {
    val ctx = LocalContext.current
    val store = Store.get(ctx)
    val tick = ticker()
    val scope = rememberCoroutineScope()
    val saved = snap.networks.find { it.ssid == ssid }
    val scan = remember(tick) { groupScan(WifiReader.accessPoints(ctx)).find { it.ssid == ssid } }
    val security = saved?.security ?: scan?.security
    var target by rememberSaveable { mutableStateOf(saved?.target ?: if (scan?.has(Target.G5) != false) Target.G5 else Target.G24) }
    var password by rememberSaveable { mutableStateOf("") }
    var editingPw by rememberSaveable { mutableStateOf(saved == null || saved.authFailed) }
    var started by rememberSaveable { mutableLongStateOf(if (saved != null) 0L else -1L) }
    var busy by remember { mutableStateOf(false) }
    var confirmRemove by remember { mutableStateOf(false) }
    var sharing by remember { mutableStateOf(false) }
    var tuning by remember { mutableStateOf(false) }
    var handBack by remember { mutableStateOf<WifiNetworkSuggestion?>(null) }
    if (saved?.authFailed == true && !editingPw) editingPw = true
    // A network that only has one band: the other one can't be picked.
    val has5 = scan?.has(Target.G5) ?: true
    val has24 = scan?.has(Target.G24) ?: true
    val has6 = scan?.has(Target.G6) == true || saved?.target == Target.G6
    val onlyOne = onlyBand(has24, has5, scan?.has(Target.G6) == true)
    if (onlyOne != null && target != onlyOne && saved == null) target = onlyOne

    val needsPw = security?.needsPassword == true && editingPw
    val pwOk = !needsPw || validPassword(security!!, password)
    val shizuku = remember(tick) { Shizuku.ready(ctx) }

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp)) {
        Header(ssid, nav::back) {
            if (saved != null) IconButton(onClick = { tuning = true }) { Icon(Icons.Rounded.Tune, stringResource(R.string.signal_limits)) }
            if (saved != null) IconButton(onClick = { confirmUser(ctx, com.nourddinak.bandlock.Loc.ctx(ctx).getString(R.string.share_network)) { sharing = true } }) { Icon(Icons.Rounded.QrCode2, stringResource(R.string.share_network)) }
            if (saved != null) IconButton(onClick = { confirmRemove = true }) { Icon(Icons.Rounded.Delete, stringResource(R.string.remove)) }
        }
        if (security == null) {
            Panel { Row2(Icons.Rounded.WifiOff, stringResource(R.string.not_nearby), stringResource(R.string.come_closer), tint = tones.warn) }
            return@Column
        }

        Text(stringResource(R.string.band), style = MaterialTheme.typography.titleLarge)
        Gap(10.dp)
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            BandCard(Target.G5, Icons.Rounded.Speed, stringResource(R.string.fast), scan?.best(Target.G5), target == Target.G5, has5, Modifier.weight(1f)) {
                target = Target.G5; if (saved != null && !editingPw) Lock.setTarget(ctx, ssid, Target.G5)
            }
            BandCard(Target.G24, Icons.Rounded.WifiTethering, stringResource(R.string.far_reach), scan?.best(Target.G24), target == Target.G24, has24, Modifier.weight(1f)) {
                target = Target.G24; if (saved != null && !editingPw) Lock.setTarget(ctx, ssid, Target.G24)
            }
            // Only offered where the network has 6 GHz (or is already locked to it).
            if (has6) BandCard(Target.G6, Icons.Rounded.Bolt, stringResource(R.string.fastest), scan?.best(Target.G6), target == Target.G6, scan?.has(Target.G6) != false, Modifier.weight(1f)) {
                target = Target.G6; if (saved != null && !editingPw) Lock.setTarget(ctx, ssid, Target.G6)
            }
        }
        if (onlyOne != null) {
            Gap(10.dp)
            Panel(color = MaterialTheme.colorScheme.primary.copy(alpha = 0.10f)) {
                Row2(Icons.Rounded.Info, stringResource(R.string.network_only, onlyOne.short),
                    if (target != onlyOne) stringResource(R.string.no_band_pick, target.short, onlyOne.short) else stringResource(R.string.no_band, if (onlyOne == Target.G5) "2.4G" else "5G"),
                    tint = if (target != onlyOne) tones.warn else MaterialTheme.colorScheme.primary)
            }
        }
        // Smart only makes sense where there is a fast band and 2.4 GHz to fall back to.
        if (onlyOne == null && (has5 || has6)) {
            Gap(10.dp)
            SmartCard(target == Target.AUTO) { target = Target.AUTO; if (saved != null && !editingPw) Lock.setTarget(ctx, ssid, Target.AUTO) }
        }

        fun connect() {
            busy = true
            scope.launch {
                withContext(Dispatchers.IO) {
                    Lock.connect(ctx, ssid, security, password.takeIf { security.needsPassword } ?: store.password(ssid), target)
                }
                password = ""; editingPw = false; busy = false
                started = System.currentTimeMillis()
            }
        }
        // Opened from the in-app QR scanner: fill in the password and connect right away.
        LaunchedEffect(Unit) {
            val (qrSsid, qrPw) = QrHandoff.pending ?: return@LaunchedEffect
            if (qrSsid != ssid) return@LaunchedEffect
            QrHandoff.pending = null
            if (qrPw != null) { password = qrPw; editingPw = true }
            if (!security.needsPassword || (qrPw != null && validPassword(security, qrPw))) connect()
        }

        Gap(20.dp)
        if (needsPw) {
            PasswordField(password) { password = it }
            if (password.isNotEmpty() && !pwOk) Text(stringResource(R.string.pw_length), color = tones.bad, style = MaterialTheme.typography.bodySmall,
                modifier = Modifier.padding(start = 8.dp, top = 4.dp))
            Gap(16.dp)
        } else if (saved != null && security.needsPassword) {
            TextButton(onClick = { editingPw = true }) { Icon(Icons.Rounded.Key, null); Text("  " + stringResource(R.string.change_password)) }
            Gap(8.dp)
        }

        if (saved == null || editingPw || started < 0) {
            BigButton(if (busy) stringResource(R.string.connecting) else stringResource(R.string.connect), Icons.Rounded.Bolt, enabled = pwOk && !busy) { connect() }
        }

        val net = snap.networks.find { it.ssid == ssid }
        val conn = remember(tick) { WifiReader.connection(ctx) }
        val here = conn?.takeIf { it.ssid == ssid }
        AnimatedVisibility(net != null && started >= 0 && !editingPw) {
            val approval = remember(tick) { runCatching { Pinner(ctx).approval() }.getOrNull() }
            val h = hint(net, snap.lockOn, conn, approval == Pinner.Approval.PENDING, approval == Pinner.Approval.REJECTED,
                shizuku, if (started == 0L) Long.MAX_VALUE else System.currentTimeMillis() - started)
            Column { Gap(8.dp); HintCard(h, ssid, net?.target ?: target, conn, onRetype = { editingPw = true }, nav = nav) }
        }

        // Wi-Fi 7 MLO notice right under status so users understand why multiple bands stay bonded.
        if (here != null && here.links.size > 1) { Gap(12.dp); MloCard(here.links) }

        // Live details while the phone is on this network.
        val samples = remember { mutableStateListOf<Int>() }
        LaunchedEffect(tick) { here?.let { samples.add(it.rssi); if (samples.size > MAX_SAMPLES) samples.removeAt(0) } }
        if (here != null && samples.size > 1) { Gap(12.dp); SignalGraph(samples) }
        if (saved != null && scan != null) {
            Gap(20.dp)
            ApList(scan.aps, saved.target, saved.ap) { Lock.setAp(ctx, ssid, it) }
        }
        val all = remember(tick) { WifiReader.accessPoints(ctx) }
        val chFreq = here?.freqMhz ?: scan?.best(target)?.freqMhz
        if (chFreq != null) { Gap(12.dp); ChannelChart(all, bandOf(chFreq), channelOf(chFreq)) }
        Gap(24.dp)
    }

    if (tuning) SwitchesSheet(snap, nav) { tuning = false }

    if (sharing && saved != null) {
        val pw = remember { store.password(ssid) }
        val qr = remember(pw) { qrBitmap(wifiQr(ssid, saved.security, pw)) }
        AlertDialog(
            onDismissRequest = { sharing = false },
            title = { Text(stringResource(R.string.share_network)) },
            text = {
                Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.fillMaxWidth()) {
                    Image(qr, stringResource(R.string.share_scan), Modifier.size(240.dp), filterQuality = FilterQuality.None)
                    Gap(8.dp)
                    Text(stringResource(R.string.share_scan), style = MaterialTheme.typography.bodySmall)
                    if (pw != null) {
                        var shown by remember { mutableStateOf(false) }
                        Gap(12.dp)
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            SelectionContainer(Modifier.weight(1f, fill = false)) {
                                Text(stringResource(R.string.password) + ": " + if (shown) pw else "•".repeat(pw.length.coerceAtMost(12)), style = MaterialTheme.typography.titleMedium)
                            }
                            IconButton(onClick = { shown = !shown }) { Icon(if (shown) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility, stringResource(R.string.password)) }
                        }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { sharing = false }) { Text(stringResource(android.R.string.ok)) } },
        )
    }

    if (confirmRemove) AlertDialog(
        onDismissRequest = { confirmRemove = false },
        icon = { Icon(Icons.Rounded.Delete, null) },
        title = { Text(stringResource(R.string.remove_q, ssid)) },
        text = { Text(stringResource(R.string.stops_locking)) },
        confirmButton = {
            TextButton(onClick = {
                confirmRemove = false
                scope.launch {
                    val back = withContext(Dispatchers.IO) { Lock.remove(ctx, ssid) }
                    if (back != null) handBack = back else nav.back()
                }
            }) { Text(stringResource(R.string.remove)) }
        },
        dismissButton = { TextButton(onClick = { confirmRemove = false }) { Text(stringResource(R.string.cancel)) } },
    )

    handBack?.let { s ->
        AlertDialog(
            onDismissRequest = { handBack = null; nav.back() },
            title = { Text(stringResource(R.string.keep_q, ssid)) },
            text = { Text(stringResource(R.string.save_to_phone)) },
            confirmButton = {
                TextButton(onClick = {
                    runCatching {
                        ctx.startActivity(Intent(Settings.ACTION_WIFI_ADD_NETWORKS)
                            .putParcelableArrayListExtra(Settings.EXTRA_WIFI_NETWORK_LIST, arrayListOf(s)))
                    }
                    handBack = null; nav.back()
                }) { Text(stringResource(R.string.save)) }
            },
            dismissButton = { TextButton(onClick = { handBack = null; nav.back() }) { Text(stringResource(R.string.no)) } },
        )
    }
}

@Composable
private fun BandCard(t: Target, icon: ImageVector, sub: String, ap: AccessPoint?, selected: Boolean, available: Boolean, modifier: Modifier, onClick: () -> Unit) {
    val primary = MaterialTheme.colorScheme.primary
    Panel(modifier.alpha(if (available) 1f else 0.4f), onClick = if (available) onClick else null,
        color = if (selected) primary.copy(alpha = 0.12f) else tones.card, border = if (selected) primary else null) {
        Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
            Badge(icon, if (selected) primary else MaterialTheme.colorScheme.onSurfaceVariant, 52.dp)
            Gap(10.dp)
            Text(t.short, style = MaterialTheme.typography.headlineSmall, color = if (selected) primary else MaterialTheme.colorScheme.onSurface)
            Text(sub, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Gap(8.dp)
            if (ap != null) Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(signalIcon(ap.rssi), null, Modifier.size(18.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
                Text(" ${ap.rssi} dBm", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            } else Text(if (available) stringResource(R.string.not_nearby) else stringResource(R.string.not_on_network), style = MaterialTheme.typography.bodySmall, color = tones.warn)
        }
    }
}

@Composable
private fun PasswordField(value: String, onChange: (String) -> Unit) {
    var show by remember { mutableStateOf(false) }
    OutlinedTextField(
        value, onChange, Modifier.fillMaxWidth(),
        label = { Text(stringResource(R.string.wifi_password)) },
        leadingIcon = { Icon(Icons.Rounded.Key, null) },
        trailingIcon = {
            IconButton(onClick = { show = !show }) {
                Icon(if (show) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility, if (show) stringResource(R.string.hide) else stringResource(R.string.show))
            }
        },
        singleLine = true,
        shape = RoundedCornerShape(18.dp),
        visualTransformation = if (show) VisualTransformation.None else PasswordVisualTransformation(),
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
    )
}

/** One clear next step, with an icon and (if needed) one button. */
@Composable
private fun HintCard(h: Hint, ssid: String, target: Target, conn: Connection?, onRetype: () -> Unit, nav: Nav) {
    val ctx = LocalContext.current
    val onSsid = conn?.ssid
    // Locked: keep the chosen band steady on MLO (MloCard right below explains multi-link); Smart shows actual band.
    val mlo = target != Target.AUTO && conn != null && conn.ssid == ssid &&
        conn.links.size > 1 && conn.links.any { target.accepts(it.band) }
    val band = when {
        h == Hint.CONNECTED && mlo -> target.short
        h == Hint.CONNECTED && conn != null -> bandOf(conn.freqMhz).short
        else -> target.short
    }
    data class V(val icon: ImageVector, val color: Color, val title: String, val sub: String?, val button: String?, val action: () -> Unit)
    val good = tones.good; val warn = tones.warn; val bad = tones.bad; val primary = MaterialTheme.colorScheme.primary
    val v = when (h) {
        Hint.CONNECTED -> V(Icons.Rounded.CheckCircle, good, stringResource(R.string.locked_on, band), stringResource(R.string.all_set), null) {}
        Hint.WAITING -> V(Icons.Rounded.HourglassTop, primary, stringResource(R.string.connecting), null, null) {}
        Hint.SWITCHING -> V(Icons.Rounded.Bolt, primary, stringResource(R.string.switching_to, band), null, null) {}
        Hint.LOCK_OFF -> V(Icons.Rounded.PowerSettingsNew, warn, stringResource(R.string.lock_is_off), null, stringResource(R.string.turn_on)) { Lock.setEnabled(ctx, true) }
        Hint.WRONG_PASSWORD -> V(Icons.Rounded.ErrorOutline, bad, stringResource(R.string.wrong_password), stringResource(R.string.type_it_again), stringResource(R.string.retype), onRetype)
        Hint.ALLOW_SUGGESTION -> V(Icons.Rounded.Notifications, warn, stringResource(R.string.tap_allow), stringResource(R.string.allow_notification_hint), null) {}
        Hint.SUGGESTION_BLOCKED -> V(Icons.Rounded.ErrorOutline, bad, stringResource(R.string.wifi_blocked), stringResource(R.string.wifi_turned_down), stringResource(R.string.fix_it)) { nav.go(Route.FIX) }
        Hint.NO_BAND_NEARBY -> V(Icons.Rounded.WifiOff, warn, stringResource(R.string.no_band_nearby, band), stringResource(R.string.locks_when_back), null) {}
        Hint.FORGET_SAVED_COPY -> V(Icons.Rounded.TouchApp, warn, stringResource(R.string.saved_copy_in_way),
            if (onSsid != null) stringResource(R.string.forget_steps, onSsid) else stringResource(R.string.forget_steps_it), stringResource(R.string.open_wifi)) { Perms.wifiSettings(ctx) }
        Hint.TAP_NETWORK -> V(Icons.Rounded.TouchApp, primary, stringResource(R.string.tap_it_once),
            if (onSsid != null && onSsid != ssid) stringResource(R.string.phone_is_on, onSsid) else stringResource(R.string.open_wifi_tap),
            stringResource(R.string.open_wifi)) { Perms.wifiSettings(ctx) }
    }
    Panel(color = v.color.copy(alpha = 0.10f)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            if (h == Hint.WAITING || h == Hint.SWITCHING) CircularProgressIndicator(Modifier.size(40.dp).padding(4.dp), strokeWidth = 3.dp)
            else Badge(v.icon, v.color)
            Column(Modifier.weight(1f).padding(start = 14.dp)) {
                Text(v.title, style = MaterialTheme.typography.titleMedium)
                if (v.sub != null) Text(v.sub, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        if (v.button != null) {
            Gap(12.dp)
            FilledTonalButton(onClick = v.action, Modifier.fillMaxWidth(), shape = RoundedCornerShape(16.dp)) { Text(v.button) }
        }
    }
    if (h == Hint.CONNECTED) {
        Gap(12.dp)
        Text(stringResource(R.string.tip_background), Modifier.fillMaxWidth(), textAlign = TextAlign.Center,
            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

/** Black-on-white QR code; a white border keeps it scannable on dark themes. */
private fun qrBitmap(text: String): androidx.compose.ui.graphics.ImageBitmap {
    val m = com.google.zxing.qrcode.QRCodeWriter().encode(text, com.google.zxing.BarcodeFormat.QR_CODE, 0, 0, mapOf(com.google.zxing.EncodeHintType.MARGIN to 4))
    val px = IntArray(m.width * m.height) { if (m.get(it % m.width, it / m.width)) android.graphics.Color.BLACK else android.graphics.Color.WHITE }
    return android.graphics.Bitmap.createBitmap(px, m.width, m.height, android.graphics.Bitmap.Config.ARGB_8888).asImageBitmap()
}

/** Asks for the screen lock (fingerprint, PIN...) before showing a saved password; skipped if the phone has no lock. */
private fun confirmUser(ctx: android.content.Context, title: String, onOk: () -> Unit) {
    if (ctx.getSystemService(android.app.KeyguardManager::class.java)?.isDeviceSecure != true) return onOk()
    val b = android.hardware.biometrics.BiometricPrompt.Builder(ctx).setTitle(title)
    if (android.os.Build.VERSION.SDK_INT >= 30) b.setAllowedAuthenticators(
        android.hardware.biometrics.BiometricManager.Authenticators.BIOMETRIC_WEAK or android.hardware.biometrics.BiometricManager.Authenticators.DEVICE_CREDENTIAL)
    else @Suppress("DEPRECATION") b.setDeviceCredentialAllowed(true)
    b.build().authenticate(android.os.CancellationSignal(), ctx.mainExecutor, object : android.hardware.biometrics.BiometricPrompt.AuthenticationCallback() {
        override fun onAuthenticationSucceeded(result: android.hardware.biometrics.BiometricPrompt.AuthenticationResult) = onOk()
    })
}
