package com.msmobile.visitas.settings

import com.msmobile.visitas.privacy.DataCounts
import com.msmobile.visitas.privacy.DeleteAllDataOutcome
import com.msmobile.visitas.privacy.DeleteAllDataUseCase
import com.msmobile.visitas.privacy.PrivacyPreferences
import com.msmobile.visitas.privacy.PrivacySettings
import com.msmobile.visitas.util.DispatcherProvider
import com.msmobile.visitas.util.MainDispatcherRule
import com.msmobile.visitas.util.MockReferenceHolder
import junit.framework.TestCase.assertEquals
import junit.framework.TestCase.assertFalse
import junit.framework.TestCase.assertTrue
import kotlinx.coroutines.flow.MutableStateFlow
import org.junit.Rule
import org.junit.Test
import org.mockito.kotlin.doReturn
import org.mockito.kotlin.mock
import org.mockito.kotlin.verifyBlocking

class PrivacySettingsViewModelTest {
    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    @Test
    fun `privacy switches show the stored values`() {
        // Arrange & Act
        val viewModel = createViewModel(
            savedPrivacySettings = PrivacySettings(
                crashReportingEnabled = false,
                addressLookupEnabled = false,
                onlineMapEnabled = true,
                hasSeenPrivacyNotice = true
            )
        )

        // Assert
        val state = viewModel.uiState.value
        assertFalse(state.crashReportingEnabled)
        assertFalse(state.addressLookupEnabled)
        assertTrue(state.onlineMapEnabled)
    }

    @Test
    fun `privacy switches follow a change to the stored values such as a restore`() {
        // Arrange
        val privacySettingsRef = MockReferenceHolder<MutableStateFlow<PrivacySettings>>()
        val viewModel = createViewModel(privacySettingsRef = privacySettingsRef)

        // Act
        requireNotNull(privacySettingsRef.value).value = PrivacySettings(
            crashReportingEnabled = false,
            addressLookupEnabled = false,
            onlineMapEnabled = false,
            hasSeenPrivacyNotice = true
        )

        // Assert
        val state = viewModel.uiState.value
        assertFalse(state.crashReportingEnabled)
        assertFalse(state.addressLookupEnabled)
        assertFalse(state.onlineMapEnabled)
    }

    @Test
    fun `CrashReportingToggled saves the choice and updates the state`() {
        // Arrange
        val privacyRef = MockReferenceHolder<PrivacyPreferences>()
        val viewModel = createViewModel(privacyPreferencesRef = privacyRef)

        // Act
        viewModel.onEvent(PrivacySettingsViewModel.UiEvent.CrashReportingToggled(enabled = false))

        // Assert
        verifyBlocking(requireNotNull(privacyRef.value)) { setCrashReportingEnabled(false) }
        assertFalse(viewModel.uiState.value.crashReportingEnabled)
    }

    @Test
    fun `AddressLookupToggled saves the choice and updates the state`() {
        // Arrange
        val privacyRef = MockReferenceHolder<PrivacyPreferences>()
        val viewModel = createViewModel(privacyPreferencesRef = privacyRef)

        // Act
        viewModel.onEvent(PrivacySettingsViewModel.UiEvent.AddressLookupToggled(enabled = false))

        // Assert
        verifyBlocking(requireNotNull(privacyRef.value)) { setAddressLookupEnabled(false) }
        assertFalse(viewModel.uiState.value.addressLookupEnabled)
    }

    @Test
    fun `OnlineMapToggled saves the choice and updates the state`() {
        // Arrange
        val privacyRef = MockReferenceHolder<PrivacyPreferences>()
        val viewModel = createViewModel(privacyPreferencesRef = privacyRef)

        // Act
        viewModel.onEvent(PrivacySettingsViewModel.UiEvent.OnlineMapToggled(enabled = false))

        // Assert
        verifyBlocking(requireNotNull(privacyRef.value)) { setOnlineMapEnabled(false) }
        assertFalse(viewModel.uiState.value.onlineMapEnabled)
    }

    @Test
    fun `DeleteAllDataClicked asks for confirmation with the counts`() {
        // Arrange
        val viewModel = createViewModel(dataCounts = DataCounts(visits = 4, householders = 3, conversations = 2))

        // Act
        viewModel.onEvent(PrivacySettingsViewModel.UiEvent.DeleteAllDataClicked)

        // Assert
        assertEquals(
            PrivacySettingsViewModel.DeleteAllDataState.Confirming(DataCounts(4, 3, 2)),
            viewModel.uiState.value.deleteAllDataState
        )
    }

    @Test
    fun `DeleteAllDataConfirmed ends in Deleted on success`() {
        // Arrange
        val viewModel = createViewModel()
        viewModel.onEvent(PrivacySettingsViewModel.UiEvent.DeleteAllDataClicked)

        // Act
        viewModel.onEvent(PrivacySettingsViewModel.UiEvent.DeleteAllDataConfirmed)

        // Assert
        assertEquals(PrivacySettingsViewModel.DeleteAllDataState.Deleted, viewModel.uiState.value.deleteAllDataState)
    }

