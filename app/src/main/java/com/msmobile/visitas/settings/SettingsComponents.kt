package com.msmobile.visitas.settings

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Snackbar
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.msmobile.visitas.util.CalendarEventManager
import com.msmobile.visitas.util.CalendarInfo
import com.msmobile.visitas.util.borderPadding
import com.msmobile.visitas.util.cardInnerPadding
import com.msmobile.visitas.util.identity
import com.msmobile.visitas.util.scaffold.AppScaffoldState
import com.msmobile.visitas.util.scaffold.topNavigationActions

/** Horizontal padding of every Settings screen's content. */
internal val settingsContentPadding = borderPadding + cardInnerPadding

/** Publishes a Settings screen's chrome: a back arrow and nothing else. */
@Composable
internal fun SettingsChrome(
    appScaffoldState: AppScaffoldState,
    onNavigateUp: () -> Unit
) {
    val topNavigationActions = topNavigationActions(onNavigateUp = onNavigateUp)
    val chromeOwner = remember { Any() }
    DisposableEffect(Unit) {
        appScaffoldState.setUiState(
            owner = chromeOwner,
            uiState = AppScaffoldState.UiState(topNavigationActions = topNavigationActions)
        )
        onDispose { appScaffoldState.clearUiState(chromeOwner) }
    }
}

/**
 * The scrolling body of a Settings sub-screen. Scrolls so every option stays reachable on short
 * screens and large font scales.
 */
@Composable
internal fun SettingsSubScreenColumn(
    content: @Composable ColumnScope.() -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = settingsContentPadding),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Spacer(modifier = Modifier.height(16.dp))
        content()
        Spacer(modifier = Modifier.navigationBarsPadding().height(16.dp))
    }
}

/**
 * A result message at the bottom of a Settings screen, overlaid rather than inside the scrolling
 * column so it stays at the bottom of the screen. Callers pad it to the content width.
 */
@Composable
internal fun SettingsSnackbar(modifier: Modifier, message: String) {
    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.BottomCenter) {
        Snackbar(
            modifier = modifier,
            containerColor = MaterialTheme.colorScheme.secondaryContainer
        ) {
            Text(
                text = message,
                color = MaterialTheme.colorScheme.onSecondaryContainer
            )
        }
    }
}

/**
 * The calendars visits can be written to, or none without calendar permission. A calendar whose
 * provider omits part of its identity cannot be remembered across a restart, so offering it would be
 * offering a control that silently does nothing.
 */
internal suspend fun CalendarEventManager.selectableCalendars(): List<CalendarInfo> {
    if (!hasCalendarPermission()) return emptyList()
    return getAvailableCalendars().filter { it.identity != null }
}

/**
 * A calendar's title. `displayName` is empty when the provider supplies no name; the account name is
 * a guaranteed fallback, because a calendar without one has no identity and is filtered out before
 * it reaches the UI.
 */
internal fun CalendarInfo.label(): String =
    displayName.ifBlank { accountName.orEmpty() }
