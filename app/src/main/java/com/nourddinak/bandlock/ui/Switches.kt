package com.nourddinak.bandlock.ui

import android.content.Context
import android.content.Intent
import android.text.format.DateFormat
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.SaveAlt
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.RangeSlider
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.nourddinak.bandlock.Engine
import com.nourddinak.bandlock.Lock
import com.nourddinak.bandlock.R
import com.nourddinak.bandlock.core.Band
import com.nourddinak.bandlock.core.BandSwitch
import com.nourddinak.bandlock.core.Limits
import com.nourddinak.bandlock.core.switchesCsv
import com.nourddinak.bandlock.data.Snapshot
import com.nourddinak.bandlock.data.Store
import com.nourddinak.bandlock.wifi.WifiReader
import java.util.Date
import kotlin.math.roundToInt
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Kept left-to-right inside Arabic, Persian and Urdu text, so the minus sign stays in front. */
private fun ltr(s: String) = "\u2066$s\u2069"
private fun BandSwitch.label() = ltr("${from.short} → ${to.short}")
private fun time(ctx: Context, at: Long): String = DateFormat.getTimeFormat(ctx).format(Date(at))

/** In Settings. */
@Composable
fun SwitchesPanel(snap: Snapshot, nav: Nav) = Panel { Switches(snap) { nav.go(Route.LOG) } }

