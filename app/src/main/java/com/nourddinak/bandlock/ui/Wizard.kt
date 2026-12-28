package com.nourddinak.bandlock.ui

import android.Manifest
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.BatteryChargingFull
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material.icons.rounded.MyLocation
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.WifiLock
import androidx.compose.material.icons.rounded.WifiTethering
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import com.nourddinak.bandlock.R
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.nourddinak.bandlock.Perms
import com.nourddinak.bandlock.data.Snapshot
import com.nourddinak.bandlock.data.Store
import com.nourddinak.bandlock.wifi.Shizuku
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private const val STEPS = 4

/** First start: welcome, Shizuku (optional), permissions, fallback choice. */
@Composable
fun Wizard(snap: Snapshot, onDone: () -> Unit) {
    val ctx = LocalContext.current
    var step by rememberSaveable { mutableIntStateOf(0) }
    val next: () -> Unit = { if (step < STEPS - 1) step++ else { Store.get(ctx).update { it.copy(onboarded = true) }; onDone() } }

    Column(Modifier.fillMaxSize().padding(24.dp)) {
        Dots(step)
        AnimatedContent(step, Modifier.weight(1f), transitionSpec = {
            slideInHorizontally { it } togetherWith slideOutHorizontally { -it }
        }, label = "wizard") { s ->
            Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.Center) {
                when (s) {
                    0 -> Welcome(next)
                    1 -> ShizukuStep(next)
                    2 -> PermissionStep(next)
                    else -> FallbackStep(snap, next)
                }
            }
        }
    }
}

@Composable
private fun Dots(step: Int) = Row(Modifier.fillMaxWidth().padding(vertical = 8.dp), horizontalArrangement = Arrangement.Center) {
    repeat(STEPS) { i ->
        Box(
            Modifier.padding(horizontal = 4.dp).height(8.dp).width(if (i == step) 28.dp else 8.dp).clip(CircleShape)
                .background(if (i <= step) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant),
        )
    }
}

