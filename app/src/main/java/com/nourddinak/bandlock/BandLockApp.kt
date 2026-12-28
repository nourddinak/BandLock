package com.nourddinak.bandlock

import android.app.Application

class BandLockApp : Application() {
    override fun onCreate() {
        super.onCreate()
        // First, so a crash anywhere after this (even on first launch) is reported.
        Crash.apply(this)
        // Ensure notification channels exist even for background starts (WatchWorker, BootReceiver, LockService).
        Notices.createChannels(this)
    }
}
