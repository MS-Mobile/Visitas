package com.msmobile.visitas.visit

import com.msmobile.visitas.conversation.Conversation
import com.msmobile.visitas.conversation.ConversationRepository
import com.msmobile.visitas.householder.Householder
import com.msmobile.visitas.householder.HouseholderRepository
import com.msmobile.visitas.householder.HouseholderSnapshot
import com.msmobile.visitas.preference.Preference
import com.msmobile.visitas.preference.PreferenceRepository
import com.msmobile.visitas.preference.preferredCalendar
import com.msmobile.visitas.preference.withPreferredCalendar
import com.msmobile.visitas.privacy.PrivacyPreferences
import com.msmobile.visitas.privacy.PrivacySettings
import com.msmobile.visitas.util.AddressProvider
import com.msmobile.visitas.util.CalendarEventManager
import com.msmobile.visitas.util.CalendarIdentity
import com.msmobile.visitas.util.SyncVisitCalendarEventUseCase
import com.msmobile.visitas.util.ClipboardHandler
import com.msmobile.visitas.util.DateTimeProvider
import com.msmobile.visitas.util.DispatcherProvider
import com.msmobile.visitas.util.IdProvider
import com.msmobile.visitas.util.LatLong
import com.msmobile.visitas.util.LatLongParser
import com.msmobile.visitas.util.MainDispatcherRule
import com.msmobile.visitas.util.MockReferenceHolder
import com.msmobile.visitas.util.LocaleProvider
import com.msmobile.visitas.util.PermissionChecker
import com.msmobile.visitas.util.UrlUtil
import com.msmobile.visitas.util.VisitDataFormatter
import junit.framework.TestCase.assertEquals
import junit.framework.TestCase.assertFalse
import junit.framework.TestCase.assertNotNull
import junit.framework.TestCase.assertNull
import junit.framework.TestCase.assertTrue
import org.junit.Rule
import org.junit.Test
import org.mockito.kotlin.any
import org.mockito.kotlin.anyOrNull
import org.mockito.kotlin.argThat
import org.mockito.kotlin.atLeastOnce
import org.mockito.kotlin.doAnswer
import org.mockito.kotlin.doReturn
import org.mockito.kotlin.doSuspendableAnswer
import org.mockito.kotlin.eq
import org.mockito.kotlin.mock
import org.mockito.kotlin.never
import org.mockito.kotlin.verify
import org.mockito.kotlin.verifyBlocking
import java.time.LocalDateTime
import java.util.UUID
import kotlinx.coroutines.ExperimentalCoroutinesApi

@OptIn(ExperimentalCoroutinesApi::class)
class VisitDetailViewModelTest {
    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    @Test
    fun `initial state has expected default values`() {
        // Arrange
        val viewModel = createViewModel()

        // Act
        viewModel.onEvent(VisitDetailViewModel.UiEvent.ViewCreated(householderId = null))

        // Assert
        val state = viewModel.uiState.value
        assertEquals("", state.householder.name)
        assertEquals("", state.householder.address)
        assertEquals(1, state.visitList.size)
        assertEquals(3, state.conversationList.size)
        assertEquals(VisitDetailViewModel.UiEventState.Idle, state.eventState)
        assertFalse(state.showDeleteButton)
    }

    @Test
    fun `onEvent with ViewCreated shows the add visit to calendar message when it was never seen`() {
        // Arrange
        val viewModel = createViewModel(hasSeenAddVisitToCalendarMessage = false)

        // Act
        viewModel.onEvent(VisitDetailViewModel.UiEvent.ViewCreated(householderId = HOUSEHOLDER_ID))

        // Assert
        assertTrue(viewModel.uiState.value.showAddVisitToCalendarMessage)
    }

    @Test
    fun `onEvent with ViewCreated hides the add visit to calendar message once it was seen`() {
        // Arrange
        val viewModel = createViewModel(hasSeenAddVisitToCalendarMessage = true)

        // Act
        viewModel.onEvent(VisitDetailViewModel.UiEvent.ViewCreated(householderId = HOUSEHOLDER_ID))

        // Assert
        assertFalse(viewModel.uiState.value.showAddVisitToCalendarMessage)
    }

    @Test
    fun `onEvent with ViewCreated hides the add visit to calendar message when the setting is on`() {
        // Arrange
        val viewModel = createViewModel(
            addVisitsToCalendar = true,
            hasSeenAddVisitToCalendarMessage = false
        )

        // Act
        viewModel.onEvent(VisitDetailViewModel.UiEvent.ViewCreated(householderId = HOUSEHOLDER_ID))

        // Assert
        assertFalse(viewModel.uiState.value.showAddVisitToCalendarMessage)
    }

    @Test
    fun `onEvent with AddVisitToCalendarMessageDismissed marks the message as seen`() {
        // Arrange
        val savedPreferenceRef = MockReferenceHolder<Preference>()
        val viewModel = createViewModel(savedPreferenceRef = savedPreferenceRef)
        viewModel.onEvent(VisitDetailViewModel.UiEvent.ViewCreated(householderId = HOUSEHOLDER_ID))

        // Act
        viewModel.onEvent(VisitDetailViewModel.UiEvent.AddVisitToCalendarMessageDismissed)

        // Assert
        assertFalse(viewModel.uiState.value.showAddVisitToCalendarMessage)
        assertTrue(requireNotNull(savedPreferenceRef.value).hasSeenAddVisitToCalendarMessage)
    }

    @Test
    fun `onEvent with AddVisitToCalendarMessageLearnMoreClicked marks the message as seen`() {
        // Arrange
        val savedPreferenceRef = MockReferenceHolder<Preference>()
        val viewModel = createViewModel(savedPreferenceRef = savedPreferenceRef)
        viewModel.onEvent(VisitDetailViewModel.UiEvent.ViewCreated(householderId = HOUSEHOLDER_ID))

        // Act
        viewModel.onEvent(VisitDetailViewModel.UiEvent.AddVisitToCalendarMessageLearnMoreClicked)

        // Assert
        assertFalse(viewModel.uiState.value.showAddVisitToCalendarMessage)
        assertTrue(requireNotNull(savedPreferenceRef.value).hasSeenAddVisitToCalendarMessage)
    }

    @Test
    fun `onEvent with ViewCreated without householderId loads conversation list`() {
        // Arrange
        val conversationRepositoryRef = MockReferenceHolder<ConversationRepository>()
        val viewModel = createViewModel(conversationRepositoryRef = conversationRepositoryRef)

        // Act
        viewModel.onEvent(VisitDetailViewModel.UiEvent.ViewCreated(householderId = null))

        // Assert
        val conversationRepository = requireNotNull(conversationRepositoryRef.value)
        verifyBlocking(conversationRepository) { listForSuggestions() }
        val state = viewModel.uiState.value
        assertEquals(3, state.conversationList.size)
        assertFalse(state.showDeleteButton)
    }

    @Test
    fun `onEvent with ViewCreated with householderId loads householder and visits`() {
        // Arrange
        val householderRepositoryRef = MockReferenceHolder<HouseholderRepository>()
        val visitRepositoryRef = MockReferenceHolder<VisitRepository>()
        val viewModel = createViewModel(
            householderRepositoryRef = householderRepositoryRef,
            visitRepositoryRef = visitRepositoryRef
        )

        // Act
        viewModel.onEvent(VisitDetailViewModel.UiEvent.ViewCreated(householderId = HOUSEHOLDER_ID))

        // Assert
        val householderRepository = requireNotNull(householderRepositoryRef.value)
        val visitRepository = requireNotNull(visitRepositoryRef.value)
        verifyBlocking(householderRepository) { getById(HOUSEHOLDER_ID) }
        verifyBlocking(visitRepository) { getAll(HOUSEHOLDER_ID) }
        val state = viewModel.uiState.value
        assertEquals("Test Name", state.householder.name)
        assertEquals("Test Address", state.householder.address)
        assertTrue(state.showDeleteButton)
    }

    @Test
    fun `auto save marks an edited existing visit as draft`() {
        // Arrange
        val viewModel = createViewModel()
        viewModel.onEvent(VisitDetailViewModel.UiEvent.ViewCreated(householderId = HOUSEHOLDER_ID))
        val visit = viewModel.uiState.value.visitList.first()
        assertFalse(visit.isDraft)

        // Act — edit the existing visit, then let the debounced auto-save run
        viewModel.onEvent(VisitDetailViewModel.UiEvent.VisitDoneChanged(value = true, visit = visit))
        mainDispatcherRule.dispatcher.scheduler.advanceUntilIdle()

        // Assert
        assertTrue(viewModel.uiState.value.visitList.first().isDraft)
    }

    @Test
    fun `phone clicked without a saved number opens the input dialog`() {
        // Arrange — the loaded householder has no phone number
        val viewModel = createViewModel(householderPhoneNumber = null)
        viewModel.onEvent(VisitDetailViewModel.UiEvent.ViewCreated(householderId = HOUSEHOLDER_ID))

        // Act
        viewModel.onEvent(VisitDetailViewModel.UiEvent.PhoneClicked)

        // Assert
        val state = viewModel.uiState.value
        assertTrue(state.showPhoneInputDialog)
        assertFalse(state.showPhoneOptionsSheet)
    }

    @Test
    fun `phone clicked with a saved number opens the options sheet`() {
        // Arrange — the loaded householder already has a phone number
        val viewModel = createViewModel(householderPhoneNumber = "+55 11 99999-0000")
        viewModel.onEvent(VisitDetailViewModel.UiEvent.ViewCreated(householderId = HOUSEHOLDER_ID))

        // Act
        viewModel.onEvent(VisitDetailViewModel.UiEvent.PhoneClicked)

        // Assert
        val state = viewModel.uiState.value
        assertTrue(state.showPhoneOptionsSheet)
        assertFalse(state.showPhoneInputDialog)
    }

    @Test
    fun `householder phone changed updates state and persists via auto save`() {
        // Arrange
        val householderRepositoryRef = MockReferenceHolder<HouseholderRepository>()
        val viewModel = createViewModel(householderRepositoryRef = householderRepositoryRef)
        viewModel.onEvent(VisitDetailViewModel.UiEvent.ViewCreated(householderId = HOUSEHOLDER_ID))

        // Act — enter a number, then let the debounced auto-save run
        viewModel.onEvent(
            VisitDetailViewModel.UiEvent.HouseholderPhoneChanged("+55 11 99999-0000")
        )
        mainDispatcherRule.dispatcher.scheduler.advanceUntilIdle()

        // Assert — state reflects the number and it is persisted
        assertEquals("+55 11 99999-0000", viewModel.uiState.value.householder.phoneNumber)
        val householderRepository = requireNotNull(householderRepositoryRef.value)
        val captor = org.mockito.kotlin.argumentCaptor<Householder>()
        verifyBlocking(householderRepository, org.mockito.kotlin.atLeastOnce()) {
            save(captor.capture())
        }
        assertTrue(captor.allValues.any { it.phoneNumber == "+55 11 99999-0000" })
    }

