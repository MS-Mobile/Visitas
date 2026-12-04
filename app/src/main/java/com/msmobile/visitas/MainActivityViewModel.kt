package com.msmobile.visitas

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.msmobile.visitas.navigation.AppDestination
import com.msmobile.visitas.privacy.PrivacyPreferences
import com.msmobile.visitas.util.DispatcherProvider
import com.msmobile.visitas.util.IntentState
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

typealias OnIntentStateHandled = () -> Unit

@HiltViewModel
class MainActivityViewModel
@Inject constructor(
    private val privacyPreferences: PrivacyPreferences,
    private val dispatchers: DispatcherProvider
) : ViewModel() {
    private val _uiState = MutableStateFlow(
        UiState(
            intentState = IntentState.None,
            eventState = UiEventState.Idle
        )
    )
    val uiState: StateFlow<UiState> = _uiState

    init {
        privacyPreferences.settings
            .map { it.hasSeenPrivacyNotice }
            .distinctUntilChanged()
            .onEach { seen ->
                newState {
                    // Once dismissed here, a stale "unseen" emission must not bring it back.
                    if (privacyNotice == PrivacyNoticeState.Seen) this
                    else copy(privacyNotice = if (seen) PrivacyNoticeState.Seen else PrivacyNoticeState.Unseen)
                }
            }
            .flowOn(dispatchers.io)
            .launchIn(viewModelScope)
    }

    fun onEvent(uiEvent: UiEvent) {
        when (uiEvent) {
            is UiEvent.FabClicked -> fabClicked(uiEvent.currentDestination)
            is UiEvent.FabClickHandled -> fabClickHandled()
            is UiEvent.NetworkStatusChangeAcknowledged -> networkStatusChangeAcknowledged()
            is UiEvent.IntentStateChanged -> intentStateChanged(uiEvent.intentState)
            is UiEvent.IntentStateHandled -> intentStateHandled()
            is UiEvent.PrivacyNoticeDismissed -> privacyNoticeDismissed()
        }
    }

    private fun privacyNoticeDismissed() {
        newState { copy(privacyNotice = PrivacyNoticeState.Seen) }
        viewModelScope.launch(dispatchers.io) { privacyPreferences.markPrivacyNoticeSeen() }
    }

    private fun intentStateChanged(intentState: IntentState) {
        newState {
            copy(intentState = intentState)
        }
    }

    private fun intentStateHandled() {
        newState {
            copy(intentState = IntentState.None)
        }
    }

    private fun networkStatusChangeAcknowledged() {
        newState {
            copy(eventState = UiEventState.Idle)
        }
    }

    private fun fabClicked(currentDestination: AppDestination) {
        newState {
            val fabDestination = currentDestination.asFabDestination
            copy(eventState = UiEventState.HandleFabClick(fabDestination))
        }
    }

    private fun fabClickHandled() {
        newState {
            copy(eventState = UiEventState.Idle)
        }
    }

    private fun newState(value: UiState.() -> UiState) {
        _uiState.update(value)
    }

    private val AppDestination.asFabDestination: AppDestination
        get() {
            return when (this) {
                is AppDestination.VisitList -> AppDestination.VisitDetail()
                is AppDestination.ConversationList -> AppDestination.ConversationDetail()
                else -> this
            }
        }

    sealed class UiEvent {
        data class FabClicked(val currentDestination: AppDestination) : UiEvent()
        data object FabClickHandled : UiEvent()
        data object NetworkStatusChangeAcknowledged : UiEvent()
        data class IntentStateChanged(val intentState: IntentState) : UiEvent()
        data object IntentStateHandled : UiEvent()
        data object PrivacyNoticeDismissed : UiEvent()
    }

    sealed class UiEventState {
        data object Idle : UiEventState()

        data class HandleFabClick(
            val fabDestination: AppDestination
        ) : UiEventState()
    }

    enum class PrivacyNoticeState { Unknown, Unseen, Seen }

    data class UiState(
        val intentState: IntentState,
        val eventState: UiEventState,
        val privacyNotice: PrivacyNoticeState = PrivacyNoticeState.Unknown
    )
}