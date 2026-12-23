package com.msmobile.visitas.visit

import androidx.annotation.VisibleForTesting
import androidx.compose.ui.tooling.preview.PreviewParameterProvider
import com.msmobile.visitas.MainActivityViewModel
import com.msmobile.visitas.summary.SummaryViewModel
import com.msmobile.visitas.util.AddressProvider
import com.msmobile.visitas.util.IntentState
import java.time.LocalDateTime
import java.util.UUID

private val previewDate1 = LocalDateTime.of(2024, 1, 15, 10, 12)
private val previewDate2 = previewDate1.plusWeeks(1)
private val previewDate3 = previewDate1.plusWeeks(2)

@VisibleForTesting
internal class VisitListPreviewConfigProvider : PreviewParameterProvider<VisitListPreviewConfig> {
    override val values: Sequence<VisitListPreviewConfig> = sequenceOf(
        VisitListPreviewConfig(
            configName = "Summary details collapsed",
            mainActivityUiState = previewMainActivityUiState,
            summaryUiState = previewSummaryUiState,
            visitListUiState = previewVisitListUiState
        ),
        VisitListPreviewConfig(
            configName = "Summary details expanded",
            mainActivityUiState = previewMainActivityUiState,
            summaryUiState = previewSummaryUiState.copy(shouldShowSummaryDetails = true),
            visitListUiState = previewVisitListUiState
        ),
        VisitListPreviewConfig(
            configName = "Bible students sheet expanded",
            mainActivityUiState = previewMainActivityUiState,
            summaryUiState = previewSummaryUiState.copy(
                shouldShowSummaryDetails = true,
                bibleStudyCount = "2",
                bibleStudentNames = listOf("Mary Magdalene", "Nicodemus"),
                isBibleStudentsSheetVisible = true
            ),
            visitListUiState = previewVisitListUiState
        ),
        VisitListPreviewConfig(
            configName = "Summary menu expanded",
            mainActivityUiState = previewMainActivityUiState,
            summaryUiState = previewSummaryUiState.copy(isSummaryMenuExpanded = true),
            visitListUiState = previewVisitListUiState
        ),
        VisitListPreviewConfig(
            configName = "Loading visits",
            mainActivityUiState = previewMainActivityUiState,
            summaryUiState = previewSummaryUiState,
            visitListUiState = previewVisitListUiState.copy(isLoadingVisits = true)
        ),
        VisitListPreviewConfig(
            configName = "Filtering visits",
            mainActivityUiState = previewMainActivityUiState,
            summaryUiState = previewSummaryUiState,
            visitListUiState = previewVisitListUiState.copy(
                visitList = emptyList(),
                filter = previewVisitListUiState.filter.copy(search = "Mary")
            )
        ),
        VisitListPreviewConfig(
            configName = "Location rationale",
            mainActivityUiState = previewMainActivityUiState,
            summaryUiState = previewSummaryUiState,
            visitListUiState = previewVisitListUiState.copy(
                showLocationRationale = true
            )
        ),
        VisitListPreviewConfig(
            configName = "With draft visit",
            mainActivityUiState = previewMainActivityUiState,
            summaryUiState = previewSummaryUiState,
            visitListUiState = previewVisitListUiState.copy(
                visitList = listOf(
                    previewVisitListUiState.visitList[0].copy(hasDrafts = true),
                    previewVisitListUiState.visitList[1],
                    previewVisitListUiState.visitList[2],
                )
            )
        ),
        VisitListPreviewConfig(
            configName = "Filter options expanded",
            mainActivityUiState = previewMainActivityUiState,
            summaryUiState = previewSummaryUiState,
            visitListUiState = previewVisitListUiState.copy(
                visitList = listOf(
                    previewVisitListUiState.visitList[0],
                    previewVisitListUiState.visitList[1],
                    previewVisitListUiState.visitList[2],
                ),
                isVisitsFilterMenuExpanded = true
            )
        ),
        VisitListPreviewConfig(
            configName = "Address options sheet",
            mainActivityUiState = previewMainActivityUiState,
            summaryUiState = previewSummaryUiState,
            visitListUiState = previewVisitListUiState.copy(
                addressOptionsSheet = VisitListViewModel.HouseholderAddressState.Data(
                    latitude = 0.0,
                    longitude = 0.0,
                    address = "12 Olive Tree Street - Near the Garden of Gethsemane"
                )
            )
        ),
        VisitListPreviewConfig(
            configName = "Markdown link subject",
            mainActivityUiState = previewMainActivityUiState,
            summaryUiState = previewSummaryUiState,
            visitListUiState = previewVisitListUiState.copy(
                visitList = listOf(
                    previewVisitListUiState.visitList[0],
                    previewVisitListUiState.visitList[1],
                    previewVisitListUiState.visitList[2].copy(
                        subjectPreview = "[Who is Jesus Christ? — Luke 1:31-33](https://wol.jw.org)"
                    ),
                )
            )
        ),
        VisitListPreviewConfig(
            configName = "Long householder name",
            mainActivityUiState = previewMainActivityUiState,
            summaryUiState = previewSummaryUiState,
            visitListUiState = previewVisitListUiState.copy(
                visitList = listOf(
                    // Long name competing with both badges and the menu button
                    previewVisitListUiState.visitList[0].copy(
                        householderName = "Mary Magdalene of Magdala by the Sea of Galilee",
                        hasDrafts = true
                    ),
                    // Long name with nothing but the menu button next to it
                    previewVisitListUiState.visitList[1].copy(
                        householderName = "Joseph of Arimathea, member of the Sanhedrin"
                    ),
                    // Short name, so the badges keep their natural width
                    previewVisitListUiState.visitList[2].copy(hasDrafts = true),
                )
            )
        ),
        VisitListPreviewConfig(
            configName = "Today by time of day",
            mainActivityUiState = previewMainActivityUiState,
            summaryUiState = previewSummaryUiState,
            visitListUiState = previewVisitListUiState.copy(
                selectedVisitFilterOption = VisitListDateFilterOption.ScheduledForToday,
                // Off, so the nearby visit stays in its period instead of the Nearby section
                showNearbyVisits = false,
                visitList = listOf(
                    previewVisitListUiState.visitList[0].copy(date = previewDate1.withHour(9)),
                    previewVisitListUiState.visitList[1].copy(date = previewDate1.withHour(14)),
                    previewVisitListUiState.visitList[2].copy(date = previewDate1.withHour(19)),
                )
            )
        ),
        VisitListPreviewConfig(
            configName = "Location in use",
            mainActivityUiState = previewMainActivityUiState,
            summaryUiState = previewSummaryUiState,
            // The nearby section is what turned tracking on here, and the pill has to clear the
            // floating bar without hiding the last card.
            visitListUiState = previewVisitListUiState.copy(isTrackingLocation = true)
        ),
        VisitListPreviewConfig(
            configName = "Pending visit menu expanded",
            mainActivityUiState = previewMainActivityUiState,
            summaryUiState = previewSummaryUiState,
            // Covers the reschedule menu itself — the only variant that renders its options.
            visitListUiState = previewVisitListUiState.copy(
                visitList = listOf(
                    previewVisitListUiState.visitList[0].copy(isPendingVisitMenuExpanded = true),
                    previewVisitListUiState.visitList[1],
                    previewVisitListUiState.visitList[2],
                )
            )
        ),
        VisitListPreviewConfig(
            configName = "Online map off",
            mainActivityUiState = previewMainActivityUiState,
            summaryUiState = previewSummaryUiState,
            // No map button in the top bar.
            visitListUiState = previewVisitListUiState.copy(isOnlineMapEnabled = false)
        ),
        VisitListPreviewConfig(
            configName = "Markdown formatted subject",
            mainActivityUiState = previewMainActivityUiState,
            summaryUiState = previewSummaryUiState,
            visitListUiState = previewVisitListUiState.copy(
                visitList = listOf(
                    previewVisitListUiState.visitList[0].copy(
                        subjectPreview = "**God's Kingdom** — *Daniel 2:44*"
                    ),
                    previewVisitListUiState.visitList[1].copy(
                        subjectPreview = "- Read ~~Matthew 5~~ Matthew 6:9, 10"
                    ),
                    previewVisitListUiState.visitList[2].copy(
                        subjectPreview = "**[Who is Jesus Christ?](https://wol.jw.org)** — Luke 1:31-33"
                    ),
                )
            )
        ),
        VisitListPreviewConfig(
            configName = "Agreed visit",
            mainActivityUiState = previewMainActivityUiState,
            summaryUiState = previewSummaryUiState,
            visitListUiState = previewVisitListUiState.copy(
                visitList = listOf(
                    previewVisitListUiState.visitList[0].copy(isAgreed = true),
                    previewVisitListUiState.visitList[1],
                    previewVisitListUiState.visitList[2],
                )
            )
        ),
        VisitListPreviewConfig(
            configName = "Agreed visit menu expanded",
            mainActivityUiState = previewMainActivityUiState,
            summaryUiState = previewSummaryUiState,
            visitListUiState = previewVisitListUiState.copy(
                visitList = listOf(
                    previewVisitListUiState.visitList[0].copy(
                        isAgreed = true,
                        isPendingVisitMenuExpanded = true
                    ),
                    previewVisitListUiState.visitList[1],
                    previewVisitListUiState.visitList[2],
                )
            )
        ),
        VisitListPreviewConfig(
            configName = "Agreed visit rescheduled notice",
            mainActivityUiState = previewMainActivityUiState,
            summaryUiState = previewSummaryUiState,
            visitListUiState = previewVisitListUiState.copy(
                showRescheduledNotice = true
            )
        ),
        VisitListPreviewConfig(
            configName = "Agreed visit overdue",
            mainActivityUiState = previewMainActivityUiState,
            summaryUiState = previewSummaryUiState,
            visitListUiState = previewVisitListUiState.copy(
                visitList = listOf(
                    previewVisitListUiState.visitList[0].copy(
                        isAgreed = true,
                        hasToBeRescheduled = true
                    ),
                    previewVisitListUiState.visitList[1],
                    previewVisitListUiState.visitList[2].copy(isAgreed = true),
                )
            )
        ),
        VisitListPreviewConfig(
            configName = "Agreed visit overdue menu expanded",
            mainActivityUiState = previewMainActivityUiState,
            summaryUiState = previewSummaryUiState,
            visitListUiState = previewVisitListUiState.copy(
                visitList = listOf(
                    previewVisitListUiState.visitList[0].copy(
                        isAgreed = true,
                        hasToBeRescheduled = true,
                        isPendingVisitMenuExpanded = true
                    ),
                    previewVisitListUiState.visitList[1],
                    previewVisitListUiState.visitList[2].copy(isAgreed = true),
                )
            )
        )
    )

