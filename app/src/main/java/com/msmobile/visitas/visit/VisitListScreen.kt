package com.msmobile.visitas.visit

import androidx.annotation.StringRes
import androidx.annotation.VisibleForTesting
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.outlined.Analytics
import androidx.compose.material.icons.outlined.ExpandLess
import androidx.compose.material.icons.outlined.ExpandMore
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Explore
import androidx.compose.material.icons.rounded.FilterList
import androidx.compose.material.icons.rounded.FindInPage
import androidx.compose.material.icons.rounded.Group
import androidx.compose.material.icons.rounded.Handshake
import androidx.compose.material.icons.rounded.LocalTaxi
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material.icons.rounded.Map
import androidx.compose.material.icons.rounded.Update
import androidx.compose.material3.BasicAlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.toMutableStateList
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.PreviewParameter
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.window.DialogWindowProvider
import androidx.core.view.WindowCompat
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.msmobile.visitas.AppScaffold
import com.msmobile.visitas.navigation.AppDestination
import com.msmobile.visitas.util.scaffold.AppScaffoldState
import com.msmobile.visitas.util.scaffold.PublishChrome
import com.msmobile.visitas.OnIntentStateHandled
import com.msmobile.visitas.R
import com.msmobile.visitas.util.scaffold.TopBarAction
import com.msmobile.visitas.util.scaffold.TopNavigationAction
import com.msmobile.visitas.util.scaffold.settingsTopMenuActions
import com.msmobile.visitas.backup.BackupSheet
import com.msmobile.visitas.backup.BackupViewModel
import com.msmobile.visitas.extension.RequestLocationPermission
import com.msmobile.visitas.extension.bottomSheetListItemColors
import com.msmobile.visitas.extension.isKeyboardOpen
import com.msmobile.visitas.extension.launchGoogleMaps
import com.msmobile.visitas.extension.launchUber
import com.msmobile.visitas.extension.launchUrl
import com.msmobile.visitas.extension.textShimmer
import com.msmobile.visitas.extension.toString
import com.msmobile.visitas.extension.tonalButtonColors
import com.msmobile.visitas.summary.SummaryViewModel
import com.msmobile.visitas.ui.theme.PreviewPhone
import com.msmobile.visitas.ui.theme.VisitasTheme
import com.msmobile.visitas.ui.views.LazyColumnWithScrollbar
import com.msmobile.visitas.ui.views.LocationActiveIndicator
import com.msmobile.visitas.ui.views.MonthNavigator
import com.msmobile.visitas.ui.views.MonthNavigatorEvent
import com.msmobile.visitas.ui.views.PermissionRationaleSheet
import com.msmobile.visitas.ui.views.PreviewCompatDropdownMenu
import com.msmobile.visitas.ui.views.PreviewCompatModalSheet
import com.msmobile.visitas.ui.views.PreviewOverlayHost
import com.msmobile.visitas.ui.views.RestoreBackupDialog
import com.msmobile.visitas.ui.views.SimpleSearchBar
import com.msmobile.visitas.util.AddressProvider
import com.msmobile.visitas.util.IntentState
import com.msmobile.visitas.util.borderPadding
import com.msmobile.visitas.util.cardInnerPadding
import com.msmobile.visitas.util.floatingBarBottomPadding
import com.msmobile.visitas.util.horizontalFieldPadding
import com.msmobile.visitas.util.verticalFieldPadding
import kotlinx.coroutines.delay
import java.time.DayOfWeek
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import java.time.format.TextStyle
import java.util.UUID

private const val LOADING_VISITS_COUNT = 5
private const val VISIT_MAP_ANIMATION_DURATION = 300

// DropdownMenu container values mirrored so the filter-menu preview matches the real popup.
private val FILTER_MENU_ELEVATION = 3.dp
private val FILTER_MENU_VERTICAL_PADDING = 8.dp

/** Sized down from the 24.dp icon default so the chevron sits with the section title, not over it. */
private val SECTION_CHEVRON_SIZE = 20.dp

/** The inset the map's floating controls share, so the indicator lines up with the close button. */
private val MAP_OVERLAY_PADDING = 16.dp

/**
 * The section header is the only way to fold a section, and the card directly below it navigates
 * to a visit on tap, so the row carries the 48.dp minimum touch target rather than the ~32.dp its
 * title alone would measure.
 */
private val SECTION_HEADER_MIN_HEIGHT = 48.dp

/** Wraps the agreed note, which would otherwise stretch the reschedule menu to its full length. */
private val AGREED_NOTE_MAX_WIDTH = 180.dp

@Composable
fun VisitListScreen(
    onNavigate: (AppDestination) -> Unit,
    appScaffoldState: AppScaffoldState,
    intentState: IntentState,
    onIntentStateHandled: OnIntentStateHandled,
    summaryViewModel: SummaryViewModel = hiltViewModel(),
    visitListViewModel: VisitListViewModel = hiltViewModel(),
    backupViewModel: BackupViewModel = hiltViewModel()
) {
    val summaryUiState by summaryViewModel.uiState.collectAsStateWithLifecycle()
    val visitListUiState by visitListViewModel.uiState.collectAsStateWithLifecycle()
    val backupUiState by backupViewModel.uiState.collectAsStateWithLifecycle()
    val onSummaryEvent = summaryViewModel::onEvent
    val onVisitListEvent = visitListViewModel::onEvent
    val onBackupSheetEvent = backupViewModel::onEvent
    val onMonthPickerEvent = summaryViewModel::onMonthPickerEvent
    val isKeyboardOpen by isKeyboardOpen()
    val onMapError = { error: String ->
        visitListViewModel.onEvent(
            VisitListViewModel.UiEvent.VisitMapEventTriggered(
                visitMapEvent = VisitsMapEvent.ErrorLoadingMap(error)
            )
        )
    }

    val topBarActions = visitListTopBarActions(
        visitListUiState = visitListUiState,
        onVisitListEvent = visitListViewModel::onEvent,
        onMapClick = {
            visitListViewModel.onEvent(VisitListViewModel.UiEvent.VisitMapSheetClicked)
        },
        onFilterClick = {
            onSummaryEvent(
                SummaryViewModel.UiEvent.SummaryMenuSelected(
                    option = SummaryViewModel.SummaryMenuOption.ShowDetails
                )
            )
        },
    )
    val topNavigationActions = visitListTopNavigationActions()
    val topMenuActions = settingsTopMenuActions(
        onNavigateToSettings = { onNavigate(AppDestination.Settings) }
    )
    PublishChrome(appScaffoldState, key = visitListUiState.isOnlineMapEnabled) {
        AppScaffoldState.UiState(
            topNavigationActions = topNavigationActions,
            topBarActions = topBarActions,
            topMenuActions = topMenuActions
        )
    }

    VisitListScreenContent(
        summaryUiState = summaryUiState,
        visitListUiState = visitListUiState,
        backupUiState = backupUiState,
        intentState = intentState,
        onSummaryEvent = onSummaryEvent,
        onVisitListEvent = onVisitListEvent,
        onBackupSheetEvent = onBackupSheetEvent,
        onMonthPickerEvent = onMonthPickerEvent,
        onNavigate = onNavigate,
        onIntentStateHandled = onIntentStateHandled,
        onMapError = onMapError
    )
}

