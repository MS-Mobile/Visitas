package com.msmobile.visitas.settings

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.ActivityResultLauncher
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.VisibleForTesting
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.DateRange
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenu
import androidx.compose.material3.ExposedDropdownMenuAnchorType
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Snackbar
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.tooling.preview.PreviewParameter
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.msmobile.visitas.AppScaffold
import com.msmobile.visitas.navigation.AppDestination
import com.msmobile.visitas.util.scaffold.AppScaffoldState
import com.msmobile.visitas.R
import com.msmobile.visitas.util.scaffold.TopNavigationAction
import com.msmobile.visitas.util.scaffold.topNavigationActions
import com.msmobile.visitas.extension.RequestCalendarPermission
import com.msmobile.visitas.extension.showShareIntent
import com.msmobile.visitas.privacy.DataCounts
import com.msmobile.visitas.ui.theme.PreviewFoldable
import com.msmobile.visitas.ui.views.PermissionRationaleSheet
import com.msmobile.visitas.ui.theme.PreviewPhone
import com.msmobile.visitas.ui.theme.VisitasTheme
import com.msmobile.visitas.util.CalendarInfo
import com.msmobile.visitas.util.borderPadding
import com.msmobile.visitas.util.cardInnerPadding
import com.msmobile.visitas.util.snackbarPadding
import com.msmobile.visitas.visit.VisitMapEngineOption
import java.time.Duration
import kotlinx.coroutines.delay

private const val BACKUP_MIME_TYPE = "application/octet-stream"
private val EVENT_DURATION_OPTIONS_MINUTES = listOf(15L, 30L, 45L, 60L, 90L, 120L)
// Matches SnackbarDuration.Short, which the snackbar would get from a SnackbarHostState.
private const val DELETE_RESULT_SNACKBAR_MILLIS = 4_000L
// Material's disabled outline opacity (OutlinedButton's own disabled border uses the same).
private const val DISABLED_BORDER_ALPHA = 0.12f

@Composable
fun SettingsScreen(
    onNavigate: (AppDestination) -> Unit,
    onNavigateUp: () -> Unit,
    onAllDataDeleted: () -> Unit,
    appScaffoldState: AppScaffoldState,
    viewModel: SettingsDetailViewModel = hiltViewModel()
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val onEvent = viewModel::onEvent

    val topNavigationActions = settingsTopNavigationActions(onNavigateUp = onNavigateUp)
    val chromeOwner = remember { Any() }
    DisposableEffect(Unit) {
        appScaffoldState.setUiState(
            owner = chromeOwner,
            uiState = AppScaffoldState.UiState(topNavigationActions = topNavigationActions)
        )
        onDispose { appScaffoldState.clearUiState(chromeOwner) }
    }

    LaunchedEffect(Unit) {
        onEvent(SettingsDetailViewModel.UiEvent.ViewCreated)
    }

    SettingsScreenContent(
        uiState = uiState,
        onEvent = onEvent,
        onOpenPrivacyPolicy = { onNavigate(AppDestination.PrivacyPolicy) },
        onAllDataDeleted = onAllDataDeleted
    )
}

@Composable
private fun settingsTopNavigationActions(
    onNavigateUp: () -> Unit
): List<TopNavigationAction> = topNavigationActions(onNavigateUp = onNavigateUp)

