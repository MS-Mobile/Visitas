package com.msmobile.visitas

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MotionScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.viewmodel.navigation3.rememberViewModelStoreNavEntryDecorator
import androidx.navigation3.runtime.NavBackStack
import androidx.navigation3.runtime.NavEntry
import androidx.navigation3.runtime.NavEntryDecorator
import androidx.navigation3.runtime.NavKey
import androidx.navigation3.runtime.entryProvider
import androidx.navigation3.runtime.rememberDecoratedNavEntries
import androidx.navigation3.runtime.rememberNavBackStack
import androidx.navigation3.runtime.rememberSaveableStateHolderNavEntryDecorator
import androidx.navigation3.ui.NavDisplay
import com.msmobile.visitas.conversation.ConversationDetailScreen
import com.msmobile.visitas.conversation.ConversationListScreen
import com.msmobile.visitas.navigation.AppDestination
import com.msmobile.visitas.navigation.isSettings
import com.msmobile.visitas.privacy.PrivacyNoticeSheet
import com.msmobile.visitas.privacy.PrivacyPolicyScreen
import com.msmobile.visitas.privacy.openPrivacySettings
import com.msmobile.visitas.settings.BackupSettingsScreen
import com.msmobile.visitas.settings.CalendarSettingsScreen
import com.msmobile.visitas.settings.DeleteAllDataScreen
import com.msmobile.visitas.settings.MapSettingsScreen
import com.msmobile.visitas.settings.PrivacySettingsScreen
import com.msmobile.visitas.settings.SettingsScreen
import com.msmobile.visitas.ui.theme.VisitasTheme
import com.msmobile.visitas.util.DetailScreenStyle
import com.msmobile.visitas.util.IntentState
import com.msmobile.visitas.util.ListScreenStyle
import com.msmobile.visitas.util.scaffold.AppScaffoldStateHolder
import com.msmobile.visitas.util.scaffold.LocalAppScaffoldState
import com.msmobile.visitas.visit.VisitDetailScreen
import com.msmobile.visitas.visit.VisitListScreen

/**
 * Hosts the app's navigation. Each bottom-navigation tab keeps its own back stack, decorated
 * separately, so a tab's screens keep their ViewModels and saved UI state (search text, scroll
 * position) while another tab is shown. Only the selected tab's entries are handed to NavDisplay.
 *
 * Each tab's root is the bottom of its own stack, so NavDisplay has nothing to pop on a tab root and
 * back falls through to the system, which plays the predictive back-to-home animation. Screens
 * register no back callbacks of their own: one would take priority over NavDisplay's handler and
 * suppress its predictive pop animation.
 */
@Composable
fun Main(
    uiState: MainActivityViewModel.UiState,
    onEvent: (MainActivityViewModel.UiEvent) -> Unit
) {
    VisitasTheme {
        MainContent(uiState = uiState, onEvent = onEvent)
    }
}