@Composable
private fun Hero(icon: ImageVector, title: String, sub: String) {
    Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) { Badge(icon, size = 112.dp) }
    Gap(28.dp)
    Text(title, style = MaterialTheme.typography.headlineMedium, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
    Gap(8.dp)
    Text(sub, style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant,
        textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
    Gap(28.dp)
}

@Composable
private fun Welcome(next: () -> Unit) {
    Hero(Icons.Rounded.WifiLock, "BandLock", stringResource(R.string.welcome_sub))
    Panel {
        Row2(Icons.Rounded.Speed, "5G", stringResource(R.string.fast_short))
        Row2(Icons.Rounded.WifiTethering, "2.4G", stringResource(R.string.slow_long))
        Row2(Icons.Rounded.Shield, stringResource(R.string.private_), stringResource(R.string.passwords_stay))
    }
    Gap(12.dp)
    Panel { LanguageRow() }
    Gap(24.dp)
    BigButton(stringResource(R.string.start), onClick = next)
}

@Composable
private fun ShizukuStep(next: () -> Unit) {
    val ctx = LocalContext.current
    val tick = ticker(1000)
    var state by remember { mutableStateOf(Shizuku.state(ctx)) }
    state = remember(tick) { Shizuku.state(ctx) }
    DisposableEffect(Unit) {
        val l = Shizuku.addPermissionListener { state = Shizuku.state(ctx) }
        onDispose { Shizuku.removePermissionListener(l) }
    }
    val use = { Store.get(ctx).update { it.copy(useShizuku = true) }; next() }

    Hero(Icons.Rounded.Bolt, "Shizuku", stringResource(R.string.shizuku_sub))
    Panel {
        Row2(Icons.Rounded.CheckCircle, stringResource(R.string.all_perms_one_tap), tint = tones.good)
        Row2(Icons.Rounded.Speed, stringResource(R.string.instant_switching), tint = tones.good)
        Row2(Icons.Rounded.MyLocation, stringResource(R.string.real_mac), tint = tones.good)
    }
    Gap(24.dp)
    when (state) {
        Shizuku.State.READY -> BigButton(stringResource(R.string.use_shizuku), Icons.Rounded.CheckCircle, onClick = use)
        Shizuku.State.NO_PERMISSION -> BigButton(stringResource(R.string.allow_in_shizuku), onClick = { Shizuku.requestPermission() })
        Shizuku.State.NOT_RUNNING -> BigButton(stringResource(R.string.open_shizuku), onClick = { openShizuku(ctx) })
        Shizuku.State.NOT_INSTALLED -> BigButton(stringResource(R.string.get_shizuku), onClick = { openUrl(ctx, "https://shizuku.rikka.app/download/") })
    }
    if (state == Shizuku.State.NOT_RUNNING) Text(
        stringResource(R.string.start_shizuku_come_back),
        Modifier.fillMaxWidth().padding(top = 8.dp), textAlign = TextAlign.Center,
        style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
    TextButton(onClick = next, modifier = Modifier.fillMaxWidth().padding(top = 4.dp)) { Text(stringResource(R.string.skip)) }
}

@Composable
private fun PermissionStep(next: () -> Unit) {
    val ctx = LocalContext.current
    val tick = ticker(1000)
    val scope = rememberCoroutineScope()
    var busy by remember { mutableStateOf(false) }
    val shizuku = remember(tick) { Shizuku.ready(ctx) }
    val loc = remember(tick) { Perms.location(ctx) }
    val bg = remember(tick) { Perms.background(ctx) }
    val notif = remember(tick) { Perms.notifications(ctx) && Perms.nearby(ctx) }
    val battery = remember(tick) { Perms.battery(ctx) }
    val locOn = remember(tick) { Perms.locationOn(ctx) }
    val fg = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) {}
    val bgLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {}

    Hero(Icons.Rounded.Shield, stringResource(R.string.permissions), stringResource(R.string.perms_sub))
    Panel {
        PermRow(Icons.Rounded.LocationOn, stringResource(R.string.location), stringResource(R.string.to_see_wifi), loc) { fg.launch(Perms.foreground()) }
        PermRow(Icons.Rounded.MyLocation, stringResource(R.string.allow_all_time), stringResource(R.string.keep_in_background), bg, enabled = loc) {
            bgLauncher.launch(Manifest.permission.ACCESS_BACKGROUND_LOCATION)
        }
        PermRow(Icons.Rounded.Notifications, stringResource(R.string.notifications), stringResource(R.string.status_alerts), notif) { fg.launch(Perms.foreground()) }
        PermRow(Icons.Rounded.BatteryChargingFull, stringResource(R.string.no_battery_limit), stringResource(R.string.so_android_no_stop), battery) { Perms.batterySettings(ctx) }
        if (!locOn) PermRow(Icons.Rounded.LocationOn, stringResource(R.string.turn_on_location), stringResource(R.string.android_hides_wifi2), false) { Perms.locationSettings(ctx) }
    }
    Gap(24.dp)
    val all = loc && bg && notif && battery && locOn
    when {
        all -> BigButton(stringResource(R.string.next), Icons.Rounded.CheckCircle, onClick = next)
        shizuku -> BigButton(if (busy) stringResource(R.string.granting) else stringResource(R.string.grant_all_shizuku), Icons.Rounded.Bolt, enabled = !busy) {
            busy = true
            scope.launch {
                withContext(Dispatchers.IO) {
                    Shizuku.grantAll(ctx.packageName)
                    if (!Perms.locationOn(ctx)) Shizuku.locationOn()
                }
                busy = false
            }
        }
        else -> BigButton(stringResource(R.string.allow), onClick = {
            when {
                !loc || !notif -> fg.launch(Perms.foreground())
                !bg -> bgLauncher.launch(Manifest.permission.ACCESS_BACKGROUND_LOCATION)
                !battery -> Perms.batterySettings(ctx)
                else -> Perms.locationSettings(ctx)
            }
        })
    }
    if (!all) TextButton(onClick = next, enabled = loc, modifier = Modifier.fillMaxWidth().padding(top = 4.dp)) {
        Text(if (loc) stringResource(R.string.later) else stringResource(R.string.location_is_needed))
    }
}

@Composable
private fun PermRow(icon: ImageVector, title: String, sub: String, ok: Boolean, enabled: Boolean = true, onClick: () -> Unit) =
    Row2(icon, title, sub, tint = if (ok) tones.good else MaterialTheme.colorScheme.primary) {
        if (ok) Icon(Icons.Rounded.CheckCircle, stringResource(R.string.done), tint = tones.good, modifier = Modifier.size(28.dp))
        else FilledTonalButton(onClick = onClick, enabled = enabled, shape = RoundedCornerShape(14.dp)) { Text(stringResource(R.string.allow)) }
    }

@Composable
private fun FallbackStep(snap: Snapshot, next: () -> Unit) {
    val ctx = LocalContext.current
    Hero(Icons.Rounded.WifiLock, stringResource(R.string.if_band_gone), stringResource(R.string.what_should_do))
    FallbackChoice(snap.fallback) { m -> Store.get(ctx).update { it.copy(fallback = m) } }
    Gap(24.dp)
    BigButton(stringResource(R.string.pick_network), onClick = next)
    Spacer(Modifier.height(8.dp))
}

fun openShizuku(ctx: Context) {
    val i = ctx.packageManager.getLaunchIntentForPackage(Shizuku.PACKAGE) ?: return openUrl(ctx, "https://shizuku.rikka.app/")
    runCatching { ctx.startActivity(i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
}

fun openUrl(ctx: Context, url: String) {
    runCatching { ctx.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
}
