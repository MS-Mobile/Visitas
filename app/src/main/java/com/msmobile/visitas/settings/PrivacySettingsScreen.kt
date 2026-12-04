package com.msmobile.visitas.settings

import androidx.annotation.VisibleForTesting
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.PreviewParameter
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.msmobile.visitas.AppScaffold
import com.msmobile.visitas.R
import com.msmobile.visitas.navigation.AppDestination
import com.msmobile.visitas.privacy.DataCounts
import com.msmobile.visitas.ui.theme.PreviewPhone
import com.msmobile.visitas.ui.theme.VisitasTheme
import com.msmobile.visitas.util.scaffold.AppScaffoldState
import com.msmobile.visitas.util.scaffold.topNavigationActions
import com.msmobile.visitas.util.snackbarPadding
import kotlinx.coroutines.delay

// Material's disabled outline opacity (OutlinedButton's own disabled border uses the same).
private const val DISABLED_BORDER_ALPHA = 0.12f
// Matches SnackbarDuration.Short, which the snackbar would get from a SnackbarHostState.
private const val DELETE_RESULT_SNACKBAR_MILLIS = 4_000L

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
        onOpenPrivacyPolicy = { onNavigate(AppDestination.PrivacyPolicy) }
    )
}

@Composable
private fun PrivacySettingsContent(
    uiState: PrivacySettingsViewModel.UiState,
    onEvent: (PrivacySettingsViewModel.UiEvent) -> Unit,
    onOpenPrivacyPolicy: () -> Unit
) {
    // The result snackbar of Delete all data goes away after a standard snackbar duration.
    val deleteResultShown = when (uiState.deleteAllDataState) {
        PrivacySettingsViewModel.DeleteAllDataState.Deleted,
        is PrivacySettingsViewModel.DeleteAllDataState.DeletedCalendarEventsLeft,
        PrivacySettingsViewModel.DeleteAllDataState.Failed -> true

        is PrivacySettingsViewModel.DeleteAllDataState.Confirming,
        PrivacySettingsViewModel.DeleteAllDataState.Deleting,
        PrivacySettingsViewModel.DeleteAllDataState.Hidden -> false
    }
    LaunchedEffect(deleteResultShown) {
        if (!deleteResultShown) return@LaunchedEffect
        delay(DELETE_RESULT_SNACKBAR_MILLIS)
        onEvent(PrivacySettingsViewModel.UiEvent.DeleteAllDataResultAcknowledged)
    }

    Box(modifier = Modifier.fillMaxSize()) {
        SettingsSubScreenColumn {
            PrivacyOptions(
                uiState = uiState,
                onEvent = onEvent,
                onOpenPrivacyPolicy = onOpenPrivacyPolicy
            )
        }

        Box(modifier = Modifier.padding(horizontal = settingsContentPadding)) {
            when (val deleteState = uiState.deleteAllDataState) {
                PrivacySettingsViewModel.DeleteAllDataState.Deleted -> SettingsSnackbar(
                    modifier = Modifier
                        .snackbarPadding()
                        .semantics { liveRegion = LiveRegionMode.Polite },
                    message = stringResource(R.string.delete_all_data_success)
                )

                is PrivacySettingsViewModel.DeleteAllDataState.DeletedCalendarEventsLeft -> SettingsSnackbar(
                    modifier = Modifier
                        .snackbarPadding()
                        .semantics { liveRegion = LiveRegionMode.Polite },
                    message = pluralStringResource(
                        R.plurals.delete_all_data_calendar_events_left,
                        deleteState.count,
                        deleteState.count
                    )
                )

                PrivacySettingsViewModel.DeleteAllDataState.Failed -> SettingsSnackbar(
                    modifier = Modifier
                        .snackbarPadding()
                        .semantics { liveRegion = LiveRegionMode.Polite },
                    message = stringResource(R.string.delete_all_data_failure)
                )

                is PrivacySettingsViewModel.DeleteAllDataState.Confirming,
                PrivacySettingsViewModel.DeleteAllDataState.Deleting,
                PrivacySettingsViewModel.DeleteAllDataState.Hidden -> Unit
            }
        }
    }

    // Closing screens left open on deleted data is up to Main, which hears of the deletion through
    // DataErasureEvents even when this screen is no longer shown.
    val deleteState = uiState.deleteAllDataState
    if (deleteState is PrivacySettingsViewModel.DeleteAllDataState.Confirming) {
        DeleteAllDataDialog(counts = deleteState.counts, onEvent = onEvent)
    }
}

@Composable
private fun PrivacyOptions(
    uiState: PrivacySettingsViewModel.UiState,
    onEvent: (PrivacySettingsViewModel.UiEvent) -> Unit,
    onOpenPrivacyPolicy: () -> Unit
) {
    val deleting = uiState.deleteAllDataState is PrivacySettingsViewModel.DeleteAllDataState.Deleting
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
        onClick = { onEvent(PrivacySettingsViewModel.UiEvent.DeleteAllDataClicked) }
    ) {
        Text(text = stringResource(R.string.delete_all_data))
    }

    // Shown next to the Delete button the user just tapped.
    if (deleting) {
        Spacer(modifier = Modifier.height(16.dp))
        CircularProgressIndicator()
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
private fun DeleteAllDataDialog(
    counts: DataCounts,
    onEvent: (PrivacySettingsViewModel.UiEvent) -> Unit
) {
    AlertDialog(
        onDismissRequest = { onEvent(PrivacySettingsViewModel.UiEvent.DeleteAllDataDismissed) },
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
                onClick = { onEvent(PrivacySettingsViewModel.UiEvent.DeleteAllDataConfirmed) }
            ) {
                Text(text = stringResource(R.string.delete_all_data_confirm))
            }
        },
        dismissButton = {
            TextButton(onClick = { onEvent(PrivacySettingsViewModel.UiEvent.DeleteAllDataDismissed) }) {
                Text(text = stringResource(R.string.cancel))
            }
        }
    )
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
            PrivacySettingsContent(uiState = config.uiState, onEvent = {}, onOpenPrivacyPolicy = {})
        }
    }
}
