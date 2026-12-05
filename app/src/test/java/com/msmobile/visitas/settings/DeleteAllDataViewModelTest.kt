package com.msmobile.visitas.settings

import com.msmobile.visitas.privacy.DataCounts
import com.msmobile.visitas.privacy.DeleteAllDataOutcome
import com.msmobile.visitas.privacy.DeleteAllDataUseCase
import com.msmobile.visitas.util.DispatcherProvider
import com.msmobile.visitas.util.MainDispatcherRule
import junit.framework.TestCase.assertEquals
import org.junit.Rule
import org.junit.Test
import org.mockito.kotlin.doReturn
import org.mockito.kotlin.mock

class DeleteAllDataViewModelTest {
    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    @Test
    fun `DeleteAllDataClicked asks for confirmation with the counts`() {
        // Arrange
        val viewModel = createViewModel(dataCounts = DataCounts(visits = 4, householders = 3, conversations = 2))

        // Act
        viewModel.onEvent(DeleteAllDataViewModel.UiEvent.DeleteAllDataClicked)

        // Assert
        assertEquals(
            DeleteAllDataViewModel.DeleteAllDataState.Confirming(DataCounts(4, 3, 2)),
            viewModel.uiState.value.deleteAllDataState
        )
    }

    @Test
    fun `DeleteAllDataConfirmed ends in Deleted on success`() {
        // Arrange
        val viewModel = createViewModel()
        viewModel.onEvent(DeleteAllDataViewModel.UiEvent.DeleteAllDataClicked)

        // Act
        viewModel.onEvent(DeleteAllDataViewModel.UiEvent.DeleteAllDataConfirmed)

        // Assert
        assertEquals(DeleteAllDataViewModel.DeleteAllDataState.Deleted, viewModel.uiState.value.deleteAllDataState)
    }

    @Test
    fun `DeleteAllDataConfirmed ends in Failed when deletion fails`() {
        // Arrange
        val viewModel = createViewModel(deleteResult = Result.failure(IllegalStateException("db")))
        viewModel.onEvent(DeleteAllDataViewModel.UiEvent.DeleteAllDataClicked)

        // Act
        viewModel.onEvent(DeleteAllDataViewModel.UiEvent.DeleteAllDataConfirmed)

        // Assert
        assertEquals(DeleteAllDataViewModel.DeleteAllDataState.Failed, viewModel.uiState.value.deleteAllDataState)
    }

    @Test
    fun `DeleteAllDataConfirmed reports the calendar events that could not be removed`() {
        // Arrange
        val viewModel = createViewModel(
            deleteResult = Result.success(DeleteAllDataOutcome.DeletedCalendarEventsLeft(3))
        )
        viewModel.onEvent(DeleteAllDataViewModel.UiEvent.DeleteAllDataClicked)

        // Act
        viewModel.onEvent(DeleteAllDataViewModel.UiEvent.DeleteAllDataConfirmed)

        // Assert
        assertEquals(
            DeleteAllDataViewModel.DeleteAllDataState.DeletedCalendarEventsLeft(3),
            viewModel.uiState.value.deleteAllDataState
        )
    }

    @Test
    fun `DeleteAllDataResultAcknowledged clears the calendar events left result`() {
        // Arrange
        val viewModel = createViewModel(
            deleteResult = Result.success(DeleteAllDataOutcome.DeletedCalendarEventsLeft(3))
        )
        viewModel.onEvent(DeleteAllDataViewModel.UiEvent.DeleteAllDataClicked)
        viewModel.onEvent(DeleteAllDataViewModel.UiEvent.DeleteAllDataConfirmed)

        // Act
        viewModel.onEvent(DeleteAllDataViewModel.UiEvent.DeleteAllDataResultAcknowledged)

        // Assert
        assertEquals(DeleteAllDataViewModel.DeleteAllDataState.Hidden, viewModel.uiState.value.deleteAllDataState)
    }

    @Test
    fun `DeleteAllDataDismissed closes the confirmation`() {
        // Arrange
        val viewModel = createViewModel()
        viewModel.onEvent(DeleteAllDataViewModel.UiEvent.DeleteAllDataClicked)

        // Act
        viewModel.onEvent(DeleteAllDataViewModel.UiEvent.DeleteAllDataDismissed)

        // Assert
        assertEquals(DeleteAllDataViewModel.DeleteAllDataState.Hidden, viewModel.uiState.value.deleteAllDataState)
    }

    @Test
    fun `DeleteAllDataResultAcknowledged clears the Deleted result`() {
        // Arrange
        val viewModel = createViewModel()
        viewModel.onEvent(DeleteAllDataViewModel.UiEvent.DeleteAllDataClicked)
        viewModel.onEvent(DeleteAllDataViewModel.UiEvent.DeleteAllDataConfirmed)

        // Act
        viewModel.onEvent(DeleteAllDataViewModel.UiEvent.DeleteAllDataResultAcknowledged)

        // Assert
        assertEquals(DeleteAllDataViewModel.DeleteAllDataState.Hidden, viewModel.uiState.value.deleteAllDataState)
    }

    @Test
    fun `DeleteAllDataResultAcknowledged leaves an open confirmation in place`() {
        // Arrange
        val viewModel = createViewModel(dataCounts = DataCounts(visits = 4, householders = 3, conversations = 2))
        viewModel.onEvent(DeleteAllDataViewModel.UiEvent.DeleteAllDataClicked)

        // Act
        viewModel.onEvent(DeleteAllDataViewModel.UiEvent.DeleteAllDataResultAcknowledged)

        // Assert
        assertEquals(
            DeleteAllDataViewModel.DeleteAllDataState.Confirming(DataCounts(4, 3, 2)),
            viewModel.uiState.value.deleteAllDataState
        )
    }

    private fun createViewModel(
        dataCounts: DataCounts = DataCounts(0, 0, 0),
        deleteResult: Result<DeleteAllDataOutcome> = Result.success(DeleteAllDataOutcome.Deleted)
    ): DeleteAllDataViewModel {
        val deleteAllData = mock<DeleteAllDataUseCase> {
            onBlocking { counts() } doReturn dataCounts
            onBlocking { invoke() } doReturn deleteResult
        }
        return DeleteAllDataViewModel(
            dispatchers = DispatcherProvider(io = mainDispatcherRule.dispatcher),
            deleteAllData = deleteAllData
        )
    }
}
