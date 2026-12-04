package com.msmobile.visitas.settings

import androidx.annotation.VisibleForTesting
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Backup
import androidx.compose.material.icons.rounded.DateRange
import androidx.compose.material.icons.rounded.Map
import androidx.compose.material.icons.rounded.PrivacyTip
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.PreviewParameter
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.msmobile.visitas.AppScaffold
import com.msmobile.visitas.R
import com.msmobile.visitas.navigation.AppDestination
import com.msmobile.visitas.ui.theme.PreviewFoldable
import com.msmobile.visitas.ui.theme.PreviewPhone
import com.msmobile.visitas.ui.theme.VisitasTheme
import com.msmobile.visitas.util.scaffold.AppScaffoldState
import com.msmobile.visitas.util.scaffold.topNavigationActions

/** The Settings hub: one row per sub-screen, each with a summary of its current state. */
@Composable
fun SettingsScreen(
    onNavigate: (AppDestination) -> Unit,
    onNavigateUp: () -> Unit,
    appScaffoldState: AppScaffoldState,
    viewModel: SettingsViewModel = hiltViewModel()
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    SettingsChrome(appScaffoldState = appScaffoldState, onNavigateUp = onNavigateUp)
    SettingsScreenContent(uiState = uiState, onNavigate = onNavigate)
}

@Composable
private fun SettingsScreenContent(
    uiState: SettingsViewModel.UiState,
    onNavigate: (AppDestination) -> Unit
) {
    // Scrolls so every row stays reachable on short screens and large font scales. The minimum
    // height keeps the version line pinned to the bottom whenever everything fits.
    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .heightIn(min = maxHeight),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Top
        ) {
            Spacer(modifier = Modifier.height(8.dp))

            SettingsHubRow(
                icon = Icons.Rounded.PrivacyTip,
                title = stringResource(R.string.settings_section_privacy),
                summary = stringResource(
                    R.string.settings_privacy_summary,
                    uiState.privacyOptionsOn,
                    SettingsViewModel.PRIVACY_OPTION_COUNT
                ),
                onClick = { onNavigate(AppDestination.SettingsPrivacy) }
            )
            SettingsHubRow(
                icon = Icons.Rounded.Backup,
                title = stringResource(R.string.settings_section_backup),
                summary = stringResource(R.string.settings_backup_summary),
                onClick = { onNavigate(AppDestination.SettingsBackup) }
            )
            SettingsHubRow(
                icon = Icons.Rounded.Map,
                title = stringResource(R.string.settings_section_map),
                summary = stringResource(R.string.settings_map_summary, uiState.mapEngine.name),
                onClick = { onNavigate(AppDestination.SettingsMap) }
            )
            SettingsHubRow(
                icon = Icons.Rounded.DateRange,
                title = stringResource(R.string.settings_section_calendar),
                summary = calendarSummary(uiState),
                onClick = { onNavigate(AppDestination.SettingsCalendar) }
            )

            Spacer(modifier = Modifier.weight(1f))

            // The weighted spacer collapses to nothing once the content fills the screen, so the
            // version line keeps its own gap from the last row.
            Text(
                modifier = Modifier
                    .padding(top = 16.dp)
                    .navigationBarsPadding(),
                text = stringResource(R.string.app_version, uiState.versionName),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            Spacer(modifier = Modifier.height(16.dp))
        }
    }
}

@Composable
private fun calendarSummary(uiState: SettingsViewModel.UiState): String {
    val calendar = uiState.calendar
    return when {
        !uiState.addVisitsToCalendar -> stringResource(R.string.settings_calendar_summary_off)
        calendar == null -> stringResource(R.string.settings_calendar_selection_empty)
        else -> stringResource(R.string.settings_calendar_summary_on, calendar.label())
    }
}

@Composable
private fun SettingsHubRow(
    icon: ImageVector,
    title: String,
    summary: String,
    onClick: () -> Unit
) {
    ListItem(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick),
        colors = ListItemDefaults.colors(containerColor = Color.Transparent),
        // Decorative: the row's title already names the section.
        leadingContent = { Icon(imageVector = icon, contentDescription = null) },
        headlineContent = { Text(text = title) },
        supportingContent = { Text(text = summary) }
    )
}

@VisibleForTesting
@PreviewPhone
@PreviewFoldable
@Composable
internal fun SettingsScreenPreview(
    @PreviewParameter(SettingsPreviewConfigProvider::class)
    config: SettingsPreviewConfig<SettingsViewModel.UiState>
) {
    VisitasTheme {
        AppScaffold(
            uiState = previewMainActivityUiState,
            currentDestination = AppDestination.Settings,
            onEvent = {},
            onNavigateToTab = {},
            onNavigate = {},
            topNavigationActions = topNavigationActions(onNavigateUp = {})
        ) {
            SettingsScreenContent(uiState = config.uiState, onNavigate = {})
        }
    }
}
