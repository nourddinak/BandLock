package com.nourddinak.bandlock.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Build
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import com.nourddinak.bandlock.data.Store

/** Screens, as strings so the back stack survives rotation. "net:<ssid>" opens one network. */
object Route {
    const val WIZARD = "wizard"
    const val HOME = "home"
    const val NETWORKS = "networks"
    const val SETTINGS = "settings"
    const val FIX = "fix"
    const val LOG = "log"
    fun net(ssid: String) = "net:$ssid"
}

class Nav(private val get: () -> List<String>, private val set: (List<String>) -> Unit) {
    val top get() = get().last()
    fun go(r: String) = set(get() + r)
    fun back() { if (get().size > 1) set(get().dropLast(1)) }
    fun reset(r: String) = set(listOf(r))
    val canBack get() = get().size > 1
}

@Composable
fun App() {
    val store = Store.get(LocalContext.current)
    val snap by store.snapshot.collectAsState()
    var stack by rememberSaveable { mutableStateOf(listOf(if (snap.onboarded) Route.HOME else Route.WIZARD)) }
    val nav = Nav({ stack }, { stack = it })
    BackHandler(nav.canBack) { nav.back() }

    // Surface sets the content color, so plain Text is white on black in dark mode.
    Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        Column(Modifier.fillMaxSize().safeDrawingPadding()) {
            Box(Modifier.weight(1f).fillMaxWidth()) {
                AnimatedContent(nav.top, transitionSpec = { fadeIn() togetherWith fadeOut() }, label = "screen") { r ->
                    when {
                        r == Route.WIZARD -> Wizard(snap) { nav.reset(Route.HOME); nav.go(Route.NETWORKS) }
                        r == Route.HOME -> Home(snap, nav)
                        r == Route.NETWORKS -> Networks(snap, nav)
                        r == Route.SETTINGS -> SettingsScreen(snap, nav)
                        r == Route.FIX -> FixIt(snap, nav)
                        r == Route.LOG -> SwitchLog(nav)
                        r.startsWith("net:") -> NetworkPage(snap, r.removePrefix("net:"), nav)
                    }
                }
            }
        }
    }
    if (snap.onboarded) UpdateSheet()
}
