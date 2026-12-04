package com.msmobile.visitas.privacy

import com.msmobile.visitas.preference.Preference
import com.msmobile.visitas.preference.PreferenceRepository
import com.msmobile.visitas.util.MainDispatcherRule
import com.msmobile.visitas.util.MockReferenceHolder
import com.msmobile.visitas.visit.VisitListDateFilterOption
import com.msmobile.visitas.visit.VisitListDistanceFilterOption
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.mockito.kotlin.doReturn
import org.mockito.kotlin.mock
import org.mockito.kotlin.verifyBlocking

class PrivacyPreferencesTest {
    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    @Test
    fun `settings maps the preference row`() = runTest {
        val privacyPreferences = createPrivacyPreferences(
            stored = basePreference.copy(addressLookupEnabled = false, hasSeenPrivacyNotice = true)
        )

        assertEquals(
            PrivacySettings(
                crashReportingEnabled = true,
                addressLookupEnabled = false,
                onlineMapEnabled = true,
                hasSeenPrivacyNotice = true
            ),
            privacyPreferences.settings.first()
        )
    }

    @Test
    fun `settings treats switches the user never chose as on`() = runTest {
        val privacyPreferences = createPrivacyPreferences(stored = basePreference)

        assertEquals(
            PrivacySettings(
                crashReportingEnabled = true,
                addressLookupEnabled = true,
                onlineMapEnabled = true,
                hasSeenPrivacyNotice = false
            ),
            privacyPreferences.settings.first()
        )
    }

    @Test
    fun `get keeps an explicit off choice`() = runTest {
        val privacyPreferences = createPrivacyPreferences(
            stored = basePreference.copy(crashReportingEnabled = false, onlineMapEnabled = false)
        )

        val settings = privacyPreferences.get()

        assertEquals(false, settings.crashReportingEnabled)
        assertEquals(true, settings.addressLookupEnabled)
        assertEquals(false, settings.onlineMapEnabled)
    }

    @Test
    fun `setAddressLookupEnabled saves only that field`() = runTest {
        val repositoryRef = MockReferenceHolder<PreferenceRepository>()
        val privacyPreferences = createPrivacyPreferences(stored = basePreference, repositoryRef = repositoryRef)

        privacyPreferences.setAddressLookupEnabled(false)

        verifyBlocking(requireNotNull(repositoryRef.value)) {
            save(basePreference.copy(addressLookupEnabled = false))
        }
    }

    @Test
    fun `markPrivacyNoticeSeen saves the flag`() = runTest {
        val repositoryRef = MockReferenceHolder<PreferenceRepository>()
        val privacyPreferences = createPrivacyPreferences(stored = basePreference, repositoryRef = repositoryRef)

        privacyPreferences.markPrivacyNoticeSeen()

        verifyBlocking(requireNotNull(repositoryRef.value)) {
            save(basePreference.copy(hasSeenPrivacyNotice = true))
        }
    }

    private fun createPrivacyPreferences(
        stored: Preference,
        repositoryRef: MockReferenceHolder<PreferenceRepository>? = null
    ): PrivacyPreferences {
        val repository = mock<PreferenceRepository> {
            on { observe() } doReturn MutableStateFlow(stored)
            onBlocking { get() } doReturn stored
        }
        repositoryRef?.value = repository
        return PrivacyPreferences(repository)
    }

    private companion object {
        val basePreference = Preference(
            visitListDateFilterOption = VisitListDateFilterOption.All,
            visitListDistanceFilterOption = VisitListDistanceFilterOption.All
        )
    }
}
