package com.msmobile.visitas.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.msmobile.visitas.preference.PreferenceRepository
import com.msmobile.visitas.util.DispatcherProvider
import com.msmobile.visitas.visit.VisitMapEngineOption
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class MapSettingsViewModel @Inject constructor(
    private val preferenceRepository: PreferenceRepository,
    private val dispatchers: DispatcherProvider
) : ViewModel() {

    private val _uiState = MutableStateFlow(UiState())
    val uiState: StateFlow<UiState> = _uiState

    fun onEvent(event: UiEvent) {
        when (event) {
            is UiEvent.ViewCreated -> viewCreated()
            is UiEvent.MapEngineSelected -> mapEngineSelected(event.engine)
        }
    }

    private fun viewCreated() {
        viewModelScope.launch(dispatchers.io) {
            val preference = preferenceRepository.get()
            _uiState.update { it.copy(selectedMapEngine = preference.visitMapEngineOption) }
        }
    }

    private fun mapEngineSelected(engine: VisitMapEngineOption) {
        viewModelScope.launch(dispatchers.io) {
            preferenceRepository.update { it.copy(visitMapEngineOption = engine) }
        }
        _uiState.update { it.copy(selectedMapEngine = engine) }
    }

    sealed class UiEvent {
        data object ViewCreated : UiEvent()
        data class MapEngineSelected(val engine: VisitMapEngineOption) : UiEvent()
    }

    data class UiState(
        val selectedMapEngine: VisitMapEngineOption = VisitMapEngineOption.MapLibre
    )
}
