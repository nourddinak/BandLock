package com.nourddinak.bandlock

import android.content.Context
import android.content.Intent
import android.net.wifi.WifiNetworkSuggestion
import android.service.quicksettings.TileService
import android.content.ComponentName
import android.util.Log
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import com.nourddinak.bandlock.core.LockState
import com.nourddinak.bandlock.core.Security
import com.nourddinak.bandlock.data.LockedNetwork
import com.nourddinak.bandlock.data.Store
import com.nourddinak.bandlock.wifi.ShizukuShell
import com.nourddinak.bandlock.wifi.SuggestionPinner
import java.util.concurrent.TimeUnit

/** The user-facing actions. UI, tile and receivers all go through here. */
object Lock {
    private const val WORK = "bandlock-safety"

    /** Adds (or updates) a network and turns the lock on. Returns the suggestion status code. */
    fun addNetwork(ctx: Context, ssid: String, security: Security, password: String?): Int {
        val store = Store.get(ctx)
        store.setPassword(ssid, password)
        // Unpinned first: it also triggers Android's one-time "allow suggestions" prompt.
        val status = SuggestionPinner(ctx).set(ssid, security, password, null)
        store.update { s ->
            val others = s.networks.filter { it.ssid != ssid }
            s.copy(networks = others + LockedNetwork(ssid, security), lockOn = true)
        }
        Notices.cancelProblem(ctx)
        setEnabled(ctx, true)
        return status
    }

    fun setEnabled(ctx: Context, on: Boolean) {
        val store = Store.get(ctx)
        // Fresh state on every toggle so the lock is re-evaluated from scratch.
        store.update { s -> s.copy(lockOn = on, networks = s.networks.map { it.copy(state = LockState()) }) }
        if (on) {
            LockService.start(ctx)
            WorkManager.getInstance(ctx).enqueueUniquePeriodicWork(
                WORK, ExistingPeriodicWorkPolicy.KEEP,
                PeriodicWorkRequestBuilder<SafetyWorker>(15, TimeUnit.MINUTES).build(),
            )
        } else {
            ctx.stopService(Intent(ctx, LockService::class.java))
            WorkManager.getInstance(ctx).cancelUniqueWork(WORK)
            releaseAll(ctx)
            Notices.cancelFallback(ctx)
        }
        TileService.requestListeningState(ctx, ComponentName(ctx, LockTile::class.java))
    }

    /** Unpins every network so Android behaves normally, keeping them in the list. */
    fun releaseAll(ctx: Context) {
        val store = Store.get(ctx)
        val pinner = SuggestionPinner(ctx)
        store.now.networks.forEach { pinner.set(it.ssid, it.security, store.password(it.ssid), null) }
    }

    /**
     * Removes one network: its suggestion, password and state. Returns an unpinned suggestion the
     * UI can offer to save back into Android's own Wi-Fi list (the user may have forgotten theirs).
     */
    fun remove(ctx: Context, ssid: String): WifiNetworkSuggestion? {
        val store = Store.get(ctx)
        val net = store.now.networks.find { it.ssid == ssid } ?: return null
        val pw = store.password(ssid)
        // Shizuku edited Android's saved entry: put it back. If Shizuku isn't running, the
        // hand-back dialog below lets the user re-save it instead.
        val restored = net.shizukuTouched && ShizukuShell.restore(ssid, net.security, pw)
        if (net.shizukuTouched && !restored) Log.w("BandLock", "saved network not restored: Shizuku unavailable")
        SuggestionPinner(ctx).remove(ssid)
        val handBack = runCatching { SuggestionPinner(ctx).build(ssid, net.security, pw, null) }.getOrNull()
        store.setPassword(ssid, null)
        store.update { s ->
            val rest = s.networks.filter { it.ssid != ssid }
            s.copy(networks = rest, lockOn = s.lockOn && rest.isNotEmpty())
        }
        if (!store.now.lockOn) setEnabled(ctx, false)
        return if (restored) null else handBack
    }

    /** Removes every network, suggestion and password the app added. */
    fun removeAll(ctx: Context): List<WifiNetworkSuggestion> {
        val handBack = Store.get(ctx).now.networks.mapNotNull { remove(ctx, it.ssid) }
        SuggestionPinner(ctx).removeAll()
        setEnabled(ctx, false)
        Store.get(ctx).update { it.copy(networks = emptyList(), autoMode = false) }
        return handBack
    }
}