@Composable
private fun MainContent(
    uiState: MainActivityViewModel.UiState,
    onEvent: (MainActivityViewModel.UiEvent) -> Unit
) {
    val visitsBackStack = rememberNavBackStack(Tab.Visits.root)
    val conversationsBackStack = rememberNavBackStack(Tab.Conversations.root)
    var currentTab by rememberSaveable { mutableStateOf(Tab.Visits) }
    val currentBackStack = when (currentTab) {
        Tab.Visits -> visitsBackStack
        Tab.Conversations -> conversationsBackStack
    }
    val currentDestination = currentBackStack.last() as AppDestination
    // One per tab: chrome state is per back-stack entry, and both tabs can hold the same key.
    val visitsScaffoldStates = remember { AppScaffoldStateHolder() }
    val conversationsScaffoldStates = remember { AppScaffoldStateHolder() }
    // appEntryProvider builds entry content outside composition, and entries are remembered by
    // back-stack contents, so content that captured a value would keep the first one it saw.
    // Changing values are therefore read through State.
    val intentState by rememberUpdatedState(uiState.intentState)
    val intentStateHandled = {
        onEvent(MainActivityViewModel.UiEvent.IntentStateHandled)
    }
    // Read inside VisitasTheme, so transitions follow the theme's motion instead of fixed durations.
    val motionScheme = MaterialTheme.motionScheme
    // After Delete all data no screen may stay open on a deleted visit or conversation: saving it
    // would write the rows back. The Settings screens are kept (with their ViewModels, which live as
    // long as their keys stay in the stack) so the Delete all data screen can confirm the deletion.
    // Driven by the ViewModel rather than by Settings, so it also happens when the user left
    // Settings (or the tab) while it was deleting.
    LaunchedEffect(uiState.backStacksTrimPending) {
        if (!uiState.backStacksTrimPending) return@LaunchedEffect
        visitsBackStack.removeAll { it != Tab.Visits.root && !(it as AppDestination).isSettings }
        conversationsBackStack.removeAll {
            it != Tab.Conversations.root && !(it as AppDestination).isSettings
        }
        onEvent(MainActivityViewModel.UiEvent.BackStacksTrimmed)
    }
    val entryProviderFor = { backStack: NavBackStack<NavKey> ->
        appEntryProvider(
            backStack = backStack,
            motionScheme = motionScheme,
            intentState = { intentState },
            onIntentStateHandled = intentStateHandled
        )
    }
    val visitsEntries = rememberTabEntries(
        backStack = visitsBackStack,
        appScaffoldStateHolder = visitsScaffoldStates,
        entryProvider = entryProviderFor(visitsBackStack)
    )
    val conversationsEntries = rememberTabEntries(
        backStack = conversationsBackStack,
        appScaffoldStateHolder = conversationsScaffoldStates,
        entryProvider = entryProviderFor(conversationsBackStack)
    )
    val currentEntries = when (currentTab) {
        Tab.Visits -> visitsEntries
        Tab.Conversations -> conversationsEntries
    }
    val currentScaffoldStates = when (currentTab) {
        Tab.Visits -> visitsScaffoldStates
        Tab.Conversations -> conversationsScaffoldStates
    }
    val onNavigateToTab = { destination: AppDestination ->
        currentTab = Tab.entries.first { tab -> tab.root == destination }
    }
    // The top entry owns the chrome, not whichever screen composed last: during the predictive back
    // gesture the screen below is composed too, but is not current until the pop.
    val chrome = currentScaffoldStates.stateFor(currentEntries.last().contentKey).uiState
    AppScaffold(
        uiState = uiState,
        currentDestination = currentDestination,
        onEvent = onEvent,
        onNavigateToTab = onNavigateToTab,
        onNavigate = { destination -> currentBackStack.navigate(destination) },
        topNavigationActions = chrome.topNavigationActions,
        topBarActions = chrome.topBarActions,
        topMenuActions = chrome.topMenuActions,
        detailFooterActions = chrome.detailFooterActions,
        floatingActionButtonActions = chrome.floatingActionButtonActions,
        subtitle = chrome.subtitle,
        content = {
            NavDisplay(
                entries = currentEntries,
                onBack = { currentBackStack.navigateUp() }
            )
        }
    )
    if (uiState.privacyNotice == MainActivityViewModel.PrivacyNoticeState.Unseen) {
        val dismissNotice = { onEvent(MainActivityViewModel.UiEvent.PrivacyNoticeDismissed) }
        PrivacyNoticeSheet(
            onDismiss = dismissNotice,
            onOpenPrivacySettings = {
                dismissNotice()
                currentBackStack.openPrivacySettings()
            },
            onReadPrivacyPolicy = {
                dismissNotice()
                currentBackStack.navigate(AppDestination.PrivacyPolicy)
            }
        )
    }
}

private enum class Tab(val root: AppDestination) {
    Visits(AppDestination.VisitList),
    Conversations(AppDestination.ConversationList)
}

/**
 * Decorates one tab's back stack with decorators of its own. Separate decorators keep each tab's
 * entry state apart even when both stacks hold the same key (e.g. [AppDestination.Settings]), and
 * keep it alive while the tab is not displayed: state is only cleared when a key leaves its stack.
 * That includes each entry's chrome, kept by [appScaffoldStateHolder].
 */
@Composable
private fun rememberTabEntries(
    backStack: NavBackStack<NavKey>,
    appScaffoldStateHolder: AppScaffoldStateHolder,
    entryProvider: (NavKey) -> NavEntry<NavKey>
): List<NavEntry<NavKey>> {
    return rememberDecoratedNavEntries(
        backStack = backStack,
        entryDecorators = listOf(
            rememberSaveableStateHolderNavEntryDecorator(),
            rememberViewModelStoreNavEntryDecorator(),
            appScaffoldStateHolder.entryDecorator,
            remember { opaqueBackgroundNavEntryDecorator() }
        ),
        entryProvider = entryProvider
    )
}