/**
 * Single, state-hoisted source of truth for the [VisitListScreen] top bar actions so the real
 * screen and its preview share one implementation. Callers supply the behaviour; this only wires
 * up the icons and content descriptions.
 */
/**
 * The visit list is a start/tab destination, so it publishes no up navigation action and the app
 * bar renders without a back arrow.
 */
private fun visitListTopNavigationActions(): List<TopNavigationAction> = emptyList()

@Composable
private fun visitListTopBarActions(
    visitListUiState: VisitListViewModel.UiState,
    onVisitListEvent: (VisitListViewModel.UiEvent) -> Unit,
    onMapClick: () -> Unit,
    onFilterClick: () -> Unit,
): List<TopBarAction> {
    return listOfNotNull(
        TopBarAction(
            contentDescription = stringResource(R.string.show_visits_map_content_description),
            icon = Icons.Rounded.Map,
            onClick = onMapClick
        ).takeIf { visitListUiState.isOnlineMapEnabled },
        TopBarAction(
            contentDescription = stringResource(R.string.show_summary_details),
            icon = Icons.Outlined.Analytics,
            onClick = onFilterClick,
            menu = @Composable {
                VisitListFilterDropdown(
                    uiState = visitListUiState,
                    onEvent = onVisitListEvent
                )
            }
        )
    )
}

@Composable
private fun VisitListScreenContent(
    summaryUiState: SummaryViewModel.UiState,
    visitListUiState: VisitListViewModel.UiState,
    backupUiState: BackupViewModel.UiState,
    intentState: IntentState,
    onSummaryEvent: (SummaryViewModel.UiEvent) -> Unit,
    onVisitListEvent: (VisitListViewModel.UiEvent) -> Unit,
    onBackupSheetEvent: (BackupViewModel.UiEvent) -> Unit,
    onMonthPickerEvent: (MonthNavigatorEvent) -> Unit,
    onNavigate: (AppDestination) -> Unit,
    onIntentStateHandled: OnIntentStateHandled,
    onMapError: (String) -> Unit
) {
    Box {
        Column(
            verticalArrangement = Arrangement.spacedBy(verticalFieldPadding)
        ) {
            SummaryCard(
                summaryUiState = summaryUiState,
                visitListUiState = visitListUiState,
                onSummaryEvent = onSummaryEvent,
                onVisitListEvent = onVisitListEvent,
                onMonthPickerEvent = onMonthPickerEvent,
            )
            VisitsList(
                modifier = Modifier.padding(
                    start = borderPadding,
                    end = borderPadding
                ),
                visitListUiState = visitListUiState,
                onVisitListEvent = onVisitListEvent,
                onNavigate = onNavigate
            )
            VisitMapSheet(
                isVisible = visitListUiState.showVisitMapSheet,
                isTrackingLocation = visitListUiState.isTrackingLocation,
                currentCoordinate = visitListUiState.currentCoordinates,
                visitMapState = visitListUiState.visitMapState,
                engine = visitListUiState.visitMapEngine,
                onDismiss = {
                    onVisitListEvent(VisitListViewModel.UiEvent.VisitMapSheetDismissed)
                },
                onMapError = onMapError
            )
            visitListUiState.addressOptionsSheet?.let { address ->
                AddressOptionsSheet(
                    address = address,
                    onEvent = onVisitListEvent
                )
            }
            BibleStudentsSheet(
                isVisible = summaryUiState.isBibleStudentsSheetVisible,
                bibleStudentNames = summaryUiState.bibleStudentNames,
                onDismiss = {
                    onSummaryEvent(SummaryViewModel.UiEvent.BibleStudentsSheetDismissed)
                }
            )
            PermissionRationaleSheet(
                isVisible = visitListUiState.showLocationRationale,
                message = stringResource(R.string.location_permission_message),
                icon = Icons.Rounded.LocationOn,
                onDismiss = {
                    onVisitListEvent(VisitListViewModel.UiEvent.LocationRationaleDismissed)
                },
                onConfirm = {
                    onVisitListEvent(VisitListViewModel.UiEvent.LocationRationaleAccepted)
                }
            )
            // TODO: Remove backup sheet code
            BackupSheet(
                isVisible = visitListUiState.showBackupSheet,
                uiState = backupUiState,
                onBackupSheetEvent = { backupEvent ->
                    onBackupSheetEvent(backupEvent)
                    onVisitListEvent(VisitListViewModel.UiEvent.BackupSheetDismissed)
                },
                onDismiss = {
                    onVisitListEvent(VisitListViewModel.UiEvent.BackupSheetDismissed)
                    onBackupSheetEvent(BackupViewModel.UiEvent.BackupCanceled)
                }
            )
            when (val previewBackupFileState = visitListUiState.previewBackupFileState) {
                VisitListViewModel.PreviewBackupFileState.None -> {
                    // No preview state, do nothing
                }

                is VisitListViewModel.PreviewBackupFileState.Previewing -> {
                    val confirmRestoreEvent = BackupViewModel.UiEvent.RestoreBackup(
                        previewBackupFileState.fileUri,
                        successMessage = stringResource(id = R.string.restore_backup_success),
                        errorMessage = stringResource(id = R.string.restore_backup_failure)
                    )
                    RestoreBackupDialog(
                        onDismiss = {
                            onVisitListEvent(VisitListViewModel.UiEvent.RestorePreviewedBackupDialogDismissed)
                        },
                        onConfirm = {
                            onBackupSheetEvent(confirmRestoreEvent)
                            onVisitListEvent(VisitListViewModel.UiEvent.RestorePreviewedBackupDialogDismissed)
                        }
                    )
                }
            }
            if (visitListUiState.showLocationPermissionDialog) {
                RequestLocationPermission {
                    onVisitListEvent(VisitListViewModel.UiEvent.LocationPermissionDialogShown)
                    onVisitListEvent(VisitListViewModel.UiEvent.LocationPermissionGranted)
                }
            }
            when (backupUiState.backupResult) {
                is BackupViewModel.BackupResult.BackupCreationSuccess -> {
                    onBackupSheetEvent(BackupViewModel.UiEvent.BackupResultAcknowledged)
                }

                is BackupViewModel.BackupResult.RestoreFailure -> {
                    onBackupSheetEvent(BackupViewModel.UiEvent.BackupResultAcknowledged)
                }

                is BackupViewModel.BackupResult.RestoreSuccess -> {
                    onBackupSheetEvent(BackupViewModel.UiEvent.BackupResultAcknowledged)
                    onVisitListEvent(VisitListViewModel.UiEvent.BackupRestoredSuccessfully)
                }

                null -> {
                    // No backup result, do nothing
                }
            }
            when (intentState) {
                IntentState.None -> {
                    // No intent state, do nothing
                }

                is IntentState.PreviewBackupFile -> {
                    onVisitListEvent(
                        VisitListViewModel.UiEvent.BackupFilePreviewed(intentState.uri)
                    )
                    onIntentStateHandled()
                }
            }
        }

        // The pill floats over the list rather than in it, so nothing reflows while tracking
        // starts and stops. It clears the floating bar on the same constant the list reserves for
        // it, and rides above the keyboard, so neither one has to know the pill is there.
        LocationActiveIndicator(
            isTracking = visitListUiState.isTrackingLocation,
            contentDescription = stringResource(R.string.location_active_indicator_nearby_content_description),
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .navigationBarsPadding()
                .imePadding()
                .padding(bottom = verticalFieldPadding)
                .padding(bottom = verticalFieldPadding + floatingBarBottomPadding)
        )
        if (visitListUiState.showRescheduledNotice) {
            RescheduledNoticeSnackbar(
                onDismiss = {
                    onVisitListEvent(VisitListViewModel.UiEvent.RescheduledNoticeDismissed)
                }
            )
        }
    }
}

