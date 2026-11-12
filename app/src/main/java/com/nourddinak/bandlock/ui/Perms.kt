package com.nourddinak.bandlock.ui

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.location.LocationManager
import android.os.Build
import android.provider.Settings
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import kotlinx.coroutines.delay

object Perms {
    private fun has(ctx: Context, p: String) = ctx.checkSelfPermission(p) == PackageManager.PERMISSION_GRANTED
    fun location(ctx: Context) = has(ctx, Manifest.permission.ACCESS_FINE_LOCATION)
    fun background(ctx: Context) = has(ctx, Manifest.permission.ACCESS_BACKGROUND_LOCATION)
    fun notifications(ctx: Context) = Build.VERSION.SDK_INT < 33 || has(ctx, Manifest.permission.POST_NOTIFICATIONS)
    fun locationOn(ctx: Context) = ctx.getSystemService(LocationManager::class.java).isLocationEnabled

    fun openLocationSettings(ctx: Context) = ctx.startActivity(Intent(Settings.ACTION_LOCATION_SOURCE_SETTINGS))
    fun openWifiSettings(ctx: Context) = ctx.startActivity(Intent(Settings.ACTION_WIFI_SETTINGS))
}

/** Recomposes every [ms]; cheap way to keep live Wi-Fi info and permission state fresh. */
@Composable
fun ticker(ms: Long = 2000): Int {
    var t by remember { mutableIntStateOf(0) }
    LaunchedEffect(Unit) { while (true) { delay(ms); t++ } }
    return t
}
