package com.msmobile.visitas.settings

import com.msmobile.visitas.preference.Preference
import com.msmobile.visitas.preference.PreferenceRepository
import com.msmobile.visitas.util.DispatcherProvider
import com.msmobile.visitas.util.MainDispatcherRule
import com.msmobile.visitas.util.MockReferenceHolder
import com.msmobile.visitas.visit.VisitListDateFilterOption
import com.msmobile.visitas.visit.VisitListDistanceFilterOption
import com.msmobile.visitas.visit.VisitMapEngineOption
import junit.framework.TestCase.assertEquals
import org.junit.Rule
import org.junit.Test
import org.mockito.kotlin.any
import org.mockito.kotlin.doSuspendableAnswer
import org.mockito.kotlin.mock

class MapSettingsViewModelTest {
    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    @Test
    fun `onEvent with ViewCreated loads map engine from saved preference`() {
        val viewModel = createViewModel(savedMapEngine = VisitMapEngineOption.Leaflet)

        viewModel.onEvent(MapSettingsViewModel.UiEvent.ViewCreated)

        assertEquals(VisitMapEngineOption.Leaflet, viewModel.uiState.value.selectedMapEngine)
    }

    @Test
    fun `onEvent with MapEngineSelected updates state to selected engine`() {
        val viewModel = createViewModel()

        viewModel.onEvent(MapSettingsViewModel.UiEvent.MapEngineSelected(VisitMapEngineOption.Leaflet))

        assertEquals(VisitMapEngineOption.Leaflet, viewModel.uiState.value.selectedMapEngine)
    }

    @Test
    fun `onEvent with MapEngineSelected saves preference to repository`() {
        val savedPreferenceRef = MockReferenceHolder<Preference>()
        val viewModel = createViewModel(savedPreferenceRef = savedPreferenceRef)

        viewModel.onEvent(MapSettingsViewModel.UiEvent.MapEngineSelected(VisitMapEngineOption.Leaflet))

        assertEquals(VisitMapEngineOption.Leaflet, savedPreferenceRef.value?.visitMapEngineOption)
    }

    private fun createViewModel(
        savedMapEngine: VisitMapEngineOption = VisitMapEngineOption.MapLibre,
        savedPreferenceRef: MockReferenceHolder<Preference>? = null
    ): MapSettingsViewModel {
        // Stateful: each update applies to the row the previous one left, like the real repository.
        var storedPreference = Preference(
            visitListDateFilterOption = VisitListDateFilterOption.All,
            visitListDistanceFilterOption = VisitListDistanceFilterOption.All,
            visitMapEngineOption = savedMapEngine
        )
        val preferenceRepository = mock<PreferenceRepository> {
            on { get() } doSuspendableAnswer { storedPreference }
            on { update(any()) } doSuspendableAnswer { invocation ->
                storedPreference = invocation.getArgument<(Preference) -> Preference>(0)(storedPreference)
                savedPreferenceRef?.value = storedPreference
            }
        }
        return MapSettingsViewModel(
            preferenceRepository = preferenceRepository,
            dispatchers = DispatcherProvider(io = mainDispatcherRule.dispatcher)
        )
    }
}