@Composable
private fun SummaryCard(
    summaryUiState: SummaryViewModel.UiState,
    visitListUiState: VisitListViewModel.UiState,
    onSummaryEvent: (SummaryViewModel.UiEvent) -> Unit,
    onVisitListEvent: (VisitListViewModel.UiEvent) -> Unit,
    onMonthPickerEvent: (MonthNavigatorEvent) -> Unit
) {
    val searchValue = visitListUiState.filter.search
    val returnVisitCount = summaryUiState.returnVisitCount
    val bibleStudyCount = summaryUiState.bibleStudyCount
    val currentMonth = summaryUiState.selectedMonth
    val shouldShowSummaryDetails = summaryUiState.shouldShowSummaryDetails

    SummaryCardContent(
        searchValue = searchValue,
        returnVisitCount = returnVisitCount,
        bibleStudyCount = bibleStudyCount,
        currentMonth = currentMonth,
        shouldShowSummaryDetails = shouldShowSummaryDetails,
        onSummaryEvent = onSummaryEvent,
        onMonthPickerEvent = onMonthPickerEvent,
        onVisitListEvent = onVisitListEvent
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SummaryCardContent(
    searchValue: String,
    returnVisitCount: String,
    bibleStudyCount: String,
    currentMonth: LocalDateTime,
    shouldShowSummaryDetails: Boolean,
    onSummaryEvent: (event: SummaryViewModel.UiEvent) -> Unit,
    onMonthPickerEvent: (monthNavigatorEvent: MonthNavigatorEvent) -> Unit,
    onVisitListEvent: (uiEvent: VisitListViewModel.UiEvent) -> Unit
) {
    val isSearchEmpty = searchValue.isEmpty()
    LaunchedEffect(key1 = null) {
        onSummaryEvent(SummaryViewModel.UiEvent.ViewCreated)
    }
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(
                start = horizontalFieldPadding,
                end = horizontalFieldPadding,
                top = verticalFieldPadding,
                bottom = borderPadding
            ),
        verticalArrangement = Arrangement.Center
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            SimpleSearchBar(
                modifier = Modifier.weight(1f, true),
                search = searchValue,
                onValueChange = { search ->
                    onVisitListEvent(VisitListViewModel.UiEvent.SearchChanged(search))
                },
                isSearchEmpty = isSearchEmpty,
                onFilterCleared = {
                    onVisitListEvent(VisitListViewModel.UiEvent.FilterCleared)
                }
            )

            IconButton(onClick = {
                onVisitListEvent(VisitListViewModel.UiEvent.VisitsFilterButtonClicked)
            }) {
                Icon(
                    imageVector = Icons.Rounded.FilterList,
                    contentDescription = stringResource(R.string.filter_visits_content_description)
                )
            }
        }
        SummaryCardDetails(
            returnVisitCount = returnVisitCount,
            bibleStudyCount = bibleStudyCount,
            currentMonth = currentMonth,
            shouldShowSummaryDetails = shouldShowSummaryDetails,
            onSummaryEvent = onSummaryEvent,
            onMonthPickerEvent = onMonthPickerEvent
        )
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun ColumnScope.SummaryCardDetails(
    returnVisitCount: String,
    bibleStudyCount: String,
    currentMonth: LocalDateTime,
    shouldShowSummaryDetails: Boolean,
    onSummaryEvent: (SummaryViewModel.UiEvent) -> Unit,
    onMonthPickerEvent: (MonthNavigatorEvent) -> Unit
) {
    AnimatedVisibility(visible = shouldShowSummaryDetails) {
        Column {
            Spacer(modifier = Modifier.padding(vertical = verticalFieldPadding))
            MonthNavigator(
                modifier = Modifier.fillMaxWidth(),
                dateTime = currentMonth,
                onEvent = onMonthPickerEvent
            )
            Spacer(modifier = Modifier.padding(vertical = verticalFieldPadding))
            Text(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(
                        horizontal = horizontalFieldPadding.times(2),
                        vertical = verticalFieldPadding
                    ),
                text = stringResource(id = R.string.monthly_summary),
                style = MaterialTheme.typography.bodyLargeEmphasized
            )
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = horizontalFieldPadding.times(2))
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = stringResource(id = R.string.return_visits),
                        style = MaterialTheme.typography.bodyLarge
                    )
                    Spacer(modifier = Modifier.padding(4.dp))
                    Text(text = returnVisitCount, textAlign = TextAlign.End)
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = stringResource(id = R.string.bible_studies)
                                + stringResource(id = R.string.colon),
                        style = MaterialTheme.typography.bodyLarge
                    )
                    Spacer(modifier = Modifier.padding(4.dp))
                    Text(text = bibleStudyCount, textAlign = TextAlign.End)
                    IconButton(onClick = {
                        onSummaryEvent(SummaryViewModel.UiEvent.BibleStudentsButtonClicked)
                    }) {
                        Icon(
                            imageVector = Icons.Rounded.Group,
                            contentDescription = stringResource(
                                R.string.view_bible_students_content_description
                            )
                        )
                    }
                }
            }
            Spacer(modifier = Modifier.padding(vertical = verticalFieldPadding))
            HorizontalDivider(
                modifier = Modifier
                    .padding(horizontal = horizontalFieldPadding.times(2))
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun BibleStudentsSheet(
    isVisible: Boolean,
    bibleStudentNames: List<String>,
    onDismiss: () -> Unit
) {
    AnimatedVisibility(visible = isVisible) {
        PreviewCompatModalSheet(
            onDismissRequest = onDismiss,
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ) {
            Column(
                modifier = Modifier
                    .padding(horizontal = borderPadding * 2, vertical = verticalFieldPadding)
                    .fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(verticalFieldPadding)
            ) {
                Text(
                    text = stringResource(id = R.string.bible_studies),
                    style = MaterialTheme.typography.titleMedium
                )
                if (bibleStudentNames.isEmpty()) {
                    Text(
                        text = stringResource(id = R.string.no_bible_studies_this_month),
                        style = MaterialTheme.typography.bodyLarge
                    )
                } else {
                    LazyColumn {
                        items(bibleStudentNames) { name ->
                            Text(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = verticalFieldPadding),
                                text = name,
                                style = MaterialTheme.typography.bodyLarge
                            )
                        }
                    }
                }
                Spacer(modifier = Modifier.padding(vertical = verticalFieldPadding))
            }
        }
    }
}