    override fun getDisplayName(index: Int): String {
        return values.elementAt(index).configName
    }
}

@VisibleForTesting
internal data class VisitListPreviewConfig(
    val configName: String,
    val mainActivityUiState: MainActivityViewModel.UiState,
    val summaryUiState: SummaryViewModel.UiState,
    val visitListUiState: VisitListViewModel.UiState
)

private val previewMainActivityUiState = MainActivityViewModel.UiState(
    eventState = MainActivityViewModel.UiEventState.Idle,
    intentState = IntentState.None
)

private val previewSummaryUiState = SummaryViewModel.UiState(
    returnVisitCount = "0",
    bibleStudyCount = "0",
    bibleStudentNames = listOf(),
    isBibleStudentsSheetVisible = false,
    selectedMonth = previewDate1,
    shouldShowSummaryDetails = false,
    isSummaryMenuExpanded = false,
    summaryFilterOptions = listOf()
)

private val previewVisitListUiState = VisitListViewModel.UiState(
    visitList = listOf(
        VisitListViewModel.VisitHouseholderState(
            householderId = UUID.randomUUID(),
            householderName = "Mary Magdalene",
            householderAddressState = VisitListViewModel.HouseholderAddressState.Data(
                latitude = 0.0,
                longitude = 0.0,
                address = "12 Olive Tree Street - Near the Garden of Gethsemane"
            ),
            householderAddressDistance = AddressProvider.AddressDistance.Nearby(100f),
            date = previewDate1,
            isDone = false,
            hasDrafts = false,
            hasToBeRescheduled = false,
            isPendingVisitMenuExpanded = false,
            subject = "What is God's Kingdom?",
            subjectPreview = "What is God's Kingdom? — Daniel 2:44",
            hide = false,
            visitId = UUID.randomUUID(),
            type = VisitType.FIRST_VISIT
        ),
        VisitListViewModel.VisitHouseholderState(
            householderId = UUID.randomUUID(),
            householderName = "Joseph of Arimathea",
            householderAddressState = VisitListViewModel.HouseholderAddressState.Data(
                latitude = 0.0,
                longitude = 0.0,
                address = "45 Cedar Avenue"
            ),
            date = previewDate2,
            isDone = false,
            hasDrafts = false,
            hasToBeRescheduled = true,
            isPendingVisitMenuExpanded = false,
            subjectPreview = "The resurrection of the dead — John 5:28, 29",
            hide = false,
            visitId = UUID.randomUUID(),
            type = VisitType.FIRST_VISIT,
            householderAddressDistance = AddressProvider.AddressDistance.FarAway(600f),
            subject = "The resurrection of the dead"
        ),
        VisitListViewModel.VisitHouseholderState(
            householderId = UUID.randomUUID(),
            householderName = "Nicodemus",
            householderAddressState = VisitListViewModel.HouseholderAddressState.NoData,
            date = previewDate3,
            isDone = false,
            hasDrafts = false,
            hasToBeRescheduled = false,
            isPendingVisitMenuExpanded = false,
            subjectPreview = "Who is Jesus Christ? — Luke 1:31-33",
            hide = false,
            visitId = UUID.randomUUID(),
            type = VisitType.FIRST_VISIT,
            householderAddressDistance = AddressProvider.AddressDistance.NoData,
            subject = "Who is Jesus Christ?"
        ),
    ),
    selectedTabIndex = 0,
    filter = VisitListViewModel.VisitFilter(
        search = "",
        dateFilter = VisitListViewModel.VisitDateFilter.All,
        distanceFilter = VisitListViewModel.VisitDistanceFilter.All
    ),
    visitsFilterOptions = VisitListDateFilterOption.entries,
    selectedVisitFilterOption = VisitListDateFilterOption.ScheduledForNextDays,
    isVisitsFilterMenuExpanded = false,
    selectedDate = previewDate1,
    showLocationRationale = false,
    showLocationPermissionDialog = false,
    isLoadingVisits = false,
    showNearbyVisits = true,
    showBackupSheet = false,
    showVisitMapSheet = false,
    currentCoordinates = Pair(0.0, 0.0),
    visitMapState = VisitMapState.Empty,
    previewBackupFileState = VisitListViewModel.PreviewBackupFileState.None
)

