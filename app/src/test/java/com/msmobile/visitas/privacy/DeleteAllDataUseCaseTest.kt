package com.msmobile.visitas.privacy

import com.msmobile.visitas.util.BackupHandler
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
import org.mockito.kotlin.inOrder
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
    fun `reads the event ids, deletes the data and only then every calendar event`() = runTest {
        val calendarRef = MockReferenceHolder<CalendarEventManager>()
        val daoRef = MockReferenceHolder<DataErasureDao>()
        val useCase = createUseCase(
            calendarEventIds = listOf(10L, 11L),
            calendarRef = calendarRef,
            daoRef = daoRef
        )

        val result = useCase()

        assertEquals(DeleteAllDataOutcome.Deleted, result.getOrNull())
        val dao = requireNotNull(daoRef.value)
        val calendar = requireNotNull(calendarRef.value)
        val order = inOrder(dao, calendar)
        order.verify(dao).listCalendarEventIds()
        order.verify(dao).deleteAll()
        order.verify(calendar).deleteEvent(10L)
        order.verify(calendar).deleteEvent(11L)
    }

    @Test
    fun `a database failure removes no calendar event, no backup copy and signals nothing`() = runTest {
        val calendarRef = MockReferenceHolder<CalendarEventManager>()
        val backupRef = MockReferenceHolder<BackupHandler>()
        val compactorRef = MockReferenceHolder<DatabaseCompactor>()
        val eventsRef = MockReferenceHolder<DataErasureEvents>()
        val useCase = createUseCase(
            calendarEventIds = listOf(10L),
            deleteFails = true,
            calendarRef = calendarRef,
            backupRef = backupRef,
            compactorRef = compactorRef,
            eventsRef = eventsRef
        )

        val result = useCase()

        assertTrue(result.isFailure)
        verifyBlocking(requireNotNull(calendarRef.value), never()) { deleteEvent(any()) }
        verifyBlocking(requireNotNull(backupRef.value), never()) { deleteLocalCopies() }
        verifyBlocking(requireNotNull(compactorRef.value), never()) { compact() }
        assertEquals(0, requireNotNull(eventsRef.value).generation.value)
    }

    @Test
    fun `failing to read the event ids deletes nothing`() = runTest {
        val daoRef = MockReferenceHolder<DataErasureDao>()
        val useCase = createUseCase(listIdsFails = true, daoRef = daoRef)

        val result = useCase()

        assertTrue(result.isFailure)
        verifyBlocking(requireNotNull(daoRef.value), never()) { deleteAll() }
    }

    @Test
    fun `after the data is deleted the local backup copies are deleted and the database compacted`() = runTest {
        val backupRef = MockReferenceHolder<BackupHandler>()
        val compactorRef = MockReferenceHolder<DatabaseCompactor>()
        val useCase = createUseCase(backupRef = backupRef, compactorRef = compactorRef)

        useCase()

        verifyBlocking(requireNotNull(backupRef.value)) { deleteLocalCopies() }
        verifyBlocking(requireNotNull(compactorRef.value)) { compact() }
    }

    @Test
    fun `deleting the data signals that it was erased`() = runTest {
        val eventsRef = MockReferenceHolder<DataErasureEvents>()
        val useCase = createUseCase(eventsRef = eventsRef)

        useCase()

        assertEquals(1, requireNotNull(eventsRef.value).generation.value)
    }

    @Test
    fun `without calendar permission every event is reported as left`() = runTest {
        val calendarRef = MockReferenceHolder<CalendarEventManager>()
        val useCase = createUseCase(
            calendarEventIds = listOf(10L, 11L),
            hasCalendarPermission = false,
            calendarRef = calendarRef
        )

        val result = useCase()

        assertEquals(DeleteAllDataOutcome.DeletedCalendarEventsLeft(2), result.getOrNull())
        verifyBlocking(requireNotNull(calendarRef.value), never()) { deleteEvent(any()) }
    }

    @Test
    fun `without calendar permission and without events the data is simply deleted`() = runTest {
        val useCase = createUseCase(hasCalendarPermission = false)

        assertEquals(DeleteAllDataOutcome.Deleted, useCase().getOrNull())
    }

    @Test
    fun `events the calendar did not delete are reported as left`() = runTest {
        val useCase = createUseCase(
            calendarEventIds = listOf(10L, 11L, 12L),
            undeletableEventIds = setOf(11L),
            throwingEventIds = setOf(12L)
        )

        assertEquals(DeleteAllDataOutcome.DeletedCalendarEventsLeft(2), useCase().getOrNull())
    }

    @Test
    fun `failing cleanup after the delete still reports the data as deleted`() = runTest {
        val useCase = createUseCase(localCopiesFail = true, compactionFails = true)

        assertEquals(DeleteAllDataOutcome.Deleted, useCase().getOrNull())
    }

    private fun createUseCase(
        visits: Int = 0,
        householders: Int = 0,
        conversations: Int = 0,
        calendarEventIds: List<Long> = emptyList(),
        undeletableEventIds: Set<Long> = emptySet(),
        throwingEventIds: Set<Long> = emptySet(),
        hasCalendarPermission: Boolean = true,
        listIdsFails: Boolean = false,
        deleteFails: Boolean = false,
        localCopiesFail: Boolean = false,
        compactionFails: Boolean = false,
        calendarRef: MockReferenceHolder<CalendarEventManager>? = null,
        daoRef: MockReferenceHolder<DataErasureDao>? = null,
        backupRef: MockReferenceHolder<BackupHandler>? = null,
        compactorRef: MockReferenceHolder<DatabaseCompactor>? = null,
        eventsRef: MockReferenceHolder<DataErasureEvents>? = null
    ): DeleteAllDataUseCase {
        val dao = mock<DataErasureDao> {
            onBlocking { countVisits() } doReturn visits
            onBlocking { countHouseholders() } doReturn householders
            onBlocking { countConversations() } doReturn conversations
            if (listIdsFails) {
                onBlocking { listCalendarEventIds() } doAnswer { throw IllegalStateException("db") }
            } else {
                onBlocking { listCalendarEventIds() } doReturn calendarEventIds
            }
            if (deleteFails) {
                onBlocking { deleteAll() } doAnswer { throw IllegalStateException("db") }
            }
        }
        val calendar = mock<CalendarEventManager> {
            on { hasCalendarPermission() } doReturn hasCalendarPermission
            onBlocking { deleteEvent(any()) } doAnswer { invocation ->
                val eventId = invocation.getArgument<Long>(0)
                if (eventId in throwingEventIds) throw SecurityException("calendar")
                eventId !in undeletableEventIds
            }
        }
        val backupHandler = mock<BackupHandler> {
            if (localCopiesFail) {
                onBlocking { deleteLocalCopies() } doAnswer { throw IllegalStateException("io") }
            } else {
                onBlocking { deleteLocalCopies() } doReturn true
            }
        }
        val compactor = mock<DatabaseCompactor> {
            if (compactionFails) {
                onBlocking { compact() } doAnswer { throw IllegalStateException("vacuum") }
            }
        }
        val events = DataErasureEvents()
        calendarRef?.value = calendar
        daoRef?.value = dao
        backupRef?.value = backupHandler
        compactorRef?.value = compactor
        eventsRef?.value = events
        return DeleteAllDataUseCase(
            dataErasureDao = dao,
            calendarEventManager = calendar,
            backupHandler = backupHandler,
            databaseCompactor = compactor,
            dataErasureEvents = events,
            logger = mock<Logger>()
        )
    }
}