@Composable
private fun VisitsList(
    modifier: Modifier,
    visitListUiState: VisitListViewModel.UiState,
    onVisitListEvent: (VisitListViewModel.UiEvent) -> Unit,
    onNavigate: (AppDestination) -> Unit,
) {
    val visitList = visitListUiState.visitList.filter { !it.hide }
    val isLoadingVisits = visitListUiState.isLoadingVisits
    val showNearbyVisits = visitListUiState.showNearbyVisits
    val groupByPeriod = visitListUiState.groupsVisitsByPeriod
    val sections = remember(visitList, groupByPeriod, showNearbyVisits) {
        visitList.toSections(groupByPeriod = groupByPeriod, showNearby = showNearbyVisits)
    }
    // Which sections the reader has collapsed, by header key. Collapsing is a view affordance
    // with no other consumer, so it stays out of the ViewModel; rememberSaveable is what carries
    // it across rotation and process death. Holding the *collapsed* keys rather than the expanded
    // ones keeps a section that appears later — a new day, a re-run filter — open by default.
    val collapsedSections = rememberSaveable(
        saver = listSaver(save = { it.toList() }, restore = { it.toMutableStateList() })
    ) { mutableStateListOf<String>() }
    // Drop keys no section answers to any more. Without this the list only grows: every day
    // collapsed in date mode leaves a key behind, and all of them are written into the saved
    // instance state on every save. Collapsing is therefore deliberately not sticky across a
    // trip away from a section — a day reopened next month comes back expanded. The empty guard
    // keeps the first frames, when the visits have not loaded yet, from wiping a restored set.
    val sectionKeys = remember(sections) { sections.map { section -> section.header.key } }
    LaunchedEffect(sectionKeys) {
        if (sectionKeys.isNotEmpty()) {
            collapsedSections.retainAll(sectionKeys.toSet())
        }
    }

    LaunchedEffect(key1 = null) {
        onVisitListEvent(VisitListViewModel.UiEvent.ViewCreated)
    }
    Column(modifier = modifier) {
        val listState = rememberLazyListState()
        LazyColumnWithScrollbar(listState = listState) {
            LazyColumn(
                state = listState,
                verticalArrangement = Arrangement.spacedBy(verticalFieldPadding),
                contentPadding = PaddingValues(
                    top = verticalFieldPadding,
                    bottom = verticalFieldPadding + floatingBarBottomPadding
                )
            ) {
                if (isLoadingVisits && visitList.isEmpty()) {
                    items(LOADING_VISITS_COUNT) {
                        VisitCardSkeleton()
                    }
                } else if (visitList.isEmpty()) {
                    item {
                        Column(
                            modifier = Modifier
                                .fillParentMaxHeight()
                                .fillParentMaxWidth(),
                            verticalArrangement = Arrangement.Center,
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.FindInPage,
                                contentDescription = stringResource(R.string.no_visits_found_icon_content_description),
                                modifier = Modifier.size(24.dp)
                            )
                            Text(
                                text = stringResource(id = R.string.no_visits_found),
                                style = MaterialTheme.typography.bodyMedium,
                                modifier = Modifier.padding(horizontal = borderPadding)
                            )
                        }
                    }
                } else {
                    sections.forEach { section ->
                        val sectionKey = section.header.key
                        val isCollapsed = sectionKey in collapsedSections
                        item(key = sectionKey) {
                            VisitSectionHeader(
                                section = section,
                                isCollapsed = isCollapsed,
                                onToggle = {
                                    if (isCollapsed) {
                                        collapsedSections.remove(sectionKey)
                                    } else {
                                        collapsedSections.add(sectionKey)
                                    }
                                },
                                modifier = Modifier.animateItem()
                            )
                        }
                        if (!isCollapsed) {
                            items(
                                items = section.visits,
                                key = { visit -> visit.visitId }) { visit ->
                                VisitCard(
                                    visit = visit,
                                    isLoading = false,
                                    showNearbyVisits = showNearbyVisits,
                                    onEvent = onVisitListEvent,
                                    onNavigate = onNavigate,
                                    modifier = Modifier.animateItem()
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

/**
 * Title row above a run of cards: the section name, how many visits it holds, a rule running
 * across so the break between sections reads even while scrolling fast, and a chevron closing the
 * row. The whole row is the hit target for folding the section away, so the count stays readable
 * as a summary of what is hidden.
 *
 * The chevron trails rather than leads so the title keeps its alignment with the card text. It
 * carries no content description: the row merges its descendants, and the action it stands for is
 * already announced by the click label. The click label names the *action*, though, so the row
 * also carries a state description — without it the count of a collapsed section is announced with
 * nothing to say the cards behind it are folded away, and reads as a miscount.
 */
@Composable
private fun VisitSectionHeader(
    section: VisitListSection,
    isCollapsed: Boolean,
    onToggle: () -> Unit,
    modifier: Modifier = Modifier
) {
    val toggleLabel = if (isCollapsed) {
        stringResource(R.string.visit_list_section_expand_action)
    } else {
        stringResource(R.string.visit_list_section_collapse_action)
    }
    val collapsedState = if (isCollapsed) {
        stringResource(R.string.visit_list_section_state_collapsed)
    } else {
        stringResource(R.string.visit_list_section_state_expanded)
    }
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(top = verticalFieldPadding)
            .heightIn(min = SECTION_HEADER_MIN_HEIGHT)
            .clickable(onClickLabel = toggleLabel, onClick = onToggle)
            .padding(start = cardInnerPadding, end = cardInnerPadding)
            .semantics(mergeDescendants = true) {
                heading()
                stateDescription = collapsedState
            },
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(horizontalFieldPadding)
    ) {
        Text(
            text = section.header.label(),
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.primary
        )
        Text(
            text = section.visits.size.toString(),
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        HorizontalDivider(
            modifier = Modifier.weight(1f),
            color = MaterialTheme.colorScheme.outlineVariant
        )
        Icon(
            imageVector = if (isCollapsed) Icons.Outlined.ExpandMore else Icons.Outlined.ExpandLess,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(SECTION_CHEVRON_SIZE)
        )
    }
}

@Composable
private fun VisitListSection.Header.label(): String {
    return when (this) {
        VisitListSection.Header.Drafts -> stringResource(R.string.visit_list_section_drafts)
        VisitListSection.Header.Nearby -> stringResource(R.string.nearby_visits)
        is VisitListSection.Header.Period -> when (period) {
            VisitPreferredTime.MORNING -> stringResource(R.string.preferred_time_morning)
            VisitPreferredTime.AFTERNOON -> stringResource(R.string.preferred_time_afternoon)
            VisitPreferredTime.EVENING -> stringResource(R.string.preferred_time_evening)
            VisitPreferredTime.ANY -> stringResource(R.string.preferred_time_any)
        }

        is VisitListSection.Header.Day -> {
            val locale = LocalConfiguration.current.locales[0]
            remember(date, locale) {
                DateTimeFormatter.ofLocalizedDate(FormatStyle.FULL).withLocale(locale).format(date)
            }
        }
    }
}

/** Lazy-list key for a section header; must be saveable, so a plain string. */
private val VisitListSection.Header.key: String
    get() = when (this) {
        VisitListSection.Header.Drafts -> "section-drafts"
        VisitListSection.Header.Nearby -> "section-nearby"
        is VisitListSection.Header.Period -> "section-period-${period.name}"
        is VisitListSection.Header.Day -> "section-day-$date"
    }

@Composable
fun VisitCardSkeleton() {
    val householderName = stringResource(R.string.placeholder_medium_string)
    val householderAddress = stringResource(R.string.placeholder_long_string)
    val subjectPreview = stringResource(R.string.placeholder_very_long_string)
    val visit = remember {
        VisitListViewModel.VisitHouseholderState(
            householderId = UUID.randomUUID(),
            householderName = householderName,
            date = LocalDateTime.now(),
            isDone = false,
            hasDrafts = false,
            hasToBeRescheduled = false,
            isPendingVisitMenuExpanded = false,
            subjectPreview = subjectPreview,
            hide = false,
            visitId = UUID.randomUUID(),
            type = VisitType.FIRST_VISIT,
            householderAddressState = VisitListViewModel.HouseholderAddressState.Data(
                latitude = 0.0,
                longitude = 0.0,
                address = householderAddress
            ),
            householderAddressDistance = AddressProvider.AddressDistance.Medium(300f),
            subject = ""
        )
    }
    VisitCard(
        visit = visit,
        isLoading = true,
        showNearbyVisits = true,
        onEvent = {},
        onNavigate = {}
    )
}

@Composable
private fun VisitListFilterDropdown(
    uiState: VisitListViewModel.UiState,
    onEvent: (VisitListViewModel.UiEvent) -> Unit
) {
    PreviewCompatDropdownMenu(
        expanded = uiState.isVisitsFilterMenuExpanded,
        onDismissRequest = {
            onEvent(VisitListViewModel.UiEvent.VisitsFilterMenuDismissed)
        },
        content = {
            VisitListFilterDropdownContent(uiState = uiState, onEvent = onEvent)
        }
    )
}

/**
 * Inline content of the visit filter dropdown, extracted from the [DropdownMenu] popup so it can be
 * shared with the preview below. Layoutlib does not paint [androidx.compose.ui.window.Popup]
 * content, so previews/screenshots render this same content inside a plain [androidx.compose.material3.Surface] instead.
 */
@Composable
private fun VisitListFilterDropdownContent(
    uiState: VisitListViewModel.UiState,
    onEvent: (VisitListViewModel.UiEvent) -> Unit
) {
    // Date filter
    Text(
        modifier = Modifier.padding(borderPadding),
        text = stringResource(id = R.string.filter_visits)
    )
    HorizontalDivider()
    uiState.visitsFilterOptions.map { option ->
        val visitFilterOption = stringResource(id = option.description.textResId)
        DropdownMenuItem(text = {
            Text(text = visitFilterOption)
        }, trailingIcon = {
            if (uiState.selectedVisitFilterOption == option) {
                Icon(
                    imageVector = Icons.Rounded.Check,
                    contentDescription = visitFilterOption
                )
            }
        }, onClick = {
            onEvent(VisitListViewModel.UiEvent.VisitsFilterOptionSelected(option = option))
        })
    }

    // Distance filter
    HorizontalDivider()
    Text(
        modifier = Modifier.padding(borderPadding),
        text = stringResource(id = R.string.visit_distance)
    )
    HorizontalDivider()
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable {
                onEvent(VisitListViewModel.UiEvent.ShowNearbyVisitsToggled(!uiState.showNearbyVisits))
            },
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            modifier = Modifier.padding(borderPadding),
            text = stringResource(id = R.string.nearby_visits)
        )
        Checkbox(checked = uiState.showNearbyVisits, onCheckedChange = {
            onEvent(VisitListViewModel.UiEvent.ShowNearbyVisitsToggled(it))
        })
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun VisitCard(
    visit: VisitListViewModel.VisitHouseholderState,
    isLoading: Boolean,
    showNearbyVisits: Boolean,
    onEvent: (VisitListViewModel.UiEvent) -> Unit,
    onNavigate: (AppDestination) -> Unit,
    modifier: Modifier = Modifier,
) {
    val isHouseholderAddressNearby =
        visit.householderAddressDistance is AddressProvider.AddressDistance.Nearby
    Card(
        modifier = modifier
            .fillMaxWidth()
            .wrapContentHeight(),
        colors = CardDefaults.cardColors()
            .copy(containerColor = MaterialTheme.colorScheme.surfaceContainer),
        onClick = {
            onNavigate(AppDestination.VisitDetail(visit.householderId))
        }
    ) {
        Column(
            modifier = Modifier.padding(cardInnerPadding),
            verticalArrangement = Arrangement.Center
        ) {
            HouseholderNameRow(
                visit = visit,
                isLoading = isLoading,
                showNearbyVisits = showNearbyVisits,
                isHouseholderAddressNearby = isHouseholderAddressNearby,
                onEvent = onEvent
            )
            VisitDateRow(
                visit = visit,
                isLoading = isLoading
            )
            VisitSubjectRow(
                visit = visit,
                isLoading = isLoading,
                onEvent = onEvent
            )
        }
    }
}

@Composable
private fun HouseholderNameRow(
    visit: VisitListViewModel.VisitHouseholderState,
    isLoading: Boolean,
    showNearbyVisits: Boolean,
    isHouseholderAddressNearby: Boolean,
    onEvent: (VisitListViewModel.UiEvent) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        // The badges and the menu button are unweighted, so Row measures them first and
        // gives them exactly the width their content needs. The name is the only flexible
        // child: it takes whatever is left over (fill = false keeps it hugging short names)
        // and ellipsizes once the leftover space runs out.
        Text(
            modifier = Modifier
                .textShimmer(isLoading)
                .padding(end = horizontalFieldPadding)
                .weight(weight = 1f, fill = false),
            style = MaterialTheme.typography.titleMedium,
            text = visit.householderName,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.End
        ) {
            if (visit.hasDrafts) {
                Text(
                    modifier = Modifier
                        .weight(weight = 1f, fill = false)
                        .padding(end = horizontalFieldPadding),
                    text = stringResource(id = R.string.draft),
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.tertiary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            if (showNearbyVisits && isHouseholderAddressNearby) {
                Text(
                    modifier = Modifier
                        .weight(weight = 1f, fill = false)
                        .padding(end = horizontalFieldPadding),
                    text = stringResource(id = R.string.nearby_visit),
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary.copy(alpha = 0.75f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            if (!visit.isDone) {
                AnimatedVisibility(!isLoading) {
                    IconButton(
                        modifier = Modifier.size(26.dp),
                        onClick = {
                            onEvent(
                                VisitListViewModel.UiEvent.PendingVisitMenuClicked(
                                    visit
                                )
                            )
                        }) {
                        Icon(
                            imageVector = Icons.Rounded.Update,
                            contentDescription = stringResource(
                                id = R.string.more_options
                            )
                        )
                        PendingVisitDropdown(
                            visit = visit,
                            onEvent = onEvent
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun VisitDateRow(
    visit: VisitListViewModel.VisitHouseholderState,
    isLoading: Boolean
) {
    val locale = LocalConfiguration.current.locales[0]
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (visit.isAgreed && !visit.isDone && !isLoading) {
            AgreedVisitDate(
                date = visit.date.toString(locale),
                isOverdue = visit.hasToBeRescheduled
            )
        } else {
            Text(
                modifier = Modifier.textShimmer(isLoading),
                text = visit.date.toString(locale),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.primary
            )
        }
    }
}

/**
 * A solid date, so a visit the householder is expecting stands out from one merely planned. It turns
 * red once the date has passed without the visit being done.
 */
@Composable
private fun AgreedVisitDate(date: String, isOverdue: Boolean) {
    val containerColor = if (isOverdue) {
        MaterialTheme.colorScheme.error
    } else {
        MaterialTheme.colorScheme.primary
    }
    val contentColor = if (isOverdue) {
        MaterialTheme.colorScheme.onError
    } else {
        MaterialTheme.colorScheme.onPrimary
    }
    val textResId = if (isOverdue) R.string.agreed_visit_date_overdue else R.string.agreed_visit_date
    Surface(
        modifier = Modifier.padding(vertical = 2.dp),
        shape = CircleShape,
        color = containerColor,
        contentColor = contentColor
    ) {
        Row(
            modifier = Modifier.padding(start = 8.dp, end = 12.dp, top = 4.dp, bottom = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Icon(
                modifier = Modifier.size(18.dp),
                imageVector = Icons.Rounded.Handshake,
                contentDescription = null
            )
            Text(
                text = stringResource(textResId, date),
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = if (isOverdue) FontWeight.Bold else FontWeight.Medium
            )
        }
    }
}

@Composable
private fun VisitSubjectRow(
    visit: VisitListViewModel.VisitHouseholderState,
    isLoading: Boolean,
    onEvent: (VisitListViewModel.UiEvent) -> Unit
) {
    val context = LocalContext.current
    val linkColor = MaterialTheme.colorScheme.primary
    val subjectPreview = remember(visit.subjectPreview, linkColor) {
        annotateMarkdown(visit.subjectPreview, linkColor) { url ->
            context.launchUrl(url)
        }
    }
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Text(
            modifier = Modifier
                .textShimmer(isLoading)
                .weight(1f),
            text = subjectPreview,
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )

        val addressState = visit.householderAddressState
        AnimatedVisibility(
            visible = !isLoading && addressState is VisitListViewModel.HouseholderAddressState.Data
        ) {
            if (addressState is VisitListViewModel.HouseholderAddressState.Data) {
                IconButton(
                    modifier = Modifier.size(24.dp),
                    onClick = {
                        onEvent(VisitListViewModel.UiEvent.AddressOptionsClicked(visit))
                    }) {
                    Icon(
                        imageVector = Icons.Rounded.Explore,
                        contentDescription = stringResource(R.string.open_address_options_content_description),
                        tint = MaterialTheme.colorScheme.primary,
                    )
                }
            }
        }
    }
}

/**
 * The label wording for a visit falling on [dayOfWeek]. Weekday names carry grammatical gender in
 * some languages — in pt-BR *segunda-feira* is feminine where *sábado* is masculine — so the two
 * strings let the translation agree with the day it names; a language whose weekdays are all one
 * gender, as in es-419, translates both the same way. The split itself follows Portuguese, the only
 * supported language that needs one, so a language that divides its weekdays differently would want
 * this revisited.
 */
@StringRes
private fun nextDayOfWeekLabel(dayOfWeek: DayOfWeek): Int = when (dayOfWeek) {
    DayOfWeek.SATURDAY, DayOfWeek.SUNDAY -> R.string.reschedule_visit_next_day_of_week_masculine
    else -> R.string.reschedule_visit_next_day_of_week_feminine
}

/** Shown before an agreed visit is moved: someone is expecting it, and moving it ends the agreement. */
@Composable
private fun AgreedVisitNote(householderName: String, isOverdue: Boolean) {
    val containerColor = if (isOverdue) {
        MaterialTheme.colorScheme.errorContainer
    } else {
        MaterialTheme.colorScheme.primaryContainer
    }
    val contentColor = if (isOverdue) {
        MaterialTheme.colorScheme.onErrorContainer
    } else {
        MaterialTheme.colorScheme.onPrimaryContainer
    }
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(containerColor)
            .padding(horizontal = 12.dp, vertical = 8.dp)
            .widthIn(max = AGREED_NOTE_MAX_WIDTH)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Icon(
                modifier = Modifier.size(18.dp),
                imageVector = Icons.Rounded.Handshake,
                contentDescription = null,
                tint = contentColor
            )
            Text(
                text = stringResource(R.string.agreed),
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.Bold,
                color = contentColor
            )
        }
        Text(
            text = householderExpectingYou(householderName, isOverdue),
            style = MaterialTheme.typography.bodyMedium,
            color = contentColor
        )
        Text(
            text = stringResource(R.string.agreed_visit_reschedule_note),
            style = MaterialTheme.typography.bodyMedium,
            color = contentColor
        )
    }
}

@Composable
private fun PendingVisitDropdown(
    visit: VisitListViewModel.VisitHouseholderState,
    onEvent: (VisitListViewModel.UiEvent) -> Unit
) {
    val locale = LocalConfiguration.current.locales[0]
    PreviewCompatDropdownMenu(
        expanded = visit.isPendingVisitMenuExpanded,
        onDismissRequest = {
            onEvent(VisitListViewModel.UiEvent.PendingVisitMenuClicked(visit))
        }) {
        Text(
            modifier = Modifier.padding(borderPadding),
            text = stringResource(id = R.string.visit_reschedule)
        )
        if (visit.isAgreed) {
            AgreedVisitNote(
                householderName = visit.householderName,
                isOverdue = visit.hasToBeRescheduled
            )
        }
        HorizontalDivider()
        DropdownMenuItem(text = {
            Text(text = stringResource(id = R.string.reschedule_visit_today))
        }, onClick = {
            onEvent(VisitListViewModel.UiEvent.RescheduleVisitToday(visit))
        })
        DropdownMenuItem(text = {
            Text(text = stringResource(id = R.string.reschedule_visit_tomorrow))
        }, onClick = {
            onEvent(VisitListViewModel.UiEvent.RescheduleVisitTomorrow(visit))
        })
        DropdownMenuItem(text = {
            // Capitalised as a whole, so a translation that leads with the weekday still reads as a
            // label — java.time renders weekday names lowercase in several locales.
            Text(
                text = stringResource(
                    id = nextDayOfWeekLabel(visit.date.dayOfWeek),
                    visit.date.dayOfWeek.getDisplayName(TextStyle.FULL, locale)
                ).replaceFirstChar { it.titlecase(locale) }
            )
        }, onClick = {
            onEvent(VisitListViewModel.UiEvent.RescheduleVisitNextDayOfWeek(visit))
        })
        HorizontalDivider()
        DropdownMenuItem(text = {
            Text(text = stringResource(id = R.string.reschedule_visit_monday))
        }, onClick = {
            onEvent(VisitListViewModel.UiEvent.RescheduleVisitSelected(visit, DayOfWeek.MONDAY))
        })
        DropdownMenuItem(text = {
            Text(text = stringResource(id = R.string.reschedule_visit_tuesday))
        }, onClick = {
            onEvent(VisitListViewModel.UiEvent.RescheduleVisitSelected(visit, DayOfWeek.TUESDAY))
        })
        DropdownMenuItem(text = {
            Text(text = stringResource(id = R.string.reschedule_visit_wednesday))
        }, onClick = {
            onEvent(VisitListViewModel.UiEvent.RescheduleVisitSelected(visit, DayOfWeek.WEDNESDAY))
        })
        DropdownMenuItem(text = {
            Text(text = stringResource(id = R.string.reschedule_visit_thursday))
        }, onClick = {
            onEvent(VisitListViewModel.UiEvent.RescheduleVisitSelected(visit, DayOfWeek.THURSDAY))
        })
        DropdownMenuItem(text = {
            Text(text = stringResource(id = R.string.reschedule_visit_friday))
        }, onClick = {
            onEvent(VisitListViewModel.UiEvent.RescheduleVisitSelected(visit, DayOfWeek.FRIDAY))
        })
        DropdownMenuItem(text = {
            Text(text = stringResource(id = R.string.reschedule_visit_saturday))
        }, onClick = {
            onEvent(VisitListViewModel.UiEvent.RescheduleVisitSelected(visit, DayOfWeek.SATURDAY))
        })
        DropdownMenuItem(text = {
            Text(text = stringResource(id = R.string.reschedule_visit_sunday))
        }, onClick = {
            onEvent(VisitListViewModel.UiEvent.RescheduleVisitSelected(visit, DayOfWeek.SUNDAY))
        })
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ColumnScope.VisitMapSheet(
    isVisible: Boolean,
    isTrackingLocation: Boolean,
    currentCoordinate: Pair<Double, Double>,
    visitMapState: VisitMapState,
    engine: VisitMapEngineOption,
    onDismiss: () -> Unit,
    onMapError: (String) -> Unit
) {
    AnimatedVisibility(
        visible = isVisible,
        enter = slideInVertically(
            animationSpec = tween(VISIT_MAP_ANIMATION_DURATION),
            initialOffsetY = { fullHeight -> fullHeight }
        ) + fadeIn(animationSpec = tween(VISIT_MAP_ANIMATION_DURATION)),
        exit = slideOutVertically(
            animationSpec = tween(VISIT_MAP_ANIMATION_DURATION),
            targetOffsetY = { fullHeight -> fullHeight }
        ) + fadeOut(animationSpec = tween(VISIT_MAP_ANIMATION_DURATION))
    ) {
        BasicAlertDialog(
            onDismissRequest = onDismiss,
            // decorFitsSystemWindows = false lets the map draw behind the status and navigation
            // bars; left at its default the dialog is inset and its dim scrim shows as grey bars.
            properties = DialogProperties(
                usePlatformDefaultWidth = false,
                decorFitsSystemWindows = false
            )
        ) {
            MapDialogSystemBarAppearance()
            Box(
                Modifier
                    .fillMaxSize()
                    .background(MaterialTheme.colorScheme.background)
            ) {
                LazyLoadedVisitsMap(
                    currentCoordinate = currentCoordinate,
                    visitMapState = visitMapState,
                    engine = engine,
                    onMapError = onMapError
                )

                LocationActiveIndicator(
                    isTracking = isTrackingLocation,
                    contentDescription = stringResource(R.string.location_active_indicator_map_content_description),
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .safeDrawingPadding()
                        .padding(MAP_OVERLAY_PADDING)
                )

                FilledTonalIconButton(
                    onClick = onDismiss,
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .safeDrawingPadding()
                        .padding(MAP_OVERLAY_PADDING),
                    colors = tonalButtonColors()
                ) {
                    Icon(
                        imageVector = Icons.Default.Close,
                        contentDescription = "Close"
                    )
                }
            }
        }
    }
}

/**
 * The map dialog is its own window, so the activity's system bar appearance (set in `VisitasTheme`)
 * does not reach it. Without this the bars keep the dialog theme's light icons, which vanish over
 * the light map.
 */
@Composable
private fun MapDialogSystemBarAppearance() {
    val view = LocalView.current
    val isDarkTheme = isSystemInDarkTheme()
    SideEffect {
        val window = (view.parent as? DialogWindowProvider)?.window ?: return@SideEffect
        WindowCompat.getInsetsController(window, window.decorView).apply {
            isAppearanceLightStatusBars = !isDarkTheme
            isAppearanceLightNavigationBars = !isDarkTheme
        }
    }
}

@Composable
private fun LazyLoadedVisitsMap(
    currentCoordinate: Pair<Double, Double>,
    visitMapState: VisitMapState,
    engine: VisitMapEngineOption,
    onMapError: (String) -> Unit
) {
    var didLoadMap by remember { mutableStateOf(false) }
    var isMapEngineReady by remember(engine) { mutableStateOf(false) }
    val didLoadMapData = visitMapState is VisitMapState.Visits
    val isMapLoading = visitMapState is VisitMapState.Loading
    val didFailLoadingMap = visitMapState is VisitMapState.Error
    val noMapData = visitMapState is VisitMapState.Empty

    LaunchedEffect(Unit) {
        delay(100)
        didLoadMap = true
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
        contentAlignment = Alignment.Center
    ) {
        // WebView renders in the background as soon as data is ready so it can fetch tiles
        if (didLoadMap && didLoadMapData) {
            VisitsMap(
                currentLocation = currentCoordinate,
                visitMapState = visitMapState,
                engine = engine,
                onMapError = onMapError,
                onMapReady = { isMapEngineReady = true }
            )
        }

        // Overlay covers the WebView until the map engine signals it has rendered
        val showOverlay =
            !didLoadMap || isMapLoading || didFailLoadingMap || noMapData || !isMapEngineReady
        AnimatedVisibility(
            visible = showOverlay,
            enter = EnterTransition.None,
            exit = fadeOut(animationSpec = tween(300))
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(MaterialTheme.colorScheme.background),
                contentAlignment = Alignment.Center
            ) {
                when {
                    didFailLoadingMap -> VisitMapErrorState()
                    noMapData -> VisitMapEmptyState()
                    else -> VisitMapLoadingState()
                }
            }
        }
    }
}

@Composable
private fun VisitMapLoadingState() {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        CircularProgressIndicator(
            modifier = Modifier.size(48.dp),
            color = MaterialTheme.colorScheme.primary
        )
        Spacer(modifier = Modifier.padding(16.dp))
        Text(
            text = stringResource(R.string.loading_map),
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurface
        )
    }
}

@Composable
private fun VisitMapEmptyState() {
    Column(
        modifier = Modifier.padding(borderPadding),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Text(
            text = stringResource(R.string.no_visits_to_show_on_the_map),
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurface
        )
    }
}

@Composable
private fun VisitMapErrorState() {
    Column(
        modifier = Modifier.padding(borderPadding),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Text(
            text = stringResource(R.string.error_loading_visits_map),
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurface
        )
    }
}

@VisibleForTesting
@PreviewPhone
@Composable
internal fun VisitListScreenPreview(
    @PreviewParameter(VisitListPreviewConfigProvider::class) config: VisitListPreviewConfig
) {
    VisitasTheme {
        // Preview-only: hosts the expanded overlays (filter menu) above the app bar, which would
        // otherwise clip them in screenshots. No-op / absent in production (see PreviewOverlayHost).
        PreviewOverlayHost {
            AppScaffold(
                uiState = config.mainActivityUiState,
                currentDestination = AppDestination.VisitList,
                onEvent = {},
                onNavigateToTab = {},
                onNavigate = {},
                topNavigationActions = visitListTopNavigationActions(),
                topBarActions = visitListTopBarActions(
                    visitListUiState = config.visitListUiState,
                    onVisitListEvent = {},
                    onMapClick = {},
                    onFilterClick = {}
                ),
                topMenuActions = settingsTopMenuActions(onNavigateToSettings = {})
            ) {
                VisitListScreenContent(
                    summaryUiState = config.summaryUiState,
                    visitListUiState = config.visitListUiState,
                    backupUiState = BackupViewModel.UiState(),
                    intentState = IntentState.None,
                    onSummaryEvent = {},
                    onVisitListEvent = {},
                    onBackupSheetEvent = {},
                    onMonthPickerEvent = {},
                    onNavigate = {},
                    onIntentStateHandled = {},
                    onMapError = {}
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AddressOptionsSheet(
    address: VisitListViewModel.HouseholderAddressState.Data,
    onEvent: (VisitListViewModel.UiEvent) -> Unit
) {
    val context = LocalContext.current
    val onDismiss = { onEvent(VisitListViewModel.UiEvent.AddressOptionsDismissed) }
    PreviewCompatModalSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ) {
        Column(modifier = Modifier.navigationBarsPadding()) {
            ListItem(
                modifier = Modifier,
                leadingContent = null,
                trailingContent = null,
                overlineContent = { Text(text = stringResource(id = R.string.householder_address)) },
                supportingContent = null,
                colors = ListItemDefaults.bottomSheetListItemColors(),
                elevation = ListItemDefaults.elevation(),
                content = { Text(text = address.address) },
            )
            HorizontalDivider()
            AddressOptionItem(
                icon = Icons.Rounded.Map,
                label = stringResource(id = R.string.address_action_google_maps)
            ) {
                context.launchGoogleMaps(address.address, address.latitude, address.longitude)
                onDismiss()
            }
            AddressOptionItem(
                icon = Icons.Rounded.LocalTaxi,
                label = stringResource(id = R.string.address_action_uber)
            ) {
                context.launchUber(address.address, address.latitude, address.longitude)
                onDismiss()
            }
        }
    }
}

@Composable
private fun AddressOptionItem(
    icon: ImageVector,
    label: String,
    onClick: () -> Unit
) {
    ListItem(
        modifier = Modifier.clickable(onClick = onClick),
        leadingContent = { Icon(imageVector = icon, contentDescription = null) },
        trailingContent = null,
        overlineContent = null,
        supportingContent = null,
        colors = ListItemDefaults.bottomSheetListItemColors(),
        elevation = ListItemDefaults.elevation(),
        content = { Text(text = label) },
    )
}
