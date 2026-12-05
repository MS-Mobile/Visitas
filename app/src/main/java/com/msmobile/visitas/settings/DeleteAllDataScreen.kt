package com.msmobile.visitas.settings

import androidx.annotation.StringRes
import androidx.annotation.VisibleForTesting
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.heading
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

/** Explains what Delete all data erases and what it leaves, then erases it after a confirmation. */
@Composable
fun DeleteAllDataScreen(
    onNavigateUp: () -> Unit,
    appScaffoldState: AppScaffoldState,
    viewModel: DeleteAllDataViewModel = hiltViewModel()
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    SettingsChrome(appScaffoldState = appScaffoldState, onNavigateUp = onNavigateUp)
    DeleteAllDataContent(uiState = uiState, onEvent = viewModel::onEvent)
}

@Composable
private fun DeleteAllDataContent(
    uiState: DeleteAllDataViewModel.UiState,
    onEvent: (DeleteAllDataViewModel.UiEvent) -> Unit
) {
    // The result snackbar goes away after a standard snackbar duration.
    val deleteResultShown = when (uiState.deleteAllDataState) {
        DeleteAllDataViewModel.DeleteAllDataState.Deleted,
        is DeleteAllDataViewModel.DeleteAllDataState.DeletedCalendarEventsLeft,
        DeleteAllDataViewModel.DeleteAllDataState.Failed -> true

        is DeleteAllDataViewModel.DeleteAllDataState.Confirming,
        DeleteAllDataViewModel.DeleteAllDataState.Deleting,
        DeleteAllDataViewModel.DeleteAllDataState.Hidden -> false
    }
    LaunchedEffect(deleteResultShown) {
        if (!deleteResultShown) return@LaunchedEffect
        delay(DELETE_RESULT_SNACKBAR_MILLIS)
        onEvent(DeleteAllDataViewModel.UiEvent.DeleteAllDataResultAcknowledged)
    }

    Box(modifier = Modifier.fillMaxSize()) {
        SettingsSubScreenColumn {
            DeleteAllDataExplanation()
            Spacer(modifier = Modifier.height(24.dp))
            DeleteAllDataButton(uiState = uiState, onEvent = onEvent)
        }

        Box(modifier = Modifier.padding(horizontal = settingsContentPadding)) {
            DeleteAllDataResultSnackbar(deleteState = uiState.deleteAllDataState)
        }
    }

    // Closing screens left open on deleted data is up to Main, which hears of the deletion through
    // DataErasureEvents even when this screen is no longer shown.
    val deleteState = uiState.deleteAllDataState
    if (deleteState is DeleteAllDataViewModel.DeleteAllDataState.Confirming) {
        DeleteAllDataDialog(counts = deleteState.counts, onEvent = onEvent)
    }
}

@Composable
private fun DeleteAllDataExplanation() {
    ExplanationSection(
        heading = R.string.delete_all_data_erased_heading,
        body = R.string.delete_all_data_erased_body
    )
    ExplanationSection(
        heading = R.string.delete_all_data_kept_heading,
        body = R.string.delete_all_data_kept_body
    )
    Text(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 16.dp),
        text = stringResource(R.string.delete_all_data_undo_warning),
        style = MaterialTheme.typography.bodyLarge
    )
}

@Composable
private fun ExplanationSection(@StringRes heading: Int, @StringRes body: Int) {
    Text(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 8.dp, bottom = 8.dp)
            .semantics { heading() },
        text = stringResource(heading),
        style = MaterialTheme.typography.titleMedium,
        color = MaterialTheme.colorScheme.primary
    )
    Text(
        modifier = Modifier
            .fillMaxWidth()
            .padding(bottom = 8.dp),
        text = stringResource(body),
        style = MaterialTheme.typography.bodyLarge
    )
}

@Composable
private fun DeleteAllDataButton(
    uiState: DeleteAllDataViewModel.UiState,
    onEvent: (DeleteAllDataViewModel.UiEvent) -> Unit
) {
    val deleting = uiState.deleteAllDataState is DeleteAllDataViewModel.DeleteAllDataState.Deleting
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
        onClick = { onEvent(DeleteAllDataViewModel.UiEvent.DeleteAllDataClicked) }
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
private fun DeleteAllDataResultSnackbar(deleteState: DeleteAllDataViewModel.DeleteAllDataState) {
    val message = when (deleteState) {
        DeleteAllDataViewModel.DeleteAllDataState.Deleted ->
            stringResource(R.string.delete_all_data_success)

        is DeleteAllDataViewModel.DeleteAllDataState.DeletedCalendarEventsLeft -> pluralStringResource(
            R.plurals.delete_all_data_calendar_events_left,
            deleteState.count,
            deleteState.count
        )

        DeleteAllDataViewModel.DeleteAllDataState.Failed ->
            stringResource(R.string.delete_all_data_failure)

        is DeleteAllDataViewModel.DeleteAllDataState.Confirming,
        DeleteAllDataViewModel.DeleteAllDataState.Deleting,
        DeleteAllDataViewModel.DeleteAllDataState.Hidden -> null
    } ?: return
    SettingsSnackbar(
        modifier = Modifier
            .snackbarPadding()
            .semantics { liveRegion = LiveRegionMode.Polite },
        message = message
    )
}

@Composable
private fun DeleteAllDataDialog(
    counts: DataCounts,
    onEvent: (DeleteAllDataViewModel.UiEvent) -> Unit
) {
    AlertDialog(
        onDismissRequest = { onEvent(DeleteAllDataViewModel.UiEvent.DeleteAllDataDismissed) },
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
                onClick = { onEvent(DeleteAllDataViewModel.UiEvent.DeleteAllDataConfirmed) }
            ) {
                Text(text = stringResource(R.string.delete_all_data_confirm))
            }
        },
        dismissButton = {
            TextButton(onClick = { onEvent(DeleteAllDataViewModel.UiEvent.DeleteAllDataDismissed) }) {
                Text(text = stringResource(R.string.cancel))
            }
        }
    )
}

@VisibleForTesting
@PreviewPhone
@Composable
internal fun DeleteAllDataScreenPreview(
    @PreviewParameter(DeleteAllDataPreviewConfigProvider::class)
    config: SettingsPreviewConfig<DeleteAllDataViewModel.UiState>
) {
    VisitasTheme {
        AppScaffold(
            uiState = previewMainActivityUiState,
            currentDestination = AppDestination.SettingsDeleteAllData,
            onEvent = {},
            onNavigateToTab = {},
            onNavigate = {},
            topNavigationActions = topNavigationActions(onNavigateUp = {})
        ) {
            DeleteAllDataContent(uiState = config.uiState, onEvent = {})
        }
    }
}