    @Test
    fun `auto save does not mark an unchanged visit as draft when only householder changes`() {
        // Arrange
        val viewModel = createViewModel()
        viewModel.onEvent(VisitDetailViewModel.UiEvent.ViewCreated(householderId = HOUSEHOLDER_ID))
        assertFalse(viewModel.uiState.value.visitList.first().isDraft)

        // Act — change only the householder, then let the debounced auto-save run
        viewModel.onEvent(VisitDetailViewModel.UiEvent.HouseholderNameChanged("Changed Name"))
        mainDispatcherRule.dispatcher.scheduler.advanceUntilIdle()

        // Assert
        assertFalse(viewModel.uiState.value.visitList.first().isDraft)
    }

    @Test
    fun `auto save snapshots the committed visit before marking it a draft`() {
        // Arrange
        val snapshotRepositoryRef = MockReferenceHolder<SnapshotRepository>()
        val viewModel = createViewModel(snapshotRepositoryRef = snapshotRepositoryRef)
        viewModel.onEvent(VisitDetailViewModel.UiEvent.ViewCreated(householderId = HOUSEHOLDER_ID))
        val visit = viewModel.uiState.value.visitList.first()

        // Act — edit the existing visit, then let the debounced auto-save run
        viewModel.onEvent(VisitDetailViewModel.UiEvent.VisitDoneChanged(value = true, visit = visit))
        mainDispatcherRule.dispatcher.scheduler.advanceUntilIdle()

        // Assert — the committed visit (isDone = false) was snapshotted
        val snapshotRepository = requireNotNull(snapshotRepositoryRef.value)
        val captor = org.mockito.kotlin.argumentCaptor<VisitSnapshot>()
        verifyBlocking(snapshotRepository) { saveVisitSnapshot(captor.capture()) }
        assertEquals(FIRST_VISIT_ID, captor.firstValue.visit.id)
        assertFalse(captor.firstValue.visit.isDone)
    }

    @Test
    fun `auto save snapshots an edited visit only once across multiple passes`() {
        // Arrange
        val snapshotRepositoryRef = MockReferenceHolder<SnapshotRepository>()
        val viewModel = createViewModel(snapshotRepositoryRef = snapshotRepositoryRef)
        viewModel.onEvent(VisitDetailViewModel.UiEvent.ViewCreated(householderId = HOUSEHOLDER_ID))
        val visit = viewModel.uiState.value.visitList.first()

        // Act — edit the visit, settle, then edit it again and settle again
        viewModel.onEvent(VisitDetailViewModel.UiEvent.VisitDoneChanged(value = true, visit = visit))
        mainDispatcherRule.dispatcher.scheduler.advanceUntilIdle()
        val draftedVisit = viewModel.uiState.value.visitList.first()
        viewModel.onEvent(
            VisitDetailViewModel.UiEvent.VisitSubjectChanged(
                visit = draftedVisit,
                value = "Edited subject",
                caretPosition = 0
            )
        )
        mainDispatcherRule.dispatcher.scheduler.advanceUntilIdle()

        // Assert — the committed visit was snapshotted exactly once, not on the second pass
        val snapshotRepository = requireNotNull(snapshotRepositoryRef.value)
        verifyBlocking(snapshotRepository, org.mockito.kotlin.times(1)) { saveVisitSnapshot(any()) }
    }

    @Test
    fun `auto save snapshots the committed householder before marking it a draft`() {
        // Arrange
        val snapshotRepositoryRef = MockReferenceHolder<SnapshotRepository>()
        val viewModel = createViewModel(snapshotRepositoryRef = snapshotRepositoryRef)
        viewModel.onEvent(VisitDetailViewModel.UiEvent.ViewCreated(householderId = HOUSEHOLDER_ID))

        // Act
        viewModel.onEvent(VisitDetailViewModel.UiEvent.HouseholderNameChanged("Changed Name"))
        mainDispatcherRule.dispatcher.scheduler.advanceUntilIdle()

        // Assert — the committed householder ("Test Name") was snapshotted
        val snapshotRepository = requireNotNull(snapshotRepositoryRef.value)
        val captor = org.mockito.kotlin.argumentCaptor<HouseholderSnapshot>()
        verifyBlocking(snapshotRepository) { saveHouseholderSnapshot(captor.capture()) }
        assertEquals("Test Name", captor.firstValue.householder.name)
    }

    @Test
    fun `auto save on a brand-new record marks householder draft without snapshotting`() {
        // Arrange — a new record has no committed rows in the DB
        val snapshotRepositoryRef = MockReferenceHolder<SnapshotRepository>()
        val viewModel = createViewModel(
            snapshotRepositoryRef = snapshotRepositoryRef,
            committedRowsExist = false
        )
        viewModel.onEvent(VisitDetailViewModel.UiEvent.ViewCreated(householderId = null))

        // Act — edit only a householder field
        viewModel.onEvent(VisitDetailViewModel.UiEvent.HouseholderNameChanged("New Name"))
        mainDispatcherRule.dispatcher.scheduler.advanceUntilIdle()

        // Assert — marked draft, but no snapshot written
        assertTrue(viewModel.uiState.value.householder.isDraft)
        val snapshotRepository = requireNotNull(snapshotRepositoryRef.value)
        verifyBlocking(snapshotRepository, org.mockito.kotlin.never()) { saveHouseholderSnapshot(any()) }
    }

    @Test
    fun `save deletes snapshots and finalizes householder draft flag`() {
        // Arrange
        val snapshotRepositoryRef = MockReferenceHolder<SnapshotRepository>()
        val viewModel = createViewModel(snapshotRepositoryRef = snapshotRepositoryRef)
        viewModel.onEvent(VisitDetailViewModel.UiEvent.ViewCreated(householderId = HOUSEHOLDER_ID))
        // Dirty the householder so it becomes a draft first.
        viewModel.onEvent(VisitDetailViewModel.UiEvent.HouseholderNameChanged("Edited Name"))
        mainDispatcherRule.dispatcher.scheduler.advanceUntilIdle()
        assertTrue(viewModel.uiState.value.householder.isDraft)

        // Act
        val visit = viewModel.uiState.value.visitList.first()
        viewModel.onEvent(VisitDetailViewModel.UiEvent.VisitDoneChanged(value = true, visit = visit))
        viewModel.onEvent(VisitDetailViewModel.UiEvent.SaveClicked)
        mainDispatcherRule.dispatcher.scheduler.advanceUntilIdle()

        // Assert
        val snapshotRepository = requireNotNull(snapshotRepositoryRef.value)
        verifyBlocking(snapshotRepository) { deleteHouseholderSnapshot(HOUSEHOLDER_ID) }
        verifyBlocking(snapshotRepository) { deleteVisitSnapshots(HOUSEHOLDER_ID) }
        assertFalse(viewModel.uiState.value.householder.isDraft)
        assertFalse(viewModel.uiState.value.hasDrafts)
    }

    @Test
    fun `save adds visits to the calendar when the preference is enabled`() {
        // Arrange
        val syncVisitCalendarEventRef = MockReferenceHolder<SyncVisitCalendarEventUseCase>()
        val viewModel = createViewModel(
            addVisitsToCalendar = true,
            syncVisitCalendarEventRef = syncVisitCalendarEventRef
        )
        viewModel.onEvent(VisitDetailViewModel.UiEvent.ViewCreated(householderId = HOUSEHOLDER_ID))

        // Act
        viewModel.onEvent(VisitDetailViewModel.UiEvent.SaveClicked)
        mainDispatcherRule.dispatcher.scheduler.advanceUntilIdle()

        // Assert
        verifyBlocking(requireNotNull(syncVisitCalendarEventRef.value)) {
            invoke(anyOrNull(), anyOrNull(), any(), any(), any(), any(), any(), anyOrNull())
        }
    }

    @Test
    fun `save skips the calendar when the preference is disabled`() {
        // Arrange
        val syncVisitCalendarEventRef = MockReferenceHolder<SyncVisitCalendarEventUseCase>()
        val viewModel = createViewModel(
            addVisitsToCalendar = false,
            syncVisitCalendarEventRef = syncVisitCalendarEventRef
        )
        viewModel.onEvent(VisitDetailViewModel.UiEvent.ViewCreated(householderId = HOUSEHOLDER_ID))

        // Act
        viewModel.onEvent(VisitDetailViewModel.UiEvent.SaveClicked)
        mainDispatcherRule.dispatcher.scheduler.advanceUntilIdle()

        // Assert
        verifyBlocking(requireNotNull(syncVisitCalendarEventRef.value), never()) {
            invoke(anyOrNull(), anyOrNull(), any(), any(), any(), any(), any(), anyOrNull())
        }
    }

    @Test
    fun `save passes the chosen calendar to the calendar sync`() {
        // Arrange
        val chosen = CalendarIdentity(
            accountType = "com.google",
            accountName = "user@gmail.com",
            ownerAccount = "ministry123@group.calendar.google.com"
        )
        val syncVisitCalendarEventRef = MockReferenceHolder<SyncVisitCalendarEventUseCase>()
        val viewModel = createViewModel(
            addVisitsToCalendar = true,
            savedPreferredCalendar = chosen,
            syncVisitCalendarEventRef = syncVisitCalendarEventRef
        )
        viewModel.onEvent(VisitDetailViewModel.UiEvent.ViewCreated(householderId = HOUSEHOLDER_ID))

        // Act
        viewModel.onEvent(VisitDetailViewModel.UiEvent.SaveClicked)
        mainDispatcherRule.dispatcher.scheduler.advanceUntilIdle()

        // Assert
        verifyBlocking(requireNotNull(syncVisitCalendarEventRef.value)) {
            invoke(anyOrNull(), argThat { preferredCalendar == chosen }, any(), any(), any(), any(), any(), anyOrNull())
        }
    }

    @Test
    fun `save keeps existing calendar event ids when the preference is disabled`() {
        // Arrange
        val visitRepositoryRef = MockReferenceHolder<VisitRepository>()
        val viewModel = createViewModel(
            addVisitsToCalendar = false,
            liveVisits = createVisitList().map { it.copy(calendarEventId = EXISTING_CALENDAR_EVENT_ID) },
            visitRepositoryRef = visitRepositoryRef
        )
        viewModel.onEvent(VisitDetailViewModel.UiEvent.ViewCreated(householderId = HOUSEHOLDER_ID))

        // Act
        viewModel.onEvent(VisitDetailViewModel.UiEvent.SaveClicked)
        mainDispatcherRule.dispatcher.scheduler.advanceUntilIdle()

        // Assert — events already on the calendar keep their id instead of being orphaned
        verifyBlocking(requireNotNull(visitRepositoryRef.value), atLeastOnce()) {
            save(argThat { calendarEventId == EXISTING_CALENDAR_EVENT_ID })
        }
    }

