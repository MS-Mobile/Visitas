package com.msmobile.visitas

import com.msmobile.visitas.navigation.AppDestination
import com.msmobile.visitas.privacy.DataErasureEvents
import com.msmobile.visitas.privacy.PrivacyPreferences
import com.msmobile.visitas.privacy.PrivacySettings
import com.msmobile.visitas.util.DispatcherProvider
import com.msmobile.visitas.util.IntentState
import com.msmobile.visitas.util.MainDispatcherRule
import com.msmobile.visitas.util.MockReferenceHolder
import junit.framework.TestCase.assertEquals
import junit.framework.TestCase.assertFalse
import junit.framework.TestCase.assertTrue
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import org.junit.Rule
import org.junit.Test
import org.mockito.kotlin.doReturn
import org.mockito.kotlin.mock
import org.mockito.kotlin.verifyBlocking

class MainActivityViewModelTest {
    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    @Test
    fun `initial state has expected default values`() {
        // Arrange
        val viewModel = createViewModel()

        // Assert
        val state = viewModel.uiState.value
        assertEquals(IntentState.None, state.intentState)
        assertEquals(MainActivityViewModel.UiEventState.Idle, state.eventState)
    }

    @Test
    fun `onEvent with FabClicked from VisitListScreen navigates to VisitDetailScreen`() {
        // Arrange
        val viewModel = createViewModel()

        // Act
        viewModel.onEvent(MainActivityViewModel.UiEvent.FabClicked(AppDestination.VisitList))

        // Assert
        val state = viewModel.uiState.value
        assertTrue(state.eventState is MainActivityViewModel.UiEventState.HandleFabClick)
        val handleFabClick = state.eventState as MainActivityViewModel.UiEventState.HandleFabClick
        assertEquals(AppDestination.VisitDetail(), handleFabClick.fabDestination)
    }

    @Test
    fun `onEvent with FabClicked from ConversationListScreen navigates to ConversationDetailScreen`() {
        // Arrange
        val viewModel = createViewModel()

        // Act
        viewModel.onEvent(MainActivityViewModel.UiEvent.FabClicked(AppDestination.ConversationList))

        // Assert
        val state = viewModel.uiState.value
        assertTrue(state.eventState is MainActivityViewModel.UiEventState.HandleFabClick)
        val handleFabClick = state.eventState as MainActivityViewModel.UiEventState.HandleFabClick
        assertEquals(AppDestination.ConversationDetail(), handleFabClick.fabDestination)
    }

    @Test
    fun `onEvent with FabClickHandled resets eventState to Idle`() {
        // Arrange
        val viewModel = createViewModel()
        viewModel.onEvent(MainActivityViewModel.UiEvent.FabClicked(AppDestination.VisitList))

        // Act
        viewModel.onEvent(MainActivityViewModel.UiEvent.FabClickHandled)

        // Assert
        val state = viewModel.uiState.value
        assertEquals(MainActivityViewModel.UiEventState.Idle, state.eventState)
    }

    @Test
    fun `onEvent with IntentStateChanged updates intentState`() {
        // Arrange
        val uriRef = MockReferenceHolder<android.net.Uri>()
        val viewModel = createViewModel(uriRef = uriRef)
        val uri = requireNotNull(uriRef.value)
        val newIntentState = IntentState.PreviewBackupFile(uri)

        // Act
        viewModel.onEvent(MainActivityViewModel.UiEvent.IntentStateChanged(newIntentState))

        // Assert
        assertEquals(newIntentState, viewModel.uiState.value.intentState)
    }

    @Test
    fun `onEvent with IntentStateHandled resets intentState to None`() {
        // Arrange
        val uriRef = MockReferenceHolder<android.net.Uri>()
        val viewModel = createViewModel(uriRef = uriRef)
        val uri = requireNotNull(uriRef.value)
        viewModel.onEvent(MainActivityViewModel.UiEvent.IntentStateChanged(IntentState.PreviewBackupFile(uri)))

        // Act
        viewModel.onEvent(MainActivityViewModel.UiEvent.IntentStateHandled)

        // Assert
        assertEquals(IntentState.None, viewModel.uiState.value.intentState)
    }

    @Test
    fun `onEvent with NetworkStatusChangeAcknowledged resets eventState to Idle`() {
        // Arrange
        val viewModel = createViewModel()
        viewModel.onEvent(MainActivityViewModel.UiEvent.FabClicked(AppDestination.VisitList))

        // Act
        viewModel.onEvent(MainActivityViewModel.UiEvent.NetworkStatusChangeAcknowledged)

        // Assert
        assertEquals(MainActivityViewModel.UiEventState.Idle, viewModel.uiState.value.eventState)
    }

