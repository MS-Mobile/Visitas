package com.msmobile.visitas.settings

import android.net.Uri
import com.msmobile.visitas.util.BackupHandler
import com.msmobile.visitas.util.DispatcherProvider
import com.msmobile.visitas.util.MainDispatcherRule
import junit.framework.TestCase.assertEquals
import junit.framework.TestCase.assertFalse
import junit.framework.TestCase.assertNull
import org.junit.Rule
import org.junit.Test
import org.mockito.kotlin.any
import org.mockito.kotlin.doReturn
import org.mockito.kotlin.mock

class BackupSettingsViewModelTest {
    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    @Test
    fun `CreateBackup offers the created file for sharing`() {
        // Arrange
        val fileUri = mock<Uri>()
        val viewModel = createViewModel(createResult = Result.success(fileUri))

        // Act
        viewModel.onEvent(BackupSettingsViewModel.UiEvent.CreateBackup(SUCCESS, FAILURE))

        // Assert
        assertEquals(
            BackupSettingsViewModel.BackupResult.BackupCreationSuccess(SUCCESS, fileUri),
            viewModel.uiState.value.backupResult
        )
        assertFalse(viewModel.uiState.value.isLoading)
    }

    @Test
    fun `CreateBackup reports a failure`() {
        // Arrange
        val viewModel = createViewModel(createResult = Result.failure(IllegalStateException("disk")))

        // Act
        viewModel.onEvent(BackupSettingsViewModel.UiEvent.CreateBackup(SUCCESS, FAILURE))

        // Assert
        assertEquals(
            BackupSettingsViewModel.BackupResult.RestoreFailure(FAILURE),
            viewModel.uiState.value.backupResult
        )
    }

    @Test
    fun `RestoreBackup reports success`() {
        // Arrange
        val viewModel = createViewModel(restoreResult = Result.success(Unit))

        // Act
        viewModel.onEvent(BackupSettingsViewModel.UiEvent.RestoreBackup(mock(), SUCCESS, FAILURE))

        // Assert
        assertEquals(
            BackupSettingsViewModel.BackupResult.RestoreSuccess(SUCCESS),
            viewModel.uiState.value.backupResult
        )
        assertFalse(viewModel.uiState.value.isLoading)
    }

    @Test
    fun `BackupResultAcknowledged clears the result`() {
        // Arrange
        val viewModel = createViewModel(restoreResult = Result.success(Unit))
        viewModel.onEvent(BackupSettingsViewModel.UiEvent.RestoreBackup(mock(), SUCCESS, FAILURE))

        // Act
        viewModel.onEvent(BackupSettingsViewModel.UiEvent.BackupResultAcknowledged)

        // Assert
        assertNull(viewModel.uiState.value.backupResult)
    }

    private fun createViewModel(
        createResult: Result<Uri> = Result.failure(IllegalStateException("not stubbed")),
        restoreResult: Result<Unit> = Result.failure(IllegalStateException("not stubbed"))
    ): BackupSettingsViewModel {
        val backupHandler = mock<BackupHandler> {
            onBlocking { createBackupFile() } doReturn createResult
            onBlocking { restoreBackup(any()) } doReturn restoreResult
        }
        return BackupSettingsViewModel(
            backupHandler = backupHandler,
            dispatchers = DispatcherProvider(io = mainDispatcherRule.dispatcher)
        )
    }

    private companion object {
        const val SUCCESS = "done"
        const val FAILURE = "failed"
    }
}