    @Test
    fun `save lets the calendar sync recognize events by the householder name they were saved under`() {
        // Arrange
        val syncVisitCalendarEventRef = MockReferenceHolder<SyncVisitCalendarEventUseCase>()
        val viewModel = createViewModel(
            addVisitsToCalendar = true,
            householderSnapshot = HouseholderSnapshot(createHouseholder().copy(name = SAVED_NAME)),
            syncVisitCalendarEventRef = syncVisitCalendarEventRef
        )
        viewModel.onEvent(VisitDetailViewModel.UiEvent.ViewCreated(householderId = HOUSEHOLDER_ID))

        // Act
        viewModel.onEvent(VisitDetailViewModel.UiEvent.SaveClicked)
        mainDispatcherRule.dispatcher.scheduler.advanceUntilIdle()

        // Assert
        verifyBlocking(requireNotNull(syncVisitCalendarEventRef.value)) {
            invoke(anyOrNull(), anyOrNull(), any(), any(), any(), any(), eq("Test Name"), eq(SAVED_NAME))
        }
    }

    @Test
    fun `deleting the householder deletes its events only when they carry its current or saved name`() {
        // Arrange
        val calendarEventManagerRef = MockReferenceHolder<CalendarEventManager>()
        val viewModel = createViewModel(
            liveVisits = createVisitList().map { it.copy(calendarEventId = EXISTING_CALENDAR_EVENT_ID) },
            householderSnapshot = HouseholderSnapshot(createHouseholder().copy(name = SAVED_NAME)),
            calendarEventManagerRef = calendarEventManagerRef
        )
        viewModel.onEvent(VisitDetailViewModel.UiEvent.ViewCreated(householderId = HOUSEHOLDER_ID))

        // Act
        viewModel.onEvent(VisitDetailViewModel.UiEvent.DeleteAccepted)
        mainDispatcherRule.dispatcher.scheduler.advanceUntilIdle()

        // Assert
        verifyBlocking(requireNotNull(calendarEventManagerRef.value)) {
            deleteEvent(eq(EXISTING_CALENDAR_EVENT_ID), eq(setOf("Test Name", SAVED_NAME)))
        }
    }

    @Test
    fun `onEvent with HouseholderNameChanged updates householder name`() {
        // Arrange
        val viewModel = createViewModel()

        // Act
        viewModel.onEvent(VisitDetailViewModel.UiEvent.HouseholderNameChanged("New Name"))

        // Assert
        assertEquals("New Name", viewModel.uiState.value.householder.name)
    }

    @Test
    fun `onEvent with HouseholderAddressChanged updates householder address`() {
        // Arrange
        val viewModel = createViewModel()

        // Act
        viewModel.onEvent(VisitDetailViewModel.UiEvent.HouseholderAddressChanged("New Address"))

        // Assert
        assertEquals("New Address", viewModel.uiState.value.householder.address)
    }

    @Test
    fun `onEvent with HouseholderNotesChanged updates householder notes`() {
        // Arrange
        val viewModel = createViewModel()

        // Act
        viewModel.onEvent(VisitDetailViewModel.UiEvent.HouseholderNotesChanged("Some notes"))

        // Assert
        assertEquals("Some notes", viewModel.uiState.value.householder.notes)
    }

    @Test
    fun `onEvent with ClearNameClicked clears householder name`() {
        // Arrange
        val viewModel = createViewModel()
        viewModel.onEvent(VisitDetailViewModel.UiEvent.HouseholderNameChanged("Test Name"))

        // Act
        viewModel.onEvent(VisitDetailViewModel.UiEvent.ClearNameClicked)

        // Assert
        assertEquals("", viewModel.uiState.value.householder.name)
    }

    @Test
    fun `onEvent with ClearAddressClicked clears householder address`() {
        // Arrange
        val viewModel = createViewModel()
        viewModel.onEvent(VisitDetailViewModel.UiEvent.HouseholderAddressChanged("Test Address"))

        // Act
        viewModel.onEvent(VisitDetailViewModel.UiEvent.ClearAddressClicked)

        // Assert
        assertEquals("", viewModel.uiState.value.householder.address)
    }

    @Test
    fun `onEvent with ClearNotesClicked clears householder notes`() {
        // Arrange
        val viewModel = createViewModel()
        viewModel.onEvent(VisitDetailViewModel.UiEvent.HouseholderNotesChanged("Some notes"))

        // Act
        viewModel.onEvent(VisitDetailViewModel.UiEvent.ClearNotesClicked)

        // Assert
        assertEquals("", viewModel.uiState.value.householder.notes)
    }

    @Test
    fun `onEvent with HouseholderNotesChanged shows clear button when field is focused`() {
        // Arrange
        val viewModel = createViewModel()
        viewModel.onEvent(VisitDetailViewModel.UiEvent.NotesFocusChanged(hasFocus = true))

        // Act
        viewModel.onEvent(VisitDetailViewModel.UiEvent.HouseholderNotesChanged("Some notes"))

        // Assert
        assertTrue(viewModel.uiState.value.householder.showClearNotes)
    }

    @Test
    fun `onEvent with HouseholderNotesChanged hides clear button when notes is empty`() {
        // Arrange
        val viewModel = createViewModel()
        viewModel.onEvent(VisitDetailViewModel.UiEvent.HouseholderNotesChanged("Some notes"))

        // Act
        viewModel.onEvent(VisitDetailViewModel.UiEvent.HouseholderNotesChanged(""))

        // Assert
        assertFalse(viewModel.uiState.value.householder.showClearNotes)
    }

    @Test
    fun `onEvent with ClearNotesClicked hides clear button`() {
        // Arrange
        val viewModel = createViewModel()
        viewModel.onEvent(VisitDetailViewModel.UiEvent.HouseholderNotesChanged("Some notes"))

        // Act
        viewModel.onEvent(VisitDetailViewModel.UiEvent.ClearNotesClicked)

        // Assert
        assertFalse(viewModel.uiState.value.householder.showClearNotes)
    }

    @Test
    fun `onEvent with NotesFocusChanged gaining focus shows clear and hides expand when notes has content`() {
        // Arrange
        val viewModel = createViewModel()
        viewModel.onEvent(VisitDetailViewModel.UiEvent.HouseholderNotesChanged("Some notes"))

        // Act
        viewModel.onEvent(VisitDetailViewModel.UiEvent.NotesFocusChanged(hasFocus = true))

        // Assert
        assertTrue(viewModel.uiState.value.householder.showClearNotes)
    }

    @Test
    fun `onEvent with NotesFocusChanged losing focus hides clear button when notes has content`() {
        // Arrange
        val viewModel = createViewModel()
        viewModel.onEvent(VisitDetailViewModel.UiEvent.HouseholderNotesChanged("Line 1\nLine 2"))
        viewModel.onEvent(VisitDetailViewModel.UiEvent.NotesFocusChanged(hasFocus = true))

        // Act
        viewModel.onEvent(VisitDetailViewModel.UiEvent.NotesFocusChanged(hasFocus = false))

        // Assert
        assertFalse(viewModel.uiState.value.householder.showClearNotes)
    }

    @Test
    fun `onEvent with NotesFocusChanged losing focus hides clear button when notes is empty`() {
        // Arrange
        val viewModel = createViewModel()

        // Act
        viewModel.onEvent(VisitDetailViewModel.UiEvent.NotesFocusChanged(hasFocus = false))

        // Assert
        assertFalse(viewModel.uiState.value.householder.showClearNotes)
    }

    @Test
    fun `onEvent with NotesFocusChanged gaining focus hides clear button when notes is empty`() {
        // Arrange
        val viewModel = createViewModel()

        // Act
        viewModel.onEvent(VisitDetailViewModel.UiEvent.NotesFocusChanged(hasFocus = true))

        // Assert
        assertFalse(viewModel.uiState.value.householder.showClearNotes)
    }

    @Test
    fun `onEvent with ExpandNotesClicked toggles isNotesExpanded to true`() {
        // Arrange
        val viewModel = createViewModel()
        assertFalse(viewModel.uiState.value.householder.isNotesExpanded)

        // Act
        viewModel.onEvent(VisitDetailViewModel.UiEvent.ExpandNotesClicked)

        // Assert
        assertTrue(viewModel.uiState.value.householder.isNotesExpanded)
    }

    @Test
    fun `onEvent with ExpandNotesClicked toggles isNotesExpanded back to false`() {
        // Arrange
        val viewModel = createViewModel()
        viewModel.onEvent(VisitDetailViewModel.UiEvent.ExpandNotesClicked)
        assertTrue(viewModel.uiState.value.householder.isNotesExpanded)

        // Act
        viewModel.onEvent(VisitDetailViewModel.UiEvent.ExpandNotesClicked)

        // Assert
        assertFalse(viewModel.uiState.value.householder.isNotesExpanded)
    }

    @Test
    fun `ViewCreated with existing householder does not set showClearNotes on load`() {
        // Arrange — default householder has single-line "Test Notes"
        val viewModel = createViewModel()

        // Act
        viewModel.onEvent(VisitDetailViewModel.UiEvent.ViewCreated(householderId = HOUSEHOLDER_ID))

        // Assert
        assertFalse(viewModel.uiState.value.householder.showClearNotes)
    }


    @Test
    fun `onEvent with NameFocusChanged gaining focus hides showCopyData`() {
        // Arrange
        val viewModel = createViewModel()

        // Act
        viewModel.onEvent(VisitDetailViewModel.UiEvent.NameFocusChanged(hasFocus = true))

        // Assert
        assertFalse(viewModel.uiState.value.householder.showCopyData)
    }

    @Test
    fun `onEvent with NameFocusChanged losing focus shows showCopyData`() {
        // Arrange
        val viewModel = createViewModel()
        viewModel.onEvent(VisitDetailViewModel.UiEvent.NameFocusChanged(hasFocus = true))
        assertFalse(viewModel.uiState.value.householder.showCopyData)

        // Act
        viewModel.onEvent(VisitDetailViewModel.UiEvent.NameFocusChanged(hasFocus = false))

        // Assert
        assertTrue(viewModel.uiState.value.householder.showCopyData)
    }

    @Test
    fun `initial state has showCopyData true`() {
        // Arrange & Act
        val viewModel = createViewModel()

        // Assert
        assertTrue(viewModel.uiState.value.householder.showCopyData)
    }

