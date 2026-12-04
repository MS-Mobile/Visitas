package com.msmobile.visitas.settings

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.msmobile.visitas.R
import com.msmobile.visitas.privacy.DataCounts

// Material's disabled outline opacity (OutlinedButton's own disabled border uses the same).
private const val DISABLED_BORDER_ALPHA = 0.12f

@Composable
internal fun ColumnScope.PrivacySection(
    uiState: SettingsDetailViewModel.UiState,
    onEvent: (SettingsDetailViewModel.UiEvent) -> Unit,
    onOpenPrivacyPolicy: () -> Unit
) {
    val deleting = uiState.deleteAllDataState is SettingsDetailViewModel.DeleteAllDataState.Deleting
    SettingsSection(title = stringResource(R.string.settings_section_privacy)) {
        PrivacySwitchRow(
            title = stringResource(R.string.privacy_crash_reporting_title),
            subtitle = stringResource(R.string.privacy_crash_reporting_subtitle),
            checked = uiState.crashReportingEnabled,
            onCheckedChange = { enabled ->
                onEvent(SettingsDetailViewModel.UiEvent.CrashReportingToggled(enabled))
            }
        )
        PrivacySwitchRow(
            title = stringResource(R.string.privacy_address_lookup_title),
            subtitle = stringResource(R.string.privacy_address_lookup_subtitle),
            checked = uiState.addressLookupEnabled,
            onCheckedChange = { enabled ->
                onEvent(SettingsDetailViewModel.UiEvent.AddressLookupToggled(enabled))
            }
        )
        PrivacySwitchRow(
            title = stringResource(R.string.privacy_online_map_title),
            subtitle = stringResource(R.string.privacy_online_map_subtitle),
            checked = uiState.onlineMapEnabled,
            onCheckedChange = { enabled ->
                onEvent(SettingsDetailViewModel.UiEvent.OnlineMapToggled(enabled))
            }
        )

        Spacer(modifier = Modifier.height(8.dp))

        OutlinedButton(
            modifier = Modifier.fillMaxWidth(),
            onClick = onOpenPrivacyPolicy
        ) {
            Text(text = stringResource(R.string.privacy_policy_title))
        }

        Spacer(modifier = Modifier.height(8.dp))

        // Disabled while deleting: a second tap would reopen the confirmation mid-deletion.
        OutlinedButton(
            modifier = Modifier.fillMaxWidth(),
            enabled = !deleting,
            colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error),
            border = BorderStroke(
                width = 1.dp,
                color = if (deleting) {
                    MaterialTheme.colorScheme.onSurface.copy(alpha = DISABLED_BORDER_ALPHA)
                } else {
                    MaterialTheme.colorScheme.error
                }
            ),
            onClick = { onEvent(SettingsDetailViewModel.UiEvent.DeleteAllDataClicked) }
        ) {
            Text(text = stringResource(R.string.delete_all_data))
        }

        // Shown here rather than with the loading indicator further down, which can be below the
        // fold while the user is looking at the Delete button they just tapped.
        if (deleting) {
            Spacer(modifier = Modifier.height(16.dp))
            CircularProgressIndicator()
        }
    }
}

@Composable
private fun PrivacySwitchRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .toggleable(value = checked, role = Role.Switch, onValueChange = onCheckedChange)
            .padding(vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(text = title, style = MaterialTheme.typography.bodyLarge)
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Spacer(modifier = Modifier.width(16.dp))
        // The row is the toggle target, so the switch itself takes no clicks (one TalkBack stop).
        Switch(checked = checked, onCheckedChange = null)
    }
}

@Composable
internal fun DeleteAllDataDialog(
    counts: DataCounts,
    onEvent: (SettingsDetailViewModel.UiEvent) -> Unit
) {
    AlertDialog(
        onDismissRequest = { onEvent(SettingsDetailViewModel.UiEvent.DeleteAllDataDismissed) },
        title = { Text(text = stringResource(R.string.delete_all_data_title)) },
        text = {
            Text(
                text = stringResource(
                    R.string.delete_all_data_message,
                    counts.visits,
                    counts.householders,
                    counts.conversations
                )
            )
        },
        confirmButton = {
            TextButton(
                colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error),
                onClick = { onEvent(SettingsDetailViewModel.UiEvent.DeleteAllDataConfirmed) }
            ) {
                Text(text = stringResource(R.string.delete_all_data_confirm))
            }
        },
        dismissButton = {
            TextButton(onClick = { onEvent(SettingsDetailViewModel.UiEvent.DeleteAllDataDismissed) }) {
                Text(text = stringResource(R.string.cancel))
            }
        }
    )
}
