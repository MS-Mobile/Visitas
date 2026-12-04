package com.msmobile.visitas.settings

import androidx.annotation.VisibleForTesting
import androidx.compose.ui.tooling.preview.PreviewParameterProvider
import com.msmobile.visitas.MainActivityViewModel
import com.msmobile.visitas.privacy.DataCounts
import com.msmobile.visitas.util.CalendarInfo
import com.msmobile.visitas.util.IntentState
import com.msmobile.visitas.util.identity
import com.msmobile.visitas.visit.VisitMapEngineOption
import java.time.Duration

private const val APP_VERSION = "1.0.1#710"

private val PREVIEW_PERSONAL_CALENDAR = CalendarInfo(
    id = 1L,
    displayName = "Personal",
    accountName = "user@gmail.com",
    ownerAccount = "user@gmail.com",
    accountType = "com.google",
    isPrimary = true,
    isVisible = true
)

private val PREVIEW_MINISTRY_CALENDAR = CalendarInfo(
    id = 2L,
    displayName = "Ministry",
    accountName = "user@gmail.com",
    ownerAccount = "ministry123@group.calendar.google.com",
    accountType = "com.google",
    isPrimary = false,
    isVisible = true
)

private val PREVIEW_CALENDARS = listOf(PREVIEW_PERSONAL_CALENDAR, PREVIEW_MINISTRY_CALENDAR)

/** The Settings hub. */
@VisibleForTesting
internal class SettingsPreviewConfigProvider :
    PreviewParameterProvider<SettingsPreviewConfig<SettingsViewModel.UiState>> {

    override val values = sequenceOf(
        SettingsPreviewConfig(
            configName = "Default",
            uiState = SettingsViewModel.UiState(versionName = APP_VERSION)
        ),
        SettingsPreviewConfig(
            configName = "Calendar Selected",
            uiState = SettingsViewModel.UiState(
                versionName = APP_VERSION,
                addVisitsToCalendar = true,
                calendar = PREVIEW_MINISTRY_CALENDAR
            )
        ),
        SettingsPreviewConfig(
            configName = "Calendar On No Calendar Available",
            uiState = SettingsViewModel.UiState(
                versionName = APP_VERSION,
                addVisitsToCalendar = true
            )
        ),
        SettingsPreviewConfig(
            configName = "Leaflet Engine Privacy Switches Off",
            uiState = SettingsViewModel.UiState(
                versionName = APP_VERSION,
                privacyOptionsOn = 0,
                mapEngine = VisitMapEngineOption.Leaflet
            )
        )
    )

    override fun getDisplayName(index: Int): String = values.elementAt(index).configName
}

@VisibleForTesting
internal class PrivacySettingsPreviewConfigProvider :
    PreviewParameterProvider<SettingsPreviewConfig<PrivacySettingsViewModel.UiState>> {

    override val values = sequenceOf(
        SettingsPreviewConfig(
            configName = "Default",
            uiState = PrivacySettingsViewModel.UiState()
        ),
        SettingsPreviewConfig(
            configName = "Privacy Switches Off",
            uiState = PrivacySettingsViewModel.UiState(
                crashReportingEnabled = false,
                addressLookupEnabled = false,
                onlineMapEnabled = false
            )
        )
    )

    override fun getDisplayName(index: Int): String = values.elementAt(index).configName
}

/** Delete all data, from its explanation to each result. */
@VisibleForTesting
internal class DeleteAllDataPreviewConfigProvider :
    PreviewParameterProvider<SettingsPreviewConfig<DeleteAllDataViewModel.UiState>> {

    override val values = sequenceOf(
        SettingsPreviewConfig(
            configName = "Default",
            uiState = DeleteAllDataViewModel.UiState()
        ),
        SettingsPreviewConfig(
            configName = "Delete All Data Confirmation",
            uiState = DeleteAllDataViewModel.UiState(
                deleteAllDataState = DeleteAllDataViewModel.DeleteAllDataState.Confirming(
                    DataCounts(visits = 42, householders = 30, conversations = 18)
                )
            )
        ),
        SettingsPreviewConfig(
            configName = "Deleting All Data",
            uiState = DeleteAllDataViewModel.UiState(
                deleteAllDataState = DeleteAllDataViewModel.DeleteAllDataState.Deleting
            )
        ),
        SettingsPreviewConfig(
            configName = "All Data Deleted Snackbar",
            uiState = DeleteAllDataViewModel.UiState(
                deleteAllDataState = DeleteAllDataViewModel.DeleteAllDataState.Deleted
            )
        ),
        SettingsPreviewConfig(
            configName = "Delete All Data Failed Snackbar",
            uiState = DeleteAllDataViewModel.UiState(
                deleteAllDataState = DeleteAllDataViewModel.DeleteAllDataState.Failed
            )
        ),
        SettingsPreviewConfig(
            configName = "All Data Deleted Calendar Events Left Snackbar",
            uiState = DeleteAllDataViewModel.UiState(
                deleteAllDataState = DeleteAllDataViewModel.DeleteAllDataState.DeletedCalendarEventsLeft(3)
            )
        )
    )

    override fun getDisplayName(index: Int): String = values.elementAt(index).configName
}

