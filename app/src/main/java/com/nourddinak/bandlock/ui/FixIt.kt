package com.nourddinak.bandlock.ui

import android.Manifest
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.BatteryChargingFull
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Build
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.LocationOff
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material.icons.rounded.MyLocation
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.PowerSettingsNew
import androidx.compose.material.icons.rounded.Router
import androidx.compose.material.icons.rounded.TouchApp
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material.icons.rounded.WifiOff
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import com.nourddinak.bandlock.R
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.nourddinak.bandlock.Fixer
import com.nourddinak.bandlock.Lock
import com.nourddinak.bandlock.Perms
import com.nourddinak.bandlock.core.Issue
import com.nourddinak.bandlock.data.Snapshot
import com.nourddinak.bandlock.wifi.Shizuku
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import androidx.compose.ui.res.pluralStringResource

private data class Look(val icon: ImageVector, val title: String, val sub: String, val button: String)

@Composable
private fun look(i: Issue, savedSsid: String?) = when (i) {
    Issue.WIFI_OFF -> Look(Icons.Rounded.WifiOff, stringResource(R.string.wifi_off), stringResource(R.string.turn_it_on), stringResource(R.string.turn_on))
    Issue.LOCATION_OFF -> Look(Icons.Rounded.LocationOff, stringResource(R.string.location_off), stringResource(R.string.android_hides_wifi), stringResource(R.string.turn_on))
    Issue.NO_LOCATION -> Look(Icons.Rounded.LocationOn, stringResource(R.string.location_not_allowed), stringResource(R.string.needed_see_wifi), stringResource(R.string.allow))
    Issue.NO_BACKGROUND_LOCATION -> Look(Icons.Rounded.MyLocation, stringResource(R.string.not_all_the_time), stringResource(R.string.pick_all_time), stringResource(R.string.allow))
    Issue.NO_NEARBY -> Look(Icons.Rounded.Router, stringResource(R.string.nearby_not_allowed), stringResource(R.string.needed_control_wifi), stringResource(R.string.allow))
    Issue.NO_NOTIFICATIONS -> Look(Icons.Rounded.Notifications, stringResource(R.string.notifications_off), stringResource(R.string.for_status_alerts), stringResource(R.string.allow))
    Issue.BATTERY -> Look(Icons.Rounded.BatteryChargingFull, stringResource(R.string.battery_limit_on), stringResource(R.string.android_may_stop), stringResource(R.string.remove))
    Issue.SUGGESTIONS_BLOCKED -> Look(Icons.Rounded.WifiOff, stringResource(R.string.wifi_blocked_title), stringResource(R.string.allow_in_app_settings), stringResource(R.string.open))
    Issue.SAVED_COPY -> Look(Icons.Rounded.TouchApp, stringResource(R.string.gets_in_way, savedSsid ?: stringResource(R.string.a_saved_network)),
        stringResource(R.string.saved_copy_steps), stringResource(R.string.open_wifi))
    Issue.WRONG_PASSWORD -> Look(Icons.Rounded.Key, stringResource(R.string.wrong_password), stringResource(R.string.type_it_again), stringResource(R.string.retype))
    Issue.LOCK_STOPPED -> Look(Icons.Rounded.PowerSettingsNew, stringResource(R.string.lock_stopped), stringResource(R.string.start_it_again), stringResource(R.string.start))
    Issue.SHIZUKU_STOPPED -> Look(Icons.Rounded.Bolt, stringResource(R.string.shizuku_stopped), stringResource(R.string.start_in_shizuku), stringResource(R.string.open))
}

/** Checks everything; one tap repairs what it can (all of it with Shizuku). */
@Composable
fun FixIt(snap: Snapshot, nav: Nav) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    val tick = ticker(2500)
    var issues by remember { mutableStateOf<List<Issue>?>(null) }
    var saved by remember { mutableStateOf<String?>(null) }
    var busy by remember { mutableStateOf(false) }
    val shizuku = remember(tick) { Shizuku.ready(ctx) }
    LaunchedEffect(tick) {
        if (busy) return@LaunchedEffect
        val f = withContext(Dispatchers.IO) { Fixer.facts(ctx) }
        saved = f.savedInTheWay
        issues = com.nourddinak.bandlock.core.issues(f)
    }
    val fg = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) {}
    val bg = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {}

    fun userFix(i: Issue) {
        when (i) {
            Issue.WIFI_OFF -> Perms.open(ctx, Settings.Panel.ACTION_WIFI) || Perms.wifiSettings(ctx)
            Issue.LOCATION_OFF -> Perms.locationSettings(ctx)
            Issue.NO_LOCATION, Issue.NO_NEARBY -> fg.launch(Perms.foreground())
            Issue.NO_BACKGROUND_LOCATION -> bg.launch(Manifest.permission.ACCESS_BACKGROUND_LOCATION)
            Issue.NO_NOTIFICATIONS -> Perms.notificationSettings(ctx)
            Issue.BATTERY -> Perms.batterySettings(ctx)
            Issue.SUGGESTIONS_BLOCKED -> Perms.appSettings(ctx)
            Issue.SAVED_COPY -> Perms.wifiSettings(ctx)
            Issue.WRONG_PASSWORD -> snap.networks.firstOrNull { it.authFailed }?.let { nav.go(Route.net(it.ssid)) }
            Issue.LOCK_STOPPED -> Lock.setEnabled(ctx, true)
            Issue.SHIZUKU_STOPPED -> openShizuku(ctx)
        }
    }

    fun fixAll() {
        busy = true
        scope.launch {
            val left = withContext(Dispatchers.IO) { Fixer.fixAll(ctx) }
            issues = left
            busy = false
            // What only the user can do: open the first one.
            left.firstOrNull { it != Issue.SHIZUKU_STOPPED && it != Issue.SAVED_COPY }?.let(::userFix)
        }
    }

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp)) {
        Header(stringResource(R.string.fix_it), nav::back)
        val list = issues
        val ok = list?.isEmpty() == true
        Column(Modifier.fillMaxWidth().padding(vertical = 16.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            StatusRing(if (ok) tones.good else if (list == null) MaterialTheme.colorScheme.primary else tones.warn,
                progress = if (ok) 1f else 0.3f, spinning = list == null || busy, size = 170.dp) {
                androidx.compose.material3.Icon(if (ok) Icons.Rounded.VerifiedUser else Icons.Rounded.Build, null,
                    Modifier.padding(8.dp), tint = if (ok) tones.good else tones.warn)
            }
            Gap(14.dp)
            Text(
                when { list == null || busy -> stringResource(R.string.checking); ok -> stringResource(R.string.all_good); else -> pluralStringResource(R.plurals.things_to_fix_count, list.size, list.size) },
                style = MaterialTheme.typography.headlineSmall,
            )
        }
        if (list.isNullOrEmpty()) return@Column

        BigButton(if (shizuku) stringResource(R.string.fix_all_shizuku) else stringResource(R.string.fix_all), if (shizuku) Icons.Rounded.Bolt else Icons.Rounded.Build, enabled = !busy) { fixAll() }
        Gap(16.dp)
        list.forEach { i ->
            val l = look(i, saved)
            Panel {
                Row2(l.icon, l.title, l.sub, tint = tones.warn) { SmallButton(l.button) { userFix(i) } }
            }
            Gap(10.dp)
        }
        if (!shizuku) Box(Modifier.fillMaxWidth().padding(vertical = 8.dp)) {
            Text(stringResource(R.string.tip_shizuku_fix), Modifier.fillMaxWidth(), textAlign = TextAlign.Center,
                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Gap(24.dp)
    }
}