    @Test
    fun `onEvent with AddVisitClicked adds a new visit`() {
        // Arrange
        val viewModel = createViewModel()
        val initialCount = viewModel.uiState.value.visitList.size

        // Act
        viewModel.onEvent(VisitDetailViewModel.UiEvent.AddVisitClicked)

        // Assert
        assertEquals(initialCount + 1, viewModel.uiState.value.visitList.size)
    }

    @Test
    fun `onEvent with DeleteClicked shows delete confirmation`() {
        // Arrange
        val viewModel = createViewModel()

        // Act
        viewModel.onEvent(VisitDetailViewModel.UiEvent.DeleteClicked)

        // Assert
        assertEquals(
            VisitDetailViewModel.UiEventState.DeleteConfirmation,
            viewModel.uiState.value.eventState
        )
    }

    @Test
    fun `onEvent with DeleteDismissed returns to Idle state`() {
        // Arrange
        val viewModel = createViewModel()
        viewModel.onEvent(VisitDetailViewModel.UiEvent.DeleteClicked)

        // Act
        viewModel.onEvent(VisitDetailViewModel.UiEvent.DeleteDismissed)

        // Assert
        assertEquals(
            VisitDetailViewModel.UiEventState.Idle,
            viewModel.uiState.value.eventState
        )
    }

    @Test
    fun `onEvent with LocationRationaleAccepted shows permission dialog`() {
        // Arrange
        val viewModel = createViewModel()

        // Act
        viewModel.onEvent(VisitDetailViewModel.UiEvent.LocationRationaleAccepted)

        // Assert
        assertFalse(viewModel.uiState.value.showLocationRationale)
        assertTrue(viewModel.uiState.value.showLocationPermissionDialog)
    }

    @Test
    fun `onEvent with LocationRationaleDismissed hides rationale and permission dialog`() {
        // Arrange
        val viewModel = createViewModel()

        // Act
        viewModel.onEvent(VisitDetailViewModel.UiEvent.LocationRationaleDismissed)

        // Assert
        assertFalse(viewModel.uiState.value.showLocationRationale)
        assertFalse(viewModel.uiState.value.showLocationPermissionDialog)
    }

    @Test
    fun `onEvent with LocationPermissionDialogShown hides permission dialog`() {
        // Arrange
        val viewModel = createViewModel()
        viewModel.onEvent(VisitDetailViewModel.UiEvent.LocationRationaleAccepted)
        assertTrue(viewModel.uiState.value.showLocationPermissionDialog)

        // Act
        viewModel.onEvent(VisitDetailViewModel.UiEvent.LocationPermissionDialogShown)

        // Assert
        assertFalse(viewModel.uiState.value.showLocationPermissionDialog)
    }

    @Test
    fun `onEvent with VisitDateDismissed returns to Idle state`() {
        // Arrange
        val viewModel = createViewModel()
        viewModel.onEvent(VisitDetailViewModel.UiEvent.ViewCreated(householderId = null))
        val visit = viewModel.uiState.value.visitList.first()
        viewModel.onEvent(VisitDetailViewModel.UiEvent.VisitDateClicked(visit))

        // Act
        viewModel.onEvent(VisitDetailViewModel.UiEvent.VisitDateDismissed)

        // Assert
        assertEquals(
            VisitDetailViewModel.UiEventState.Idle,
            viewModel.uiState.value.eventState
        )
    }

    @Test
    fun `onEvent with SnackbarDismissed returns to Idle state`() {
        // Arrange
        val viewModel = createViewModel()

        // Act
        viewModel.onEvent(VisitDetailViewModel.UiEvent.SnackbarDismissed)

        // Assert
        assertEquals(
            VisitDetailViewModel.UiEventState.Idle,
            viewModel.uiState.value.eventState
        )
    }

    @Test
    fun `onEvent with CopyVisitDataClicked copies householder data to clipboard`() {
        // Arrange
        val clipboardHandlerRef = MockReferenceHolder<ClipboardHandler>()
        val viewModel = createViewModel(clipboardHandlerRef = clipboardHandlerRef)
        viewModel.onEvent(VisitDetailViewModel.UiEvent.ViewCreated(householderId = HOUSEHOLDER_ID))

        // Act
        viewModel.onEvent(VisitDetailViewModel.UiEvent.CopyVisitDataClicked)

        // Assert
        val clipboardHandler = requireNotNull(clipboardHandlerRef.value)
        verify(clipboardHandler).copyToClipboard(any())
        assertEquals(
            VisitDetailViewModel.UiEventState.CopiedToClipboard,
            viewModel.uiState.value.eventState
        )
    }

    @Test
    fun `onEvent with CopyVisitDataClicked includes name and address`() {
        // Arrange
        val clipboardHandlerRef = MockReferenceHolder<ClipboardHandler>()
        val viewModel = createViewModel(clipboardHandlerRef = clipboardHandlerRef)
        viewModel.onEvent(VisitDetailViewModel.UiEvent.ViewCreated(householderId = HOUSEHOLDER_ID))

        // Act
        viewModel.onEvent(VisitDetailViewModel.UiEvent.CopyVisitDataClicked)

        // Assert
        val clipboardHandler = requireNotNull(clipboardHandlerRef.value)
        val captor = org.mockito.kotlin.argumentCaptor<String>()
        verify(clipboardHandler).copyToClipboard(captor.capture())
        val copiedText = captor.firstValue
        assertTrue(copiedText.contains("Test Name"))
        assertTrue(copiedText.contains("Test Address"))
    }

    @Test
    fun `onEvent with CopyVisitDataClicked includes notes when present`() {
        // Arrange
        val clipboardHandlerRef = MockReferenceHolder<ClipboardHandler>()
        val viewModel = createViewModel(clipboardHandlerRef = clipboardHandlerRef)
        viewModel.onEvent(VisitDetailViewModel.UiEvent.ViewCreated(householderId = HOUSEHOLDER_ID))

        // Act
        viewModel.onEvent(VisitDetailViewModel.UiEvent.CopyVisitDataClicked)

        // Assert
        val clipboardHandler = requireNotNull(clipboardHandlerRef.value)
        val captor = org.mockito.kotlin.argumentCaptor<String>()
        verify(clipboardHandler).copyToClipboard(captor.capture())
        val copiedText = captor.firstValue
        assertTrue(copiedText.contains("Test Notes"))
    }

    @Test
    fun `onEvent with CopyVisitDataClicked includes pending visit data`() {
        // Arrange
        val clipboardHandlerRef = MockReferenceHolder<ClipboardHandler>()
        val viewModel = createViewModel(clipboardHandlerRef = clipboardHandlerRef)
        viewModel.onEvent(VisitDetailViewModel.UiEvent.ViewCreated(householderId = HOUSEHOLDER_ID))

        // Act
        viewModel.onEvent(VisitDetailViewModel.UiEvent.CopyVisitDataClicked)

        // Assert
        val clipboardHandler = requireNotNull(clipboardHandlerRef.value)
        val captor = org.mockito.kotlin.argumentCaptor<String>()
        verify(clipboardHandler).copyToClipboard(captor.capture())
        assertTrue(captor.firstValue.contains("Subject 1"))
    }

    @Test
    fun `onEvent with CopyVisitDataClicked includes google maps url when lat long present`() {
        // Arrange
        val clipboardHandlerRef = MockReferenceHolder<ClipboardHandler>()
        val viewModel = createViewModel(
            clipboardHandlerRef = clipboardHandlerRef,
            householderLatitude = 40.7128,
            householderLongitude = -74.0060
        )
        viewModel.onEvent(VisitDetailViewModel.UiEvent.ViewCreated(householderId = HOUSEHOLDER_ID))

        // Act
        viewModel.onEvent(VisitDetailViewModel.UiEvent.CopyVisitDataClicked)

        // Assert
        val clipboardHandler = requireNotNull(clipboardHandlerRef.value)
        val captor = org.mockito.kotlin.argumentCaptor<String>()
        verify(clipboardHandler).copyToClipboard(captor.capture())
        val copiedText = captor.firstValue
        assertTrue(copiedText.contains("https://www.google.com/maps/search/?api=1&query=40.7128,-74.006"))
    }

    @Test
    fun `onEvent with CopyVisitDataClicked excludes google maps url when lat long absent`() {
        // Arrange
        val clipboardHandlerRef = MockReferenceHolder<ClipboardHandler>()
        val viewModel = createViewModel(clipboardHandlerRef = clipboardHandlerRef)
        viewModel.onEvent(VisitDetailViewModel.UiEvent.ViewCreated(householderId = HOUSEHOLDER_ID))

        // Act
        viewModel.onEvent(VisitDetailViewModel.UiEvent.CopyVisitDataClicked)

        // Assert
        val clipboardHandler = requireNotNull(clipboardHandlerRef.value)
        val captor = org.mockito.kotlin.argumentCaptor<String>()
        verify(clipboardHandler).copyToClipboard(captor.capture())
        val copiedText = captor.firstValue
        assertFalse(copiedText.contains("google.com/maps"))
    }

    @Test
    fun `onEvent with CopyVisitDataClicked excludes preferred day when ANY`() {
        // Arrange
        val clipboardHandlerRef = MockReferenceHolder<ClipboardHandler>()
        val viewModel = createViewModel(clipboardHandlerRef = clipboardHandlerRef)
        viewModel.onEvent(VisitDetailViewModel.UiEvent.ViewCreated(householderId = HOUSEHOLDER_ID))

        // Act
        viewModel.onEvent(VisitDetailViewModel.UiEvent.CopyVisitDataClicked)

        // Assert
        val clipboardHandler = requireNotNull(clipboardHandlerRef.value)
        val captor = org.mockito.kotlin.argumentCaptor<String>()
        verify(clipboardHandler).copyToClipboard(captor.capture())
        val copiedText = captor.firstValue
        assertFalse(copiedText.contains("Any"))
    }

    @Test
    fun `onEvent with CopyVisitDataClicked includes preferred day when not ANY`() {
        // Arrange
        val clipboardHandlerRef = MockReferenceHolder<ClipboardHandler>()
        val viewModel = createViewModel(
            clipboardHandlerRef = clipboardHandlerRef,
            householderPreferredDay = VisitPreferredDay.MONDAY
        )
        viewModel.onEvent(VisitDetailViewModel.UiEvent.ViewCreated(householderId = HOUSEHOLDER_ID))

        // Act
        viewModel.onEvent(VisitDetailViewModel.UiEvent.CopyVisitDataClicked)

        // Assert
        val clipboardHandler = requireNotNull(clipboardHandlerRef.value)
        val captor = org.mockito.kotlin.argumentCaptor<String>()
        verify(clipboardHandler).copyToClipboard(captor.capture())
        val copiedText = captor.firstValue
        assertTrue(copiedText.contains("Monday"))
    }