@Composable
private fun SettingsScreenContent(
    uiState: SettingsDetailViewModel.UiState,
    onEvent: (SettingsDetailViewModel.UiEvent) -> Unit,
    onOpenPrivacyPolicy: () -> Unit,
    onAllDataDeleted: () -> Unit
) {
    val context = LocalContext.current
    val createBackupSuccessMessage = stringResource(R.string.create_backup_success)
    val createBackupFailureMessage = stringResource(R.string.create_backup_failure)
    val restoreBackupLauncher = rememberRestoreBackupLauncher(onEvent)

    val backupResult =
        uiState.backupResult as? SettingsDetailViewModel.BackupResult.BackupCreationSuccess
    val shareUri = backupResult?.shareFileUri
    LaunchedEffect(shareUri) {
        if (shareUri == null) return@LaunchedEffect
        context.showShareIntent(shareUri, BACKUP_MIME_TYPE)
    }

    // The result snackbar of Delete all data goes away after a standard snackbar duration.
    val deleteResultShown =
        uiState.deleteAllDataState is SettingsDetailViewModel.DeleteAllDataState.Deleted ||
            uiState.deleteAllDataState is SettingsDetailViewModel.DeleteAllDataState.Failed
    LaunchedEffect(deleteResultShown) {
        if (!deleteResultShown) return@LaunchedEffect
        delay(DELETE_RESULT_SNACKBAR_MILLIS)
        onEvent(SettingsDetailViewModel.UiEvent.DeleteAllDataResultAcknowledged)
    }

    // Scrolls so the calendar options stay reachable on short screens and large font scales. The
    // minimum height keeps the version line pinned to the bottom whenever everything fits.
    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .heightIn(min = maxHeight)
                .padding(horizontal = borderPadding + cardInnerPadding),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Top
        ) {
            PrivacySection(
                uiState = uiState,
                onEvent = onEvent,
                onOpenPrivacyPolicy = onOpenPrivacyPolicy
            )

            SettingsSection(title = stringResource(R.string.settings_section_backup)) {
                OutlinedButton(
                    modifier = Modifier.fillMaxWidth(),
                    onClick = {
                        onEvent(
                            SettingsDetailViewModel.UiEvent.CreateBackup(
                                successMessage = createBackupSuccessMessage,
                                errorMessage = createBackupFailureMessage
                            )
                        )
                    }
                ) {
                    Text(text = stringResource(R.string.create_backup))
                }

                Spacer(modifier = Modifier.height(8.dp))

                OutlinedButton(
                    modifier = Modifier.fillMaxWidth(),
                    onClick = {
                        restoreBackupLauncher.launch(arrayOf(BACKUP_MIME_TYPE))
                    }
                ) {
                    Text(text = stringResource(R.string.restore_backup))
                }
            }


            SettingsSection(title = stringResource(R.string.settings_section_map)) {
                MapEngineDropdown(
                    selectedEngine = uiState.selectedMapEngine,
                    onEngineSelected = { engine ->
                        onEvent(SettingsDetailViewModel.UiEvent.MapEngineSelected(engine))
                    }
                )
            }

            SettingsSection(title = stringResource(R.string.settings_section_calendar)) {
                AddVisitsToCalendarCheckbox(
                    checked = uiState.addVisitsToCalendar,
                    onCheckedChange = { enabled ->
                        onEvent(SettingsDetailViewModel.UiEvent.AddVisitsToCalendarToggled(enabled))
                    }
                )

                Spacer(modifier = Modifier.height(8.dp))

                CalendarSelectionDropdown(
                    calendars = uiState.availableCalendars,
                    selectedCalendar = uiState.selectedCalendar,
                    enabled = uiState.addVisitsToCalendar,
                    onCalendarSelected = { calendar ->
                        onEvent(SettingsDetailViewModel.UiEvent.CalendarSelected(calendar))
                    }
                )

                Spacer(modifier = Modifier.height(8.dp))

                EventDurationDropdown(
                    label = stringResource(R.string.settings_return_visit_duration_label),
                    selectedDurationMillis = uiState.returnVisitDurationMillis,
                    enabled = uiState.addVisitsToCalendar,
                    onDurationSelected = { durationMillis ->
                        onEvent(SettingsDetailViewModel.UiEvent.ReturnVisitDurationSelected(durationMillis))
                    }
                )

                Spacer(modifier = Modifier.height(8.dp))

                EventDurationDropdown(
                    label = stringResource(R.string.settings_bible_study_duration_label),
                    selectedDurationMillis = uiState.bibleStudyDurationMillis,
                    enabled = uiState.addVisitsToCalendar,
                    onDurationSelected = { durationMillis ->
                        onEvent(SettingsDetailViewModel.UiEvent.BibleStudyDurationSelected(durationMillis))
                    }
                )
            }

            if (uiState.isLoading) {
                Spacer(modifier = Modifier.height(16.dp))
                CircularProgressIndicator()
            }

            Spacer(modifier = Modifier.weight(1f))

            Text(
                modifier = Modifier.navigationBarsPadding(),
                text = stringResource(R.string.app_version, uiState.versionName),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            Spacer(modifier = Modifier.height(16.dp))
        }

        // Overlaid rather than inside the scrolling column, so it stays at the bottom of the screen;
        // the padding matches the column's so the snackbar keeps the content width.
        Box(modifier = Modifier.padding(horizontal = borderPadding + cardInnerPadding)) {
            when (uiState.backupResult) {
                is SettingsDetailViewModel.BackupResult.RestoreFailure -> {
                    RestoreBackupSnackbar(
                        modifier = Modifier.snackbarPadding(),
                        message = uiState.backupResult.message
                    )
                }

                is SettingsDetailViewModel.BackupResult.RestoreSuccess -> {
                    RestoreBackupSnackbar(
                        modifier = Modifier.snackbarPadding(),
                        message = uiState.backupResult.message
                    )
                }

                is SettingsDetailViewModel.BackupResult.BackupCreationSuccess,
                null -> {
                    // Do nothing
                }
            }

            when (uiState.deleteAllDataState) {
                SettingsDetailViewModel.DeleteAllDataState.Deleted -> RestoreBackupSnackbar(
                    modifier = Modifier.snackbarPadding(),
                    message = stringResource(R.string.delete_all_data_success)
                )

                SettingsDetailViewModel.DeleteAllDataState.Failed -> RestoreBackupSnackbar(
                    modifier = Modifier.snackbarPadding(),
                    message = stringResource(R.string.delete_all_data_failure)
                )

                is SettingsDetailViewModel.DeleteAllDataState.Confirming,
                SettingsDetailViewModel.DeleteAllDataState.Deleting,
                SettingsDetailViewModel.DeleteAllDataState.Hidden -> Unit
            }
        }
    }

    when (val deleteState = uiState.deleteAllDataState) {
        is SettingsDetailViewModel.DeleteAllDataState.Confirming -> DeleteAllDataDialog(
            counts = deleteState.counts,
            onEvent = onEvent
        )

        // Keyed on Unit: Deleted is shown once, and the stacks are trimmed once, however often
        // this recomposes while the snackbar is up.
        SettingsDetailViewModel.DeleteAllDataState.Deleted -> LaunchedEffect(Unit) {
            onAllDataDeleted()
        }

        SettingsDetailViewModel.DeleteAllDataState.Hidden,
        SettingsDetailViewModel.DeleteAllDataState.Deleting,
        SettingsDetailViewModel.DeleteAllDataState.Failed -> Unit
    }

    PermissionRationaleSheet(
        isVisible = uiState.showCalendarRationale,
        message = stringResource(R.string.calendar_permission_message),
        icon = Icons.Rounded.DateRange,
        onDismiss = {
            onEvent(SettingsDetailViewModel.UiEvent.CalendarRationaleDismissed)
        },
        onConfirm = {
            onEvent(SettingsDetailViewModel.UiEvent.CalendarRationaleAccepted)
        }
    )

    if (uiState.showCalendarPermissionDialog) {
        RequestCalendarPermission(
            onPermissionDenied = {
                onEvent(SettingsDetailViewModel.UiEvent.CalendarPermissionDenied)
            },
            onPermissionGranted = {
                onEvent(SettingsDetailViewModel.UiEvent.CalendarPermissionGranted)
            }
        )
    }
}

