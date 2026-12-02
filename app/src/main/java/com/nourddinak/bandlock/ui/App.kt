package com.nourddinak.bandlock.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.nourddinak.bandlock.data.Store

private enum class Screen { Onboarding, Home, Picker, Network, Connect }

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun App() {
    val store = Store.get(LocalContext.current)
    val snap by store.snapshot.collectAsState()
    var screen by rememberSaveable { mutableStateOf(if (snap.onboarded) Screen.Home else Screen.Onboarding) }
    var connecting by rememberSaveable { mutableStateOf<String?>(null) }
    var editing by rememberSaveable { mutableStateOf<String?>(null) }
    var fromPicker by rememberSaveable { mutableStateOf(false) }
    BackHandler(screen != Screen.Home && (screen != Screen.Onboarding || snap.onboarded)) {
        screen = if (screen == Screen.Network && fromPicker) Screen.Picker else Screen.Home
    }

    UpdateSheet()

    Scaffold(topBar = {
        TopAppBar(
            title = { Text(when (screen) { Screen.Picker -> "Add network"; Screen.Network -> "Network"; Screen.Connect -> "Connect"; else -> "BandLock" }) },
            actions = { if (screen == Screen.Picker || screen == Screen.Network || screen == Screen.Connect) TextButton(onClick = { screen = Screen.Home }) { Text("Close") } },
        )
    }) { pad ->
        Column(
            Modifier.fillMaxSize().padding(pad).verticalScroll(rememberScrollState()).padding(16.dp),
        ) {
            when (screen) {
                Screen.Onboarding -> Onboarding(snap) { screen = Screen.Home }
                Screen.Home -> Home(snap, onAddNetwork = { screen = Screen.Picker }, onSetup = { screen = Screen.Onboarding },
                    onHelp = { connecting = it; screen = Screen.Connect },
                    onOpen = { editing = it; fromPicker = false; screen = Screen.Network })
                Screen.Picker -> NetworkPicker(snap) { editing = it; fromPicker = true; screen = Screen.Network }
                Screen.Network -> editing?.let {
                    NetworkEditor(snap, it, onConnect = { s -> connecting = s; screen = Screen.Connect }, onRemoved = { screen = Screen.Home })
                }
                Screen.Connect -> connecting?.let { ConnectGuide(snap, it) { screen = Screen.Home } }
            }
        }
    }
}