    @Test
    fun `onEvent with CopyVisitDataClicked includes preferred time when not ANY`() {
        // Arrange
        val clipboardHandlerRef = MockReferenceHolder<ClipboardHandler>()
        val viewModel = createViewModel(
            clipboardHandlerRef = clipboardHandlerRef,
            householderPreferredTime = VisitPreferredTime.MORNING
        )
        viewModel.onEvent(VisitDetailViewModel.UiEvent.ViewCreated(householderId = HOUSEHOLDER_ID))

        // Act
        viewModel.onEvent(VisitDetailViewModel.UiEvent.CopyVisitDataClicked)

        // Assert
        val clipboardHandler = requireNotNull(clipboardHandlerRef.value)
        val captor = org.mockito.kotlin.argumentCaptor<String>()
        verify(clipboardHandler).copyToClipboard(captor.capture())
        val copiedText = captor.firstValue
        assertTrue(copiedText.contains("Morning"))
    }

    @Test
    fun `onEvent with PreferredDayChanged sets hasVisitTimeError on pending visits when invalid`() {
        // Arrange
        val viewModel = createViewModel(visitTimeValidResult = false)
        viewModel.onEvent(VisitDetailViewModel.UiEvent.ViewCreated(householderId = HOUSEHOLDER_ID))

        // Act
        viewModel.onEvent(VisitDetailViewModel.UiEvent.PreferredDayChanged(VisitPreferredDay.MONDAY))

        // Assert
        assertTrue(viewModel.uiState.value.visitList.first().hasVisitTimeError)
    }

    @Test
    fun `onEvent with PreferredDayChanged clears hasVisitTimeError on pending visits when valid`() {
        // Arrange
        val viewModel = createViewModel(visitTimeValidResult = true)
        viewModel.onEvent(VisitDetailViewModel.UiEvent.ViewCreated(householderId = HOUSEHOLDER_ID))

        // Act
        viewModel.onEvent(VisitDetailViewModel.UiEvent.PreferredDayChanged(VisitPreferredDay.MONDAY))

        // Assert
        assertFalse(viewModel.uiState.value.visitList.first().hasVisitTimeError)
    }

    @Test
    fun `onEvent with PreferredTimeChanged sets hasVisitTimeError on pending visits when invalid`() {
        // Arrange
        val viewModel = createViewModel(visitTimeValidResult = false)
        viewModel.onEvent(VisitDetailViewModel.UiEvent.ViewCreated(householderId = HOUSEHOLDER_ID))

        // Act
        viewModel.onEvent(VisitDetailViewModel.UiEvent.PreferredTimeChanged(VisitPreferredTime.MORNING))

        // Assert
        assertTrue(viewModel.uiState.value.visitList.first().hasVisitTimeError)
    }

    @Test
    fun `onEvent with PreferredTimeChanged clears hasVisitTimeError on pending visits when valid`() {
        // Arrange
        val viewModel = createViewModel(visitTimeValidResult = true)
        viewModel.onEvent(VisitDetailViewModel.UiEvent.ViewCreated(householderId = HOUSEHOLDER_ID))

        // Act
        viewModel.onEvent(VisitDetailViewModel.UiEvent.PreferredTimeChanged(VisitPreferredTime.MORNING))

        // Assert
        assertFalse(viewModel.uiState.value.visitList.first().hasVisitTimeError)
    }

    @Test
    fun `onEvent with VisitDateAccepted sets hasVisitTimeError when invalid`() {
        // Arrange
        val viewModel = createViewModel(visitTimeValidResult = false)
        viewModel.onEvent(VisitDetailViewModel.UiEvent.ViewCreated(householderId = HOUSEHOLDER_ID))
        val visit = viewModel.uiState.value.visitList.first()

        // Act
        viewModel.onEvent(VisitDetailViewModel.UiEvent.VisitDateAccepted(visit, TEST_DATE_TIME.plusDays(1)))

        // Assert
        assertTrue(viewModel.uiState.value.visitList.first().hasVisitTimeError)
    }

    @Test
    fun `onEvent with VisitDateAccepted clears hasVisitTimeError when valid`() {
        // Arrange
        val viewModel = createViewModel(visitTimeValidResult = true)
        viewModel.onEvent(VisitDetailViewModel.UiEvent.ViewCreated(householderId = HOUSEHOLDER_ID))
        val visit = viewModel.uiState.value.visitList.first()

        // Act
        viewModel.onEvent(VisitDetailViewModel.UiEvent.VisitDateAccepted(visit, TEST_DATE_TIME.plusDays(1)))

        // Assert
        assertFalse(viewModel.uiState.value.visitList.first().hasVisitTimeError)
    }

    @Test
    fun `onEvent with VisitAgreedChanged updates the visit and persists it via auto save`() {
        // Arrange
        val visitRepositoryRef = MockReferenceHolder<VisitRepository>()
        val viewModel = createViewModel(visitRepositoryRef = visitRepositoryRef)
        viewModel.onEvent(VisitDetailViewModel.UiEvent.ViewCreated(householderId = HOUSEHOLDER_ID))
        val visit = viewModel.uiState.value.visitList.first()

        // Act
        viewModel.onEvent(VisitDetailViewModel.UiEvent.VisitAgreedChanged(visit, value = true))
        mainDispatcherRule.dispatcher.scheduler.advanceUntilIdle()

        // Assert
        assertTrue(viewModel.uiState.value.visitList.first().isAgreed)
        val captor = org.mockito.kotlin.argumentCaptor<Visit>()
        verifyBlocking(requireNotNull(visitRepositoryRef.value)) { save(captor.capture()) }
        assertTrue(captor.lastValue.isAgreed)
    }

    @Test
    fun `onEvent with VisitDateAccepted on a new date clears the agreement and shows the notice`() {
        // Arrange
        val viewModel = createViewModel(liveVisits = createVisitList().map { it.copy(isAgreed = true) })
        viewModel.onEvent(VisitDetailViewModel.UiEvent.ViewCreated(householderId = HOUSEHOLDER_ID))
        val visit = viewModel.uiState.value.visitList.first()

        // Act
        viewModel.onEvent(VisitDetailViewModel.UiEvent.VisitDateAccepted(visit, TEST_DATE_TIME.plusDays(1)))

        // Assert
        assertFalse(viewModel.uiState.value.visitList.first().isAgreed)
        assertTrue(viewModel.uiState.value.showRescheduledNotice)
    }

    @Test
    fun `onEvent with VisitDateAccepted on the same date keeps the agreement`() {
        // Arrange
        val viewModel = createViewModel(liveVisits = createVisitList().map { it.copy(isAgreed = true) })
        viewModel.onEvent(VisitDetailViewModel.UiEvent.ViewCreated(householderId = HOUSEHOLDER_ID))
        val visit = viewModel.uiState.value.visitList.first()

        // Act
        viewModel.onEvent(VisitDetailViewModel.UiEvent.VisitDateAccepted(visit, TEST_DATE_TIME))

        // Assert
        assertTrue(viewModel.uiState.value.visitList.first().isAgreed)
        assertFalse(viewModel.uiState.value.showRescheduledNotice)
    }

    @Test
    fun `onEvent with VisitDateAccepted shows no notice for a visit that was not agreed`() {
        // Arrange
        val viewModel = createViewModel()
        viewModel.onEvent(VisitDetailViewModel.UiEvent.ViewCreated(householderId = HOUSEHOLDER_ID))
        val visit = viewModel.uiState.value.visitList.first()

        // Act
        viewModel.onEvent(VisitDetailViewModel.UiEvent.VisitDateAccepted(visit, TEST_DATE_TIME.plusDays(1)))

        // Assert
        assertFalse(viewModel.uiState.value.showRescheduledNotice)
    }

    @Test
    fun `a visit is overdue from the day after its date until it is done`() {
        // Arrange
        val viewModel = createViewModel()
        viewModel.onEvent(VisitDetailViewModel.UiEvent.ViewCreated(householderId = HOUSEHOLDER_ID))
        val uiState = viewModel.uiState.value
        val template = uiState.visitList.first()
        fun visitOn(date: LocalDateTime, isDone: Boolean = false) =
            template.copy(editable = template.editable.copy(date = date, isDone = isDone))

        // Assert
        assertTrue(uiState.isOverdue(visitOn(TEST_DATE_TIME.minusDays(1))))
        assertFalse(uiState.isOverdue(visitOn(TEST_DATE_TIME.minusDays(1), isDone = true)))
        assertFalse(uiState.isOverdue(visitOn(TEST_DATE_TIME.minusHours(1))))
        assertFalse(uiState.isOverdue(visitOn(TEST_DATE_TIME.plusDays(1))))
    }

    @Test
    fun `agreeing on the new date dismisses the rescheduled notice`() {
        // Arrange
        val viewModel = createViewModel(liveVisits = createVisitList().map { it.copy(isAgreed = true) })
        viewModel.onEvent(VisitDetailViewModel.UiEvent.ViewCreated(householderId = HOUSEHOLDER_ID))
        val visit = viewModel.uiState.value.visitList.first()
        viewModel.onEvent(VisitDetailViewModel.UiEvent.VisitDateAccepted(visit, TEST_DATE_TIME.plusDays(1)))
        val movedVisit = viewModel.uiState.value.visitList.first()

        // Act
        viewModel.onEvent(VisitDetailViewModel.UiEvent.VisitAgreedChanged(movedVisit, value = true))

        // Assert
        assertTrue(viewModel.uiState.value.visitList.first().isAgreed)
        assertFalse(viewModel.uiState.value.showRescheduledNotice)
    }

    @Test
    fun `onEvent with VisitDoneChanged to true clears hasVisitTimeError`() {
        // Arrange - trigger a validation error first
        val viewModel = createViewModel(visitTimeValidResult = false)
        viewModel.onEvent(VisitDetailViewModel.UiEvent.ViewCreated(householderId = HOUSEHOLDER_ID))
        viewModel.onEvent(VisitDetailViewModel.UiEvent.PreferredDayChanged(VisitPreferredDay.MONDAY))
        val visit = viewModel.uiState.value.visitList.first()
        assertTrue(visit.hasVisitTimeError)

        // Act
        viewModel.onEvent(VisitDetailViewModel.UiEvent.VisitDoneChanged(visit, true))

        // Assert
        assertFalse(viewModel.uiState.value.visitList.first().hasVisitTimeError)
    }

    @Test
    fun `onEvent with VisitDoneChanged to false preserves hasVisitTimeError when error already present`() {
        // Arrange - trigger a validation error on a pending (not-done) visit
        val viewModel = createViewModel(visitTimeValidResult = false)
        viewModel.onEvent(VisitDetailViewModel.UiEvent.ViewCreated(householderId = HOUSEHOLDER_ID))
        viewModel.onEvent(VisitDetailViewModel.UiEvent.PreferredDayChanged(VisitPreferredDay.MONDAY))
        val visit = viewModel.uiState.value.visitList.first()
        assertTrue(visit.hasVisitTimeError)
        assertFalse(visit.isDone)

        // Act - re-dispatch not-done on a visit that already has an error
        viewModel.onEvent(VisitDetailViewModel.UiEvent.VisitDoneChanged(visit, false))

        // Assert
        assertTrue(viewModel.uiState.value.visitList.first().hasVisitTimeError)
    }

