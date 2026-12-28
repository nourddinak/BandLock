package com.nourddinak.bandlock

import android.Manifest
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.location.LocationManager
import android.net.Uri
import android.os.Build
import android.os.PowerManager
import android.provider.Settings
import com.nourddinak.bandlock.core.Facts
import com.nourddinak.bandlock.core.Issue
import com.nourddinak.bandlock.core.issues
import com.nourddinak.bandlock.core.savedCopyInTheWay
import com.nourddinak.bandlock.data.Store
import com.nourddinak.bandlock.wifi.Pinner
import com.nourddinak.bandlock.wifi.Shizuku
import com.nourddinak.bandlock.wifi.WifiReader

/** Permission and setting reads, and the screens that change them. */
object Perms {
    private fun has(ctx: Context, p: String) = ctx.checkSelfPermission(p) == PackageManager.PERMISSION_GRANTED
    fun location(ctx: Context) = has(ctx, Manifest.permission.ACCESS_FINE_LOCATION)
    fun background(ctx: Context) = has(ctx, Manifest.permission.ACCESS_BACKGROUND_LOCATION)
    fun nearby(ctx: Context) = Build.VERSION.SDK_INT < 33 || has(ctx, Manifest.permission.NEARBY_WIFI_DEVICES)
    fun notifications(ctx: Context) = Build.VERSION.SDK_INT < 33 || has(ctx, Manifest.permission.POST_NOTIFICATIONS)
    fun locationOn(ctx: Context) = ctx.getSystemService(LocationManager::class.java).isLocationEnabled
    fun battery(ctx: Context) = ctx.getSystemService(PowerManager::class.java).isIgnoringBatteryOptimizations(ctx.packageName)

    /** The runtime permissions to ask for in the foreground, in one dialog. */
    fun foreground(): Array<String> = buildList {
        add(Manifest.permission.ACCESS_FINE_LOCATION)
        add(Manifest.permission.ACCESS_COARSE_LOCATION)
        if (Build.VERSION.SDK_INT >= 33) { add(Manifest.permission.NEARBY_WIFI_DEVICES); add(Manifest.permission.POST_NOTIFICATIONS) }
    }.toTypedArray()

    fun allGranted(ctx: Context) = location(ctx) && background(ctx) && nearby(ctx) && notifications(ctx)

    fun open(ctx: Context, action: String, pkg: Boolean = false) = try {
        val i = Intent(action).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        if (pkg) i.data = Uri.parse("package:${ctx.packageName}")
        ctx.startActivity(i); true
    } catch (_: ActivityNotFoundException) { false } catch (_: SecurityException) { false }

    fun appSettings(ctx: Context) = open(ctx, Settings.ACTION_APPLICATION_DETAILS_SETTINGS, pkg = true)
    fun wifiSettings(ctx: Context) = open(ctx, Settings.ACTION_WIFI_SETTINGS)
    fun locationSettings(ctx: Context) = open(ctx, Settings.ACTION_LOCATION_SOURCE_SETTINGS)
    fun notificationSettings(ctx: Context) = try {
        ctx.startActivity(Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
            .putExtra(Settings.EXTRA_APP_PACKAGE, ctx.packageName).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)); true
    } catch (_: Exception) { appSettings(ctx) }

    @android.annotation.SuppressLint("BatteryLife") // a lock that keeps running is the whole point
    fun batterySettings(ctx: Context) =
        open(ctx, Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS, pkg = true) || open(ctx, Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS)
}

/** The Fix it button: checks everything, repairs what it can, says what's left. */
object Fixer {
    fun facts(ctx: Context): Facts {
        val snap = Store.get(ctx).now
        val conn = WifiReader.connection(ctx)
        val approval = runCatching { Pinner(ctx).approval() }.getOrNull()
        return Facts(
            wifiOn = WifiReader.wifiOn(ctx),
            locationOn = Perms.locationOn(ctx),
            fineLocation = Perms.location(ctx),
            backgroundLocation = Perms.background(ctx),
            nearby = Perms.nearby(ctx),
            notifications = Perms.notifications(ctx),
            batteryUnrestricted = Perms.battery(ctx),
            suggestionsApproved = when (approval) {
                null, Pinner.Approval.UNKNOWN -> null
                Pinner.Approval.APPROVED -> true
                else -> false
            },
            lockOn = snap.lockOn,
            serviceRunning = LockService.running,
            networks = snap.networks,
            wantsShizuku = snap.useShizuku,
            shizukuReady = Shizuku.ready(ctx),
            savedInTheWay = savedCopyInTheWay(snap.lockOn, snap.networks, conn, WifiReader.accessPoints(ctx), snap.phoneMac && Shizuku.ready(ctx)),
        )
    }

    fun check(ctx: Context): List<Issue> = issues(facts(ctx))

    /**
     * Repairs everything it can without the user: with Shizuku that's almost all of it.
     * Runs shell commands, so call it off the main thread. Returns what is still wrong.
     */
    fun fixAll(ctx: Context): List<Issue> {
        val f = facts(ctx)
        val shizuku = f.shizukuReady
        val pkg = ctx.packageName
        for (issue in issues(f)) when (issue) {
            Issue.WIFI_OFF -> if (shizuku) Shizuku.wifiOn()
            Issue.LOCATION_OFF -> if (shizuku) Shizuku.locationOn()
            Issue.NO_LOCATION, Issue.NO_BACKGROUND_LOCATION, Issue.NO_NEARBY, Issue.NO_NOTIFICATIONS ->
                if (shizuku) Shizuku.grantAll(pkg)
            Issue.BATTERY -> if (shizuku) Shizuku.allowBattery(pkg)
            Issue.SUGGESTIONS_BLOCKED -> if (shizuku) Shizuku.approveSuggestions(pkg)
            Issue.SAVED_COPY -> {
                // Only a saved copy of a locked network is removed: BandLock already has it.
                // Another saved network is the user's, so the user decides.
                val ssid = f.savedInTheWay
                if (shizuku && ssid != null && f.networks.any { it.ssid == ssid }) { Shizuku.forget(ssid); Lock.refresh(ctx) }
            }
            Issue.LOCK_STOPPED -> Lock.setEnabled(ctx, true)
            Issue.WRONG_PASSWORD, Issue.SHIZUKU_STOPPED -> Unit
        }
        Thread.sleep(800) // let Android apply the changes before checking again
        return check(ctx)
    }
}
