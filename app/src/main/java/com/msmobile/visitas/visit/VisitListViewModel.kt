package com.msmobile.visitas.visit

import android.Manifest
import android.annotation.SuppressLint
import android.net.Uri
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.msmobile.visitas.extension.containsAllWords
import com.msmobile.visitas.extension.isSameMinuteAs
import com.msmobile.visitas.preference.PreferenceRepository
import com.msmobile.visitas.privacy.PrivacyPreferences
import com.msmobile.visitas.routing.RouteOptimizer
import com.msmobile.visitas.util.AddressProvider
import com.msmobile.visitas.util.DateTimeProvider
import com.msmobile.visitas.util.SyncVisitCalendarEventUseCase
import com.msmobile.visitas.util.DispatcherProvider
import com.msmobile.visitas.util.PermissionChecker
import com.msmobile.visitas.util.UserLocationProvider
import com.msmobile.visitas.util.VisitMapAdapter
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onCompletion
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.temporal.TemporalAdjusters.next
import java.util.UUID
import java.util.concurrent.atomic.AtomicBoolean
import javax.inject.Inject
import kotlin.coroutines.cancellation.CancellationException
import kotlin.time.Duration
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.seconds

@HiltViewModel
class VisitListViewModel
@Inject
constructor(
    private val visitMapAdapter: VisitMapAdapter,
    private val dispatchers: DispatcherProvider,
    private val visitRepository: VisitRepository,
    private val visitHouseholderRepository: VisitHouseholderRepository,
    private val preferenceRepository: PreferenceRepository,
    private val addressProvider: AddressProvider,
    private val userLocationProvider: UserLocationProvider,
    private val permissionChecker: PermissionChecker,
    private val routeOptimizer: RouteOptimizer,
    private val syncVisitCalendarEvent: SyncVisitCalendarEventUseCase,
    private val dateTimeProvider: DateTimeProvider,
    private val privacyPreferences: PrivacyPreferences,
    private val savedStateHandle: SavedStateHandle
) : ViewModel() {
    private val _uiState = MutableStateFlow(
        UiState(
            visitList = listOf(),
            filter = VisitFilter(
                search = savedStateHandle[SEARCH_KEY] ?: "",
                dateFilter = VisitDateFilter.All,
                distanceFilter = VisitDistanceFilter.All
            ),
            selectedDate = dateTimeProvider.nowLocalDateTime(),
            isVisitsFilterMenuExpanded = false,
            selectedTabIndex = 0,
            visitsFilterOptions = listOf(),
            selectedVisitFilterOption = VisitListDateFilterOption.All,
            showLocationRationale = false,
            showLocationPermissionDialog = false,
            isLoadingVisits = false,
            showNearbyVisits = false,
            showBackupSheet = false,
            showVisitMapSheet = false,
            currentCoordinates = Pair(
                userLocationProvider.location.value.latitudeOrDefault,
                userLocationProvider.location.value.longitudeOrDefault
            ),
            visitMapState = VisitMapState.Empty,
            previewBackupFileState = PreviewBackupFileState.None
        )
    )
    private val isLoadingVisits = AtomicBoolean(false)

    private var nextRouteCalcJob: Job? = null
    private var nextRouteCalcInterval: Duration = INITIAL_ROUTE_CALC_INTERNAL
    private var lastRouteCalcNanoTime: Long = 0L
    private var enableNearbyVisitsAfterPermission = false
    private var showVisitMapAfterPermission = false

    val uiState: StateFlow<UiState> = _uiState

    init {
        userLocationProvider.location
            .onCompletion { stopTrackingLocation() }
            .onEach(::onLocationChanged)
            .launchIn(viewModelScope)
        combine(uiState, userLocationProvider.location) { state, location ->
            VisitMapInput(
                showVisitMapSheet = state.showVisitMapSheet,
                hasUserLocation = location is UserLocationProvider.UserLocation.Available,
                visitList = mapVisibleItems(state)
            )
        }
            .distinctUntilChanged()
            .onEach(::updateVisitMapState)
            .flowOn(dispatchers.io)
            .launchIn(viewModelScope)
        uiState
            .map { state -> needsUserLocation(state) && hasLocationPermission() }
            .distinctUntilChanged()
            .onEach(::updateLocationTracking)
            .launchIn(viewModelScope)
        userLocationProvider.isTracking
            .onEach { isTracking -> newState { copy(isTrackingLocation = isTracking) } }
            .launchIn(viewModelScope)
        privacyPreferences.settings
            .map { it.onlineMapEnabled }
            .distinctUntilChanged()
            .onEach { enabled ->
                newState {
                    copy(
                        isOnlineMapEnabled = enabled,
                        showVisitMapSheet = showVisitMapSheet && enabled
                    )
                }
            }
            .flowOn(dispatchers.io)
            .launchIn(viewModelScope)
    }

    fun onEvent(uiEvent: UiEvent) {
        when (uiEvent) {
            is UiEvent.ViewCreated -> viewCreated()
            is UiEvent.TabSelected -> tabSelected(uiEvent.tabIndex)
            is UiEvent.SearchChanged -> searchChanged(uiEvent.filter)
            is UiEvent.FilterCleared -> filterCleared()
            is UiEvent.PendingVisitMenuClicked -> pendingVisitMenuClicked(uiEvent.visit)
            is UiEvent.RescheduleVisitToday -> rescheduleVisitTodaySelected(uiEvent.visit)
            is UiEvent.RescheduleVisitTomorrow -> rescheduleVisitTomorrowSelected(uiEvent.visit)
            is UiEvent.RescheduleVisitNextDayOfWeek -> rescheduleVisitNextDayOfWeekSelected(uiEvent.visit)
            is UiEvent.RescheduleVisitSelected -> rescheduleVisitSelected(
                uiEvent.visit,
                uiEvent.dayOfWeek
            )

            is UiEvent.VisitsFilterButtonClicked -> visitsFilterButtonClicked()
            is UiEvent.VisitsFilterMenuDismissed -> visitsFilterMenuDismissed()
            is UiEvent.VisitsFilterOptionSelected -> visitsFilterOptionSelected(uiEvent.option)

            is UiEvent.VisitMapEventTriggered -> visitMapEventTriggered(uiEvent.visitMapEvent)

            is UiEvent.LocationPermissionGranted -> handleLocationPermissionGranted()
            is UiEvent.LocationRationaleAccepted -> handleDistanceBottomSheetConfirmed()
            is UiEvent.LocationRationaleDismissed -> handleDistanceBottomSheetDismissed()
            is UiEvent.LocationPermissionDialogShown -> handleLocationPermissionDialogShown()
            is UiEvent.ShowNearbyVisitsToggled -> handleShowNearbyVisitsToggled(uiEvent.show)
            is UiEvent.BackupButtonClicked -> handleBackupButtonClicked()
            is UiEvent.BackupSheetDismissed -> handleBackupSheetDismissed()
            is UiEvent.BackupRestoredSuccessfully -> refreshVisits()
            is UiEvent.BackupFilePreviewed -> handleBackupFilePreviewed(uiEvent.fileUri)
            is UiEvent.RestorePreviewedBackupDialogDismissed -> handleRestorePreviewedBackupDialogDismissed()
            is UiEvent.VisitMapSheetClicked -> handleVisitMapSheetClicked()
            is UiEvent.VisitMapSheetDismissed -> handleVisitMapSheetDismissed()
            is UiEvent.AddressOptionsClicked -> handleAddressOptionsClicked(uiEvent.visit)
            is UiEvent.AddressOptionsDismissed -> handleAddressOptionsDismissed()
            is UiEvent.RescheduledNoticeDismissed -> handleRescheduledNoticeDismissed()
        }
    }

    private fun handleLocationPermissionGranted() {
        if (enableNearbyVisitsAfterPermission) {
            enableNearbyVisitsAfterPermission = false
            handleShowNearbyVisitsToggled(showNearbyVisits = true)
        }

        if (showVisitMapAfterPermission) {
            showVisitMapAfterPermission = false
            handleVisitMapSheetClicked()
        }

        // A grant changes no UiState of its own, and the screen that asked for location may
        // already be showing, so the flow above has nothing new to react to. Reconcile here too.
        updateLocationTracking(needsUserLocation(_uiState.value) && hasLocationPermission())
    }

    private fun handleDistanceBottomSheetConfirmed() {
        newState {
            copy(
                showLocationRationale = false,
                showLocationPermissionDialog = true
            )
        }
    }

    private fun handleDistanceBottomSheetDismissed() {
        newState {
            copy(
                showLocationRationale = false,
                showLocationPermissionDialog = false
            )
        }
    }

    private fun handleLocationPermissionDialogShown() {
        newState {
            copy(showLocationPermissionDialog = false)
        }
    }

    private fun visitsFilterOptionSelected(option: VisitListDateFilterOption) {
        viewModelScope.launch(dispatchers.io) {
            preferenceRepository.update { it.copy(visitListDateFilterOption = option) }
        }
        newState {
            copy(selectedVisitFilterOption = option).applyFilters()
        }
    }

    private fun visitMapEventTriggered(visitMapEvent: VisitsMapEvent) {
        when (visitMapEvent) {
            is VisitsMapEvent.ErrorLoadingMap -> newState {
                copy(visitMapState = VisitMapState.Error)
            }
        }
    }

    private fun handleShowNearbyVisitsToggled(showNearbyVisits: Boolean) {
        enableNearbyVisitsAfterPermission = false

        if (!hasLocationPermission() && showNearbyVisits) {
            enableNearbyVisitsAfterPermission = true
            newState {
                copy(showLocationRationale = true)
            }
            return
        }

        viewModelScope.launch(dispatchers.io) {
            val option = if (showNearbyVisits) {
                VisitListDistanceFilterOption.Nearby
            } else {
                VisitListDistanceFilterOption.All
            }
            preferenceRepository.update { it.copy(visitListDistanceFilterOption = option) }
        }
        newState {
            copy(showNearbyVisits = showNearbyVisits).applyFilters()
        }
    }

    private fun visitsFilterMenuDismissed() {
        newState {
            val isVisitsFilterMenuExpanded = false
            copy(isVisitsFilterMenuExpanded = isVisitsFilterMenuExpanded)
        }
    }

    private fun visitsFilterButtonClicked() {
        newState {
            val isVisitsFilterMenuExpanded = true
            copy(isVisitsFilterMenuExpanded = isVisitsFilterMenuExpanded)
        }
    }

    /**
     * The householder agreed to the old time, not the new one, so moving an agreed visit clears the
     * agreement and reminds the user to tell them. Picking the same time again changes nothing.
     */
    private fun rescheduleVisit(visit: VisitHouseholderState, date: LocalDateTime) {
        val isMoving = !date.isSameMinuteAs(visit.date)
        newState {
            val visitList = visitList.toMutableList().apply {
                set(
                    indexOf(visit),
                    visit.copy(
                        date = date,
                        isAgreed = visit.isAgreed && !isMoving,
                        hasToBeRescheduled = hasToBeRescheduled(date, visit.isDone),
                        isPendingVisitMenuExpanded = false
                    )
                )
            }
            copy(
                visitList = visitList,
                showRescheduledNotice = showRescheduledNotice || (visit.isAgreed && isMoving)
            )
        }
        viewModelScope.launch(dispatchers.io) {
            val storedVisit = visitRepository.getById(visit.visitId)
            val visitModel = storedVisit.copy(
                date = date,
                isAgreed = storedVisit.isAgreed && !isMoving
            )
            val preference = preferenceRepository.get()
            val calendarEventId = if (preference.addVisitsToCalendar) {
                syncVisitCalendarEvent(
                    calendarEventId = visitModel.calendarEventId,
                    preference = preference,
                    visitType = visitModel.visitType,
                    subject = visitModel.subject,
                    date = visitModel.date,
                    isDone = visitModel.isDone,
                    householderName = visit.householderName,
                    previousHouseholderName = null
                )
            } else {
                visitModel.calendarEventId
            }
            val updatedVisitModel = visitModel.copy(calendarEventId = calendarEventId)
            visitRepository.save(updatedVisitModel)
            refreshVisits()
        }
    }

    private fun pendingVisitMenuClicked(visit: VisitHouseholderState) {
        newState {
            val visitList = visitList.toMutableList().apply {
                set(
                    indexOf(visit),
                    visit.copy(isPendingVisitMenuExpanded = !visit.isPendingVisitMenuExpanded)
                )
            }
            copy(
                visitList = visitList
            )
        }
    }

    private fun tabSelected(tabIndex: Int) {
        newState {
            copy(
                selectedTabIndex = tabIndex,
                visitList = visitList
            )
        }
    }

    private fun filterCleared() {
        searchChanged("")
    }

    private fun viewCreated() {
        if (!isLoadingVisits.get()) {
            isLoadingVisits.set(true)
            refreshVisits()
        }
    }

    private fun refreshVisits() {
        viewModelScope.launch(dispatchers.io) {
            // Debounce loading state update
            val debouncedLoadingStateJob = launch {
                delay(LOADING_STATE_UPDATE_DEBOUNCE)
                newState {
                    copy(isLoadingVisits = true)
                }
            }
            val preference = preferenceRepository.get()
            val selectedVisitFilterOption = preference.visitListDateFilterOption
            val selectedVisitDistanceFilterOption = preference.visitListDistanceFilterOption
            val visitMapEngine = preference.visitMapEngineOption
            val visitList = visitHouseholderRepository.getAll().map { visitHouseholder ->
                visitHouseholder.asState
            }.filterBy(_uiState.value.filter)
            val visitsFilterOptions = VisitListDateFilterOption.entries
            val showNearbyVisits =
                selectedVisitDistanceFilterOption == VisitListDistanceFilterOption.Nearby
            val userLocation = userLocationProvider.location.value

            // No need to show loading state
            if (debouncedLoadingStateJob.isActive) {
                debouncedLoadingStateJob.cancel()
            }

            newState {
                copy(
                    visitList = visitList,
                    visitsFilterOptions = visitsFilterOptions,
                    selectedVisitFilterOption = selectedVisitFilterOption,
                    isLoadingVisits = false,
                    showNearbyVisits = showNearbyVisits,
                    visitMapEngine = visitMapEngine
                ).applyFilters()
                    .calculateDistanceBetweenUserAndHouseholders(userLocation)
                    .applyFilters()
            }
        }.invokeOnCompletion {
            isLoadingVisits.set(false)
        }
    }

    private fun searchChanged(value: String) {
        // Kept in the SavedStateHandle so the search survives process death, not just tab switches.
        savedStateHandle[SEARCH_KEY] = value
        newState {
            val filter = filter.copy(search = value)
            val visitList = visitList.filterBy(filter)
            copy(
                visitList = visitList,
                filter = filter
            )
        }
    }

    private fun rescheduleVisitTodaySelected(visit: VisitHouseholderState) {
        val date = dateTimeProvider.nowLocalDate()
            .atStartOfDay()
            .withHour(visit.date.hour)
            .withMinute(visit.date.minute)
        rescheduleVisit(visit, date)
    }

    private fun rescheduleVisitTomorrowSelected(visit: VisitHouseholderState) {
        val date = dateTimeProvider.nowLocalDate()
            .plusDays(1)
            .atStartOfDay()
            .withHour(visit.date.hour)
            .withMinute(visit.date.minute)
        rescheduleVisit(visit, date)
    }

    // Shortcut for the weekday the visit already falls on, so the reader need not spot it in the
    // list below: the same next-weekday rule, sparing them the lookup.
    private fun rescheduleVisitNextDayOfWeekSelected(visit: VisitHouseholderState) {
        rescheduleVisitSelected(visit, visit.date.dayOfWeek)
    }

    private fun rescheduleVisitSelected(visit: VisitHouseholderState, dayOfWeek: DayOfWeek) {
        val date = dateTimeProvider.nowLocalDate()
            .with(next(dayOfWeek))
            .atStartOfDay()
            .withHour(visit.date.hour)
            .withMinute(visit.date.minute)
        rescheduleVisit(visit, date)
    }

    // TODO: Remove backup sheet code
    private fun handleBackupButtonClicked() {
        newState {
            copy(
                showBackupSheet = true
            )
        }
    }

    // TODO: Remove backup sheet code
    private fun handleBackupSheetDismissed() {
        newState {
            copy(
                showBackupSheet = false
            )
        }
    }

    private fun handleBackupFilePreviewed(fileUri: Uri) {
        newState {
            copy(
                previewBackupFileState = PreviewBackupFileState.Previewing(fileUri)
            )
        }
    }

    private fun handleRestorePreviewedBackupDialogDismissed() {
        newState {
            copy(
                previewBackupFileState = PreviewBackupFileState.None
            )
        }
    }

    private fun handleVisitMapSheetClicked() {
        if (!_uiState.value.isOnlineMapEnabled) return
        showVisitMapAfterPermission = false

        if (!hasLocationPermission()) {
            showVisitMapAfterPermission = true
            newState {
                copy(showLocationRationale = true)
            }
            return
        }

        newState {
            copy(
                showVisitMapSheet = true
            )
        }
    }

    private fun handleVisitMapSheetDismissed() {
        newState {
            copy(
                showVisitMapSheet = false
            )
        }
    }

    private fun handleAddressOptionsClicked(visit: VisitHouseholderState) {
        val address = visit.householderAddressState as? HouseholderAddressState.Data ?: return
        newState {
            copy(addressOptionsSheet = address)
        }
    }

    private fun handleAddressOptionsDismissed() {
        newState {
            copy(addressOptionsSheet = null)
        }
    }

    private fun handleRescheduledNoticeDismissed() {
        newState {
            copy(showRescheduledNotice = false)
        }
    }

    private fun hasToBeRescheduled(date: LocalDateTime, isDone: Boolean): Boolean {
        return !isDone && date.toLocalDate().isBefore(dateTimeProvider.nowLocalDate())
    }

    private fun onLocationChanged(location: UserLocationProvider.UserLocation) {
        if (location !is UserLocationProvider.UserLocation.Available) return
        newState {
            val updated = calculateDistanceBetweenUserAndHouseholders(location)
                .copy(
                    currentCoordinates = Pair(
                        location.latitude,
                        location.longitude
                    )
                )
            if (showNearbyVisits) {
                updated.applyFilters()
            } else {
                updated
            }
        }
    }

    /**
     * The two screens that read the user's position: the nearby filter on the list and the visits
     * map. Location is only requested while one of them is on screen, so the indicator the user
     * sees and the updates the app asks for describe the same thing.
     */
    private fun needsUserLocation(state: UiState): Boolean {
        return state.showNearbyVisits || state.showVisitMapSheet
    }

    private fun updateLocationTracking(shouldTrack: Boolean) {
        if (shouldTrack == userLocationProvider.isTracking.value) return
        if (shouldTrack) {
            startTrackingLocation()
        } else {
            stopTrackingLocation()
        }
    }

    @SuppressLint("MissingPermission")
    private fun startTrackingLocation() {
        userLocationProvider.startLocationUpdates()
    }

    private fun stopTrackingLocation() {
        userLocationProvider.stopLocationUpdates()
    }

    private fun hasLocationPermission(): Boolean {
        return permissionChecker.hasPermissions(
            Manifest.permission.ACCESS_FINE_LOCATION,
            Manifest.permission.ACCESS_COARSE_LOCATION
        )
    }

    private fun mapVisibleItems(state: UiState): List<VisitHouseholderState> {
        return state.visitList.filter { visit -> !visit.hide }
    }

    private fun updateVisitMapState(input: VisitMapInput) {
        val (showVisitMapSheet, hasUserLocation, visitList) = input

        // The route is only shown on the map, so it is only worth calculating while the map is on screen
        if (!showVisitMapSheet) {
            nextRouteCalcJob?.cancel()
            return
        }

        val visitMapState = uiState.value.visitMapState

        if (visitList.isEmpty()) {
            newState {
                copy(visitMapState = VisitMapState.Empty)
            }
            return
        }

        // Tracking only starts when the map opens, so the first fix can arrive after it. Routing
        // before then would start the route, and place the current-location marker, at 0,0.
        if (!hasUserLocation) {
            newState {
                if (this.visitMapState is VisitMapState.Visits) this else copy(visitMapState = VisitMapState.Loading)
            }
            return
        }

        // A Loading state left behind by a calculation cancelled on dismiss must not block the next one
        if (visitMapState is VisitMapState.Loading && nextRouteCalcJob?.isActive == true) {
            return
        }

        newState {
            // Don't disturb users showing loading state during preview
            if (this.visitMapState is VisitMapState.Visits) {
                return@newState this
            }
            copy(visitMapState = VisitMapState.Loading)
        }

        scheduleNextRouteCalculation(visitList)
    }

    private fun scheduleNextRouteCalculation(visitList: List<VisitHouseholderState>) {
        nextRouteCalcJob?.cancel()

        val now = dateTimeProvider.nanoTime()

        // Reset the interval after an arbitrary amount of time without regenerating the route
        if (now - lastRouteCalcNanoTime > ROUTE_CALC_IDLE_THRESHOLD.inWholeNanoseconds) {
            nextRouteCalcInterval = INITIAL_ROUTE_CALC_INTERNAL
        }

        lastRouteCalcNanoTime = now

        nextRouteCalcJob = viewModelScope.launch(dispatchers.io) {
            val routeCalcInterval = nextRouteCalcInterval
            nextRouteCalcInterval = SUBSEQUENT_ROUTE_CALC_INTERVAL

            delay(routeCalcInterval)

            val newMapState = generateVisitMapState(visitList)
            newState {
                copy(visitMapState = newMapState)
            }
        }
    }

    private fun UiState.calculateDistanceBetweenUserAndHouseholders(
        location: UserLocationProvider.UserLocation
    ): UiState {
        if (location !is UserLocationProvider.UserLocation.Available) {
            return this
        }
        val (latitude, longitude) = location
        val visitList = visitList.map { state ->
            state.copy(
                householderAddressDistance = state.calculateDistance(
                    latitude,
                    longitude
                )
            )
        }
        return copy(
            visitList = visitList
        )
    }

    private suspend fun generateVisitMapState(
        visitList: List<VisitHouseholderState>
    ): VisitMapState {
        val visitMapData = visitList.mapNotNull { visit ->
            if (visit.householderAddressState !is HouseholderAddressState.Data) {
                return@mapNotNull null
            }
            val householderAddress = visit.householderAddressState.address
            val latitude = visit.householderAddressState.latitude
            val longitude = visit.householderAddressState.longitude
            val householderDistance = visit.householderAddressDistance.distanceOrNull?.toInt()

            VisitMapData(
                householderName = visit.householderName,
                visitSubject = visit.subjectPreview,
                householderAddress = householderAddress,
                householderLatitude = latitude,
                householderLongitude = longitude,
                householderDistance = householderDistance,
                visitOrder = 0
            )
        }

        if (visitMapData.isEmpty()) {
            return VisitMapState.Empty
        }

        val mapData = fetchOptimizedRoute(visitMapData)
        val serializedMapData = visitMapAdapter.toJson(mapData) ?: return VisitMapState.Error
        val newMapState = VisitMapState.Visits(serialized = serializedMapData)

        return newMapState
    }

    private suspend fun fetchOptimizedRoute(visitMapData: List<VisitMapData>): List<VisitMapData> {
        return try {
            // Read from the provider, not uiState: the fix that unblocked this calculation may not
            // have been copied into currentCoordinates yet
            val userLocation = userLocationProvider.location.value
            if (userLocation !is UserLocationProvider.UserLocation.Available) {
                return visitMapData
            }
            val currentCoordinates = userLocation.latitude to userLocation.longitude
            val visitLocations = visitMapData.map { mapData ->
                mapData.householderLatitude to mapData.householderLongitude
            }

            val orderedVisits = routeOptimizer.optimizeVisitRoute(
                currentLocation = currentCoordinates,
                visitLocations = visitLocations
            )

            val optimizedVisitMapDataList = visitMapData.mapIndexedNotNull { visitIndex, mapData ->
                val optimizedVisit = orderedVisits.find { optimizedVisit ->
                    optimizedVisit.originalIndex == visitIndex
                }
                val optimizedOrder = optimizedVisit?.optimizedOrder ?: return@mapIndexedNotNull null
                mapData.copy(visitOrder = optimizedOrder)
            }.sortedBy { it.visitOrder }

            optimizedVisitMapDataList
        } catch (error: Throwable) {
            if (error is CancellationException) {
                throw error
            }
            visitMapData
        }
    }


    private fun newState(block: UiState.() -> UiState) {
        _uiState.update(block)
    }

    private fun VisitHouseholderState.calculateDistance(
        latitude: Double,
        longitude: Double
    ): AddressProvider.AddressDistance {
        if (householderAddressState !is HouseholderAddressState.Data) {
            return AddressProvider.AddressDistance.NoData
        }
        val householderLatitude = householderAddressState.latitude
        val householderLongitude = householderAddressState.longitude
        return addressProvider.calculateDistance(
            startLatitude = latitude,
            startLongitude = longitude,
            endLatitude = householderLatitude,
            endLongitude = householderLongitude
        )
    }

    private fun UiState.applyFilters(): UiState {
        val distanceFilter = if (showNearbyVisits) {
            VisitDistanceFilter.Nearby
        } else {
            VisitDistanceFilter.All
        }
        val filter = filter.copy(
            dateFilter = selectedVisitFilterOption.asDateFilter,
            distanceFilter = distanceFilter
        )
        val visitList = visitList.filterBy(filter)
        return copy(
            visitList = visitList,
            filter = filter
        )
    }

    private fun List<VisitHouseholderState>.filterBy(filter: VisitFilter): List<VisitHouseholderState> {
        val today = dateTimeProvider.nowLocalDate()
        return map { visit ->
            val (search, dateFilter, distanceFilter) = filter
            val householderDistance = visit.householderAddressDistance
            val householderDistanceAsFilter = householderDistance.asDistanceFilter
            val visitDate = visit.date.toLocalDate()
            val isVisitDone = visit.isDone
            // All search words must appear somewhere across name, neighborhood and city, so
            // "Ana Centro" finds Ana living in Centro.
            val searchableText = listOfNotNull(
                visit.householderName,
                visit.householderNeighborhood,
                visit.householderCity
            ).joinToString(" ")
            val matchesSearch = searchableText.containsAllWords(search)
            val isSearchEmpty = search.isEmpty()
            val isFilteringByDistance = distanceFilter is VisitDistanceFilter.Nearby
            val matchesDate = dateFilter.matchesDate(
                isVisitDone = isVisitDone,
                visitDate = visitDate,
                today = today
            )
            val matchesDistance = distanceFilter.matchesDistance(
                isFilteringByDistance = isFilteringByDistance,
                householderDistanceAsFilter = householderDistanceAsFilter
            )
            val hasDrafts = visit.hasDrafts
            // Two invariants, both deliberate:
            //  - Drafts are always visible. They are work in progress the user must not lose
            //    sight of, so no filter may hide them.
            //  - A search match is always visible. Typing a name, neighborhood or city is a
            //    direct ask that overrides the browsing filters.
            // Only the default, empty-search view is narrowed by date/distance. A new filter
            // belongs inside the isSearchEmpty branch — never wrap hasDrafts or matchesSearch
            // with it.
            val show = hasDrafts
                    || isSearchEmpty && (matchesDate || matchesDistance)
                    || matchesSearch
            visit.copy(hide = !show) to matchesDistance
        }.sortedWith(
            // Drafts sort first for the same reason they are never hidden: keep both halves
            // of that guarantee together.
            compareByDescending<Pair<VisitHouseholderState, Boolean>> { (visit, _) -> visit.hasDrafts }
                .thenByDescending { (_, matchesDistance) -> matchesDistance }
                .thenBy { (visit, _) -> visit.date }
        ).map { (visit, _) -> visit }
    }

    private val AddressProvider.AddressDistance.asDistanceFilter: VisitDistanceFilter
        get() {
            return when (this) {
                is AddressProvider.AddressDistance.Nearby -> VisitDistanceFilter.Nearby
                is AddressProvider.AddressDistance.NoData,
                is AddressProvider.AddressDistance.Medium,
                is AddressProvider.AddressDistance.FarAway -> VisitDistanceFilter.All
            }
        }

    private val VisitListDateFilterOption.asDateFilter: VisitDateFilter
        get() {
            val today = dateTimeProvider.nowLocalDate()
            val tomorrow = today.plusDays(1)
            val afterTomorrow = tomorrow.plusDays(1)
            val dateFilter = when (this) {
                VisitListDateFilterOption.All -> VisitDateFilter.All
                VisitListDateFilterOption.PastDue -> VisitDateFilter.Missed
                VisitListDateFilterOption.ScheduledForToday -> VisitDateFilter.Specific(date = today)
                VisitListDateFilterOption.ScheduledForTomorrow -> VisitDateFilter.Specific(date = tomorrow)
                VisitListDateFilterOption.ScheduledForNextDays -> VisitDateFilter.AtLeast(date = afterTomorrow)
                VisitListDateFilterOption.Done -> VisitDateFilter.Done
            }
            return dateFilter
        }

    private val VisitHouseholder.asState: VisitHouseholderState
        get() {
            val householderAddressState = if (householderAddress.isEmpty()
                || householderLatitude == null
                || householderLongitude == null
            ) {
                HouseholderAddressState.NoData
            } else {
                HouseholderAddressState.Data(
                    latitude = householderLatitude,
                    longitude = householderLongitude,
                    address = householderAddress
                )
            }
            return VisitHouseholderState(
                visitId = visitId,
                subject = subject,
                subjectPreview = subject.split("\n").firstOrNull() ?: "",
                date = date,
                isDone = isDone,
                hasDrafts = hasDrafts,
                householderId = householderId,
                householderName = householderName,
                householderAddressState = householderAddressState,
                isPendingVisitMenuExpanded = false,
                hasToBeRescheduled = hasToBeRescheduled(date, isDone),
                type = type,
                householderNeighborhood = householderNeighborhood,
                householderCity = householderCity,
                isAgreed = isAgreed,
                householderAddressDistance = AddressProvider.AddressDistance.NoData,
                hide = false
            )
        }

    private fun VisitDateFilter.matchesDate(
        isVisitDone: Boolean,
        visitDate: LocalDate,
        today: LocalDate
    ): Boolean {
        return when (this) {
            is VisitDateFilter.All -> true
            is VisitDateFilter.Missed -> !isVisitDone && visitDate.isBefore(today)
            is VisitDateFilter.Specific -> !isVisitDone && this.date == visitDate
            is VisitDateFilter.AtLeast -> !isVisitDone && visitDate >= this.date
            is VisitDateFilter.Done -> isVisitDone
        }
    }

    private fun VisitDistanceFilter.matchesDistance(
        isFilteringByDistance: Boolean,
        householderDistanceAsFilter: VisitDistanceFilter
    ): Boolean {
        return isFilteringByDistance
                && this == householderDistanceAsFilter
    }

    private val UserLocationProvider.UserLocation.latitudeOrDefault: Double
        get() = when (this) {
            is UserLocationProvider.UserLocation.Available -> latitude
            UserLocationProvider.UserLocation.NotAvailable -> 0.0
        }

    private val UserLocationProvider.UserLocation.longitudeOrDefault: Double
        get() = when (this) {
            is UserLocationProvider.UserLocation.Available -> longitude
            UserLocationProvider.UserLocation.NotAvailable -> 0.0
        }

    private val AddressProvider.AddressDistance.distanceOrNull: Float?
        get() = when (this) {
            is AddressProvider.AddressDistance.NoData -> null
            is AddressProvider.AddressDistance.Nearby -> distance
            is AddressProvider.AddressDistance.Medium -> distance
            is AddressProvider.AddressDistance.FarAway -> distance
        }

    sealed class UiEvent {
        data object ViewCreated : UiEvent()
        data object FilterCleared : UiEvent()
        data object VisitsFilterButtonClicked : UiEvent()
        data object VisitsFilterMenuDismissed : UiEvent()
        data object LocationPermissionGranted : UiEvent()
        data object LocationRationaleAccepted : UiEvent()
        data object LocationRationaleDismissed : UiEvent()
        data object LocationPermissionDialogShown : UiEvent()
        data object BackupButtonClicked : UiEvent()
        data object BackupSheetDismissed : UiEvent()
        data object BackupRestoredSuccessfully : UiEvent()
        data object VisitMapSheetClicked : UiEvent()
        data object VisitMapSheetDismissed : UiEvent()

        data class VisitsFilterOptionSelected(val option: VisitListDateFilterOption) : UiEvent()

        data class VisitMapEventTriggered(val visitMapEvent: VisitsMapEvent) : UiEvent()

        data class TabSelected(val tabIndex: Int) : UiEvent()
        data class SearchChanged(val filter: String) : UiEvent()
        data class PendingVisitMenuClicked(val visit: VisitHouseholderState) : UiEvent()
        data class AddressOptionsClicked(val visit: VisitHouseholderState) : UiEvent()
        data object AddressOptionsDismissed : UiEvent()
        data object RescheduledNoticeDismissed : UiEvent()
        data class RescheduleVisitToday(val visit: VisitHouseholderState) : UiEvent()
        data class RescheduleVisitTomorrow(val visit: VisitHouseholderState) : UiEvent()
        data class RescheduleVisitNextDayOfWeek(val visit: VisitHouseholderState) : UiEvent()
        data class RescheduleVisitSelected(
            val visit: VisitHouseholderState, val dayOfWeek: DayOfWeek
        ) : UiEvent()

        data class ShowNearbyVisitsToggled(val show: Boolean) : UiEvent()
        data class BackupFilePreviewed(val fileUri: Uri) : UiEvent()
        data object RestorePreviewedBackupDialogDismissed : UiEvent()
    }

    data class VisitFilter(
        val search: String,
        val dateFilter: VisitDateFilter,
        val distanceFilter: VisitDistanceFilter
    )

    sealed class VisitDateFilter {
        data object All : VisitDateFilter()
        data object Missed : VisitDateFilter()
        data class Specific(val date: LocalDate) : VisitDateFilter()
        data class AtLeast(val date: LocalDate) : VisitDateFilter()
        data object Done : VisitDateFilter()
    }

    sealed class VisitDistanceFilter {
        data object All : VisitDistanceFilter()
        data object Nearby : VisitDistanceFilter()
    }

    data class VisitHouseholderState(
        val visitId: UUID,
        val subject: String,
        val subjectPreview: String,
        val date: LocalDateTime,
        val isDone: Boolean,
        val hasDrafts: Boolean,
        val householderId: UUID,
        val householderName: String,
        val householderAddressDistance: AddressProvider.AddressDistance,
        val householderAddressState: HouseholderAddressState,
        val hide: Boolean,
        val isPendingVisitMenuExpanded: Boolean,
        val hasToBeRescheduled: Boolean,
        val type: VisitType,
        val householderNeighborhood: String? = null,
        val householderCity: String? = null,
        val isAgreed: Boolean = false,
    )

    sealed interface PreviewBackupFileState {
        data object None : PreviewBackupFileState
        data class Previewing(val fileUri: Uri) : PreviewBackupFileState
    }

    sealed interface HouseholderAddressState {
        data object NoData : HouseholderAddressState
        data class Data(
            val latitude: Double,
            val longitude: Double,
            val address: String,
        ) : HouseholderAddressState
    }

    data class UiState(
        val visitList: List<VisitHouseholderState>,
        val filter: VisitFilter,
        val selectedDate: LocalDateTime,
        val isVisitsFilterMenuExpanded: Boolean,
        val selectedTabIndex: Int,
        val visitsFilterOptions: List<VisitListDateFilterOption>,
        val selectedVisitFilterOption: VisitListDateFilterOption,
        val showLocationRationale: Boolean,
        val showLocationPermissionDialog: Boolean,
        val isLoadingVisits: Boolean,
        val showNearbyVisits: Boolean,
        // TODO: Remove backup sheet code
        val showBackupSheet: Boolean,
        val showVisitMapSheet: Boolean,
        val currentCoordinates: Pair<Double, Double>,
        val visitMapState: VisitMapState,
        val previewBackupFileState: PreviewBackupFileState,
        val visitMapEngine: VisitMapEngineOption = VisitMapEngineOption.MapLibre,
        val addressOptionsSheet: HouseholderAddressState.Data? = null,
        val isTrackingLocation: Boolean = false,
        val isOnlineMapEnabled: Boolean = true,
        val showRescheduledNotice: Boolean = false
    ) {
        /**
         * Whether the list is split by period of the day rather than by date. Only a single-day
         * filter shows one day; a search overrides the date filter and can match any day.
         */
        val groupsVisitsByPeriod: Boolean
            get() = filter.search.isEmpty() && selectedVisitFilterOption in SINGLE_DAY_FILTER_OPTIONS
    }

    private data class VisitMapInput(
        val showVisitMapSheet: Boolean,
        val hasUserLocation: Boolean,
        val visitList: List<VisitHouseholderState>
    )

    companion object {
        private const val SEARCH_KEY = "search"
        private val INITIAL_ROUTE_CALC_INTERNAL = 0.seconds
        private val SUBSEQUENT_ROUTE_CALC_INTERVAL = 2.seconds
        private val ROUTE_CALC_IDLE_THRESHOLD = 30.seconds
        private val LOADING_STATE_UPDATE_DEBOUNCE = 300.milliseconds
        private val SINGLE_DAY_FILTER_OPTIONS = setOf(
            VisitListDateFilterOption.ScheduledForToday,
            VisitListDateFilterOption.ScheduledForTomorrow
        )
    }
}