    @Test
    fun `revalidatePendingVisits does not set hasVisitTimeError on done visits`() {
        // Arrange - mark the visit as done first, then trigger revalidation with invalid result
        val viewModel = createViewModel(visitTimeValidResult = false)
        viewModel.onEvent(VisitDetailViewModel.UiEvent.ViewCreated(householderId = HOUSEHOLDER_ID))
        val visit = viewModel.uiState.value.visitList.first()
        viewModel.onEvent(VisitDetailViewModel.UiEvent.VisitDoneChanged(visit, true))

        // Act
        viewModel.onEvent(VisitDetailViewModel.UiEvent.PreferredDayChanged(VisitPreferredDay.MONDAY))

        // Assert - done visit should never have a time error
        assertFalse(viewModel.uiState.value.visitList.first().hasVisitTimeError)
    }

    @Test
    fun `onEvent with VisitTypeListDismissed collapses visit type list`() {
        // Arrange
        val viewModel = createViewModel()
        viewModel.onEvent(VisitDetailViewModel.UiEvent.ViewCreated(householderId = null))
        viewModel.onEvent(
            VisitDetailViewModel.UiEvent.VisitTypeClicked(viewModel.uiState.value.visitList.first())
        )
        val expandedVisit = viewModel.uiState.value.visitList.first()
        assertTrue(expandedVisit.isVisitTypeListExpanded)

        // Act
        viewModel.onEvent(VisitDetailViewModel.UiEvent.VisitTypeListDismissed(expandedVisit))

        // Assert
        assertFalse(viewModel.uiState.value.visitList.first().isVisitTypeListExpanded)
    }

    @Test
    fun `hasDrafts is true when the loaded householder is a draft`() {
        // Arrange — the committed householder row is itself a draft (e.g. a reopened draft session)
        val viewModel = createViewModel(householderIsDraft = true)

        // Act
        viewModel.onEvent(VisitDetailViewModel.UiEvent.ViewCreated(householderId = HOUSEHOLDER_ID))

        // Assert
        assertTrue(viewModel.uiState.value.householder.isDraft)
        assertTrue(viewModel.uiState.value.hasDrafts)
    }

    @Test
    fun `adding a visit to a committed record makes hasDrafts true after autosave`() {
        // Arrange
        val viewModel = createViewModel()
        viewModel.onEvent(VisitDetailViewModel.UiEvent.ViewCreated(householderId = HOUSEHOLDER_ID))
        assertFalse(viewModel.uiState.value.hasDrafts)

        // Act — add a visit and let the debounced autosave run
        viewModel.onEvent(VisitDetailViewModel.UiEvent.AddVisitClicked)
        mainDispatcherRule.dispatcher.scheduler.advanceUntilIdle()

        // Assert
        assertTrue(viewModel.uiState.value.hasDrafts)
    }

    @Test
    fun `undo changes confirmed restores committed householder and visits from snapshot`() {
        // Arrange — a committed householder snapshot exists (name "Test Name").
        val committedSnapshot = HouseholderSnapshot(
            Householder(
                id = HOUSEHOLDER_ID,
                name = "Test Name",
                address = "Test Address",
                notes = "Test Notes"
            )
        )
        val snapshotRepositoryRef = MockReferenceHolder<SnapshotRepository>()
        val householderRepositoryRef = MockReferenceHolder<HouseholderRepository>()
        val viewModel = createViewModel(
            snapshotRepositoryRef = snapshotRepositoryRef,
            householderRepositoryRef = householderRepositoryRef,
            householderSnapshot = committedSnapshot
        )
        viewModel.onEvent(VisitDetailViewModel.UiEvent.ViewCreated(householderId = HOUSEHOLDER_ID))

        // Dirty the householder so it is a draft -> restore (not delete) branch on discard.
        viewModel.onEvent(VisitDetailViewModel.UiEvent.HouseholderNameChanged("Edited Name"))
        mainDispatcherRule.dispatcher.scheduler.advanceUntilIdle()

        // Act
        viewModel.onEvent(VisitDetailViewModel.UiEvent.UndoChangesConfirmed)
        mainDispatcherRule.dispatcher.scheduler.advanceUntilIdle()

        // Assert — snapshot restored to the live table, snapshots consumed, UI reset
        val householderRepository = requireNotNull(householderRepositoryRef.value)
        val snapshotRepository = requireNotNull(snapshotRepositoryRef.value)
        val captor = org.mockito.kotlin.argumentCaptor<Householder>()
        // save() is called by both the draft autosave and the restore, so capture all calls.
        verifyBlocking(householderRepository, org.mockito.kotlin.atLeastOnce()) { save(captor.capture()) }
        assertTrue(captor.allValues.any { it.name == "Test Name" && !it.isDraft })
        verifyBlocking(snapshotRepository) { deleteHouseholderSnapshot(HOUSEHOLDER_ID) }
        verifyBlocking(snapshotRepository) { deleteVisitSnapshots(HOUSEHOLDER_ID) }
        assertFalse(viewModel.uiState.value.hasDrafts)
        assertEquals(VisitDetailViewModel.UiEventState.Idle, viewModel.uiState.value.eventState)
    }

    @Test
    fun `undo changes confirmed on a brand-new record deletes it and resets to empty form`() {
        // Arrange — new record: no committed rows (committedRowsExist = false), no snapshots (default)
        val householderRepositoryRef = MockReferenceHolder<HouseholderRepository>()
        val viewModel = createViewModel(
            householderRepositoryRef = householderRepositoryRef,
            committedRowsExist = false
        )
        viewModel.onEvent(VisitDetailViewModel.UiEvent.ViewCreated(householderId = null))
        viewModel.onEvent(VisitDetailViewModel.UiEvent.HouseholderNameChanged("New Name"))
        mainDispatcherRule.dispatcher.scheduler.advanceUntilIdle()
        val newId = viewModel.uiState.value.householder.id

        // Act
        viewModel.onEvent(VisitDetailViewModel.UiEvent.UndoChangesConfirmed)
        mainDispatcherRule.dispatcher.scheduler.advanceUntilIdle()

        // Assert — draft row deleted, form reset to empty, still on screen (not dismissed)
        val householderRepository = requireNotNull(householderRepositoryRef.value)
        verifyBlocking(householderRepository) { deleteById(newId) }
        assertEquals("", viewModel.uiState.value.householder.name)
        assertFalse(viewModel.uiState.value.hasDrafts)
        assertEquals(1, viewModel.uiState.value.visitList.size)
        assertEquals(VisitDetailViewModel.UiEventState.Idle, viewModel.uiState.value.eventState)
    }

    @Test
    fun `visit subject focus lost after undo on a brand-new record is ignored`() {
        // Arrange — the subject field is focused while undo swaps in a fresh visit with a new id
        val viewModel = createViewModel(committedRowsExist = false, uniqueGeneratedIds = true)
        viewModel.onEvent(VisitDetailViewModel.UiEvent.ViewCreated(householderId = null))
        val discardedVisit = viewModel.uiState.value.visitList.first()
        viewModel.onEvent(
            VisitDetailViewModel.UiEvent.VisitSubjectChanged(
                value = "a",
                visit = discardedVisit,
                caretPosition = 1
            )
        )
        mainDispatcherRule.dispatcher.scheduler.advanceUntilIdle()
        viewModel.onEvent(VisitDetailViewModel.UiEvent.UndoChangesConfirmed)
        mainDispatcherRule.dispatcher.scheduler.advanceUntilIdle()
        val resetVisitList = viewModel.uiState.value.visitList

        // Act — the removed field reports its focus loss for the discarded visit
        viewModel.onEvent(
            VisitDetailViewModel.UiEvent.VisitSubjectFocusChanged(
                hasFocus = false,
                visit = discardedVisit
            )
        )

        // Assert
        assertEquals(resetVisitList, viewModel.uiState.value.visitList)
    }

    @Test
    fun `undo changes confirmed deletes session-added draft visits`() {
        // Arrange — DB has one committed visit plus one session-added draft visit (no snapshot).
        val addedVisitId = UUID.fromString("aaaaaaaa-bbbb-cccc-dddd-eeeeeeeeeeee")
        val committedVisit = Visit(
            id = FIRST_VISIT_ID,
            subject = "Subject 1",
            date = TEST_DATE_TIME,
            isDone = false,
            householderId = HOUSEHOLDER_ID,
            orderIndex = 0,
            visitType = VisitType.FIRST_VISIT,
            nextConversationId = null,
            isDraft = false
        )
        val addedVisit = committedVisit.copy(id = addedVisitId, orderIndex = 1, isDraft = true)
        val visitRepositoryRef = MockReferenceHolder<VisitRepository>()
        val viewModel = createViewModel(
            visitRepositoryRef = visitRepositoryRef,
            liveVisits = listOf(committedVisit, addedVisit)
        )
        viewModel.onEvent(VisitDetailViewModel.UiEvent.ViewCreated(householderId = HOUSEHOLDER_ID))

        // Act — committed householder (not a draft, no snapshot) => restore branch.
        viewModel.onEvent(VisitDetailViewModel.UiEvent.UndoChangesConfirmed)
        mainDispatcherRule.dispatcher.scheduler.advanceUntilIdle()

        // Assert — only the session-added draft visit is deleted; the committed one is preserved.
        val visitRepository = requireNotNull(visitRepositoryRef.value)
        verifyBlocking(visitRepository) { deleteBulk(listOf(addedVisitId)) }
    }

    @Test
    fun `undo changes confirmed restores an edited committed visit from its snapshot`() {
        // Arrange — a visit snapshot exists holding the committed ("Original Subject") visit.
        val committedVisit = Visit(
            id = FIRST_VISIT_ID,
            subject = "Original Subject",
            date = TEST_DATE_TIME,
            isDone = false,
            householderId = HOUSEHOLDER_ID,
            orderIndex = 0,
            visitType = VisitType.FIRST_VISIT,
            nextConversationId = null,
            isDraft = false
        )
        val visitRepositoryRef = MockReferenceHolder<VisitRepository>()
        val viewModel = createViewModel(
            visitRepositoryRef = visitRepositoryRef,
            visitSnapshots = listOf(VisitSnapshot(committedVisit))
        )
        viewModel.onEvent(VisitDetailViewModel.UiEvent.ViewCreated(householderId = HOUSEHOLDER_ID))

        // Act
        viewModel.onEvent(VisitDetailViewModel.UiEvent.UndoChangesConfirmed)
        mainDispatcherRule.dispatcher.scheduler.advanceUntilIdle()

        // Assert — the committed visit is written back from its snapshot.
        val visitRepository = requireNotNull(visitRepositoryRef.value)
        verifyBlocking(visitRepository) { save(committedVisit) }
    }

