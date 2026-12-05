package com.msmobile.visitas

import androidx.annotation.VisibleForTesting
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.FloatingToolbarDefaults
import androidx.compose.material3.FloatingToolbarDefaults.vibrantFloatingToolbarColors
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.PreviewParameter
import com.msmobile.visitas.navigation.AppDestination
import com.msmobile.visitas.ui.theme.PreviewPhone
import com.msmobile.visitas.ui.theme.VisitasTheme
import com.msmobile.visitas.ui.views.BottomNavigation
import com.msmobile.visitas.ui.views.FloatingBar
import com.msmobile.visitas.ui.views.PreviewCompatDropdownMenu
import com.msmobile.visitas.util.borderPadding
import com.msmobile.visitas.util.scaffold.DetailFooterAction
import com.msmobile.visitas.util.scaffold.FloatingActionButtonAction
import com.msmobile.visitas.util.scaffold.TopBarAction
import com.msmobile.visitas.util.scaffold.TopMenuAction
import com.msmobile.visitas.util.scaffold.TopNavigationAction

/**
 * The one and only Scaffold in the app, hosted by `Main`.
 *
 * Screens — including detail screens — are plain composables that fill the content slot and publish
 * their chrome through `AppScaffoldState`. Do not give a screen its own Scaffold: that was the
 * original design and it flickered the top bar and bottom nav, and recomposed them, on every
 * navigation. Screen *previews* are the exception; they wrap themselves here with a throwaway
 * `AppScaffoldState` so the preview renders with chrome, which is not per-screen chrome in the app.
 *
 * Chrome visibility is derived from [currentDestination] rather than from what a screen asks for.
 * Detail destinations are deliberately absent from the bottom-navigation set, so no tab bar flashes
 * before a detail footer publishes.
 */
@OptIn(ExperimentalMaterial3ExpressiveApi::class, ExperimentalMaterial3Api::class)
@Composable
fun AppScaffold(
    uiState: MainActivityViewModel.UiState,
    currentDestination: AppDestination,
    onEvent: (MainActivityViewModel.UiEvent) -> Unit,
    onNavigateToTab: (AppDestination) -> Unit,
    onNavigate: (AppDestination) -> Unit,
    topNavigationActions: List<TopNavigationAction> = emptyList(),
    topBarActions: List<TopBarAction> = emptyList(),
    topMenuActions: List<TopMenuAction> = emptyList(),
    detailFooterActions: List<DetailFooterAction> = emptyList(),
    floatingActionButtonActions: List<FloatingActionButtonAction> = emptyList(),
    subtitle: String? = null,
    content: @Composable () -> Unit
) {
    val isTabDestination = currentDestination is AppDestination.VisitList ||
        currentDestination is AppDestination.ConversationList
    val showFAB = isTabDestination
    val showBottomNavigation = isTabDestination
    val title = when (currentDestination) {
        is AppDestination.VisitList,
        is AppDestination.VisitDetail -> stringResource(id = R.string.visits)

        is AppDestination.ConversationList,
        is AppDestination.ConversationDetail -> stringResource(id = R.string.conversations)

        is AppDestination.Settings -> stringResource(id = R.string.settings)
        is AppDestination.SettingsPrivacy -> stringResource(id = R.string.settings_section_privacy)
        is AppDestination.SettingsDeleteAllData -> stringResource(id = R.string.delete_all_data)
        is AppDestination.SettingsBackup -> stringResource(id = R.string.settings_section_backup)
        is AppDestination.SettingsMap -> stringResource(id = R.string.settings_section_map)
        is AppDestination.SettingsCalendar -> stringResource(id = R.string.settings_section_calendar)
        is AppDestination.PrivacyPolicy -> stringResource(id = R.string.privacy_policy_title)
    }
    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    ScaffoldTitle(title = title, subtitle = subtitle)
                },
                navigationIcon = {
                    ScaffoldTopNavigation(topNavigationActions = topNavigationActions)
                },
                actions = {
                    ScaffoldTopBar(topBarActions = topBarActions)
                    ScaffoldTopMenu(topMenuActions = topMenuActions)
                }
            )
        },
        content = { paddingValues ->
            Surface(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(top = paddingValues.calculateTopPadding())
                    .navigationBarsPadding(),
                color = MaterialTheme.colorScheme.background
            ) {
                content()
                StateHandler(uiState, onEvent, onNavigate)
            }
        },
        bottomBar = {
            when {
                detailFooterActions.isNotEmpty() || floatingActionButtonActions.isNotEmpty() -> {
                    ScaffoldDetailFooter(
                        detailFooterActions = detailFooterActions,
                        floatingActionButtonActions = floatingActionButtonActions
                    )
                }

                showBottomNavigation -> {
                    ScaffoldBottomNavigation(
                        showFAB = showFAB,
                        currentDestination = currentDestination,
                        onEvent = onEvent,
                        onNavigateToTab = onNavigateToTab
                    )
                }
            }
        }
    )
}