/**
 * Screens draw no background of their own, so without this a screen animating over another (e.g.
 * during a transition or the predictive back gesture) would show the one below through it.
 */
private fun opaqueBackgroundNavEntryDecorator(): NavEntryDecorator<NavKey> {
    return NavEntryDecorator { entry ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background)
        ) {
            entry.Content()
        }
    }
}

private fun appEntryProvider(
    backStack: NavBackStack<NavKey>,
    motionScheme: MotionScheme,
    intentState: () -> IntentState,
    onIntentStateHandled: OnIntentStateHandled
): (NavKey) -> NavEntry<NavKey> {
    val onNavigate = { destination: AppDestination -> backStack.navigate(destination) }
    val onNavigateUp = { backStack.navigateUp() }
    val listMetadata = ListScreenStyle.metadata(motionScheme)
    val detailMetadata = DetailScreenStyle.metadata(motionScheme)
    return entryProvider {
        entry<AppDestination.VisitList>(metadata = listMetadata) {
            VisitListScreen(
                onNavigate = onNavigate,
                appScaffoldState = LocalAppScaffoldState.current,
                intentState = intentState(),
                onIntentStateHandled = onIntentStateHandled
            )
        }
        entry<AppDestination.ConversationList>(metadata = listMetadata) {
            ConversationListScreen(
                onNavigate = onNavigate,
                appScaffoldState = LocalAppScaffoldState.current
            )
        }
        entry<AppDestination.VisitDetail>(metadata = detailMetadata) { key ->
            VisitDetailScreen(
                householderId = key.householderId,
                onNavigate = onNavigate,
                onNavigateUp = onNavigateUp,
                appScaffoldState = LocalAppScaffoldState.current
            )
        }
        entry<AppDestination.ConversationDetail>(metadata = detailMetadata) { key ->
            ConversationDetailScreen(
                firstConversationId = key.firstConversationId,
                onNavigateUp = onNavigateUp,
                appScaffoldState = LocalAppScaffoldState.current
            )
        }
        entry<AppDestination.Settings>(metadata = detailMetadata) {
            SettingsScreen(
                onNavigate = onNavigate,
                onNavigateUp = onNavigateUp,
                appScaffoldState = LocalAppScaffoldState.current
            )
        }
        entry<AppDestination.SettingsPrivacy>(metadata = detailMetadata) {
            PrivacySettingsScreen(
                onNavigate = onNavigate,
                onNavigateUp = onNavigateUp,
                appScaffoldState = LocalAppScaffoldState.current
            )
        }
        entry<AppDestination.SettingsBackup>(metadata = detailMetadata) {
            BackupSettingsScreen(
                onNavigateUp = onNavigateUp,
                appScaffoldState = LocalAppScaffoldState.current
            )
        }
        entry<AppDestination.SettingsMap>(metadata = detailMetadata) {
            MapSettingsScreen(
                onNavigateUp = onNavigateUp,
                appScaffoldState = LocalAppScaffoldState.current
            )
        }
        entry<AppDestination.SettingsCalendar>(metadata = detailMetadata) {
            CalendarSettingsScreen(
                onNavigateUp = onNavigateUp,
                appScaffoldState = LocalAppScaffoldState.current
            )
        }
        entry<AppDestination.PrivacyPolicy>(metadata = detailMetadata) {
            PrivacyPolicyScreen(
                onNavigateUp = onNavigateUp,
                appScaffoldState = LocalAppScaffoldState.current
            )
        }
        entry<AppDestination.SettingsDeleteAllData>(metadata = detailMetadata) {
            DeleteAllDataScreen(
                onNavigateUp = onNavigateUp,
                appScaffoldState = LocalAppScaffoldState.current
            )
        }
    }
}

// A double tap during the exit animation must not push the same key twice: Navigation 3 keys
// entry state by key, so a duplicate would share (or clash with) the entry below it.
private fun NavBackStack<NavKey>.navigate(destination: AppDestination) {
    if (lastOrNull() != destination) {
        add(destination)
    }
}

private fun NavBackStack<NavKey>.navigateUp() {
    if (size > 1) {
        removeAt(lastIndex)
    }
}
