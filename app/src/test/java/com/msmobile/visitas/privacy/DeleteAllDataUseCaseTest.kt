package com.msmobile.visitas.privacy

import com.msmobile.visitas.util.BackupHandler
import com.msmobile.visitas.util.CalendarEventManager
import com.msmobile.visitas.util.DeleteEventResult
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
import org.mockito.kotlin.eq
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
            calendarEvents = listOf(event(10L), event(11L)),
            calendarRef = calendarRef,
            daoRef = daoRef
        )

        val result = useCase()

        assertEquals(DeleteAllDataOutcome.Deleted, result.getOrNull())
        val dao = requireNotNull(daoRef.value)
        val calendar = requireNotNull(calendarRef.value)
        val order = inOrder(dao, calendar)
        order.verify(dao).listCalendarEvents()
        order.verify(dao).deleteAll()
        order.verify(calendar).deleteEvent(10L, setOf(HOUSEHOLDER_NAME))
        order.verify(calendar).deleteEvent(11L, setOf(HOUSEHOLDER_NAME))
    }

    @Test
    fun `a database failure removes no calendar event, no backup copy and signals nothing`() = runTest {
        val calendarRef = MockReferenceHolder<CalendarEventManager>()
        val backupRef = MockReferenceHolder<BackupHandler>()
        val compactorRef = MockReferenceHolder<DatabaseCompactor>()
        val eventsRef = MockReferenceHolder<DataErasureEvents>()
        val useCase = createUseCase(
            calendarEvents = listOf(event(10L)),
            deleteFails = true,
            calendarRef = calendarRef,
            backupRef = backupRef,
            compactorRef = compactorRef,
            eventsRef = eventsRef
        )

        val result = useCase()

        assertTrue(result.isFailure)
        verifyBlocking(requireNotNull(calendarRef.value), never()) { deleteEvent(any(), any()) }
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
            calendarEvents = listOf(event(10L), event(11L)),
            hasCalendarPermission = false,
            calendarRef = calendarRef
        )

        val result = useCase()

        assertEquals(DeleteAllDataOutcome.DeletedCalendarEventsLeft(2), result.getOrNull())
        verifyBlocking(requireNotNull(calendarRef.value), never()) { deleteEvent(any(), any()) }
    }

    @Test
    fun `without calendar permission and without events the data is simply deleted`() = runTest {
        val useCase = createUseCase(hasCalendarPermission = false)

        assertEquals(DeleteAllDataOutcome.Deleted, useCase().getOrNull())
    }

    @Test
    fun `events the calendar did not delete are reported as left`() = runTest {
        val useCase = createUseCase(
            calendarEvents = listOf(event(10L), event(11L), event(12L)),
            undeletableEventIds = setOf(11L),
            throwingEventIds = setOf(12L)
        )

        assertEquals(DeleteAllDataOutcome.DeletedCalendarEventsLeft(2), useCase().getOrNull())
    }

    @Test
    fun `ids that are not the app's events are skipped and not reported as left`() = runTest {
        val useCase = createUseCase(
            calendarEvents = listOf(event(10L), event(11L), event(12L)),
            notOwnedEventIds = setOf(10L, 11L),
            undeletableEventIds = setOf(12L)
        )

        assertEquals(DeleteAllDataOutcome.DeletedCalendarEventsLeft(1), useCase().getOrNull())
    }

    @Test
    fun `when only ids that are not the app's events remain, the data is simply deleted`() = runTest {
        val useCase = createUseCase(
            calendarEvents = listOf(event(10L)),
            notOwnedEventIds = setOf(10L)
        )

        assertEquals(DeleteAllDataOutcome.Deleted, useCase().getOrNull())
    }

    @Test
    fun `each event is checked against the live and the last saved householder name`() = runTest {
        val calendarRef = MockReferenceHolder<CalendarEventManager>()
        val useCase = createUseCase(
            calendarEvents = listOf(
                VisitCalendarEvent(
                    calendarEventId = 10L,
                    householderName = "Draft name",
                    savedHouseholderName = HOUSEHOLDER_NAME
                )
            ),
            calendarRef = calendarRef
        )

        useCase()

        verifyBlocking(requireNotNull(calendarRef.value)) {
            deleteEvent(eq(10L), eq(setOf("Draft name", HOUSEHOLDER_NAME)))
        }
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
        calendarEvents: List<VisitCalendarEvent> = emptyList(),
        undeletableEventIds: Set<Long> = emptySet(),
        notOwnedEventIds: Set<Long> = emptySet(),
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
                onBlocking { listCalendarEvents() } doAnswer { throw IllegalStateException("db") }
            } else {
                onBlocking { listCalendarEvents() } doReturn calendarEvents
            }
            if (deleteFails) {
                onBlocking { deleteAll() } doAnswer { throw IllegalStateException("db") }
            }
        }
        val calendar = mock<CalendarEventManager> {
            on { hasCalendarPermission() } doReturn hasCalendarPermission
            onBlocking { deleteEvent(any(), any()) } doAnswer { invocation ->
                val eventId = invocation.getArgument<Long>(0)
                when (eventId) {
                    in throwingEventIds -> throw SecurityException("calendar")
                    in notOwnedEventIds -> DeleteEventResult.NOT_OURS_OR_MISSING
                    in undeletableEventIds -> DeleteEventResult.FAILED
                    else -> DeleteEventResult.DELETED
                }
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

    private fun event(calendarEventId: Long) = VisitCalendarEvent(
        calendarEventId = calendarEventId,
        householderName = HOUSEHOLDER_NAME,
        savedHouseholderName = null
    )

    private companion object {
        const val HOUSEHOLDER_NAME = "Maria"
    }
}
