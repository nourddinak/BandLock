package com.nourddinak.bandlock.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.BarChart
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Lightbulb
import androidx.compose.material.icons.rounded.Router
import androidx.compose.material.icons.rounded.ShowChart
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.nourddinak.bandlock.R
import com.nourddinak.bandlock.core.AccessPoint
import com.nourddinak.bandlock.core.Band
import com.nourddinak.bandlock.core.Link
import com.nourddinak.bandlock.core.MIN_VALID_RSSI
import com.nourddinak.bandlock.core.Target
import com.nourddinak.bandlock.core.channelLoad
import com.nourddinak.bandlock.core.quietestChannel

/** The Smart band choice, below the three band cards. */
@Composable
fun SmartCard(selected: Boolean, onClick: () -> Unit) {
    val primary = MaterialTheme.colorScheme.primary
    Panel(onClick = onClick, color = if (selected) primary.copy(alpha = 0.12f) else tones.card, border = if (selected) primary else null) {
        Row2(Icons.Rounded.AutoAwesome, stringResource(R.string.smart), stringResource(R.string.smart_sub),
            tint = if (selected) primary else MaterialTheme.colorScheme.onSurfaceVariant) {
            if (selected) Icon(Icons.Rounded.CheckCircle, stringResource(R.string.selected), tint = primary)
        }
    }
}

/** Signal of the current connection while the page is open. [samples] are dBm, oldest first. */
@Composable
fun SignalGraph(samples: List<Int>) {
    if (samples.size < 2) return
    val color = MaterialTheme.colorScheme.primary
    val grid = MaterialTheme.colorScheme.outlineVariant
    Panel {
        Row2(Icons.Rounded.ShowChart, stringResource(R.string.signal), stringResource(R.string.signal_sub)) {
            Chip("${samples.last()} dBm", if (samples.last() >= -65) tones.good else if (samples.last() >= -75) tones.warn else tones.bad)
        }
        Spacer(Modifier.height(8.dp))
        Canvas(Modifier.fillMaxWidth().height(72.dp)) {
            // -30 dBm at the top, -90 at the bottom.
            fun y(rssi: Int) = size.height * ((-30f - rssi.coerceIn(-90, -30)) / 60f)
            listOf(-50, -70).forEach { drawLine(grid, Offset(0f, y(it)), Offset(size.width, y(it)), strokeWidth = 1.dp.toPx()) }
            val step = size.width / (MAX_SAMPLES - 1)
            val start = size.width - step * (samples.size - 1)
            val path = Path().apply {
                samples.forEachIndexed { i, r -> if (i == 0) moveTo(start, y(r)) else lineTo(start + step * i, y(r)) }
            }
            drawPath(path, color, style = Stroke(width = 3.dp.toPx(), cap = StrokeCap.Round))
        }
    }
}

/** 2 minutes at the page's 2 s tick. */
const val MAX_SAMPLES = 60

/** Wi-Fi 7: the phone uses several bands at once; say so honestly. */
@Composable
fun MloCard(links: List<Link>) {
    if (links.size < 2) return
    Panel(color = tones.warn.copy(alpha = 0.10f)) {
        Row2(Icons.Rounded.Info, stringResource(R.string.mlo_title, links.size), stringResource(R.string.mlo_sub), tint = tones.warn)
        Spacer(Modifier.height(6.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.padding(start = 58.dp)) {
            links.forEach { link ->
                Chip(if (link.rssi >= MIN_VALID_RSSI) "${link.band.short} · ${link.rssi} dBm" else link.band.short)
            }
        }
    }
}

/** Every access point of the network on the chosen band; tap one to use only it. */
@Composable
fun ApList(aps: List<AccessPoint>, target: Target, pinned: String?, onPick: (String?) -> Unit) {
    val mine = aps.filter { target.matches(it) }.sortedByDescending { it.rssi }
    if (mine.size < 2 && pinned == null) return
    val primary = MaterialTheme.colorScheme.primary
    Text(stringResource(R.string.access_points), style = MaterialTheme.typography.titleLarge)
    Spacer(Modifier.height(10.dp))
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Panel(onClick = { onPick(null) }, border = if (pinned == null) primary else null) {
            Row2(Icons.Rounded.AutoAwesome, stringResource(R.string.any_ap), stringResource(R.string.any_ap_sub),
                tint = if (pinned == null) primary else MaterialTheme.colorScheme.onSurfaceVariant) {
                if (pinned == null) Icon(Icons.Rounded.CheckCircle, stringResource(R.string.selected), tint = primary)
            }
        }
        mine.forEach { ap ->
            val on = ap.bssid.equals(pinned, ignoreCase = true)
            Panel(onClick = { onPick(ap.bssid) }, border = if (on) primary else null) {
                Row2(Icons.Rounded.Router, ap.bssid.uppercase(), "${ap.band.label} · ${ap.channel} · ${ap.rssi} dBm",
                    tint = if (on) primary else MaterialTheme.colorScheme.onSurfaceVariant) {
                    if (on) Chip(stringResource(R.string.ap_pinned))
                }
            }
        }
    }
}

/** How many access points sit on each channel of [band], with this network's channel marked. */
@Composable
fun ChannelChart(all: List<AccessPoint>, band: Band, mine: Int?) {
    val load = channelLoad(all, band)
    if (load.values.sum() < 2) return
    val max = load.values.max().coerceAtLeast(1)
    val quiet = quietestChannel(load, band, mine)
    val primary = MaterialTheme.colorScheme.primary
    Panel {
        Row2(Icons.Rounded.BarChart, stringResource(R.string.busy_channels), stringResource(R.string.busy_channels_sub, band.label))
        Spacer(Modifier.height(10.dp))
        Row(Modifier.fillMaxWidth().height(90.dp), horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.Bottom) {
            load.forEach { (ch, n) ->
                val color = when (ch) { mine -> primary; quiet -> tones.good; else -> MaterialTheme.colorScheme.onSurfaceVariant }
                Column(Modifier.weight(1f).fillMaxHeight(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Bottom) {
                    Text("$n", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Box(Modifier.fillMaxWidth().height((6 + 56 * n / max).dp).clip(RoundedCornerShape(4.dp)).background(color))
                    Text("$ch", style = MaterialTheme.typography.labelSmall, color = if (ch == mine) primary else MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center, maxLines = 1)
                }
            }
        }
        if (mine != null) Text("■ " + stringResource(R.string.your_channel), color = primary, style = MaterialTheme.typography.labelMedium,
            modifier = Modifier.padding(top = 6.dp))
        if (quiet != null) {
            Spacer(Modifier.height(8.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Rounded.Lightbulb, null, tint = tones.good)
                Spacer(Modifier.width(8.dp))
                Text(stringResource(R.string.quiet_channel, quiet), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}
