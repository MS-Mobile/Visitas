package com.msmobile.visitas.privacy

import com.msmobile.visitas.util.CalendarEventManager
import com.msmobile.visitas.util.Logger
import com.msmobile.visitas.util.MainDispatcherRule
import com.msmobile.visitas.util.MockReferenceHolder
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.mockito.kotlin.any
import org.mockito.kotlin.doAnswer
import org.mockito.kotlin.doReturn
import org.mockito.kotlin.mock
import org.mockito.kotlin.never
import org.mockito.kotlin.verifyBlocking

class DeleteAllDataUseCaseTest {
    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    @Test
    fun `counts reports visits, householders and conversations`() = runTest {
        val useCase = createUseCase(visits = 4, householders = 3, conversations = 2)

        assertEquals(DataCounts(visits = 4, householders = 3, conversations = 2), useCase.counts())
    }

    @Test
    fun `deletes every calendar event and then the data`() = runTest {
        val calendarRef = MockReferenceHolder<CalendarEventManager>()
        val daoRef = MockReferenceHolder<DataErasureDao>()
        val useCase = createUseCase(
            calendarEventIds = listOf(10L, 11L),
            calendarRef = calendarRef,
            daoRef = daoRef
        )

        val result = useCase()

        assertTrue(result.isSuccess)
        verifyBlocking(requireNotNull(calendarRef.value)) { deleteEvent(10L) }
        verifyBlocking(requireNotNull(calendarRef.value)) { deleteEvent(11L) }
        verifyBlocking(requireNotNull(daoRef.value)) { deleteAll() }
    }

    @Test
    fun `skips calendar events without calendar permission`() = runTest {
        val calendarRef = MockReferenceHolder<CalendarEventManager>()
        val useCase = createUseCase(
            calendarEventIds = listOf(10L),
            hasCalendarPermission = false,
            calendarRef = calendarRef
        )

        useCase()

        verifyBlocking(requireNotNull(calendarRef.value), never()) { deleteEvent(any()) }
    }

    @Test
    fun `returns failure when the database delete fails`() = runTest {
        val useCase = createUseCase(deleteFails = true)

        assertTrue(useCase().isFailure)
    }

    private fun createUseCase(
        visits: Int = 0,
        householders: Int = 0,
        conversations: Int = 0,
        calendarEventIds: List<Long> = emptyList(),
        hasCalendarPermission: Boolean = true,
        deleteFails: Boolean = false,
        calendarRef: MockReferenceHolder<CalendarEventManager>? = null,
        daoRef: MockReferenceHolder<DataErasureDao>? = null
    ): DeleteAllDataUseCase {
        val dao = mock<DataErasureDao> {
            onBlocking { countVisits() } doReturn visits
            onBlocking { countHouseholders() } doReturn householders
            onBlocking { countConversations() } doReturn conversations
            onBlocking { listCalendarEventIds() } doReturn calendarEventIds
            if (deleteFails) {
                onBlocking { deleteAll() } doAnswer { throw IllegalStateException("db") }
            }
        }
        val calendar = mock<CalendarEventManager> {
            on { hasCalendarPermission() } doReturn hasCalendarPermission
            onBlocking { deleteEvent(any()) } doReturn true
        }
        calendarRef?.value = calendar
        daoRef?.value = dao
        return DeleteAllDataUseCase(dao, calendar, mock<Logger>())
    }
}
