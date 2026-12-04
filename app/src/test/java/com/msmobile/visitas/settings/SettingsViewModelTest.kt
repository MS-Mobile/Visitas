package com.msmobile.visitas.settings

import com.msmobile.visitas.preference.Preference
import com.msmobile.visitas.preference.PreferenceRepository
import com.msmobile.visitas.preference.withPreferredCalendar
import com.msmobile.visitas.privacy.PrivacyPreferences
import com.msmobile.visitas.privacy.PrivacySettings
import com.msmobile.visitas.util.AppVersionProvider
import com.msmobile.visitas.util.CalendarEventManager
import com.msmobile.visitas.util.CalendarInfo
import com.msmobile.visitas.util.DispatcherProvider
import com.msmobile.visitas.util.MainDispatcherRule
import com.msmobile.visitas.util.MockReferenceHolder
import com.msmobile.visitas.util.identity
import com.msmobile.visitas.visit.VisitListDateFilterOption
import com.msmobile.visitas.visit.VisitListDistanceFilterOption
import com.msmobile.visitas.visit.VisitMapEngineOption
import junit.framework.TestCase.assertEquals
import junit.framework.TestCase.assertFalse
import junit.framework.TestCase.assertNull
import junit.framework.TestCase.assertTrue
import kotlinx.coroutines.flow.MutableStateFlow
import org.junit.Rule
import org.junit.Test
import org.mockito.kotlin.doReturn
import org.mockito.kotlin.mock
import org.mockito.kotlin.never
import org.mockito.kotlin.verifyBlocking

class SettingsViewModelTest {
    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    @Test
    fun `shows the app version name and code`() {
        // Arrange & Act
        val viewModel = createViewModel()

        // Assert
        assertEquals(
            "${AppVersionProvider.getVersionName()}+${AppVersionProvider.getVersionCode()}",
            viewModel.uiState.value.versionName
        )
    }

    @Test
    fun `privacy summary counts the switches that are on`() {
        // Arrange & Act
        val viewModel = createViewModel(
            savedPrivacySettings = PRIVACY_ALL_ON.copy(crashReportingEnabled = false)
        )

        // Assert
        assertEquals(2, viewModel.uiState.value.privacyOptionsOn)
    }

    @Test
    fun `privacy summary follows a change to the switches`() {
        // Arrange
        val privacySettingsRef = MockReferenceHolder<MutableStateFlow<PrivacySettings>>()
        val viewModel = createViewModel(privacySettingsRef = privacySettingsRef)

        // Act
        requireNotNull(privacySettingsRef.value).value = PRIVACY_ALL_ON.copy(
            crashReportingEnabled = false,
            addressLookupEnabled = false,
            onlineMapEnabled = false
        )

        // Assert
        assertEquals(0, viewModel.uiState.value.privacyOptionsOn)
    }

    @Test
    fun `map summary shows the saved engine`() {
        // Arrange & Act
        val viewModel = createViewModel(savedPreference = preference(mapEngine = VisitMapEngineOption.Leaflet))

        // Assert
        assertEquals(VisitMapEngineOption.Leaflet, viewModel.uiState.value.mapEngine)
    }

    @Test
    fun `map summary follows a change to the saved engine`() {
        // Arrange
        val preferenceRef = MockReferenceHolder<MutableStateFlow<Preference>>()
        val viewModel = createViewModel(preferenceRef = preferenceRef)

        // Act
        requireNotNull(preferenceRef.value).value = preference(mapEngine = VisitMapEngineOption.Leaflet)

        // Assert
        assertEquals(VisitMapEngineOption.Leaflet, viewModel.uiState.value.mapEngine)
    }

    @Test
    fun `calendar summary is off and queries no calendars while the setting is off`() {
        // Arrange
        val calendarEventManagerRef = MockReferenceHolder<CalendarEventManager>()

        // Act
        val viewModel = createViewModel(
            savedPreference = preference(addVisitsToCalendar = false),
            availableCalendars = listOf(PERSONAL_CALENDAR),
            calendarEventManagerRef = calendarEventManagerRef
        )

        // Assert
        assertFalse(viewModel.uiState.value.addVisitsToCalendar)
        assertNull(viewModel.uiState.value.calendar)
        verifyBlocking(requireNotNull(calendarEventManagerRef.value), never()) { getAvailableCalendars() }
    }

    @Test
    fun `calendar summary names the chosen calendar`() {
        // Arrange & Act
        val viewModel = createViewModel(
            savedPreference = preference(addVisitsToCalendar = true)
                .withPreferredCalendar(MINISTRY_CALENDAR.identity),
            availableCalendars = listOf(PERSONAL_CALENDAR, MINISTRY_CALENDAR)
        )

        // Assert
        assertTrue(viewModel.uiState.value.addVisitsToCalendar)
        assertEquals(MINISTRY_CALENDAR, viewModel.uiState.value.calendar)
    }

