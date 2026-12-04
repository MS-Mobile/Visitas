package com.msmobile.visitas.preference

import com.msmobile.visitas.util.MainDispatcherRule
import com.msmobile.visitas.util.MockReferenceHolder
import com.msmobile.visitas.visit.VisitListDateFilterOption
import com.msmobile.visitas.visit.VisitListDistanceFilterOption
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.mockito.kotlin.any
import org.mockito.kotlin.doReturn
import org.mockito.kotlin.doSuspendableAnswer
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

    @Test
    fun `update applies the change to the stored row and saves it`() = runTest {
        val rowRef = MockReferenceHolder<Preference>()
        val stored = defaultPreference().copy(addVisitsToCalendar = true)
        val repository = createRepository(stored = stored, rowRef = rowRef)

        repository.update { it.copy(onlineMapEnabled = false) }

        assertEquals(stored.copy(onlineMapEnabled = false), rowRef.value)
    }

    @Test
    fun `update starts from the default row while no row exists`() = runTest {
        val rowRef = MockReferenceHolder<Preference>()
        val repository = createRepository(stored = null, rowRef = rowRef)

        repository.update { it.copy(crashReportingEnabled = false) }

        val saved = requireNotNull(rowRef.value)
        assertEquals(false, saved.crashReportingEnabled)
        assertEquals(VisitListDateFilterOption.All, saved.visitListDateFilterOption)
    }

    @Test
    fun `concurrent updates of different fields both land`() = runTest {
        // The DAO read suspends, as real Room I/O does: without serialization both updates read
        // the same row and the second save silently reverts the first.
        val rowRef = MockReferenceHolder<Preference>()
        val repository = createRepository(stored = defaultPreference(), rowRef = rowRef)

        launch { repository.update { it.copy(addVisitsToCalendar = true) } }
        launch { repository.update { it.copy(crashReportingEnabled = false) } }
        advanceUntilIdle()

        val saved = requireNotNull(rowRef.value)
        assertTrue(saved.addVisitsToCalendar)
        assertEquals(false, saved.crashReportingEnabled)
    }

    private fun createRepository(
        stored: Preference?,
        rowRef: MockReferenceHolder<Preference>? = null
    ): PreferenceRepository {
        val row = rowRef ?: MockReferenceHolder()
        row.value = stored
        val dao = mock<PreferenceDao> {
            on { observePreference() } doReturn MutableStateFlow(stored)
            onBlocking { getPreference() } doSuspendableAnswer {
                val snapshot = row.value
                delay(1)
                snapshot
            }
            onBlocking { save(any()) } doSuspendableAnswer { invocation ->
                row.value = invocation.getArgument(0)
            }
        }
        return PreferenceRepository(dao)
    }
}
