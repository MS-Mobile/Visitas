package com.msmobile.visitas.settings

import androidx.annotation.VisibleForTesting
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.DateRange
import androidx.compose.material3.Checkbox
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenu
import androidx.compose.material3.ExposedDropdownMenuAnchorType
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.PreviewParameter
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.msmobile.visitas.AppScaffold
import com.msmobile.visitas.R
import com.msmobile.visitas.extension.RequestCalendarPermission
import com.msmobile.visitas.navigation.AppDestination
import com.msmobile.visitas.ui.theme.PreviewPhone
import com.msmobile.visitas.ui.theme.VisitasTheme
import com.msmobile.visitas.ui.views.PermissionRationaleSheet
import com.msmobile.visitas.util.CalendarInfo
import com.msmobile.visitas.util.scaffold.AppScaffoldState
import com.msmobile.visitas.util.scaffold.topNavigationActions
import java.time.Duration

private val EVENT_DURATION_OPTIONS_MINUTES = listOf(15L, 30L, 45L, 60L, 90L, 120L)

@Composable
fun CalendarSettingsScreen(
    onNavigateUp: () -> Unit,
    appScaffoldState: AppScaffoldState,
    viewModel: CalendarSettingsViewModel = hiltViewModel()
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val onEvent = viewModel::onEvent
    SettingsChrome(appScaffoldState = appScaffoldState, onNavigateUp = onNavigateUp)
    LaunchedEffect(Unit) {
        onEvent(CalendarSettingsViewModel.UiEvent.ViewCreated)
    }
    CalendarSettingsContent(uiState = uiState, onEvent = onEvent)
}

@Composable
private fun CalendarSettingsContent(
    uiState: CalendarSettingsViewModel.UiState,
    onEvent: (CalendarSettingsViewModel.UiEvent) -> Unit
) {
    SettingsSubScreenColumn {
        AddVisitsToCalendarCheckbox(
            checked = uiState.addVisitsToCalendar,
            onCheckedChange = { enabled ->
                onEvent(CalendarSettingsViewModel.UiEvent.AddVisitsToCalendarToggled(enabled))
            }
        )

        Spacer(modifier = Modifier.height(8.dp))

        CalendarSelectionDropdown(
            calendars = uiState.availableCalendars,
            selectedCalendar = uiState.selectedCalendar,
            enabled = uiState.addVisitsToCalendar,
            onCalendarSelected = { calendar ->
                onEvent(CalendarSettingsViewModel.UiEvent.CalendarSelected(calendar))
            }
        )

        Spacer(modifier = Modifier.height(8.dp))

        EventDurationDropdown(
            label = stringResource(R.string.settings_return_visit_duration_label),
            selectedDurationMillis = uiState.returnVisitDurationMillis,
            enabled = uiState.addVisitsToCalendar,
            onDurationSelected = { durationMillis ->
                onEvent(CalendarSettingsViewModel.UiEvent.ReturnVisitDurationSelected(durationMillis))
            }
        )

        Spacer(modifier = Modifier.height(8.dp))

        EventDurationDropdown(
            label = stringResource(R.string.settings_bible_study_duration_label),
            selectedDurationMillis = uiState.bibleStudyDurationMillis,
            enabled = uiState.addVisitsToCalendar,
            onDurationSelected = { durationMillis ->
                onEvent(CalendarSettingsViewModel.UiEvent.BibleStudyDurationSelected(durationMillis))
            }
        )
    }

    PermissionRationaleSheet(
        isVisible = uiState.showCalendarRationale,
        message = stringResource(R.string.calendar_permission_message),
        icon = Icons.Rounded.DateRange,
        onDismiss = {
            onEvent(CalendarSettingsViewModel.UiEvent.CalendarRationaleDismissed)
        },
        onConfirm = {
            onEvent(CalendarSettingsViewModel.UiEvent.CalendarRationaleAccepted)
        }
    )

    if (uiState.showCalendarPermissionDialog) {
        RequestCalendarPermission(
            onPermissionDenied = {
                onEvent(CalendarSettingsViewModel.UiEvent.CalendarPermissionDenied)
            },
            onPermissionGranted = {
                onEvent(CalendarSettingsViewModel.UiEvent.CalendarPermissionGranted)
            }
        )
    }
}

