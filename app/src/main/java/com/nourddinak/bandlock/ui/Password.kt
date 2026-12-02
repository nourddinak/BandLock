package com.nourddinak.bandlock.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp

/** WPA2/WPA3 passphrases are 8–63 characters; anything else can never work. */
fun passwordProblem(pw: String): String? = when {
    pw.isEmpty() -> null
    pw.length < 8 -> "At least 8 characters"
    pw.length > 63 -> "At most 63 characters"
    else -> null
}

fun passwordOk(pw: String) = pw.isNotEmpty() && passwordProblem(pw) == null

@Composable
fun PasswordField(value: String, onChange: (String) -> Unit, label: String = "Wi-Fi password") {
    var show by remember { mutableStateOf(false) }
    val problem = passwordProblem(value)
    OutlinedTextField(
        value = value, onValueChange = onChange, label = { Text(label) }, singleLine = true,
        isError = problem != null,
        supportingText = problem?.let { { Text(it) } },
        visualTransformation = if (show) VisualTransformation.None else PasswordVisualTransformation(),
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
        trailingIcon = { TextButton(onClick = { show = !show }) { Text(if (show) "Hide" else "Show") } },
    )
}

/** Shown when a network rejected the saved password: retype it without leaving the screen. */
@Composable
fun RetypePasswordDialog(ssid: String, onDismiss: () -> Unit, onSave: (String) -> Unit) {
    var pw by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Wrong password for $ssid") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("$ssid rejected the password you entered. Type it again; passwords are case-sensitive.",
                    style = MaterialTheme.typography.bodyMedium)
                PasswordField(pw, { pw = it }, "New password")
            }
        },
        confirmButton = { TextButton(enabled = passwordOk(pw), onClick = { onSave(pw) }) { Text("Save") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Later") } },
    )
}
