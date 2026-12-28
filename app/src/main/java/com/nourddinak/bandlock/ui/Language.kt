package com.nourddinak.bandlock.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.nourddinak.bandlock.Loc
import com.nourddinak.bandlock.R

@Composable
private fun currentName(): String {
    val t = Loc.current()
    return if (t.isEmpty()) stringResource(R.string.system_default) else Loc.languages.first { it.first == t }.second
}

/** Globe button for headers. */
@Composable
fun LanguageButton() {
    var open by remember { mutableStateOf(false) }
    IconButton(onClick = { open = true }) { Icon(Icons.Rounded.Language, stringResource(R.string.language)) }
    if (open) LanguageDialog { open = false }
}

/** "Language · English" row, inside a Panel. */
@Composable
fun LanguageRow() {
    var open by remember { mutableStateOf(false) }
    Row2(Icons.Rounded.Language, stringResource(R.string.language), currentName(), onClick = { open = true }) {
        Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, null)
    }
    if (open) LanguageDialog { open = false }
}

@Composable
fun LanguageDialog(onClose: () -> Unit) {
    val current = Loc.current()
    val all = listOf("" to stringResource(R.string.system_default)) + Loc.languages
    AlertDialog(
        onDismissRequest = onClose,
        icon = { Icon(Icons.Rounded.Language, null) },
        title = { Text(stringResource(R.string.language)) },
        text = {
            LazyColumn(Modifier.heightIn(max = 420.dp)) {
                items(all, key = { it.first }) { (tag, name) ->
                    Row(
                        Modifier.fillMaxWidth().clickable { onClose(); if (tag != current) Loc.set(tag) }.padding(vertical = 12.dp, horizontal = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(name, Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge,
                            color = if (tag == current) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface)
                        if (tag == current) { Spacer(Modifier.width(8.dp)); Icon(Icons.Rounded.CheckCircle, null, tint = MaterialTheme.colorScheme.primary) }
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onClose) { Text(stringResource(R.string.cancel)) } },
    )
}
