package com.msmobile.visitas.preference

import com.msmobile.visitas.util.MainDispatcherRule
import com.msmobile.visitas.visit.VisitListDateFilterOption
import com.msmobile.visitas.visit.VisitListDistanceFilterOption
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test
import org.mockito.kotlin.doReturn
import org.mockito.kotlin.mock

class PreferenceRepositoryTest {
    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    @Test
    fun `observe emits the default preference while no row exists`() = runTest {
        val repository = createRepository(stored = null)

        val preference = repository.observe().first()

        assertNull(preference.crashReportingEnabled)
        assertNull(preference.addressLookupEnabled)
        assertNull(preference.onlineMapEnabled)
        assertFalse(preference.hasSeenPrivacyNotice)
    }

    @Test
    fun `observe emits the stored preference`() = runTest {
        val stored = Preference(
            visitListDateFilterOption = VisitListDateFilterOption.All,
            visitListDistanceFilterOption = VisitListDistanceFilterOption.All,
            onlineMapEnabled = false
        )
        val repository = createRepository(stored = stored)

        assertEquals(stored, repository.observe().first())
    }

    private fun createRepository(stored: Preference?): PreferenceRepository {
        val dao = mock<PreferenceDao> {
            on { observePreference() } doReturn MutableStateFlow(stored)
        }
        return PreferenceRepository(dao)
    }
}
