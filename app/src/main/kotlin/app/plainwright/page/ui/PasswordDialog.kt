package app.plainwright.page.ui

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import app.plainwright.page.R
import app.plainwright.page.fill.PasswordAsk

/** Asks for a protected PDF's password. What is typed is never saved, not even across a restart of the app. */
@Composable
fun PasswordDialog(name: String, ask: PasswordAsk, onUnlock: (String) -> Unit, onCancel: () -> Unit) {
    var password by remember { mutableStateOf("") }
    var visible by remember { mutableStateOf(false) }
    // Stays until something new is typed, so the message doesn't argue with the next try.
    var wrong by remember { mutableStateOf(ask.wrong) }
    val focus = remember { FocusRequester() }
    LaunchedEffect(Unit) { focus.requestFocus() }
    fun unlock() {
        if (password.isNotEmpty()) onUnlock(password)
    }

    AlertDialog(
        onDismissRequest = onCancel,
        title = { Text(stringResource(if (ask.forChanges) R.string.password_changes_title else R.string.password_title)) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                Text(stringResource(if (ask.forChanges) R.string.password_changes_body else R.string.password_body, name))
                OutlinedTextField(
                    value = password,
                    onValueChange = {
                        password = it
                        wrong = false
                    },
                    modifier = Modifier.fillMaxWidth().padding(top = 16.dp).focusRequester(focus),
                    label = { Text(stringResource(R.string.password)) },
                    singleLine = true,
                    isError = wrong,
                    supportingText = if (wrong) {
                        { Text(stringResource(R.string.password_wrong)) }
                    } else {
                        null
                    },
                    visualTransformation = if (visible) VisualTransformation.None else PasswordVisualTransformation(),
                    trailingIcon = {
                        IconButton(onClick = { visible = !visible }) {
                            Icon(
                                if (visible) Icons.Outlined.VisibilityOff else Icons.Outlined.Visibility,
                                contentDescription = stringResource(if (visible) R.string.password_hide else R.string.password_show),
                            )
                        }
                    },
                    keyboardOptions = KeyboardOptions(autoCorrectEnabled = false, keyboardType = KeyboardType.Password, imeAction = ImeAction.Done),
                    keyboardActions = KeyboardActions(onDone = { unlock() }),
                )
            }
        },
        confirmButton = { TextButton(onClick = ::unlock, enabled = password.isNotEmpty()) { Text(stringResource(R.string.unlock)) } },
        dismissButton = { TextButton(onClick = onCancel) { Text(stringResource(R.string.cancel)) } },
    )
}
