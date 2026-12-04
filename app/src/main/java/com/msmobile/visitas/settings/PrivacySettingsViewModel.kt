package com.msmobile.visitas.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.msmobile.visitas.privacy.PrivacyPreferences
import com.msmobile.visitas.util.DispatcherProvider
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class PrivacySettingsViewModel @Inject constructor(
    private val dispatchers: DispatcherProvider,
    private val privacyPreferences: PrivacyPreferences
) : ViewModel() {

    private val _uiState = MutableStateFlow(UiState())
    val uiState: StateFlow<UiState> = _uiState

    init {
        // Followed rather than read once, so the switches show a restored backup's choices.
        privacyPreferences.settings
            .onEach { privacy ->
                _uiState.update {
                    it.copy(
                        crashReportingEnabled = privacy.crashReportingEnabled,
                        addressLookupEnabled = privacy.addressLookupEnabled,
                        onlineMapEnabled = privacy.onlineMapEnabled
                    )
                }
            }
            .flowOn(dispatchers.io)
            .launchIn(viewModelScope)
    }

    fun onEvent(event: UiEvent) {
        when (event) {
            is UiEvent.CrashReportingToggled -> crashReportingToggled(event.enabled)
            is UiEvent.AddressLookupToggled -> addressLookupToggled(event.enabled)
            is UiEvent.OnlineMapToggled -> onlineMapToggled(event.enabled)
        }
    }

    private fun crashReportingToggled(enabled: Boolean) {
        viewModelScope.launch(dispatchers.io) { privacyPreferences.setCrashReportingEnabled(enabled) }
        _uiState.update { it.copy(crashReportingEnabled = enabled) }
    }

    private fun addressLookupToggled(enabled: Boolean) {
        viewModelScope.launch(dispatchers.io) { privacyPreferences.setAddressLookupEnabled(enabled) }
        _uiState.update { it.copy(addressLookupEnabled = enabled) }
    }

    private fun onlineMapToggled(enabled: Boolean) {
        viewModelScope.launch(dispatchers.io) { privacyPreferences.setOnlineMapEnabled(enabled) }
        _uiState.update { it.copy(onlineMapEnabled = enabled) }
    }

    sealed class UiEvent {
        data class CrashReportingToggled(val enabled: Boolean) : UiEvent()
        data class AddressLookupToggled(val enabled: Boolean) : UiEvent()
        data class OnlineMapToggled(val enabled: Boolean) : UiEvent()
    }

    data class UiState(
        val crashReportingEnabled: Boolean = true,
        val addressLookupEnabled: Boolean = true,
        val onlineMapEnabled: Boolean = true
    )
}
