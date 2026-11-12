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

private enum class Screen { Onboarding, Home, Picker }

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun App() {
    val store = Store.get(LocalContext.current)
    val snap by store.snapshot.collectAsState()
    var screen by rememberSaveable { mutableStateOf(if (snap.onboarded) Screen.Home else Screen.Onboarding) }
    BackHandler(screen == Screen.Picker || (screen == Screen.Onboarding && snap.onboarded)) { screen = Screen.Home }

    Scaffold(topBar = {
        TopAppBar(
            title = { Text(if (screen == Screen.Picker) "Add network" else "BandLock") },
            actions = { if (screen == Screen.Picker) TextButton(onClick = { screen = Screen.Home }) { Text("Close") } },
        )
    }) { pad ->
        Column(
            Modifier.fillMaxSize().padding(pad).verticalScroll(rememberScrollState()).padding(16.dp),
        ) {
            when (screen) {
                Screen.Onboarding -> Onboarding(snap) { screen = Screen.Home }
                Screen.Home -> Home(snap, onAddNetwork = { screen = Screen.Picker }, onSetup = { screen = Screen.Onboarding })
                Screen.Picker -> NetworkPicker(onLocked = { screen = Screen.Home })
            }
        }
    }
}
