package com.msmobile.visitas.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.msmobile.visitas.privacy.DataCounts
import com.msmobile.visitas.privacy.DeleteAllDataOutcome
import com.msmobile.visitas.privacy.DeleteAllDataUseCase
import com.msmobile.visitas.util.DispatcherProvider
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import javax.inject.Inject

@HiltViewModel
class DeleteAllDataViewModel @Inject constructor(
    private val dispatchers: DispatcherProvider,
    private val deleteAllData: DeleteAllDataUseCase
) : ViewModel() {

    private val _uiState = MutableStateFlow(UiState())
    val uiState: StateFlow<UiState> = _uiState

    fun onEvent(event: UiEvent) {
        when (event) {
            is UiEvent.DeleteAllDataClicked -> deleteAllDataClicked()
            is UiEvent.DeleteAllDataConfirmed -> deleteAllDataConfirmed()
            is UiEvent.DeleteAllDataDismissed -> deleteAllDataStateCleared()
            is UiEvent.DeleteAllDataResultAcknowledged -> deleteAllDataResultAcknowledged()
        }
    }

    private fun deleteAllDataClicked() {
        viewModelScope.launch(dispatchers.io) {
            val counts = deleteAllData.counts()
            _uiState.update { it.copy(deleteAllDataState = DeleteAllDataState.Confirming(counts)) }
        }
    }

    private fun deleteAllDataConfirmed() {
        _uiState.update { it.copy(deleteAllDataState = DeleteAllDataState.Deleting) }
        viewModelScope.launch(dispatchers.io) {
            // Leaving the Delete all data screen mid-delete must not cancel it halfway: calendar
            // events would be gone while the rows they belong to stay.
            val result = withContext(NonCancellable) { deleteAllData() }
            val deleteAllDataState = result.fold(
                onSuccess = { outcome ->
                    when (outcome) {
                        DeleteAllDataOutcome.Deleted -> DeleteAllDataState.Deleted
                        is DeleteAllDataOutcome.DeletedCalendarEventsLeft ->
                            DeleteAllDataState.DeletedCalendarEventsLeft(outcome.count)
                    }
                },
                onFailure = { DeleteAllDataState.Failed }
            )
            _uiState.update { it.copy(deleteAllDataState = deleteAllDataState) }
        }
    }

    private fun deleteAllDataStateCleared() {
        _uiState.update { it.copy(deleteAllDataState = DeleteAllDataState.Hidden) }
    }

    // Only a shown result is acknowledged: a late acknowledgement must not close a confirmation
    // (or hide a deletion in progress) that was opened after the result snackbar.
    private fun deleteAllDataResultAcknowledged() {
        _uiState.update {
            when (it.deleteAllDataState) {
                DeleteAllDataState.Deleted,
                is DeleteAllDataState.DeletedCalendarEventsLeft,
                DeleteAllDataState.Failed -> it.copy(deleteAllDataState = DeleteAllDataState.Hidden)

                is DeleteAllDataState.Confirming,
                DeleteAllDataState.Deleting,
                DeleteAllDataState.Hidden -> it
            }
        }
    }

    sealed class UiEvent {
        data object DeleteAllDataClicked : UiEvent()
        data object DeleteAllDataConfirmed : UiEvent()
        data object DeleteAllDataDismissed : UiEvent()
        data object DeleteAllDataResultAcknowledged : UiEvent()
    }

    sealed class DeleteAllDataState {
        data object Hidden : DeleteAllDataState()
        data class Confirming(val counts: DataCounts) : DeleteAllDataState()
        data object Deleting : DeleteAllDataState()
        data object Deleted : DeleteAllDataState()
        data class DeletedCalendarEventsLeft(val count: Int) : DeleteAllDataState()
        data object Failed : DeleteAllDataState()
    }

    data class UiState(
        val deleteAllDataState: DeleteAllDataState = DeleteAllDataState.Hidden
    )
}