    @Test
    fun `notice stays hidden while the preference is loading`() {
        val viewModel = createViewModel(settings = MutableSharedFlow())

        assertEquals(MainActivityViewModel.PrivacyNoticeState.Unknown, viewModel.uiState.value.privacyNotice)
    }

    @Test
    fun `notice shows when it has not been seen`() {
        val viewModel = createViewModel(settings = MutableStateFlow(settings(seen = false)))

        assertEquals(MainActivityViewModel.PrivacyNoticeState.Unseen, viewModel.uiState.value.privacyNotice)
    }

    @Test
    fun `notice stays hidden once seen`() {
        val viewModel = createViewModel(settings = MutableStateFlow(settings(seen = true)))

        assertEquals(MainActivityViewModel.PrivacyNoticeState.Seen, viewModel.uiState.value.privacyNotice)
    }

    @Test
    fun `dismissing the notice hides it and saves it as seen`() {
        val privacyRef = MockReferenceHolder<PrivacyPreferences>()
        val viewModel = createViewModel(
            settings = MutableStateFlow(settings(seen = false)),
            privacyPreferencesRef = privacyRef
        )

        viewModel.onEvent(MainActivityViewModel.UiEvent.PrivacyNoticeDismissed)

        assertEquals(MainActivityViewModel.PrivacyNoticeState.Seen, viewModel.uiState.value.privacyNotice)
        verifyBlocking(requireNotNull(privacyRef.value)) { markPrivacyNoticeSeen() }
    }

    @Test
    fun `erasing all data asks for the back stacks to be trimmed`() {
        // Arrange
        val eventsRef = MockReferenceHolder<DataErasureEvents>()
        val viewModel = createViewModel(dataErasureEventsRef = eventsRef)

        // Act
        requireNotNull(eventsRef.value).allDataErased()

        // Assert
        assertTrue(viewModel.uiState.value.backStacksTrimPending)
    }

    @Test
    fun `an erasure from before the ViewModel existed trims nothing`() {
        // Arrange & Act
        val viewModel = createViewModel(erasuresBeforeCreation = 2)

        // Assert
        assertFalse(viewModel.uiState.value.backStacksTrimPending)
    }

    @Test
    fun `BackStacksTrimmed clears the pending trim`() {
        // Arrange
        val eventsRef = MockReferenceHolder<DataErasureEvents>()
        val viewModel = createViewModel(dataErasureEventsRef = eventsRef)
        requireNotNull(eventsRef.value).allDataErased()

        // Act
        viewModel.onEvent(MainActivityViewModel.UiEvent.BackStacksTrimmed)

        // Assert
        assertFalse(viewModel.uiState.value.backStacksTrimPending)
    }

    @Test
    fun `a second erasure after a trim asks for another trim`() {
        // Arrange
        val eventsRef = MockReferenceHolder<DataErasureEvents>()
        val viewModel = createViewModel(dataErasureEventsRef = eventsRef)
        val events = requireNotNull(eventsRef.value)
        events.allDataErased()
        viewModel.onEvent(MainActivityViewModel.UiEvent.BackStacksTrimmed)

        // Act
        events.allDataErased()

        // Assert
        assertTrue(viewModel.uiState.value.backStacksTrimPending)
    }

    private fun createViewModel(
        uriRef: MockReferenceHolder<android.net.Uri>? = null,
        settings: Flow<PrivacySettings> = MutableStateFlow(settings(seen = true)),
        privacyPreferencesRef: MockReferenceHolder<PrivacyPreferences>? = null,
        erasuresBeforeCreation: Int = 0,
        dataErasureEventsRef: MockReferenceHolder<DataErasureEvents>? = null
    ): MainActivityViewModel {
        val mockUri = mock<android.net.Uri>()
        uriRef?.value = mockUri
        val privacyPreferences = mock<PrivacyPreferences> {
            on { this.settings } doReturn settings
        }
        privacyPreferencesRef?.value = privacyPreferences
        val dataErasureEvents = DataErasureEvents()
        repeat(erasuresBeforeCreation) { dataErasureEvents.allDataErased() }
        dataErasureEventsRef?.value = dataErasureEvents

        return MainActivityViewModel(
            privacyPreferences = privacyPreferences,
            dataErasureEvents = dataErasureEvents,
            dispatchers = DispatcherProvider(io = mainDispatcherRule.dispatcher, main = mainDispatcherRule.dispatcher)
        )
    }

    private fun settings(seen: Boolean) = PrivacySettings(
        crashReportingEnabled = true,
        addressLookupEnabled = true,
        onlineMapEnabled = true,
        hasSeenPrivacyNotice = seen
    )
}