    @Test
    fun `DeleteAllDataConfirmed ends in Failed when deletion fails`() {
        // Arrange
        val viewModel = createViewModel(deleteResult = Result.failure(IllegalStateException("db")))
        viewModel.onEvent(PrivacySettingsViewModel.UiEvent.DeleteAllDataClicked)

        // Act
        viewModel.onEvent(PrivacySettingsViewModel.UiEvent.DeleteAllDataConfirmed)

        // Assert
        assertEquals(PrivacySettingsViewModel.DeleteAllDataState.Failed, viewModel.uiState.value.deleteAllDataState)
    }

    @Test
    fun `DeleteAllDataConfirmed reports the calendar events that could not be removed`() {
        // Arrange
        val viewModel = createViewModel(
            deleteResult = Result.success(DeleteAllDataOutcome.DeletedCalendarEventsLeft(3))
        )
        viewModel.onEvent(PrivacySettingsViewModel.UiEvent.DeleteAllDataClicked)

        // Act
        viewModel.onEvent(PrivacySettingsViewModel.UiEvent.DeleteAllDataConfirmed)

        // Assert
        assertEquals(
            PrivacySettingsViewModel.DeleteAllDataState.DeletedCalendarEventsLeft(3),
            viewModel.uiState.value.deleteAllDataState
        )
    }

    @Test
    fun `DeleteAllDataResultAcknowledged clears the calendar events left result`() {
        // Arrange
        val viewModel = createViewModel(
            deleteResult = Result.success(DeleteAllDataOutcome.DeletedCalendarEventsLeft(3))
        )
        viewModel.onEvent(PrivacySettingsViewModel.UiEvent.DeleteAllDataClicked)
        viewModel.onEvent(PrivacySettingsViewModel.UiEvent.DeleteAllDataConfirmed)

        // Act
        viewModel.onEvent(PrivacySettingsViewModel.UiEvent.DeleteAllDataResultAcknowledged)

        // Assert
        assertEquals(PrivacySettingsViewModel.DeleteAllDataState.Hidden, viewModel.uiState.value.deleteAllDataState)
    }

    @Test
    fun `DeleteAllDataDismissed closes the confirmation`() {
        // Arrange
        val viewModel = createViewModel()
        viewModel.onEvent(PrivacySettingsViewModel.UiEvent.DeleteAllDataClicked)

        // Act
        viewModel.onEvent(PrivacySettingsViewModel.UiEvent.DeleteAllDataDismissed)

        // Assert
        assertEquals(PrivacySettingsViewModel.DeleteAllDataState.Hidden, viewModel.uiState.value.deleteAllDataState)
    }

    @Test
    fun `DeleteAllDataResultAcknowledged clears the Deleted result`() {
        // Arrange
        val viewModel = createViewModel()
        viewModel.onEvent(PrivacySettingsViewModel.UiEvent.DeleteAllDataClicked)
        viewModel.onEvent(PrivacySettingsViewModel.UiEvent.DeleteAllDataConfirmed)

        // Act
        viewModel.onEvent(PrivacySettingsViewModel.UiEvent.DeleteAllDataResultAcknowledged)

        // Assert
        assertEquals(PrivacySettingsViewModel.DeleteAllDataState.Hidden, viewModel.uiState.value.deleteAllDataState)
    }

    @Test
    fun `DeleteAllDataResultAcknowledged leaves an open confirmation in place`() {
        // Arrange
        val viewModel = createViewModel(dataCounts = DataCounts(visits = 4, householders = 3, conversations = 2))
        viewModel.onEvent(PrivacySettingsViewModel.UiEvent.DeleteAllDataClicked)

        // Act
        viewModel.onEvent(PrivacySettingsViewModel.UiEvent.DeleteAllDataResultAcknowledged)

        // Assert
        assertEquals(
            PrivacySettingsViewModel.DeleteAllDataState.Confirming(DataCounts(4, 3, 2)),
            viewModel.uiState.value.deleteAllDataState
        )
    }

    private fun createViewModel(
        savedPrivacySettings: PrivacySettings = PRIVACY_ALL_ON,
        privacyPreferencesRef: MockReferenceHolder<PrivacyPreferences>? = null,
        privacySettingsRef: MockReferenceHolder<MutableStateFlow<PrivacySettings>>? = null,
        dataCounts: DataCounts = DataCounts(0, 0, 0),
        deleteResult: Result<DeleteAllDataOutcome> = Result.success(DeleteAllDataOutcome.Deleted)
    ): PrivacySettingsViewModel {
        val privacySettings = MutableStateFlow(savedPrivacySettings)
        privacySettingsRef?.value = privacySettings
        val privacyPreferences = mock<PrivacyPreferences> {
            on { settings } doReturn privacySettings
        }
        privacyPreferencesRef?.value = privacyPreferences
        val deleteAllData = mock<DeleteAllDataUseCase> {
            onBlocking { counts() } doReturn dataCounts
            onBlocking { invoke() } doReturn deleteResult
        }
        return PrivacySettingsViewModel(
            dispatchers = DispatcherProvider(io = mainDispatcherRule.dispatcher),
            privacyPreferences = privacyPreferences,
            deleteAllData = deleteAllData
        )
    }

    private companion object {
        val PRIVACY_ALL_ON = PrivacySettings(
            crashReportingEnabled = true,
            addressLookupEnabled = true,
            onlineMapEnabled = true,
            hasSeenPrivacyNotice = true
        )
    }
}
