package com.msmobile.visitas.settings

import androidx.annotation.VisibleForTesting
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.tooling.preview.PreviewParameter
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.msmobile.visitas.AppScaffold
import com.msmobile.visitas.R
import com.msmobile.visitas.navigation.AppDestination
import com.msmobile.visitas.ui.theme.PreviewPhone
import com.msmobile.visitas.ui.theme.VisitasTheme
import com.msmobile.visitas.util.scaffold.AppScaffoldState
import com.msmobile.visitas.util.scaffold.topNavigationActions

@Composable
fun PrivacySettingsScreen(
    onNavigate: (AppDestination) -> Unit,
    onNavigateUp: () -> Unit,
    appScaffoldState: AppScaffoldState,
    viewModel: PrivacySettingsViewModel = hiltViewModel()
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    SettingsChrome(appScaffoldState = appScaffoldState, onNavigateUp = onNavigateUp)
    PrivacySettingsContent(
        uiState = uiState,
        onEvent = viewModel::onEvent,
        onNavigate = onNavigate
    )
}

@Composable
private fun PrivacySettingsContent(
    uiState: PrivacySettingsViewModel.UiState,
    onEvent: (PrivacySettingsViewModel.UiEvent) -> Unit,
    onNavigate: (AppDestination) -> Unit
) {
    SettingsSubScreenColumn {
        PrivacySwitchRow(
            title = stringResource(R.string.privacy_crash_reporting_title),
            subtitle = stringResource(R.string.privacy_crash_reporting_subtitle),
            checked = uiState.crashReportingEnabled,
            onCheckedChange = { enabled ->
                onEvent(PrivacySettingsViewModel.UiEvent.CrashReportingToggled(enabled))
            }
        )
        PrivacySwitchRow(
            title = stringResource(R.string.privacy_address_lookup_title),
            subtitle = stringResource(R.string.privacy_address_lookup_subtitle),
            checked = uiState.addressLookupEnabled,
            onCheckedChange = { enabled ->
                onEvent(PrivacySettingsViewModel.UiEvent.AddressLookupToggled(enabled))
            }
        )
        PrivacySwitchRow(
            title = stringResource(R.string.privacy_online_map_title),
            subtitle = stringResource(R.string.privacy_online_map_subtitle),
            checked = uiState.onlineMapEnabled,
            onCheckedChange = { enabled ->
                onEvent(PrivacySettingsViewModel.UiEvent.OnlineMapToggled(enabled))
            }
        )

        Spacer(modifier = Modifier.height(8.dp))

        OutlinedButton(
            modifier = Modifier.fillMaxWidth(),
            onClick = { onNavigate(AppDestination.PrivacyPolicy) }
        ) {
            Text(text = stringResource(R.string.privacy_policy_title))
        }

        // Destructive, so set apart at the bottom and behind a screen of its own.
        HorizontalDivider(modifier = Modifier.padding(vertical = 16.dp))

        DeleteAllDataRow(onClick = { onNavigate(AppDestination.SettingsDeleteAllData) })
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
private fun DeleteAllDataRow(onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(role = Role.Button, onClick = onClick)
            .padding(vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = stringResource(R.string.delete_all_data),
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.error
            )
            Text(
                text = stringResource(R.string.settings_delete_all_data_summary),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Spacer(modifier = Modifier.width(16.dp))
        // Decorative: the row's title already says where it leads.
        Icon(
            imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@VisibleForTesting
@PreviewPhone
@Composable
internal fun PrivacySettingsScreenPreview(
    @PreviewParameter(PrivacySettingsPreviewConfigProvider::class)
    config: SettingsPreviewConfig<PrivacySettingsViewModel.UiState>
) {
    VisitasTheme {
        AppScaffold(
            uiState = previewMainActivityUiState,
            currentDestination = AppDestination.SettingsPrivacy,
            onEvent = {},
            onNavigateToTab = {},
            onNavigate = {},
            topNavigationActions = topNavigationActions(onNavigateUp = {})
        ) {
            PrivacySettingsContent(uiState = config.uiState, onEvent = {}, onNavigate = {})
        }
    }
}