@Composable
private fun ColumnScope.PrivacySection(
    uiState: SettingsDetailViewModel.UiState,
    onEvent: (SettingsDetailViewModel.UiEvent) -> Unit,
    onOpenPrivacyPolicy: () -> Unit
) {
    val deleting = uiState.deleteAllDataState is SettingsDetailViewModel.DeleteAllDataState.Deleting
    SettingsSection(title = stringResource(R.string.settings_section_privacy)) {
        PrivacySwitchRow(
            title = stringResource(R.string.privacy_crash_reporting_title),
            subtitle = stringResource(R.string.privacy_crash_reporting_subtitle),
            checked = uiState.crashReportingEnabled,
            onCheckedChange = { enabled ->
                onEvent(SettingsDetailViewModel.UiEvent.CrashReportingToggled(enabled))
            }
        )
        PrivacySwitchRow(
            title = stringResource(R.string.privacy_address_lookup_title),
            subtitle = stringResource(R.string.privacy_address_lookup_subtitle),
            checked = uiState.addressLookupEnabled,
            onCheckedChange = { enabled ->
                onEvent(SettingsDetailViewModel.UiEvent.AddressLookupToggled(enabled))
            }
        )
        PrivacySwitchRow(
            title = stringResource(R.string.privacy_online_map_title),
            subtitle = stringResource(R.string.privacy_online_map_subtitle),
            checked = uiState.onlineMapEnabled,
            onCheckedChange = { enabled ->
                onEvent(SettingsDetailViewModel.UiEvent.OnlineMapToggled(enabled))
            }
        )

        Spacer(modifier = Modifier.height(8.dp))

        OutlinedButton(
            modifier = Modifier.fillMaxWidth(),
            onClick = onOpenPrivacyPolicy
        ) {
            Text(text = stringResource(R.string.privacy_policy_title))
        }

        Spacer(modifier = Modifier.height(8.dp))

        // Disabled while deleting: a second tap would reopen the confirmation mid-deletion.
        OutlinedButton(
            modifier = Modifier.fillMaxWidth(),
            enabled = !deleting,
            colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error),
            border = BorderStroke(
                width = 1.dp,
                color = if (deleting) {
                    MaterialTheme.colorScheme.onSurface.copy(alpha = DISABLED_BORDER_ALPHA)
                } else {
                    MaterialTheme.colorScheme.error
                }
            ),
            onClick = { onEvent(SettingsDetailViewModel.UiEvent.DeleteAllDataClicked) }
        ) {
            Text(text = stringResource(R.string.delete_all_data))
        }

        // Shown here rather than with the loading indicator further down, which can be below the
        // fold while the user is looking at the Delete button they just tapped.
        if (deleting) {
            Spacer(modifier = Modifier.height(16.dp))
            CircularProgressIndicator()
        }
    }
}

