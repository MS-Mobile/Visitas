package com.msmobile.visitas.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.msmobile.visitas.preference.DEFAULT_BIBLE_STUDY_DURATION_MILLIS
import com.msmobile.visitas.preference.DEFAULT_RETURN_VISIT_DURATION_MILLIS
import com.msmobile.visitas.preference.PreferenceRepository
import com.msmobile.visitas.preference.preferredCalendar
import com.msmobile.visitas.preference.withPreferredCalendar
import com.msmobile.visitas.util.CalendarEventManager
import com.msmobile.visitas.util.CalendarIdentity
import com.msmobile.visitas.util.CalendarInfo
import com.msmobile.visitas.util.DispatcherProvider
import com.msmobile.visitas.util.identity
import com.msmobile.visitas.util.resolvePreferred
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class CalendarSettingsViewModel @Inject constructor(
    private val preferenceRepository: PreferenceRepository,
    private val calendarEventManager: CalendarEventManager,
    private val dispatchers: DispatcherProvider
) : ViewModel() {

    private val _uiState = MutableStateFlow(UiState())
    val uiState: StateFlow<UiState> = _uiState

    fun onEvent(event: UiEvent) {
        when (event) {
            is UiEvent.ViewCreated -> viewCreated()
            is UiEvent.AddVisitsToCalendarToggled -> addVisitsToCalendarToggled(event.enabled)
            is UiEvent.CalendarSelected -> calendarSelected(event.calendar)
            is UiEvent.ReturnVisitDurationSelected -> returnVisitDurationSelected(event.durationMillis)
            is UiEvent.BibleStudyDurationSelected -> bibleStudyDurationSelected(event.durationMillis)
            is UiEvent.CalendarRationaleAccepted -> calendarRationaleAccepted()
            is UiEvent.CalendarRationaleDismissed -> calendarRationaleDismissed()
            is UiEvent.CalendarPermissionGranted -> calendarPermissionGranted()
            is UiEvent.CalendarPermissionDenied -> calendarPermissionDenied()
        }
    }

    private fun viewCreated() {
        viewModelScope.launch(dispatchers.io) {
            val preference = preferenceRepository.get()
            _uiState.update {
                it.copy(
                    addVisitsToCalendar = preference.addVisitsToCalendar,
                    preferredCalendar = preference.preferredCalendar,
                    returnVisitDurationMillis = preference.returnVisitDurationMillis,
                    bibleStudyDurationMillis = preference.bibleStudyDurationMillis
                )
            }
            loadAvailableCalendars()
        }
    }

    /**
     * Loads the calendars the dropdown offers, and drops a stored choice that no longer resolves —
     * the calendar was deleted, or its account was removed. Clearing it here rather than on the
     * write path keeps saving a visit free of preference writes; the write path falls back on its
     * own.
     *
     * This runs whenever calendar permission is granted, not only while the checkbox is on, so the
     * dropdown can be populated even while it is disabled.
     */
    private suspend fun loadAvailableCalendars() {
        // Without permission nothing is known about the calendars, so the stored one is not stale.
        if (!calendarEventManager.hasCalendarPermission()) return
        val calendars = calendarEventManager.selectableCalendars()
        val stored = preferenceRepository.get().preferredCalendar
        val isStale = stored != null && calendars.none { it.identity == stored }
        if (isStale) {
            // Only clear the calendar that was found stale, not one chosen in the meantime.
            preferenceRepository.update { preference ->
                if (preference.preferredCalendar == stored) preference.withPreferredCalendar(null) else preference
            }
        }
        _uiState.update {
            it.copy(
                availableCalendars = calendars,
                preferredCalendar = if (isStale) null else stored
            )
        }
    }

    private fun calendarSelected(calendar: CalendarInfo) {
        val identity = calendar.identity
        viewModelScope.launch(dispatchers.io) {
            preferenceRepository.update { it.withPreferredCalendar(identity) }
        }
        _uiState.update { it.copy(preferredCalendar = identity) }
    }

    private fun returnVisitDurationSelected(durationMillis: Long) {
        viewModelScope.launch(dispatchers.io) {
            preferenceRepository.update { it.copy(returnVisitDurationMillis = durationMillis) }
        }
        _uiState.update { it.copy(returnVisitDurationMillis = durationMillis) }
    }

    private fun bibleStudyDurationSelected(durationMillis: Long) {
        viewModelScope.launch(dispatchers.io) {
            preferenceRepository.update { it.copy(bibleStudyDurationMillis = durationMillis) }
        }
        _uiState.update { it.copy(bibleStudyDurationMillis = durationMillis) }
    }

    /**
     * Turning the setting on needs calendar permission, so an ungranted permission routes through
     * the rationale sheet first and only persists once the system prompt is granted. Turning it off
     * needs no permission and is persisted immediately; calendar events already created are left in
     * place so re-enabling keeps updating them.
     */
    private fun addVisitsToCalendarToggled(enabled: Boolean) {
        if (!enabled) {
            saveAddVisitsToCalendar(enabled = false)
            return
        }
        if (calendarEventManager.hasCalendarPermission()) {
            saveAddVisitsToCalendar(enabled = true)
            return
        }
        _uiState.update { it.copy(showCalendarRationale = true) }
    }

    private fun calendarRationaleAccepted() {
        _uiState.update {
            it.copy(
                showCalendarRationale = false,
                showCalendarPermissionDialog = true
            )
        }
    }

    private fun calendarRationaleDismissed() {
        _uiState.update {
            it.copy(
                showCalendarRationale = false,
                showCalendarPermissionDialog = false
            )
        }
    }

    private fun calendarPermissionGranted() {
        _uiState.update {
            it.copy(showCalendarPermissionDialog = false, addVisitsToCalendar = true)
        }
        // One coroutine, ordered: enabling the setting must land before the calendar load, which
        // does its own read-modify-write of the same row. Two coroutines here would both read the
        // pre-write preference and the second write would silently revert the first.
        viewModelScope.launch(dispatchers.io) {
            persistAddVisitsToCalendar(enabled = true)
            loadAvailableCalendars()
        }
    }

    private fun calendarPermissionDenied() {
        // The checkbox stays off: without permission there is nothing to write events to.
        _uiState.update { it.copy(showCalendarPermissionDialog = false) }
    }

    private fun saveAddVisitsToCalendar(enabled: Boolean) {
        viewModelScope.launch(dispatchers.io) { persistAddVisitsToCalendar(enabled) }
        _uiState.update { it.copy(addVisitsToCalendar = enabled) }
    }

    private suspend fun persistAddVisitsToCalendar(enabled: Boolean) {
        preferenceRepository.update { it.copy(addVisitsToCalendar = enabled) }
    }

    sealed class UiEvent {
        data object ViewCreated : UiEvent()
        data class AddVisitsToCalendarToggled(val enabled: Boolean) : UiEvent()
        data class CalendarSelected(val calendar: CalendarInfo) : UiEvent()
        data class ReturnVisitDurationSelected(val durationMillis: Long) : UiEvent()
        data class BibleStudyDurationSelected(val durationMillis: Long) : UiEvent()
        data object CalendarRationaleAccepted : UiEvent()
        data object CalendarRationaleDismissed : UiEvent()
        data object CalendarPermissionGranted : UiEvent()
        data object CalendarPermissionDenied : UiEvent()
    }

    data class UiState(
        val addVisitsToCalendar: Boolean = false,
        val availableCalendars: List<CalendarInfo> = emptyList(),
        val preferredCalendar: CalendarIdentity? = null,
        val returnVisitDurationMillis: Long = DEFAULT_RETURN_VISIT_DURATION_MILLIS,
        val bibleStudyDurationMillis: Long = DEFAULT_BIBLE_STUDY_DURATION_MILLIS,
        val showCalendarRationale: Boolean = false,
        val showCalendarPermissionDialog: Boolean = false
    ) {
        /** The calendar events actually go to — the chosen one, else the best automatic pick. */
        val selectedCalendar: CalendarInfo?
            get() = availableCalendars.resolvePreferred(preferredCalendar)
    }
}