@VisibleForTesting
internal class BackupSettingsPreviewConfigProvider :
    PreviewParameterProvider<SettingsPreviewConfig<BackupSettingsViewModel.UiState>> {

    override val values = sequenceOf(
        SettingsPreviewConfig(
            configName = "Default",
            uiState = BackupSettingsViewModel.UiState()
        ),
        SettingsPreviewConfig(
            configName = "Loading",
            uiState = BackupSettingsViewModel.UiState(isLoading = true)
        ),
        SettingsPreviewConfig(
            configName = "Restore Success",
            uiState = BackupSettingsViewModel.UiState(
                backupResult = BackupSettingsViewModel.BackupResult.RestoreSuccess("Backup restored successfully")
            )
        ),
        SettingsPreviewConfig(
            configName = "Restore Failure",
            uiState = BackupSettingsViewModel.UiState(
                backupResult = BackupSettingsViewModel.BackupResult.RestoreFailure("Failed to restore backup")
            )
        )
    )

    override fun getDisplayName(index: Int): String = values.elementAt(index).configName
}

@VisibleForTesting
internal class MapSettingsPreviewConfigProvider :
    PreviewParameterProvider<SettingsPreviewConfig<MapSettingsViewModel.UiState>> {

    override val values = sequenceOf(
        SettingsPreviewConfig(
            configName = "MapLibre Engine",
            uiState = MapSettingsViewModel.UiState(selectedMapEngine = VisitMapEngineOption.MapLibre)
        ),
        SettingsPreviewConfig(
            configName = "Leaflet Engine",
            uiState = MapSettingsViewModel.UiState(selectedMapEngine = VisitMapEngineOption.Leaflet)
        )
    )

    override fun getDisplayName(index: Int): String = values.elementAt(index).configName
}

@VisibleForTesting
internal class CalendarSettingsPreviewConfigProvider :
    PreviewParameterProvider<SettingsPreviewConfig<CalendarSettingsViewModel.UiState>> {

    override val values = sequenceOf(
        SettingsPreviewConfig(
            configName = "Default",
            uiState = CalendarSettingsViewModel.UiState()
        ),
        SettingsPreviewConfig(
            configName = "Add Visits To Calendar Enabled",
            uiState = CalendarSettingsViewModel.UiState(addVisitsToCalendar = true)
        ),
        SettingsPreviewConfig(
            configName = "Calendar Selected",
            uiState = CalendarSettingsViewModel.UiState(
                addVisitsToCalendar = true,
                availableCalendars = PREVIEW_CALENDARS,
                preferredCalendar = PREVIEW_MINISTRY_CALENDAR.identity
            )
        ),
        SettingsPreviewConfig(
            configName = "Custom Event Durations",
            uiState = CalendarSettingsViewModel.UiState(
                addVisitsToCalendar = true,
                availableCalendars = PREVIEW_CALENDARS,
                preferredCalendar = PREVIEW_MINISTRY_CALENDAR.identity,
                returnVisitDurationMillis = Duration.ofMinutes(45).toMillis(),
                bibleStudyDurationMillis = Duration.ofMinutes(90).toMillis()
            )
        ),
        SettingsPreviewConfig(
            configName = "Custom Event Durations Disabled",
            uiState = CalendarSettingsViewModel.UiState(
                addVisitsToCalendar = false,
                returnVisitDurationMillis = Duration.ofMinutes(45).toMillis(),
                bibleStudyDurationMillis = Duration.ofMinutes(90).toMillis()
            )
        )
    )

    override fun getDisplayName(index: Int): String = values.elementAt(index).configName
}

/** One screenshot-test case of a Settings screen. */
@VisibleForTesting
internal data class SettingsPreviewConfig<S>(
    val configName: String,
    val uiState: S
)

internal val previewMainActivityUiState = MainActivityViewModel.UiState(
    eventState = MainActivityViewModel.UiEventState.Idle,
    intentState = IntentState.None
)
