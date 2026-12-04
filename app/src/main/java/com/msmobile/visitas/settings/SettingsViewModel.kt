package com.msmobile.visitas.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.msmobile.visitas.preference.PreferenceRepository
import com.msmobile.visitas.preference.preferredCalendar
import com.msmobile.visitas.privacy.PrivacyPreferences
import com.msmobile.visitas.util.AppVersionProvider
import com.msmobile.visitas.util.CalendarEventManager
import com.msmobile.visitas.util.CalendarInfo
import com.msmobile.visitas.util.DispatcherProvider
import com.msmobile.visitas.util.resolvePreferred
import com.msmobile.visitas.visit.VisitMapEngineOption
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.update
import javax.inject.Inject

/**
 * The Settings hub: one summary per sub-screen. Summaries follow the stored values rather than read
 * them once, so they are current when the user comes back from a sub-screen or restores a backup.
 */
@HiltViewModel
class SettingsViewModel @Inject constructor(
    preferenceRepository: PreferenceRepository,
    privacyPreferences: PrivacyPreferences,
    private val calendarEventManager: CalendarEventManager,
    appVersionProvider: AppVersionProvider,
    dispatchers: DispatcherProvider
) : ViewModel() {

    private val _uiState = MutableStateFlow(
        UiState(versionName = "${appVersionProvider.getVersionName()}+${appVersionProvider.getVersionCode()}")
    )
    val uiState: StateFlow<UiState> = _uiState

    init {
        privacyPreferences.settings
            .onEach { privacy ->
                _uiState.update {
                    it.copy(
                        privacyOptionsOn = listOf(
                            privacy.crashReportingEnabled,
                            privacy.addressLookupEnabled,
                            privacy.onlineMapEnabled
                        ).count { enabled -> enabled }
                    )
                }
            }
            .flowOn(dispatchers.io)
            .launchIn(viewModelScope)
        preferenceRepository.observe()
            .onEach { preference ->
                // Read-only: clearing a stored calendar that no longer exists is the Calendar
                // screen's job.
                val calendar = if (preference.addVisitsToCalendar) {
                    calendarEventManager.selectableCalendars().resolvePreferred(preference.preferredCalendar)
                } else {
                    null
                }
                _uiState.update {
                    it.copy(
                        mapEngine = preference.visitMapEngineOption,
                        addVisitsToCalendar = preference.addVisitsToCalendar,
                        calendar = calendar
                    )
                }
            }
            .flowOn(dispatchers.io)
            .launchIn(viewModelScope)
    }

    data class UiState(
        val versionName: String = "",
        val privacyOptionsOn: Int = PRIVACY_OPTION_COUNT,
        val mapEngine: VisitMapEngineOption = VisitMapEngineOption.MapLibre,
        val addVisitsToCalendar: Boolean = false,
        /** The calendar visits go to; null while the setting is off or no calendar is available. */
        val calendar: CalendarInfo? = null
    )

    companion object {
        /** Crash reporting, address lookup and online map. */
        const val PRIVACY_OPTION_COUNT = 3
    }
}
