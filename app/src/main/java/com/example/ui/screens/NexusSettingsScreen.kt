package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.source.RiotKeyStore
import com.example.ui.components.NexusPageHeader
import com.example.ui.i18n.NexusFormat
import com.example.ui.theme.NexusBackground
import com.example.ui.theme.NexusSpacing
import com.example.ui.theme.NexusTextSecondary
import com.example.ui.theme.NexusTypeRole
import com.example.ui.theme.nexusTextStyle
import java.text.DateFormat
import java.util.Date

/**
 * Settings, and the one thing in it: the Riot Open Access key.
 *
 * The key is pasted once and then never shown again. The screen can say that a key is
 * present and when it was added, which is everything it is allowed to know: the store
 * keeps the value encrypted and hands it only to the adapter. Nothing here logs, copies
 * or previews the key, and the field is masked while it is being typed.
 */
@Composable
fun NexusSettingsScreen(
    modifier: Modifier = Modifier,
    onBack: () -> Unit = {},
    /** Called after a key is saved or removed, so the caller can refresh what it shows. */
    onKeyChanged: () -> Unit = {},
    onOpenHelp: (() -> Unit)? = null
) {
    var status by remember { mutableStateOf(RiotKeyStore.status()) }
    var draft by remember { mutableStateOf("") }
    var notice by remember { mutableStateOf<Int?>(null) }

    val addedLabel = status.addedAtMillis?.let { millis ->
        DateFormat.getDateInstance(DateFormat.MEDIUM).format(Date(millis))
    }

    Column(modifier.fillMaxSize().background(NexusBackground)) {
        NexusPageHeader(title = stringResource(R.string.settings_title), onBack = onBack)

        Column(
            Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = NexusSpacing.gutter, vertical = NexusSpacing.innerGap),
            verticalArrangement = Arrangement.spacedBy(NexusSpacing.innerGap)
        ) {
            if (onOpenHelp != null) {
                Text(
                    text = stringResource(R.string.help_action),
                    style = nexusTextStyle(NexusTypeRole.LABEL),
                    modifier = Modifier
                        .clickable(role = Role.Button, onClick = onOpenHelp)
                        .padding(vertical = 4.dp)
                )
            }
            Text(
                text = stringResource(R.string.settings_key_section),
                style = nexusTextStyle(NexusTypeRole.SECTION)
            )
            Text(
                text = stringResource(R.string.settings_key_explanation),
                style = nexusTextStyle(NexusTypeRole.BODY).copy(color = NexusTextSecondary)
            )
            Text(
                text = if (status.present && addedLabel != null) {
                    stringResource(R.string.settings_key_present, NexusFormat.latin(addedLabel))
                } else {
                    stringResource(R.string.settings_key_absent)
                },
                style = nexusTextStyle(NexusTypeRole.BODY)
            )
            if (status.present) {
                Text(
                    text = stringResource(R.string.settings_key_never_shown),
                    style = nexusTextStyle(NexusTypeRole.LABEL).copy(color = NexusTextSecondary)
                )
            }

            OutlinedTextField(
                value = draft,
                onValueChange = {
                    draft = it
                    notice = null
                },
                label = { Text(stringResource(R.string.settings_key_field_label)) },
                placeholder = { Text(stringResource(R.string.settings_key_field_hint)) },
                singleLine = true,
                // Masked while typing, and the keyboard is a password keyboard so the
                // system does not offer to remember or suggest it.
                visualTransformation = PasswordVisualTransformation(),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                modifier = Modifier.fillMaxWidth()
            )

            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(NexusSpacing.innerGap)
            ) {
                Button(onClick = {
                    if (draft.isBlank()) {
                        notice = R.string.settings_key_empty_warning
                    } else {
                        RiotKeyStore.save(draft)
                        // The typed value is dropped from the field as soon as it is
                        // stored: the screen has no reason to keep it in memory.
                        draft = ""
                        status = RiotKeyStore.status()
                        notice = R.string.settings_key_saved
                        onKeyChanged()
                    }
                }) {
                    Text(stringResource(R.string.settings_key_save))
                }

                if (status.present) {
                    TextButton(onClick = {
                        RiotKeyStore.clear()
                        status = RiotKeyStore.status()
                        notice = null
                        onKeyChanged()
                    }) {
                        Text(stringResource(R.string.settings_key_remove))
                    }
                }
            }

            notice?.let { noticeRes ->
                Text(
                    text = stringResource(noticeRes),
                    style = nexusTextStyle(NexusTypeRole.LABEL)
                )
            }

            Text(
                text = stringResource(R.string.settings_key_where),
                style = nexusTextStyle(NexusTypeRole.LABEL).copy(color = NexusTextSecondary),
                modifier = Modifier.padding(top = 4.dp)
            )
        }
    }
}