@Composable
private fun AddVisitsToCalendarCheckbox(
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onCheckedChange(!checked) },
        verticalAlignment = Alignment.CenterVertically
    ) {
        Checkbox(
            checked = checked,
            onCheckedChange = onCheckedChange
        )
        Text(
            modifier = Modifier.padding(start = 8.dp),
            text = stringResource(R.string.settings_add_visits_to_calendar),
            style = MaterialTheme.typography.bodyLarge
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun CalendarSelectionDropdown(
    calendars: List<CalendarInfo>,
    selectedCalendar: CalendarInfo?,
    enabled: Boolean,
    onCalendarSelected: (CalendarInfo) -> Unit
) {
    var expanded by remember { mutableStateOf(false) }
    val emptyLabel = stringResource(R.string.settings_calendar_selection_empty)
    // "enabled" is the feature switch; "menuEnabled" is whether there is anything to pick. An
    // empty list still shows the placeholder text, but the popup itself should not open.
    val menuEnabled = enabled && calendars.isNotEmpty()
    // The list can empty out or the checkbox can be turned off while the menu is open.
    LaunchedEffect(menuEnabled) { if (!menuEnabled) expanded = false }
    ExposedDropdownMenuBox(
        expanded = expanded,
        onExpandedChange = { expanded = it },
        modifier = Modifier.fillMaxWidth()
    ) {
        OutlinedTextField(
            // Shows the calendar events actually go to, so it never reads as "nothing selected"
            // while events are being written to the automatic pick.
            value = selectedCalendar?.label() ?: emptyLabel,
            onValueChange = {},
            readOnly = true,
            enabled = menuEnabled,
            label = { Text(text = stringResource(R.string.settings_calendar_selection_label)) },
            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = expanded) },
            modifier = Modifier
                // menuAnchor's own `enabled` drops the expandable modifier entirely when false,
                // so the control stops advertising a dropdown role and click action to
                // accessibility services, not just visually.
                .menuAnchor(ExposedDropdownMenuAnchorType.PrimaryNotEditable, enabled = menuEnabled)
                .fillMaxWidth()
        )
        ExposedDropdownMenu(
            expanded = expanded,
            onDismissRequest = { expanded = false }
        ) {
            calendars.forEach { calendar ->
                DropdownMenuItem(
                    text = {
                        Column {
                            Text(text = calendar.label())
                            // Two calendars on different accounts can share a display name — but
                            // don't repeat the account when it is already serving as the title.
                            val account = calendar.accountName
                            if (!account.isNullOrBlank() && account != calendar.label()) {
                                Text(
                                    text = account,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    },
                    onClick = {
                        onCalendarSelected(calendar)
                        expanded = false
                    }
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun EventDurationDropdown(
    label: String,
    selectedDurationMillis: Long,
    enabled: Boolean,
    onDurationSelected: (Long) -> Unit
) {
    var expanded by remember { mutableStateOf(false) }
    // The checkbox can be turned off while the menu is open.
    LaunchedEffect(enabled) { if (!enabled) expanded = false }
    ExposedDropdownMenuBox(
        expanded = expanded,
        onExpandedChange = { expanded = it },
        modifier = Modifier.fillMaxWidth()
    ) {
        OutlinedTextField(
            value = durationLabel(selectedDurationMillis),
            onValueChange = {},
            readOnly = true,
            enabled = enabled,
            label = { Text(text = label) },
            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = expanded) },
            modifier = Modifier
                .menuAnchor(ExposedDropdownMenuAnchorType.PrimaryNotEditable, enabled = enabled)
                .fillMaxWidth()
        )
        ExposedDropdownMenu(
            expanded = expanded,
            onDismissRequest = { expanded = false }
        ) {
            EVENT_DURATION_OPTIONS_MINUTES.forEach { minutes ->
                val durationMillis = Duration.ofMinutes(minutes).toMillis()
                DropdownMenuItem(
                    text = { Text(text = durationLabel(durationMillis)) },
                    onClick = {
                        onDurationSelected(durationMillis)
                        expanded = false
                    }
                )
            }
        }
    }
}

@Composable
private fun durationLabel(durationMillis: Long): String {
    val minutes = Duration.ofMillis(durationMillis).toMinutes().toInt()
    return pluralStringResource(R.plurals.settings_duration_minutes, minutes, minutes)
}

@VisibleForTesting
@PreviewPhone
@Composable
internal fun CalendarSettingsScreenPreview(
    @PreviewParameter(CalendarSettingsPreviewConfigProvider::class)
    config: SettingsPreviewConfig<CalendarSettingsViewModel.UiState>
) {
    VisitasTheme {
        AppScaffold(
            uiState = previewMainActivityUiState,
            currentDestination = AppDestination.SettingsCalendar,
            onEvent = {},
            onNavigateToTab = {},
            onNavigate = {},
            topNavigationActions = topNavigationActions(onNavigateUp = {})
        ) {
            CalendarSettingsContent(uiState = config.uiState, onEvent = {})
        }
    }
}