    @Test
    fun `selecting a conversation with a url response inserts a markdown link only`() {
        // Arrange
        val viewModel = createViewModel(
            conversations = listOf(
                Conversation(
                    id = FIRST_CONVERSATION_ID,
                    question = "Question 1",
                    response = "https://example.com/article",
                    conversationGroupId = null,
                    orderIndex = 0
                )
            )
        )
        viewModel.onEvent(VisitDetailViewModel.UiEvent.ViewCreated(householderId = HOUSEHOLDER_ID))
        val visit = viewModel.uiState.value.visitList.first()
        val conversation = viewModel.uiState.value.conversationList.first()

        // Act
        viewModel.onEvent(
            VisitDetailViewModel.UiEvent.ConversationSelected(
                visit = visit,
                conversation = conversation,
                caretPosition = 0
            )
        )

        // Assert — the subject line is the link alone, not question + link
        val updatedVisit = viewModel.uiState.value.visitList.first()
        assertEquals("[Question 1](https://example.com/article)", updatedVisit.subject)
    }

    @Test
    fun `accepting a next visit suggestion with a url response uses a markdown link subject`() {
        // Arrange — selecting the first conversation makes the second one the suggestion
        val viewModel = createViewModel(
            conversations = listOf(
                Conversation(
                    id = FIRST_CONVERSATION_ID,
                    question = "Question 1",
                    response = "Response 1",
                    conversationGroupId = null,
                    orderIndex = 0
                ),
                Conversation(
                    id = SECOND_CONVERSATION_ID,
                    question = "Question 2",
                    response = "https://example.com/next",
                    conversationGroupId = FIRST_CONVERSATION_ID,
                    orderIndex = 1
                )
            )
        )
        viewModel.onEvent(VisitDetailViewModel.UiEvent.ViewCreated(householderId = HOUSEHOLDER_ID))
        viewModel.onEvent(
            VisitDetailViewModel.UiEvent.ConversationSelected(
                visit = viewModel.uiState.value.visitList.first(),
                conversation = viewModel.uiState.value.conversationList.first(),
                caretPosition = 0
            )
        )
        val visitWithSuggestion = viewModel.uiState.value.visitList.first()
        assertNotNull(visitWithSuggestion.nextConversationSuggestion)

        // Act
        viewModel.onEvent(
            VisitDetailViewModel.UiEvent.NextVisitSuggestionAccepted(visitWithSuggestion)
        )

        // Assert — the new visit's subject is the link alone, not question + raw url
        val newVisit = viewModel.uiState.value.visitList.first()
        assertEquals("[Question 2](https://example.com/next)", newVisit.subject)
    }

    @Test
    fun `selecting a conversation with a plain response inserts question and response`() {
        // Arrange — default fixtures have non-url responses
        val viewModel = createViewModel()
        viewModel.onEvent(VisitDetailViewModel.UiEvent.ViewCreated(householderId = HOUSEHOLDER_ID))
        val visit = viewModel.uiState.value.visitList.first()
        val conversation = viewModel.uiState.value.conversationList.first()

        // Act
        viewModel.onEvent(
            VisitDetailViewModel.UiEvent.ConversationSelected(
                visit = visit,
                conversation = conversation,
                caretPosition = 0
            )
        )

        // Assert
        val updatedVisit = viewModel.uiState.value.visitList.first()
        assertEquals("Question 1\nResponse 1", updatedVisit.subject)
    }

    @Test
    fun `looking up the address from lat long saves its neighborhood and city`() {
        // Arrange
        val householderRepositoryRef = MockReferenceHolder<HouseholderRepository>()
        val viewModel = createViewModel(
            householderRepositoryRef = householderRepositoryRef,
            useRealLatLongParser = true,
            addressFromLatLong = AddressProvider.AddressSpecs.Data(
                address = "Rua Henrique Lage, 100",
                latitude = LOOKUP_LATITUDE,
                longitude = LOOKUP_LONGITUDE,
                neighborhood = "Centro",
                city = "Criciúma"
            )
        )
        viewModel.onEvent(VisitDetailViewModel.UiEvent.ViewCreated(householderId = HOUSEHOLDER_ID))
        viewModel.onEvent(
            VisitDetailViewModel.UiEvent.HouseholderAddressChanged("$LOOKUP_LATITUDE,$LOOKUP_LONGITUDE")
        )

        // Act
        viewModel.onEvent(VisitDetailViewModel.UiEvent.LookUpAddressFromLatLongClicked)
        mainDispatcherRule.dispatcher.scheduler.advanceUntilIdle()
        viewModel.onEvent(VisitDetailViewModel.UiEvent.SaveClicked)
        mainDispatcherRule.dispatcher.scheduler.advanceUntilIdle()

        // Assert
        val householder = viewModel.uiState.value.householder
        assertEquals("Rua Henrique Lage, 100", householder.address)
        assertEquals("Centro", householder.neighborhood)
        assertEquals("Criciúma", householder.city)
        verifyBlocking(requireNotNull(householderRepositoryRef.value), atLeastOnce()) {
            save(argThat { !isDraft && neighborhood == "Centro" && city == "Criciúma" })
        }
    }

    @Test
    fun `looking up an address that is not found clears the previous neighborhood and city`() {
        // Arrange
        val viewModel = createViewModel(
            useRealLatLongParser = true,
            householderNeighborhood = "Centro",
            householderCity = "Criciúma",
            addressFromLatLong = AddressProvider.AddressSpecs.NoData
        )
        viewModel.onEvent(VisitDetailViewModel.UiEvent.ViewCreated(householderId = HOUSEHOLDER_ID))
        viewModel.onEvent(
            VisitDetailViewModel.UiEvent.HouseholderAddressChanged("$LOOKUP_LATITUDE,$LOOKUP_LONGITUDE")
        )

        // Act
        viewModel.onEvent(VisitDetailViewModel.UiEvent.LookUpAddressFromLatLongClicked)
        mainDispatcherRule.dispatcher.scheduler.advanceUntilIdle()

        // Assert
        val state = viewModel.uiState.value
        assertEquals(VisitDetailViewModel.UiEventState.NoAddressFound, state.eventState)
        assertNull(state.householder.neighborhood)
        assertNull(state.householder.city)
    }

    @Test
    fun `LoadAddressClicked with address lookup off stores the coordinates without geocoding`() {
        // Arrange
        val addressRef = MockReferenceHolder<AddressProvider>()
        val viewModel = createViewModel(
            addressLookupEnabled = false,
            currentLatLong = LatLong(latitude = -28.66, longitude = -49.42),
            addressProviderRef = addressRef
        )
        viewModel.onEvent(VisitDetailViewModel.UiEvent.ViewCreated(householderId = HOUSEHOLDER_ID))

        // Act
        viewModel.onEvent(VisitDetailViewModel.UiEvent.LoadAddressClicked)
        mainDispatcherRule.dispatcher.scheduler.advanceUntilIdle()

        // Assert
        val state = viewModel.uiState.value
        assertEquals(-28.66, state.householder.editable.addressLatitude)
        assertEquals(-49.42, state.householder.editable.addressLongitude)
        assertFalse(state.householder.isLoadingAddress)
        assertEquals(VisitDetailViewModel.UiEventState.AddressLookupDisabled, state.eventState)
        verifyBlocking(requireNotNull(addressRef.value), never()) { getAddressListFromCurrentLocation() }
    }

    @Test
    fun `LoadAddressClicked with address lookup off and no location reports no address found`() {
        // Arrange
        val addressRef = MockReferenceHolder<AddressProvider>()
        val viewModel = createViewModel(
            addressLookupEnabled = false,
            currentLatLong = null,
            addressProviderRef = addressRef
        )
        viewModel.onEvent(VisitDetailViewModel.UiEvent.ViewCreated(householderId = HOUSEHOLDER_ID))

        // Act
        viewModel.onEvent(VisitDetailViewModel.UiEvent.LoadAddressClicked)
        mainDispatcherRule.dispatcher.scheduler.advanceUntilIdle()

        // Assert
        val state = viewModel.uiState.value
        assertNull(state.householder.editable.addressLatitude)
        assertNull(state.householder.editable.addressLongitude)
        assertFalse(state.householder.isLoadingAddress)
        assertEquals(VisitDetailViewModel.UiEventState.NoAddressFound, state.eventState)
        verifyBlocking(requireNotNull(addressRef.value), never()) { getAddressListFromCurrentLocation() }
    }

    @Test
    fun `LookUpAddressFromLatLongClicked with address lookup off keeps the coordinates and skips Google`() {
        // Arrange
        val addressRef = MockReferenceHolder<AddressProvider>()
        val viewModel = createViewModel(
            addressLookupEnabled = false,
            useRealLatLongParser = true,
            addressProviderRef = addressRef
        )
        viewModel.onEvent(VisitDetailViewModel.UiEvent.ViewCreated(householderId = HOUSEHOLDER_ID))
        viewModel.onEvent(
            VisitDetailViewModel.UiEvent.HouseholderAddressChanged("$LOOKUP_LATITUDE,$LOOKUP_LONGITUDE")
        )

        // Act
        viewModel.onEvent(VisitDetailViewModel.UiEvent.LookUpAddressFromLatLongClicked)
        mainDispatcherRule.dispatcher.scheduler.advanceUntilIdle()

        // Assert
        val state = viewModel.uiState.value
        assertEquals(LOOKUP_LATITUDE, state.householder.editable.addressLatitude)
        assertFalse(state.householder.isLoadingAddress)
        assertEquals(VisitDetailViewModel.UiEventState.AddressLookupDisabled, state.eventState)
        verifyBlocking(requireNotNull(addressRef.value), never()) { getAddressFromLatLong(any(), any()) }
    }

    @Test
    fun `clearing the address clears its neighborhood and city`() {
        // Arrange
        val viewModel = createViewModel(
            householderNeighborhood = "Centro",
            householderCity = "Criciúma"
        )
        viewModel.onEvent(VisitDetailViewModel.UiEvent.ViewCreated(householderId = HOUSEHOLDER_ID))
        assertEquals("Centro", viewModel.uiState.value.householder.neighborhood)

        // Act
        viewModel.onEvent(VisitDetailViewModel.UiEvent.ClearAddressClicked)

        // Assert
        val householder = viewModel.uiState.value.householder
        assertNull(householder.neighborhood)
        assertNull(householder.city)
    }

