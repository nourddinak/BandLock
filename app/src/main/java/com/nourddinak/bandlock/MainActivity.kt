package com.nourddinak.bandlock

import android.os.Bundle
import androidx.appcompat.app.AppCompatActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import com.nourddinak.bandlock.ui.App
import com.nourddinak.bandlock.ui.BandLockTheme
import kotlin.concurrent.thread

class MainActivity : AppCompatActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        Notices.createChannels(this)
        // A failure here must not close the app; it is still reported.
        thread { runCatching { Legacy.cleanUp(applicationContext) }.onFailure(Crash::record) }
        Updater.schedule(this)
        setContent { BandLockTheme { App() } }
    }

    override fun onResume() {
        super.onResume()
        LockService.resetBackgroundGuard(this)
        // After an app update or a kill, the watcher may be gone while the lock is on.
        if (com.nourddinak.bandlock.data.Store.get(this).now.lockOn && !LockService.running) LockService.start(this)
    }
}
