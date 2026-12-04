package com.msmobile.visitas.settings

import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.msmobile.visitas.preference.DEFAULT_BIBLE_STUDY_DURATION_MILLIS
import com.msmobile.visitas.preference.DEFAULT_RETURN_VISIT_DURATION_MILLIS
import com.msmobile.visitas.preference.PreferenceRepository
import com.msmobile.visitas.preference.preferredCalendar
import com.msmobile.visitas.preference.withPreferredCalendar
import com.msmobile.visitas.privacy.DataCounts
import com.msmobile.visitas.privacy.DeleteAllDataOutcome
import com.msmobile.visitas.privacy.DeleteAllDataUseCase
import com.msmobile.visitas.privacy.PrivacyPreferences
import com.msmobile.visitas.util.AppVersionProvider
import com.msmobile.visitas.util.BackupHandler
import com.msmobile.visitas.util.CalendarEventManager
import com.msmobile.visitas.util.CalendarIdentity
import com.msmobile.visitas.util.CalendarInfo
import com.msmobile.visitas.util.DispatcherProvider
import com.msmobile.visitas.util.identity
import com.msmobile.visitas.util.resolvePreferred
import com.msmobile.visitas.visit.VisitMapEngineOption
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import javax.inject.Inject

@HiltViewModel
class SettingsDetailViewModel @Inject constructor(
    private val preferenceRepository: PreferenceRepository,
    private val calendarEventManager: CalendarEventManager,
    private val backupHandler: BackupHandler,
    private val dispatchers: DispatcherProvider,
    private val appVersionProvider: AppVersionProvider,
    private val privacyPreferences: PrivacyPreferences,
    private val deleteAllData: DeleteAllDataUseCase
) : ViewModel() {

    private val _uiState = MutableStateFlow(UiState())
    val uiState: StateFlow<UiState> = _uiState

    init {
        _uiState.update { state ->
            state.copy(versionName = "${appVersionProvider.getVersionName()}+${appVersionProvider.getVersionCode()}")
        }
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
            is UiEvent.ViewCreated -> viewCreated()
            is UiEvent.MapEngineSelected -> mapEngineSelected(event.engine)
            is UiEvent.CrashReportingToggled -> crashReportingToggled(event.enabled)
            is UiEvent.AddressLookupToggled -> addressLookupToggled(event.enabled)
            is UiEvent.OnlineMapToggled -> onlineMapToggled(event.enabled)
            is UiEvent.DeleteAllDataClicked -> deleteAllDataClicked()
            is UiEvent.DeleteAllDataConfirmed -> deleteAllDataConfirmed()
            is UiEvent.DeleteAllDataDismissed -> deleteAllDataStateCleared()
            is UiEvent.DeleteAllDataResultAcknowledged -> deleteAllDataResultAcknowledged()
            is UiEvent.AddVisitsToCalendarToggled -> addVisitsToCalendarToggled(event.enabled)
            is UiEvent.CalendarSelected -> calendarSelected(event.calendar)
            is UiEvent.ReturnVisitDurationSelected -> returnVisitDurationSelected(event.durationMillis)
            is UiEvent.BibleStudyDurationSelected -> bibleStudyDurationSelected(event.durationMillis)
            is UiEvent.CalendarRationaleAccepted -> calendarRationaleAccepted()
            is UiEvent.CalendarRationaleDismissed -> calendarRationaleDismissed()
            is UiEvent.CalendarPermissionGranted -> calendarPermissionGranted()
            is UiEvent.CalendarPermissionDenied -> calendarPermissionDenied()
            is UiEvent.CreateBackup -> handleCreateBackup(event.successMessage, event.errorMessage)
            is UiEvent.RestoreBackup -> handleRestoreBackup(
                event.fileUri,
                event.successMessage,
                event.errorMessage
            )

            is UiEvent.CreateBackupFailed -> handleCreateBackupError(event.message)
            is UiEvent.RestoreBackupFailed -> handleRestoreBackupError(event.message)
            is UiEvent.BackupCanceled -> handleBackupCanceled()
            is UiEvent.BackupResultAcknowledged -> handleBackupResultAcknowledged()
        }
    }

    private fun viewCreated() {
        viewModelScope.launch(dispatchers.io) {
            val preference = preferenceRepository.get()
            _uiState.update {
                it.copy(
                    selectedMapEngine = preference.visitMapEngineOption,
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
        if (!calendarEventManager.hasCalendarPermission()) return
        // A calendar whose provider omits part of its identity cannot be remembered across a
        // restart, so offering it would be offering a control that silently does nothing.
        val calendars = calendarEventManager.getAvailableCalendars().filter { it.identity != null }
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

    private fun mapEngineSelected(engine: VisitMapEngineOption) {
        viewModelScope.launch(dispatchers.io) {
            preferenceRepository.update { it.copy(visitMapEngineOption = engine) }
        }
        _uiState.update { it.copy(selectedMapEngine = engine) }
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

    private fun deleteAllDataClicked() {
        viewModelScope.launch(dispatchers.io) {
            val counts = deleteAllData.counts()
            _uiState.update { it.copy(deleteAllDataState = DeleteAllDataState.Confirming(counts)) }
        }
    }

    private fun deleteAllDataConfirmed() {
        _uiState.update { it.copy(deleteAllDataState = DeleteAllDataState.Deleting) }
        viewModelScope.launch(dispatchers.io) {
            // Leaving Settings mid-delete must not cancel it halfway: calendar events would be gone
            // while the rows they belong to stay.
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

    private fun handleCreateBackup(successMessage: String, errorMessage: String) {
        _uiState.update { it.copy(isLoading = true) }
        viewModelScope.launch(dispatchers.io) {
            backupHandler.createBackupFile()
                .onSuccess { uri ->
                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            backupResult = BackupResult.BackupCreationSuccess(
                                message = successMessage,
                                shareFileUri = uri
                            )
                        )
                    }
                }
                .onFailure {
                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            backupResult = BackupResult.RestoreFailure(errorMessage)
                        )
                    }
                }
        }
    }

    private fun handleRestoreBackup(fileUri: Uri, successMessage: String, errorMessage: String) {
        _uiState.update { it.copy(isLoading = true) }
        viewModelScope.launch(dispatchers.io) {
            backupHandler.restoreBackup(fileUri)
                .onSuccess {
                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            backupResult = BackupResult.RestoreSuccess(successMessage)
                        )
                    }
                }
                .onFailure {
                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            backupResult = BackupResult.RestoreFailure(errorMessage)
                        )
                    }
                }
        }
    }

    private fun handleCreateBackupError(message: String) {
        _uiState.update {
            it.copy(
                isLoading = false,
                backupResult = BackupResult.RestoreFailure(message)
            )
        }
    }

    private fun handleRestoreBackupError(message: String) {
        _uiState.update {
            it.copy(
                isLoading = false,
                backupResult = BackupResult.RestoreFailure(message)
            )
        }
    }

    private fun handleBackupResultAcknowledged() {
        _uiState.update { it.copy(backupResult = null) }
    }

    private fun handleBackupCanceled() {
        _uiState.update { it.copy(backupResult = null) }
    }

    sealed class UiEvent {
        data object ViewCreated : UiEvent()
        data class MapEngineSelected(val engine: VisitMapEngineOption) : UiEvent()
        data class CrashReportingToggled(val enabled: Boolean) : UiEvent()
        data class AddressLookupToggled(val enabled: Boolean) : UiEvent()
        data class OnlineMapToggled(val enabled: Boolean) : UiEvent()
        data object DeleteAllDataClicked : UiEvent()
        data object DeleteAllDataConfirmed : UiEvent()
        data object DeleteAllDataDismissed : UiEvent()
        data object DeleteAllDataResultAcknowledged : UiEvent()
        data class AddVisitsToCalendarToggled(val enabled: Boolean) : UiEvent()
        data class CalendarSelected(val calendar: CalendarInfo) : UiEvent()
        data class ReturnVisitDurationSelected(val durationMillis: Long) : UiEvent()
        data class BibleStudyDurationSelected(val durationMillis: Long) : UiEvent()
        data object CalendarRationaleAccepted : UiEvent()
        data object CalendarRationaleDismissed : UiEvent()
        data object CalendarPermissionGranted : UiEvent()
        data object CalendarPermissionDenied : UiEvent()

        data class CreateBackup(
            val successMessage: String,
            val errorMessage: String
        ) : UiEvent()

        data class RestoreBackup(
            val fileUri: Uri,
            val successMessage: String,
            val errorMessage: String
        ) : UiEvent()

        data class CreateBackupFailed(val message: String) : UiEvent()
        data class RestoreBackupFailed(val message: String) : UiEvent()
        data object BackupCanceled : UiEvent()
        data object BackupResultAcknowledged : UiEvent()
    }

    sealed class UiEventState {
        data object Idle : UiEventState()
    }

    sealed class BackupResult {
        data class BackupCreationSuccess(
            val message: String,
            val shareFileUri: Uri
        ) : BackupResult()

        data class RestoreSuccess(val message: String) : BackupResult()
        data class RestoreFailure(val message: String) : BackupResult()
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
        val isLoading: Boolean = false,
        val backupResult: BackupResult? = null,
        val eventState: UiEventState = UiEventState.Idle,
        val selectedMapEngine: VisitMapEngineOption = VisitMapEngineOption.MapLibre,
        val addVisitsToCalendar: Boolean = false,
        val availableCalendars: List<CalendarInfo> = emptyList(),
        val preferredCalendar: CalendarIdentity? = null,
        val returnVisitDurationMillis: Long = DEFAULT_RETURN_VISIT_DURATION_MILLIS,
        val bibleStudyDurationMillis: Long = DEFAULT_BIBLE_STUDY_DURATION_MILLIS,
        val showCalendarRationale: Boolean = false,
        val showCalendarPermissionDialog: Boolean = false,
        val versionName: String = "",
        val crashReportingEnabled: Boolean = true,
        val addressLookupEnabled: Boolean = true,
        val onlineMapEnabled: Boolean = true,
        val deleteAllDataState: DeleteAllDataState = DeleteAllDataState.Hidden
    ) {
        /** The calendar events actually go to — the chosen one, else the best automatic pick. */
        val selectedCalendar: CalendarInfo?
            get() = availableCalendars.resolvePreferred(preferredCalendar)
    }
}
