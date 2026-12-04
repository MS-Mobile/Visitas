package com.msmobile.visitas.settings

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.ActivityResultLauncher
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.VisibleForTesting
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.PreviewParameter
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.msmobile.visitas.AppScaffold
import com.msmobile.visitas.R
import com.msmobile.visitas.extension.showShareIntent
import com.msmobile.visitas.navigation.AppDestination
import com.msmobile.visitas.ui.theme.PreviewPhone
import com.msmobile.visitas.ui.theme.VisitasTheme
import com.msmobile.visitas.util.scaffold.AppScaffoldState
import com.msmobile.visitas.util.scaffold.topNavigationActions
import com.msmobile.visitas.util.snackbarPadding

private const val BACKUP_MIME_TYPE = "application/octet-stream"

@Composable
fun BackupSettingsScreen(
    onNavigateUp: () -> Unit,
    appScaffoldState: AppScaffoldState,
    viewModel: BackupSettingsViewModel = hiltViewModel()
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    SettingsChrome(appScaffoldState = appScaffoldState, onNavigateUp = onNavigateUp)
    BackupSettingsContent(uiState = uiState, onEvent = viewModel::onEvent)
}

@Composable
private fun BackupSettingsContent(
    uiState: BackupSettingsViewModel.UiState,
    onEvent: (BackupSettingsViewModel.UiEvent) -> Unit
) {
    val context = LocalContext.current
    val createBackupSuccessMessage = stringResource(R.string.create_backup_success)
    val createBackupFailureMessage = stringResource(R.string.create_backup_failure)
    val restoreBackupLauncher = rememberRestoreBackupLauncher(onEvent)

    val backupResult =
        uiState.backupResult as? BackupSettingsViewModel.BackupResult.BackupCreationSuccess
    val shareUri = backupResult?.shareFileUri
    LaunchedEffect(shareUri) {
        if (shareUri == null) return@LaunchedEffect
        context.showShareIntent(shareUri, BACKUP_MIME_TYPE)
    }

    Box(modifier = Modifier.fillMaxSize()) {
        SettingsSubScreenColumn {
            OutlinedButton(
                modifier = Modifier.fillMaxWidth(),
                onClick = {
                    onEvent(
                        BackupSettingsViewModel.UiEvent.CreateBackup(
                            successMessage = createBackupSuccessMessage,
                            errorMessage = createBackupFailureMessage
                        )
                    )
                }
            ) {
                Text(text = stringResource(R.string.create_backup))
            }

            Spacer(modifier = Modifier.height(8.dp))

            OutlinedButton(
                modifier = Modifier.fillMaxWidth(),
                onClick = {
                    restoreBackupLauncher.launch(arrayOf(BACKUP_MIME_TYPE))
                }
            ) {
                Text(text = stringResource(R.string.restore_backup))
            }

            if (uiState.isLoading) {
                Spacer(modifier = Modifier.height(16.dp))
                CircularProgressIndicator()
            }
        }

        Box(modifier = Modifier.padding(horizontal = settingsContentPadding)) {
            when (uiState.backupResult) {
                is BackupSettingsViewModel.BackupResult.RestoreFailure -> {
                    SettingsSnackbar(
                        modifier = Modifier.snackbarPadding(),
                        message = uiState.backupResult.message
                    )
                }

                is BackupSettingsViewModel.BackupResult.RestoreSuccess -> {
                    SettingsSnackbar(
                        modifier = Modifier.snackbarPadding(),
                        message = uiState.backupResult.message
                    )
                }

                is BackupSettingsViewModel.BackupResult.BackupCreationSuccess,
                null -> {
                    // Do nothing
                }
            }
        }
    }
}

@Composable
private fun rememberRestoreBackupLauncher(
    onEvent: (BackupSettingsViewModel.UiEvent) -> Unit
): ActivityResultLauncher<Array<String>> {
    val restoreBackupSuccessMessage = stringResource(R.string.restore_backup_success)
    val restoreBackupFailureMessage = stringResource(R.string.restore_backup_failure)
    return rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        uri?.let {
            onEvent(
                BackupSettingsViewModel.UiEvent.RestoreBackup(
                    fileUri = uri,
                    successMessage = restoreBackupSuccessMessage,
                    errorMessage = restoreBackupFailureMessage
                )
            )
        }
    }
}

@VisibleForTesting
@PreviewPhone
@Composable
internal fun BackupSettingsScreenPreview(
    @PreviewParameter(BackupSettingsPreviewConfigProvider::class)
    config: SettingsPreviewConfig<BackupSettingsViewModel.UiState>
) {
    VisitasTheme {
        AppScaffold(
            uiState = previewMainActivityUiState,
            currentDestination = AppDestination.SettingsBackup,
            onEvent = {},
            onNavigateToTab = {},
            onNavigate = {},
            topNavigationActions = topNavigationActions(onNavigateUp = {})
        ) {
            BackupSettingsContent(uiState = config.uiState, onEvent = {})
        }
    }
}