@Composable
private fun ScaffoldTopNavigation(topNavigationActions: List<TopNavigationAction>) {
    topNavigationActions.forEach { action ->
        IconButton(onClick = action.onClick) {
            Icon(
                imageVector = action.icon,
                contentDescription = action.contentDescription
            )
        }
    }
}

@Composable
private fun ScaffoldTitle(title: String, subtitle: String?) {
    // Retain the last non-null subtitle so it stays rendered while the
    // exit animation plays out (subtitle is already null by then).
    var lastSubtitle by remember { mutableStateOf(subtitle) }
    LaunchedEffect(subtitle) {
        if (subtitle != null) lastSubtitle = subtitle
    }
    Column {
        Text(text = title)
        AnimatedVisibility(visible = subtitle != null) {
            Text(
                text = lastSubtitle.orEmpty(),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.tertiary
            )
        }
    }
}

@Composable
private fun ScaffoldTopBar(topBarActions: List<TopBarAction>) {
    topBarActions.forEach { action ->
        Box {
            IconButton(onClick = action.onClick) {
                Icon(
                    imageVector = action.icon,
                    contentDescription = action.contentDescription
                )
            }
            action.menu?.invoke()
        }
    }
}

@Composable
private fun ScaffoldTopMenu(topMenuActions: List<TopMenuAction>) {
    if (topMenuActions.isEmpty()) return
    var menuExpanded by remember { mutableStateOf(false) }
    IconButton(onClick = { menuExpanded = true }) {
        Icon(
            imageVector = Icons.Rounded.MoreVert,
            contentDescription = stringResource(id = R.string.more_options)
        )
    }
    PreviewCompatDropdownMenu(
        expanded = menuExpanded,
        onDismissRequest = { menuExpanded = false }
    ) {
        topMenuActions.forEach { action ->
            DropdownMenuItem(
                leadingIcon = {
                    Icon(
                        imageVector = action.icon,
                        contentDescription = null
                    )
                },
                text = { Text(action.text) },
                onClick = {
                    menuExpanded = false
                    action.onClick()
                }
            )
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun ScaffoldDetailFooter(
    detailFooterActions: List<DetailFooterAction>,
    floatingActionButtonActions: List<FloatingActionButtonAction>
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .navigationBarsPadding(),
        horizontalArrangement = Arrangement.Center
    ) {
        Row(modifier = Modifier.offset(y = -FloatingToolbarDefaults.ScreenOffset)) {
            FloatingBar(
                modifier = Modifier.weight(weight = .5f, fill = false),
                floatingActionButton = {
                    floatingActionButtonActions.forEach { action ->
                        FloatingActionButton(
                            modifier = Modifier.padding(end = borderPadding),
                            onClick = action.onClick,
                            containerColor = vibrantFloatingToolbarColors().fabContainerColor,
                            contentColor = vibrantFloatingToolbarColors().fabContentColor
                        ) {
                            Icon(
                                imageVector = action.icon,
                                contentDescription = action.contentDescription
                            )
                        }
                    }
                },
                content = {
                    detailFooterActions.forEach { action ->
                        IconButton(
                            onClick = action.onClick,
                            enabled = action.isEnabled
                        ) {
                            Icon(
                                imageVector = action.icon,
                                contentDescription = action.contentDescription
                            )
                        }
                    }
                }
            )
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun ScaffoldBottomNavigation(
    showFAB: Boolean,
    currentDestination: AppDestination,
    onEvent: (MainActivityViewModel.UiEvent) -> Unit,
    onNavigateToTab: (AppDestination) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .offset(y = -FloatingToolbarDefaults.ScreenOffset),
        horizontalArrangement = Arrangement.Center
    ) {
        BottomNavigation(
            showFAB = showFAB,
            onFabClickedEvent = {
                onEvent(
                    MainActivityViewModel.UiEvent.FabClicked(
                        currentDestination = currentDestination
                    )
                )
            },
            currentDestination = currentDestination,
            onNavigateToTab = onNavigateToTab
        )
    }
}

@Composable
private fun StateHandler(
    uiState: MainActivityViewModel.UiState,
    onEvent: (MainActivityViewModel.UiEvent) -> Unit,
    onNavigate: (AppDestination) -> Unit
) {
    when (val eventState = uiState.eventState) {
        is MainActivityViewModel.UiEventState.Idle -> {}
        is MainActivityViewModel.UiEventState.HandleFabClick -> {
            onNavigate(eventState.fabDestination)
            onEvent(MainActivityViewModel.UiEvent.FabClickHandled)
        }
    }
}

@VisibleForTesting
@Composable
@PreviewPhone
internal fun AppScaffoldPreview(
    @PreviewParameter(AppScaffoldPreviewConfigProvider::class) config: AppScaffoldPreviewConfig
) {
    VisitasTheme {
        AppScaffold(
            uiState = config.uiState,
            currentDestination = config.currentDestination,
            onEvent = {},
            onNavigateToTab = {},
            onNavigate = {},
            subtitle = config.subtitle
        ) {}
    }
}