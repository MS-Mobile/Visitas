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
import org.mockito.kotlin.any
import org.mockito.kotlin.doReturn
import org.mockito.kotlin.doSuspendableAnswer
import org.mockito.kotlin.mock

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
        val savedRef = MockReferenceHolder<Preference>()
        val privacyPreferences = createPrivacyPreferences(stored = basePreference, savedRef = savedRef)

        privacyPreferences.setAddressLookupEnabled(false)

        assertEquals(basePreference.copy(addressLookupEnabled = false), savedRef.value)
    }

    @Test
    fun `setCrashReportingEnabled writes an explicit choice`() = runTest {
        val savedRef = MockReferenceHolder<Preference>()
        val privacyPreferences = createPrivacyPreferences(stored = basePreference, savedRef = savedRef)

        privacyPreferences.setCrashReportingEnabled(true)

        assertEquals(true, savedRef.value?.crashReportingEnabled)
    }

    @Test
    fun `markPrivacyNoticeSeen saves the flag`() = runTest {
        val savedRef = MockReferenceHolder<Preference>()
        val privacyPreferences = createPrivacyPreferences(stored = basePreference, savedRef = savedRef)

        privacyPreferences.markPrivacyNoticeSeen()

        assertEquals(basePreference.copy(hasSeenPrivacyNotice = true), savedRef.value)
    }

    private fun createPrivacyPreferences(
        stored: Preference,
        savedRef: MockReferenceHolder<Preference>? = null
    ): PrivacyPreferences {
        val repository = mock<PreferenceRepository> {
            on { observe() } doReturn MutableStateFlow(stored)
            onBlocking { get() } doReturn stored
            onBlocking { update(any()) } doSuspendableAnswer { invocation ->
                savedRef?.value = invocation.getArgument<(Preference) -> Preference>(0)(stored)
            }
        }
        return PrivacyPreferences(repository)
    }

    private companion object {
        val basePreference = Preference(
            visitListDateFilterOption = VisitListDateFilterOption.All,
            visitListDistanceFilterOption = VisitListDistanceFilterOption.All
        )
    }
}