    @Test
    fun `calendar summary names the automatic pick when none was chosen`() {
        // Arrange & Act: the calendar manager lists the best automatic candidate first.
        val viewModel = createViewModel(
            savedPreference = preference(addVisitsToCalendar = true),
            availableCalendars = listOf(MINISTRY_CALENDAR, PERSONAL_CALENDAR)
        )

        // Assert
        assertEquals(MINISTRY_CALENDAR, viewModel.uiState.value.calendar)
    }

    @Test
    fun `calendar summary names no calendar without calendar permission`() {
        // Arrange & Act
        val viewModel = createViewModel(
            savedPreference = preference(addVisitsToCalendar = true),
            availableCalendars = listOf(PERSONAL_CALENDAR),
            hasCalendarPermission = false
        )

        // Assert
        assertTrue(viewModel.uiState.value.addVisitsToCalendar)
        assertNull(viewModel.uiState.value.calendar)
    }

    @Test
    fun `calendar summary follows the setting being turned on`() {
        // Arrange
        val preferenceRef = MockReferenceHolder<MutableStateFlow<Preference>>()
        val viewModel = createViewModel(
            availableCalendars = listOf(PERSONAL_CALENDAR),
            preferenceRef = preferenceRef
        )

        // Act
        requireNotNull(preferenceRef.value).value = preference(addVisitsToCalendar = true)

        // Assert
        assertTrue(viewModel.uiState.value.addVisitsToCalendar)
        assertEquals(PERSONAL_CALENDAR, viewModel.uiState.value.calendar)
    }

    private fun createViewModel(
        savedPreference: Preference = preference(),
        savedPrivacySettings: PrivacySettings = PRIVACY_ALL_ON,
        availableCalendars: List<CalendarInfo> = emptyList(),
        hasCalendarPermission: Boolean = true,
        preferenceRef: MockReferenceHolder<MutableStateFlow<Preference>>? = null,
        privacySettingsRef: MockReferenceHolder<MutableStateFlow<PrivacySettings>>? = null,
        calendarEventManagerRef: MockReferenceHolder<CalendarEventManager>? = null
    ): SettingsViewModel {
        val storedPreference = MutableStateFlow(savedPreference)
        preferenceRef?.value = storedPreference
        val preferenceRepository = mock<PreferenceRepository> {
            on { observe() } doReturn storedPreference
        }
        val privacySettings = MutableStateFlow(savedPrivacySettings)
        privacySettingsRef?.value = privacySettings
        val privacyPreferences = mock<PrivacyPreferences> {
            on { settings } doReturn privacySettings
        }
        val calendarEventManager = mock<CalendarEventManager> {
            on { hasCalendarPermission() } doReturn hasCalendarPermission
            onBlocking { getAvailableCalendars() } doReturn availableCalendars
        }
        calendarEventManagerRef?.value = calendarEventManager
        return SettingsViewModel(
            preferenceRepository = preferenceRepository,
            privacyPreferences = privacyPreferences,
            calendarEventManager = calendarEventManager,
            appVersionProvider = AppVersionProvider,
            dispatchers = DispatcherProvider(io = mainDispatcherRule.dispatcher)
        )
    }

    private fun preference(
        mapEngine: VisitMapEngineOption = VisitMapEngineOption.MapLibre,
        addVisitsToCalendar: Boolean = false
    ) = Preference(
        visitListDateFilterOption = VisitListDateFilterOption.All,
        visitListDistanceFilterOption = VisitListDistanceFilterOption.All,
        visitMapEngineOption = mapEngine,
        addVisitsToCalendar = addVisitsToCalendar
    )

    private companion object {
        val PRIVACY_ALL_ON = PrivacySettings(
            crashReportingEnabled = true,
            addressLookupEnabled = true,
            onlineMapEnabled = true,
            hasSeenPrivacyNotice = true
        )

        val PERSONAL_CALENDAR = CalendarInfo(
            id = 1L,
            displayName = "Personal",
            accountName = "user@gmail.com",
            ownerAccount = "user@gmail.com",
            accountType = "com.google",
            isPrimary = true,
            isVisible = true
        )
        val MINISTRY_CALENDAR = CalendarInfo(
            id = 2L,
            displayName = "Ministry",
            accountName = "user@gmail.com",
            ownerAccount = "ministry123@group.calendar.google.com",
            accountType = "com.google",
            isPrimary = false,
            isVisible = true
        )
    }
}