@Composable
private fun PrivacySwitchRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .toggleable(value = checked, role = Role.Switch, onValueChange = onCheckedChange)
            .padding(vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(text = title, style = MaterialTheme.typography.bodyLarge)
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Spacer(modifier = Modifier.width(16.dp))
        // The row is the toggle target, so the switch itself takes no clicks (one TalkBack stop).
        Switch(checked = checked, onCheckedChange = null)
    }
}

@Composable
private fun DeleteAllDataDialog(
    counts: DataCounts,
    onEvent: (SettingsDetailViewModel.UiEvent) -> Unit
) {
    AlertDialog(
        onDismissRequest = { onEvent(SettingsDetailViewModel.UiEvent.DeleteAllDataDismissed) },
        title = { Text(text = stringResource(R.string.delete_all_data_title)) },
        text = {
            Text(
                text = stringResource(
                    R.string.delete_all_data_message,
                    counts.visits,
                    counts.householders,
                    counts.conversations
                )
            )
        },
        confirmButton = {
            TextButton(
                colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error),
                onClick = { onEvent(SettingsDetailViewModel.UiEvent.DeleteAllDataConfirmed) }
            ) {
                Text(text = stringResource(R.string.delete_all_data_confirm))
            }
        },
        dismissButton = {
            TextButton(onClick = { onEvent(SettingsDetailViewModel.UiEvent.DeleteAllDataDismissed) }) {
                Text(text = stringResource(R.string.cancel))
            }
        }
    )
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

@Composable
private fun RestoreBackupSnackbar(modifier: Modifier, message: String) {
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

@Composable
private fun ColumnScope.SettingsSection(
    title: String,
    content: @Composable ColumnScope.() -> Unit
) {
    Text(
        text = title,
        style = MaterialTheme.typography.labelLarge,
        color = MaterialTheme.colorScheme.primary,
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 24.dp, bottom = 8.dp)
    )
    HorizontalDivider()
    Spacer(modifier = Modifier.height(12.dp))
    content()
}

@Composable
private fun rememberRestoreBackupLauncher(
    onEvent: (SettingsDetailViewModel.UiEvent) -> Unit
): ActivityResultLauncher<Array<String>> {
    val restoreBackupSuccessMessage = stringResource(R.string.restore_backup_success)
    val restoreBackupFailureMessage = stringResource(R.string.restore_backup_failure)
    return rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        uri?.let {
            onEvent(
                SettingsDetailViewModel.UiEvent.RestoreBackup(
                    fileUri = uri,
                    successMessage = restoreBackupSuccessMessage,
                    errorMessage = restoreBackupFailureMessage
                )
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun MapEngineDropdown(
    selectedEngine: VisitMapEngineOption,
    onEngineSelected: (VisitMapEngineOption) -> Unit
) {
    var expanded by remember { mutableStateOf(false) }
    ExposedDropdownMenuBox(
        expanded = expanded,
        onExpandedChange = { expanded = it },
        modifier = Modifier.fillMaxWidth()
    ) {
        OutlinedTextField(
            value = selectedEngine.name,
            onValueChange = {},
            readOnly = true,
            label = { Text(text = stringResource(R.string.map_engine_label)) },
            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = expanded) },
            modifier = Modifier
                .menuAnchor(ExposedDropdownMenuAnchorType.PrimaryNotEditable)
                .fillMaxWidth()
        )
        ExposedDropdownMenu(
            expanded = expanded,
            onDismissRequest = { expanded = false }
        ) {
            VisitMapEngineOption.entries.forEach { engine ->
                DropdownMenuItem(
                    text = { Text(text = engine.name) },
                    onClick = {
                        onEngineSelected(engine)
                        expanded = false
                    }
                )
            }
        }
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

/**
 * A calendar's title in the dropdown. `displayName` is empty when the provider supplies no name;
 * the account name is a guaranteed fallback, because a calendar without one has no identity and is
 * filtered out before it reaches the UI.
 */
private fun CalendarInfo.label(): String =
    displayName.ifBlank { accountName.orEmpty() }

@VisibleForTesting
@PreviewPhone
@PreviewFoldable
@Composable
internal fun SettingsScreenPreview(
    @PreviewParameter(SettingsPreviewConfigProvider::class) config: SettingsPreviewConfig
) {
    VisitasTheme {
        AppScaffold(
            uiState = config.mainActivityUiState,
            currentDestination = AppDestination.Settings,
            onEvent = {},
            onNavigateToTab = {},
            onNavigate = {},
            topNavigationActions = settingsTopNavigationActions(onNavigateUp = {})
        ) {
            SettingsScreenContent(
                uiState = config.uiState,
                onEvent = {},
                onOpenPrivacyPolicy = {},
                onAllDataDeleted = {}
            )
        }
    }
}