/** The same controls over the network page. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SwitchesSheet(snap: Snapshot, nav: Nav, onDismiss: () -> Unit) =
    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)) {
        Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = 24.dp).padding(bottom = 16.dp).navigationBarsPadding()) {
            Switches(snap) { onDismiss(); nav.go(Route.LOG) }
        }
    }

/** The user's own Smart limits, and the way into the switch log. */
@Composable
private fun Switches(snap: Snapshot, openLog: () -> Unit) {
    val ctx = LocalContext.current
    val last = Store.get(ctx).switches.collectAsState().value.lastOrNull()
    Column {
        SwitchRow(Icons.Rounded.Tune, stringResource(R.string.signal_limits), stringResource(R.string.signal_limits_sub), snap.customLimits) { on ->
            Lock.setLimits(ctx, on, snap.limits)
        }
        AnimatedVisibility(snap.customLimits) { LimitSliders(snap.limits) { Lock.setLimits(ctx, true, it) } }
        Row2(Icons.Rounded.History, stringResource(R.string.switch_log),
            last?.let { "${it.label()} · ${time(ctx, it.at)}" } ?: stringResource(R.string.no_switches), onClick = openLog) {
            Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

/** One slider per band. The colored part is where the phone stays on that band. */
@Composable
private fun LimitSliders(saved: Limits, onSave: (Limits) -> Unit) {
    val ctx = LocalContext.current
    val tick = ticker()
    var l by remember(saved) { mutableStateOf(saved) }
    // The signal of each band right now, to set the sliders by.
    val now = remember(tick) {
        val ssid = WifiReader.connection(ctx)?.ssid
        WifiReader.accessPoints(ctx).filter { it.ssid == ssid }.groupBy { it.band }.mapValues { (_, a) -> a.maxOf { it.rssi } }
    }
    val has6 = remember { WifiReader.has6(ctx) }
    val range = Limits.RANGE.first.toFloat()..Limits.RANGE.last.toFloat()
    val save = { onSave(l) }
    Column(Modifier.padding(top = 4.dp, bottom = 8.dp)) {
        if (has6) LimitRow(Band.GHZ_6, now[Band.GHZ_6], min = l.min6) { m ->
            Slider(l.min6.toFloat(), { l = l.copy(min6 = it.roundToInt()) }, m, valueRange = range, onValueChangeFinished = save, colors = stayAbove())
        }
        // Without 6 GHz there is nothing above 5 GHz, so it only needs a minimum.
        LimitRow(Band.GHZ_5, now[Band.GHZ_5], min = l.min5, max = l.max5.takeIf { has6 }) { m ->
            if (has6) RangeSlider(l.min5.toFloat()..l.max5.toFloat(), { r ->
                val lo = r.start.roundToInt(); val hi = r.endInclusive.roundToInt()
                if (hi - lo >= Limits.GAP) l = l.copy(min5 = lo, max5 = hi)
            }, m, valueRange = range, onValueChangeFinished = save)
            else Slider(l.min5.toFloat(), { v ->
                val lo = v.roundToInt().coerceAtMost(Limits.RANGE.last - Limits.GAP)
                l = l.copy(min5 = lo, max5 = maxOf(l.max5, lo + Limits.GAP))
            }, m, valueRange = range, onValueChangeFinished = save, colors = stayAbove())
        }
        LimitRow(Band.GHZ_2_4, now[Band.GHZ_2_4], max = l.max24) { m ->
            Slider(l.max24.toFloat(), { l = l.copy(max24 = it.roundToInt()) }, m, valueRange = range, onValueChangeFinished = save)
        }
        if (l != Limits()) TextButton(onClick = { onSave(Limits()) }, Modifier.align(Alignment.End)) { Text(stringResource(R.string.reset)) }
    }
}

/** A minimum: the part above the thumb is the colored one. */
@Composable
private fun stayAbove() = MaterialTheme.colorScheme.let { SliderDefaults.colors(activeTrackColor = it.secondaryContainer, inactiveTrackColor = it.primary) }

@Composable
private fun LimitRow(band: Band, now: Int?, min: Int? = null, max: Int? = null, slider: @Composable (Modifier) -> Unit) {
    val muted = MaterialTheme.colorScheme.onSurfaceVariant
    val below = min?.let { stringResource(R.string.leave_below, ltr("$it dBm")) }
    val above = max?.let { stringResource(R.string.go_up_above, ltr("$it dBm")) }
    Gap(12.dp)
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Chip(band.short)
        Spacer(Modifier.weight(1f))
        if (now != null) {
            Icon(signalIcon(now), null, Modifier.size(18.dp), tint = muted)
            Text(" " + ltr("$now dBm"), style = MaterialTheme.typography.bodySmall, color = muted)
        }
    }
    slider(Modifier.semantics { contentDescription = listOfNotNull(band.label, below, above).joinToString(". ") })
    Row(Modifier.fillMaxWidth()) {
        Text(below.orEmpty(), Modifier.weight(1f), style = MaterialTheme.typography.bodySmall, color = muted)
        Text(above.orEmpty(), Modifier.weight(1f), style = MaterialTheme.typography.bodySmall, color = muted, textAlign = TextAlign.End)
    }
}

/** Every change of band, newest first, with Save (a CSV file) and Share. */
@Composable
fun SwitchLog(nav: Nav) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    val log by Store.get(ctx).switches.collectAsState()
    val failed = stringResource(R.string.save_failed)
    val save = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("text/csv")) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            val ok = withContext(Dispatchers.IO) {
                runCatching { ctx.contentResolver.openOutputStream(uri, "wt")!!.use { it.write(switchesCsv(log).toByteArray()) } }.isSuccess
            }
            if (!ok) Toast.makeText(ctx, failed, Toast.LENGTH_SHORT).show()
        }
    }
    Column(Modifier.fillMaxSize().padding(horizontal = 20.dp)) {
        Header(stringResource(R.string.switch_log), nav::back) {
            if (log.isNotEmpty()) {
                IconButton(onClick = { save.launch("bandlock-switches.csv") }) { Icon(Icons.Rounded.SaveAlt, stringResource(R.string.save)) }
                IconButton(onClick = {
                    val send = Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, switchesCsv(log))
                    runCatching { ctx.startActivity(Intent.createChooser(send, null)) }
                }) { Icon(Icons.Rounded.Share, stringResource(R.string.share)) }
            }
        }
        if (log.isEmpty()) {
            Column(Modifier.fillMaxWidth().padding(top = 96.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                Badge(Icons.Rounded.History, size = 96.dp)
                Gap(16.dp)
                Text(stringResource(R.string.no_switches), style = MaterialTheme.typography.titleLarge)
            }
            return@Column
        }
        val days = remember(log) { log.asReversed().groupBy { Engine.today(it.at) }.toList() }
        LazyColumn(contentPadding = PaddingValues(bottom = 24.dp)) {
            items(days, key = { it.first }) { (day, list) ->
                Text(if (day == Engine.today()) stringResource(R.string.today) else DateFormat.getMediumDateFormat(ctx).format(Date(list.first().at)),
                    style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(start = 4.dp, top = 12.dp, bottom = 8.dp))
                Panel {
                    list.forEach { s ->
                        val up = s.to > s.from
                        Row2(if (up) Icons.Rounded.ArrowUpward else Icons.Rounded.ArrowDownward, s.label(),
                            "${s.ssid} · " + ltr("${s.fromRssi} → ${s.toRssi} dBm"), tint = if (up) tones.good else tones.warn) {
                            Text(time(ctx, s.at), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            }
        }
    }
}