    private fun createViewModel(
        conversationRepositoryRef: MockReferenceHolder<ConversationRepository>? = null,
        householderRepositoryRef: MockReferenceHolder<HouseholderRepository>? = null,
        visitRepositoryRef: MockReferenceHolder<VisitRepository>? = null,
        clipboardHandlerRef: MockReferenceHolder<ClipboardHandler>? = null,
        snapshotRepositoryRef: MockReferenceHolder<SnapshotRepository>? = null,
        committedRowsExist: Boolean = true,
        householderIsDraft: Boolean = false,
        householderSnapshot: HouseholderSnapshot? = null,
        visitSnapshots: List<VisitSnapshot> = emptyList(),
        liveVisits: List<Visit>? = null,
        householderLatitude: Double? = null,
        householderLongitude: Double? = null,
        householderPreferredDay: VisitPreferredDay = VisitPreferredDay.ANY,
        householderPreferredTime: VisitPreferredTime = VisitPreferredTime.ANY,
        householderNotes: String = "Test Notes",
        householderPhoneNumber: String? = null,
        householderNeighborhood: String? = null,
        householderCity: String? = null,
        addressFromLatLong: AddressProvider.AddressSpecs = AddressProvider.AddressSpecs.NoData,
        useRealLatLongParser: Boolean = false,
        visitTimeValidResult: Boolean = true,
        conversations: List<Conversation>? = null,
        addVisitsToCalendar: Boolean = false,
        hasSeenAddVisitToCalendarMessage: Boolean = false,
        savedPreferredCalendar: CalendarIdentity? = null,
        savedPreferenceRef: MockReferenceHolder<Preference>? = null,
        syncVisitCalendarEventRef: MockReferenceHolder<SyncVisitCalendarEventUseCase>? = null,
        calendarEventManagerRef: MockReferenceHolder<CalendarEventManager>? = null,
        uniqueGeneratedIds: Boolean = false,
        addressLookupEnabled: Boolean = true,
        currentLatLong: LatLong? = null,
        hasLocationPermission: Boolean = true,
        addressProviderRef: MockReferenceHolder<AddressProvider>? = null
    ): VisitDetailViewModel {
        val dispatchers = DispatcherProvider(
            io = mainDispatcherRule.dispatcher
        )
        val conversationRepository = mock<ConversationRepository> {
            on { listForSuggestions() } doReturn (conversations ?: createConversationList())
        }
        conversationRepositoryRef?.value = conversationRepository

        val householderRepository = mock<HouseholderRepository> {
            on { getById(any()) } doReturn createHouseholder(
                latitude = householderLatitude,
                longitude = householderLongitude,
                preferredDay = householderPreferredDay,
                preferredTime = householderPreferredTime,
                notes = householderNotes,
                phoneNumber = householderPhoneNumber,
                neighborhood = householderNeighborhood,
                city = householderCity,
                isDraft = householderIsDraft
            )
            on { getByIdOrNull(any()) } doReturn if (committedRowsExist) {
                createHouseholder(
                    latitude = householderLatitude,
                    longitude = householderLongitude,
                    preferredDay = householderPreferredDay,
                    preferredTime = householderPreferredTime,
                    notes = householderNotes
                )
            } else {
                null
            }
        }
        householderRepositoryRef?.value = householderRepository

        val visitRepository = mock<VisitRepository> {
            on { getAll(any()) } doReturn (liveVisits ?: createVisitList())
            on { getByIdOrNull(any()) } doReturn if (committedRowsExist) createVisitList().first() else null
        }
        visitRepositoryRef?.value = visitRepository

        val snapshotRepository = mock<SnapshotRepository> {
            on { getHouseholderSnapshot(any()) } doReturn householderSnapshot
            on { getVisitSnapshots(any()) } doReturn visitSnapshots
        }
        snapshotRepositoryRef?.value = snapshotRepository

        val storedPreference = Preference(
            visitListDateFilterOption = VisitListDateFilterOption.All,
            visitListDistanceFilterOption = VisitListDistanceFilterOption.All,
            addVisitsToCalendar = addVisitsToCalendar,
            hasSeenAddVisitToCalendarMessage = hasSeenAddVisitToCalendarMessage
        ).withPreferredCalendar(savedPreferredCalendar)
        val preferenceRepository = mock<PreferenceRepository> {
            on { get() } doReturn storedPreference
            on { update(any()) } doSuspendableAnswer { invocation ->
                savedPreferenceRef?.value = invocation.getArgument<(Preference) -> Preference>(0)(storedPreference)
            }
        }

        val addressProvider = mock<AddressProvider> {
            onBlocking { getAddressFromLatLong(any(), any()) } doReturn addressFromLatLong
            onBlocking { getCurrentLatLong() } doReturn currentLatLong
        }
        addressProviderRef?.value = addressProvider
        val privacyPreferences = mock<PrivacyPreferences> {
            onBlocking { get() } doReturn PrivacySettings(
                crashReportingEnabled = true,
                addressLookupEnabled = addressLookupEnabled,
                onlineMapEnabled = true,
                hasSeenPrivacyNotice = true
            )
        }
        val idProvider = mock<IdProvider> {
            if (uniqueGeneratedIds) {
                var nextId = 0L
                on { generateId() } doAnswer { UUID(0L, ++nextId) }
            } else {
                on { generateId() } doReturn NEW_UUID
            }
        }
        val permissionChecker = mock<PermissionChecker> {
            on { hasPermissions(any(), any()) } doReturn hasLocationPermission
        }
        val calendarEventManager = mock<CalendarEventManager> {
            on { hasCalendarPermission() } doReturn false
        }
        calendarEventManagerRef?.value = calendarEventManager
        val syncVisitCalendarEvent = mock<SyncVisitCalendarEventUseCase>()
        syncVisitCalendarEventRef?.value = syncVisitCalendarEvent
        val visitTimeValidator = mock<VisitTimeValidator> {
            on { isValidVisitTime(any(), any(), any()) } doReturn visitTimeValidResult
        }
        val dateTimeProvider = mock<DateTimeProvider> {
            on { nowLocalDateTime() } doReturn TEST_DATE_TIME
        }
        // The mock is the default so existing address-state assertions keep their behavior; tests
        // that need a real coordinate parse opt into the real parser.
        val latLongParser = if (useRealLatLongParser) LatLongParser() else mock<LatLongParser>()
        val clipboardHandler = mock<ClipboardHandler>()
        val visitDataFormatter = VisitDataFormatter(LocaleProvider())
        clipboardHandlerRef?.value = clipboardHandler
        // android.webkit.URLUtil is a framework stub on the JVM, so mirror its
        // on-device contract (scheme-prefixed urls are valid) with a mock
        val urlUtil = mock<UrlUtil> {
            on { isValidUrl(any()) } doAnswer { invocation ->
                val url = invocation.getArgument<String>(0)
                url.startsWith("http://") || url.startsWith("https://")
            }
        }

        return VisitDetailViewModel(
            dispatchers = dispatchers,
            householderRepository = householderRepository,
            visitRepository = visitRepository,
            snapshotRepository = snapshotRepository,
            conversationRepository = conversationRepository,
            preferenceRepository = preferenceRepository,
            addressProvider = addressProvider,
            idProvider = idProvider,
            permissionChecker = permissionChecker,
            calendarEventManager = calendarEventManager,
            syncVisitCalendarEvent = syncVisitCalendarEvent,
            visitTimeValidator = visitTimeValidator,
            dateTimeProvider = dateTimeProvider,
            latLongParser = latLongParser,
            clipboardHandler = clipboardHandler,
            visitDataFormatter = visitDataFormatter,
            urlUtil = urlUtil,
            privacyPreferences = privacyPreferences
        )
    }

    private fun createConversationList(): List<Conversation> {
        return listOf(
            Conversation(
                id = FIRST_CONVERSATION_ID,
                question = "Question 1",
                response = "Response 1",
                conversationGroupId = null,
                orderIndex = 0
            ),
            Conversation(
                id = SECOND_CONVERSATION_ID,
                question = "Question 2",
                response = "Response 2",
                conversationGroupId = FIRST_CONVERSATION_ID,
                orderIndex = 1
            ),
            Conversation(
                id = THIRD_CONVERSATION_ID,
                question = "Question 3",
                response = "Response 3",
                conversationGroupId = FIRST_CONVERSATION_ID,
                orderIndex = 2
            )
        )
    }

    private fun createHouseholder(
        latitude: Double? = null,
        longitude: Double? = null,
        preferredDay: VisitPreferredDay = VisitPreferredDay.ANY,
        preferredTime: VisitPreferredTime = VisitPreferredTime.ANY,
        notes: String = "Test Notes",
        phoneNumber: String? = null,
        neighborhood: String? = null,
        city: String? = null,
        isDraft: Boolean = false
    ): Householder {
        return Householder(
            id = HOUSEHOLDER_ID,
            name = "Test Name",
            address = "Test Address",
            notes = notes,
            phoneNumber = phoneNumber,
            addressLatitude = latitude,
            addressLongitude = longitude,
            preferredDay = preferredDay,
            preferredTime = preferredTime,
            isDraft = isDraft,
            neighborhood = neighborhood,
            city = city
        )
    }

    private fun createVisitList(): List<Visit> {
        return listOf(
            Visit(
                id = FIRST_VISIT_ID,
                subject = "Subject 1",
                date = TEST_DATE_TIME,
                isDone = false,
                householderId = HOUSEHOLDER_ID,
                orderIndex = 0,
                visitType = VisitType.FIRST_VISIT,
                nextConversationId = null,
                calendarEventId = null
            )
        )
    }

    companion object {
        private val HOUSEHOLDER_ID = UUID.fromString("3f2b7d9a-8c4e-4e2a-9b1d-5c6a7f8e1a23")
        private val FIRST_CONVERSATION_ID = UUID.fromString("c1a9f7b4-2e3d-4f5a-8b6c-0d1e2f3a4b5c")
        private val SECOND_CONVERSATION_ID = UUID.fromString("7a4e1c9b-6d2f-4a3e-8b5c-0f9d1e2a3c4b")
        private val THIRD_CONVERSATION_ID = UUID.fromString("5c4b3a2f-1e9d-7c6b-4a3e-8b5c0f9d1e2a")
        private val FIRST_VISIT_ID = UUID.fromString("9e8d7c6b-5a4f-3e2d-1c0b-a9e8d7c6b5a4")
        private val NEW_UUID = UUID.fromString("1a2b3c4d-5e6f-7a8b-9c0d-1e2f3a4b5c6d")
        private val TEST_DATE_TIME = LocalDateTime.of(2024, 1, 15, 10, 30)
        private const val LOOKUP_LATITUDE = -28.6775
        private const val LOOKUP_LONGITUDE = -49.3697
        private const val EXISTING_CALENDAR_EVENT_ID = 77L
        private const val SAVED_NAME = "Saved Name"
    }
}
