package com.nourddinak.bandlock

import android.content.Context
import android.util.Log
import com.nourddinak.bandlock.core.Action
import com.nourddinak.bandlock.core.LockPolicy
import com.nourddinak.bandlock.data.Store
import com.nourddinak.bandlock.wifi.ShizukuShell
import com.nourddinak.bandlock.wifi.SuggestionPinner
import com.nourddinak.bandlock.wifi.WifiReader

/** One evaluation of every locked network: read Wi-Fi state, decide, apply. Cheap; no scan. */
object Engine {
    private const val TAG = "BandLock"
    private const val FORCE_EVERY_MS = 60_000L
    private val lastForce = mutableMapOf<String, Long>()

    @Synchronized
    fun tick(ctx: Context) {
        val store = Store.get(ctx)
        if (!store.now.lockOn) return
        val aps = WifiReader.accessPoints(ctx)
        val conn = WifiReader.connection(ctx)
        val now = System.currentTimeMillis()
        val pinner = SuggestionPinner(ctx)
        val shizuku = ShizukuShell.state(ctx) == ShizukuShell.State.READY

        for (net in store.now.networks) {
            val mine = aps.filter { it.ssid == net.ssid }
            val d = LockPolicy.decide(net.ssid, net.state, mine, conn, now)
            val pw = store.password(net.ssid)
            // Only force a switch when it can't pull the phone off a different network.
            val mayForce = shizuku && (conn == null || conn.ssid == net.ssid)
            var touched = net.shizukuTouched
            when (val a = d.action) {
                is Action.Pin -> {
                    Log.i(TAG, "pin ${net.ssid} -> ${bandOf(mine, a.bssid)}")
                    pinner.set(net.ssid, net.security, pw, a.bssid)
                    Notices.cancelFallback(ctx)
                    if (mayForce) { touched = true; lastForce[net.ssid] = now; ShizukuShell.connect(net.ssid, net.security, pw, a.bssid) }
                }
                Action.Release -> {
                    Log.i(TAG, "fallback ${net.ssid}")
                    pinner.set(net.ssid, net.security, pw, null)
                    if (mine.isNotEmpty()) Notices.fallback(ctx, net.ssid)
                }
                Action.None -> if (d.state.stuck && mayForce && now - (lastForce[net.ssid] ?: 0) > FORCE_EVERY_MS) {
                    lastForce[net.ssid] = now
                    touched = true
                    ShizukuShell.connect(net.ssid, net.security, pw, d.state.pinned!!)
                }
            }
            if (d.state != net.state || touched != net.shizukuTouched)
                store.updateNetwork(net.ssid) { it.copy(state = d.state, shizukuTouched = touched) }
        }
    }

    private fun bandOf(aps: List<com.nourddinak.bandlock.core.AccessPoint>, bssid: String) =
        aps.find { it.bssid == bssid }?.let { "${it.band.label} ch${it.channel} ${it.rssi}dBm" } ?: "?"
}
