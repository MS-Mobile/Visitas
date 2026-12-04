package com.msmobile.visitas.settings

import com.msmobile.visitas.privacy.PrivacyPreferences
import com.msmobile.visitas.privacy.PrivacySettings
import com.msmobile.visitas.util.DispatcherProvider
import com.msmobile.visitas.util.MainDispatcherRule
import com.msmobile.visitas.util.MockReferenceHolder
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

    private fun createViewModel(
        savedPrivacySettings: PrivacySettings = PRIVACY_ALL_ON,
        privacyPreferencesRef: MockReferenceHolder<PrivacyPreferences>? = null,
        privacySettingsRef: MockReferenceHolder<MutableStateFlow<PrivacySettings>>? = null
    ): PrivacySettingsViewModel {
        val privacySettings = MutableStateFlow(savedPrivacySettings)
        privacySettingsRef?.value = privacySettings
        val privacyPreferences = mock<PrivacyPreferences> {
            on { settings } doReturn privacySettings
        }
        privacyPreferencesRef?.value = privacyPreferences
        return PrivacySettingsViewModel(
            dispatchers = DispatcherProvider(io = mainDispatcherRule.dispatcher),
            privacyPreferences = privacyPreferences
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
