package com.nourddinak.bandlock

import android.content.Context
import androidx.work.Worker
import androidx.work.WorkerParameters
import com.nourddinak.bandlock.data.Store

/** Every 15 min: re-check even if the watcher service was killed, and try to bring it back. */
class SafetyWorker(ctx: Context, params: WorkerParameters) : Worker(ctx, params) {
    override fun doWork(): Result {
        if (!Store.get(applicationContext).now.lockOn) return Result.success()
        Engine.tick(applicationContext)
        LockService.start(applicationContext)
        return Result.success()
    }
}
