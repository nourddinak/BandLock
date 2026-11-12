package com.nourddinak.bandlock.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.Modifier
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.net.HttpURLConnection
import java.net.URL

private const val TEST_URL = "https://speed.cloudflare.com/__down?bytes=25000000"
private const val MAX_MS = 20_000L

/** Downloads up to 25 MB (stops after 20 s). Returns bytes per second. The app's only network call. */
suspend fun runSpeedTest(): Double = withContext(Dispatchers.IO) {
    val c = URL(TEST_URL).openConnection() as HttpURLConnection
    c.connectTimeout = 10_000; c.readTimeout = 10_000; c.useCaches = false
    try {
        c.inputStream.use { input ->
            val buf = ByteArray(64 * 1024)
            var total = 0L
            val t0 = System.nanoTime()
            while (true) {
                val n = input.read(buf)
                if (n < 0 || (System.nanoTime() - t0) / 1_000_000 > MAX_MS) break
                total += n
            }
            total / ((System.nanoTime() - t0) / 1e9)
        }
    } finally { c.disconnect() }
}

@Composable
fun SpeedTestRow() {
    val scope = rememberCoroutineScope()
    var running by remember { mutableStateOf(false) }
    var result by remember { mutableStateOf<String?>(null) }
    Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
        FilledTonalButton(enabled = !running, onClick = {
            running = true; result = null
            scope.launch {
                result = runCatching { runSpeedTest() }.fold(
                    { "%.1f MB/s · %.0f Mbit/s".format(it / 1e6, it * 8 / 1e6) },
                    { "Failed: ${it.javaClass.simpleName}" },
                )
                running = false
            }
        }) { Text(if (running) "Testing…" else "Run") }
        if (running) CircularProgressIndicator(Modifier.size(24.dp), strokeWidth = 3.dp)
        result?.let { Text(it, style = MaterialTheme.typography.titleMedium) }
    }
}
