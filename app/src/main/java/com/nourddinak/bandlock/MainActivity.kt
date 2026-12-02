package com.nourddinak.bandlock

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import com.nourddinak.bandlock.ui.App
import com.nourddinak.bandlock.ui.BandLockTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        Notices.createChannels(this)
        Updater.schedule(this)
        setContent { BandLockTheme { App() } }
    }
}
