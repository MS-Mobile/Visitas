package com.msmobile.visitas.visit

import androidx.annotation.VisibleForTesting
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyItemScope
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Message
import androidx.compose.material.icons.automirrored.rounded.Undo
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.rounded.ArrowDropDown
import androidx.compose.material.icons.rounded.Call
import androidx.compose.material.icons.rounded.Chat
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.DateRange
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.DoneOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Handshake
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.TravelExplore
import androidx.compose.material.icons.rounded.Whatsapp
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.material3.Snackbar
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLocale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.PreviewParameter
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.PopupProperties
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.msmobile.visitas.AppScaffold
import com.msmobile.visitas.R
import com.msmobile.visitas.extension.EditableTextFieldColors
import com.msmobile.visitas.extension.launchDialer
import com.msmobile.visitas.extension.launchSms
import com.msmobile.visitas.extension.launchUrl
import com.msmobile.visitas.extension.launchWhatsApp
import com.msmobile.visitas.extension.ReadOnlyTextFieldColors
import com.msmobile.visitas.extension.RequestLocationPermission
import com.msmobile.visitas.extension.bottomSheetListItemColors
import com.msmobile.visitas.extension.removeBottomCorner
import com.msmobile.visitas.extension.removeTopCorner
import com.msmobile.visitas.extension.sharp
import com.msmobile.visitas.extension.stringResource
import com.msmobile.visitas.extension.textField
import com.msmobile.visitas.extension.toString
import com.msmobile.visitas.navigation.AppDestination
import com.msmobile.visitas.ui.theme.PreviewPhone
import com.msmobile.visitas.ui.theme.VisitasTheme
import com.msmobile.visitas.ui.views.DateTimePicker
import com.msmobile.visitas.ui.views.LazyColumnWithScrollbar
import com.msmobile.visitas.ui.views.PermissionRationaleSheet
import com.msmobile.visitas.ui.views.PreviewCompatDropdownMenu
import com.msmobile.visitas.ui.views.PreviewCompatModalSheet
import com.msmobile.visitas.ui.views.PreviewOverlayHost
import com.msmobile.visitas.ui.views.TextFieldClearButton
import com.msmobile.visitas.ui.views.TextFieldExpandButton
import com.msmobile.visitas.util.borderPadding
import com.msmobile.visitas.util.floatingBarBottomPadding
import com.msmobile.visitas.util.horizontalFieldPadding
import com.msmobile.visitas.util.scaffold.AppScaffoldState
import com.msmobile.visitas.util.scaffold.PublishChrome
import com.msmobile.visitas.util.scaffold.DetailFooterAction
import com.msmobile.visitas.util.scaffold.FloatingActionButtonAction
import com.msmobile.visitas.util.scaffold.TopBarAction
import com.msmobile.visitas.util.scaffold.TopNavigationAction
import com.msmobile.visitas.util.scaffold.topNavigationActions
import com.msmobile.visitas.util.snackbarPadding
import com.msmobile.visitas.util.verticalFieldPadding
import java.util.UUID

@Composable
fun VisitDetailScreen(
    householderId: UUID?,
    onNavigate: (AppDestination) -> Unit,
    onNavigateUp: () -> Unit,
    appScaffoldState: AppScaffoldState,
    viewModel: VisitDetailViewModel = hiltViewModel()
) {
    val uiState: VisitDetailViewModel.UiState by viewModel.uiState.collectAsStateWithLifecycle()
    val onEvent = viewModel::onEvent
    val onNavigateToSettings = {
        navigateToCalendarSettings(onNavigate)
    }
    VisitDetailScreenContent(
        householderId = householderId,
        uiState = uiState,
        appScaffoldState = appScaffoldState,
        onEvent = onEvent,
        onNavigateUp = onNavigateUp,
        onNavigateToSettings = onNavigateToSettings,
    )
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class, ExperimentalMaterial3Api::class)
@Composable
private fun VisitDetailScreenContent(
    householderId: UUID?,
    uiState: VisitDetailViewModel.UiState,
    appScaffoldState: AppScaffoldState,
    onNavigateUp: () -> Unit,
    onNavigateToSettings: () -> Unit,
    onEvent: (VisitDetailViewModel.UiEvent) -> Unit,
) {
    LaunchedEffect(key1 = null) {
        onEvent(VisitDetailViewModel.UiEvent.ViewCreated(householderId))
    }

    val hasDrafts = uiState.hasDrafts
    val topNavigationActions = visitDetailTopNavigationActions(onNavigateUp = onNavigateUp)
    val topBarActions = visitDetailTopBarActions(onEvent = onEvent)
    val detailFooterActions = visitDetailFooterActions(
        shouldEnableDiscardButton = hasDrafts,
        onEvent = onEvent
    )
    val floatingActionButtonActions = visitDetailFloatingActionButtonActions(onEvent = onEvent)
    val subtitle = visitDetailSubtitleString(hasDrafts)

    // Keyed on subtitle, not Unit: the published actions and subtitle close over draft state, so
    // the chrome has to be re-published when that changes or the scaffold keeps stale values.
    PublishChrome(appScaffoldState, key = subtitle) {
        AppScaffoldState.UiState(
            topNavigationActions = topNavigationActions,
            topBarActions = topBarActions,
            detailFooterActions = detailFooterActions,
            floatingActionButtonActions = floatingActionButtonActions,
            subtitle = subtitle
        )
    }
    VisitDetail(
        uiState = uiState,
        onEvent = onEvent
    )
    if (uiState.showLocationPermissionDialog) {
        RequestLocationPermission {
            onEvent(VisitDetailViewModel.UiEvent.LocationPermissionDialogShown)
            onEvent(VisitDetailViewModel.UiEvent.LocationPermissionGranted)
        }
    }
    PermissionRationaleSheet(
        isVisible = uiState.showLocationRationale,
        message = stringResource(R.string.location_permission_message),
        icon = Icons.Rounded.LocationOn,
        onDismiss = {
            onEvent(VisitDetailViewModel.UiEvent.LocationRationaleDismissed)
        },
        onConfirm = {
            onEvent(VisitDetailViewModel.UiEvent.LocationRationaleAccepted)
        }
    )
    if (uiState.showRescheduledNotice) {
        RescheduledNoticeSnackbar(
            onDismiss = {
                onEvent(VisitDetailViewModel.UiEvent.RescheduledNoticeDismissed)
            }
        )
    } else if (uiState.showAddVisitToCalendarMessage) {
        AddVisitToCalendarSnackbar(
            modifier = Modifier.snackbarPadding(),
            onLearnMore = {
                onEvent(VisitDetailViewModel.UiEvent.AddVisitToCalendarMessageLearnMoreClicked)
                onNavigateToSettings()
            },
            onDismiss = {
                onEvent(VisitDetailViewModel.UiEvent.AddVisitToCalendarMessageDismissed)
            }
        )
    }
    if (uiState.showPhoneInputDialog) {
        PhoneInputDialog(
            initialPhoneNumber = uiState.householder.phoneNumber.orEmpty(),
            onEvent = onEvent
        )
    }
    if (uiState.showPhoneOptionsSheet) {
        PhoneOptionsSheet(
            phoneNumber = uiState.householder.phoneNumber.orEmpty(),
            onEvent = onEvent
        )
    }
    StateHandler(uiState = uiState, onNavigateUp = onNavigateUp, onEvent = onEvent)
}

@Composable
private fun PhoneInputDialog(
    initialPhoneNumber: String,
    onEvent: (VisitDetailViewModel.UiEvent) -> Unit
) {
    var phoneNumber by remember { mutableStateOf(initialPhoneNumber) }
    val onDismiss = { onEvent(VisitDetailViewModel.UiEvent.PhoneInputDismissed) }
    AlertDialog(
        onDismissRequest = onDismiss,
        icon = { Icon(imageVector = Icons.Rounded.Call, contentDescription = null) },
        title = { Text(text = stringResource(id = R.string.householder_phone)) },
        text = {
            TextField(
                modifier = Modifier.fillMaxWidth(),
                value = phoneNumber,
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                trailingIcon = {
                    TextFieldClearButton(phoneNumber.isNotEmpty(), onClear = { phoneNumber = "" })
                },
                label = { Text(text = stringResource(id = R.string.householder_phone)) },
                colors = EditableTextFieldColors,
                shape = MaterialTheme.shapes.textField,
                onValueChange = { value -> phoneNumber = value }
            )
        },
        confirmButton = {
            TextButton(onClick = {
                onEvent(VisitDetailViewModel.UiEvent.HouseholderPhoneChanged(phoneNumber))
                onDismiss()
            }) {
                Text(text = stringResource(id = R.string.save))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(text = stringResource(id = R.string.cancel))
            }
        }
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun PhoneOptionsSheet(
    phoneNumber: String,
    onEvent: (VisitDetailViewModel.UiEvent) -> Unit
) {
    val context = LocalContext.current
    val onDismiss = { onEvent(VisitDetailViewModel.UiEvent.PhoneOptionsDismissed) }
    PreviewCompatModalSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ) {
        Column(modifier = Modifier.navigationBarsPadding()) {
            ListItem(
                modifier = Modifier,
                leadingContent = null,
                trailingContent = null,
                overlineContent = { Text(text = stringResource(id = R.string.householder_phone)) },
                supportingContent = null,
                colors = ListItemDefaults.bottomSheetListItemColors(),
                elevation = ListItemDefaults.elevation(),
                content = { Text(text = phoneNumber) },
            )
            HorizontalDivider()
            PhoneOptionItem(
                icon = Icons.Rounded.Call,
                label = stringResource(id = R.string.phone_action_call)
            ) {
                context.launchDialer(phoneNumber)
                onDismiss()
            }
            PhoneOptionItem(
                icon = Icons.AutoMirrored.Rounded.Message,
                label = stringResource(id = R.string.phone_action_sms)
            ) {
                context.launchSms(phoneNumber)
                onDismiss()
            }
            PhoneOptionItem(
                icon = Icons.Rounded.Whatsapp,
                label = stringResource(id = R.string.phone_action_whatsapp)
            ) {
                context.launchWhatsApp(phoneNumber)
                onDismiss()
            }
            PhoneOptionItem(
                icon = Icons.Rounded.Edit,
                label = stringResource(id = R.string.phone_action_edit)
            ) {
                onEvent(VisitDetailViewModel.UiEvent.EditPhoneClicked)
            }
        }
    }
}

@Composable
private fun PhoneOptionItem(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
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

@Composable
private fun VisitDetail(
    uiState: VisitDetailViewModel.UiState,
    onEvent: (VisitDetailViewModel.UiEvent) -> Unit
) {
    val visitList = uiState.visitList.filter { !it.wasRemoved }
    val listState = rememberLazyListState()
    LazyColumnWithScrollbar(listState = listState) {
        LazyColumn(
            state = listState,
            modifier = Modifier
                .padding(horizontal = borderPadding),
            verticalArrangement = Arrangement.spacedBy(verticalFieldPadding)
        ) {
            item {
                HouseholderDetail(
                    householder = uiState.householder,
                    onEvent = onEvent
                )
            }
            items(visitList, key = { it.id }) { visit ->
                AnimatedVisibility(
                    visible = true,
                    modifier = Modifier.animateItem()
                ) {
                    VisitItem(
                        visit = visit,
                        householderName = uiState.householder.name,
                        isOverdue = uiState.isOverdue(visit),
                        conversationList = uiState.conversationList,
                        visitTypeList = uiState.visitTypeList,
                        onEvent = onEvent
                    )
                }
            }
            item {
                Spacer(
                    modifier = Modifier
                        .imePadding()
                        .padding(bottom = verticalFieldPadding + floatingBarBottomPadding)
                )
            }
        }
    }
}

@Composable
private fun HouseholderDetail(
    householder: VisitDetailViewModel.HouseholderState,
    onEvent: (VisitDetailViewModel.UiEvent) -> Unit
) {
    TextField(
        modifier = Modifier
            .fillMaxWidth()
            .onFocusChanged { focusState ->
                onEvent(VisitDetailViewModel.UiEvent.NameFocusChanged(focusState.hasFocus))
            },
        value = householder.name,
        keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
        trailingIcon = {
            TextFieldClearButton(householder.showClearName, onClear = {
                onEvent(VisitDetailViewModel.UiEvent.ClearNameClicked)
            })
        },
        label = {
            Text(text = stringResource(id = R.string.householder_name))
        },
        colors = EditableTextFieldColors,
        shape = MaterialTheme.shapes.textField.removeBottomCorner(),
        onValueChange = { value ->
            onEvent(VisitDetailViewModel.UiEvent.HouseholderNameChanged(value))
        }
    )
    HorizontalDivider()
    TextField(
        modifier = Modifier
            .fillMaxWidth()
            .onFocusChanged { focusState ->
                onEvent(VisitDetailViewModel.UiEvent.AddressFocusChanged(focusState.hasFocus))
            },
        value = householder.address,
        readOnly = householder.isLoadingAddress,
        keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
        trailingIcon = {
            HouseholderAddressActionButton(
                householder.addressState,
                householder.isLoadingAddress,
                onEvent
            )
        },
        label = {
            Text(text = stringResource(id = R.string.householder_address))
        },
        colors = EditableTextFieldColors,
        shape = MaterialTheme.shapes.sharp,
        onValueChange = { value ->
            onEvent(VisitDetailViewModel.UiEvent.HouseholderAddressChanged(value))
        }
    )
    HorizontalDivider()
    Row {
        PreferredDayDropdown(
            modifier = Modifier.weight(.5f),
            householder = householder,
            onEvent = onEvent
        )
        VerticalDivider()
        PreferredTimeDropdown(
            modifier = Modifier.weight(.5f),
            householder = householder,
            onEvent = onEvent
        )
    }
    HorizontalDivider()
    val textStyle = LocalTextStyle.current
    val textMeasurer = rememberTextMeasurer()
    var notesTextValue by remember { mutableStateOf(TextFieldValue(householder.notes ?: "")) }
    LaunchedEffect(householder.notes) {
        if (notesTextValue.text != (householder.notes ?: "")) {
            notesTextValue = TextFieldValue(householder.notes ?: "")
        }
    }
    BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
        val notesHasOverflow = remember(householder.notes, constraints.maxWidth, textStyle) {
            val notes = householder.notes
            if (notes.isNullOrEmpty()) false
            else {
                val result = textMeasurer.measure(
                    text = notes,
                    style = textStyle,
                    constraints = constraints,
                    maxLines = 3,
                    overflow = TextOverflow.Clip
                )
                result.hasVisualOverflow
            }
        }
        TextField(
            modifier = Modifier
                .fillMaxWidth()
                .onFocusChanged { focusState ->
                    if (!focusState.hasFocus) {
                        notesTextValue = notesTextValue.copy(selection = TextRange(0))
                    }
                    onEvent(VisitDetailViewModel.UiEvent.NotesFocusChanged(focusState.hasFocus))
                },
            value = notesTextValue,
            keyboardOptions = KeyboardOptions(
                capitalization = KeyboardCapitalization.Sentences,
                autoCorrectEnabled = true
            ),
            trailingIcon = {
                TextFieldClearButton(show = householder.showClearNotes, onClear = {
                    onEvent(VisitDetailViewModel.UiEvent.ClearNotesClicked)
                })
                TextFieldExpandButton(
                    show = !householder.showClearNotes && notesHasOverflow,
                    isExpanded = householder.isNotesExpanded,
                    onExpand = {
                        onEvent(VisitDetailViewModel.UiEvent.ExpandNotesClicked)
                    }
                )
            },
            label = {
                Text(text = stringResource(id = R.string.householder_notes))
            },
            colors = EditableTextFieldColors,
            shape = MaterialTheme.shapes.textField.removeTopCorner(),
            maxLines = if (householder.isNotesExpanded) Int.MAX_VALUE else 3,
            onValueChange = { value ->
                notesTextValue = value
                onEvent(VisitDetailViewModel.UiEvent.HouseholderNotesChanged(value.text))
            }
        )
    }
}

@Composable
private fun DiscardChangesConfirmation(onEvent: (VisitDetailViewModel.UiEvent) -> Unit) {
    AlertDialog(
        onDismissRequest = {
            onEvent(VisitDetailViewModel.UiEvent.UndoChangesConfirmationDismissed)
        },
        title = {
            Text(text = stringResource(id = R.string.discard_changes_title))
        },
        text = {
            Text(text = stringResource(id = R.string.discard_changes_message))
        },
        confirmButton = {
            TextButton(
                onClick = {
                    onEvent(VisitDetailViewModel.UiEvent.UndoChangesConfirmed)
                }
            ) {
                Text(stringResource(id = R.string.confirm))
            }
        },
        dismissButton = {
            TextButton(
                onClick = {
                    onEvent(VisitDetailViewModel.UiEvent.UndoChangesConfirmationDismissed)
                }
            ) {
                Text(stringResource(id = R.string.cancel))
            }
        }
    )
}

@Composable
private fun visitDetailTopNavigationActions(
    onNavigateUp: () -> Unit
): List<TopNavigationAction> = topNavigationActions(onNavigateUp = onNavigateUp)

@Composable
private fun visitDetailTopBarActions(
    onEvent: (VisitDetailViewModel.UiEvent) -> Unit
): List<TopBarAction> {
    val contactDescription = stringResource(id = R.string.contact_householder)
    val copyDataDescription = stringResource(id = R.string.copy_data_content_description)
    val deleteDescription = stringResource(id = R.string.delete)
    return listOf(
        TopBarAction(
            contentDescription = contactDescription,
            icon = Icons.Rounded.Call,
            onClick = { onEvent(VisitDetailViewModel.UiEvent.PhoneClicked) }
        ),
        TopBarAction(
            contentDescription = copyDataDescription,
            icon = Icons.Rounded.ContentCopy,
            onClick = { onEvent(VisitDetailViewModel.UiEvent.CopyVisitDataClicked) }
        ),
        TopBarAction(
            contentDescription = deleteDescription,
            icon = Icons.Rounded.Delete,
            onClick = { onEvent(VisitDetailViewModel.UiEvent.DeleteClicked) }
        )
    )
}

@Composable
private fun visitDetailFooterActions(
    shouldEnableDiscardButton: Boolean,
    onEvent: (VisitDetailViewModel.UiEvent) -> Unit
): List<DetailFooterAction> {
    return listOf(
        DetailFooterAction(
            contentDescription = stringResource(id = R.string.undo_changes),
            icon = Icons.AutoMirrored.Rounded.Undo,
            isEnabled = shouldEnableDiscardButton
        ) { onEvent(VisitDetailViewModel.UiEvent.UndoChangesClicked) },
        DetailFooterAction(
            contentDescription = stringResource(id = R.string.save),
            icon = Icons.Rounded.DoneOutline,
            isEnabled = true
        ) { onEvent(VisitDetailViewModel.UiEvent.SaveClicked) }
    )
}

@Composable
private fun visitDetailFloatingActionButtonActions(
    onEvent: (VisitDetailViewModel.UiEvent) -> Unit
): List<FloatingActionButtonAction> {
    return listOf(
        FloatingActionButtonAction(
            contentDescription = stringResource(id = R.string.add_visit),
            icon = Icons.Filled.Add,
            onClick = { onEvent(VisitDetailViewModel.UiEvent.AddVisitClicked) }
        )
    )
}

@Composable
private fun HouseholderAddressActionButton(
    addressState: VisitDetailViewModel.HouseholderAddressState,
    isLoadingAddress: Boolean,
    onEvent: (VisitDetailViewModel.UiEvent) -> Unit
) {
    val animatedRotationValue by rememberInfiniteTransition(label = "").animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(
                durationMillis = 1000,
                easing = LinearEasing
            )
        ), label = ""
    )
    if (isLoadingAddress) {
        Icon(
            modifier = Modifier.rotate(animatedRotationValue),
            imageVector = Icons.Rounded.Refresh,
            contentDescription = stringResource(id = R.string.loading_address_content_description)
        )
    } else {
        when (addressState) {
            VisitDetailViewModel.HouseholderAddressState.ShowClearAddress -> {
                TextFieldClearButton(true, onClear = {
                    onEvent(VisitDetailViewModel.UiEvent.ClearAddressClicked)
                })
            }

            VisitDetailViewModel.HouseholderAddressState.LoadLocation -> {
                IconButton(onClick = {
                    onEvent(VisitDetailViewModel.UiEvent.LoadAddressClicked)
                }) {
                    Icon(
                        imageVector = Icons.Rounded.LocationOn,
                        contentDescription = stringResource(id = R.string.load_address_content_description)
                    )
                }
            }

            VisitDetailViewModel.HouseholderAddressState.LookUpAddressFromLatLong -> {
                IconButton(onClick = {
                    onEvent(VisitDetailViewModel.UiEvent.LookUpAddressFromLatLongClicked)
                }) {
                    Icon(
                        imageVector = Icons.Rounded.TravelExplore,
                        contentDescription = stringResource(id = R.string.lookup_address_content_description)
                    )
                }
            }

            VisitDetailViewModel.HouseholderAddressState.None -> {
                // No button
            }
        }
    }
}

@Composable
private fun PreferredDayDropdown(
    modifier: Modifier = Modifier,
    householder: VisitDetailViewModel.HouseholderState,
    onEvent: (VisitDetailViewModel.UiEvent) -> Unit
) {
    var expanded by remember { mutableStateOf(false) }
    val selectedDay = householder.preferredDay
    val displayText = when (selectedDay) {
        VisitPreferredDay.ANY -> stringResource(R.string.preferred_day_any)
        VisitPreferredDay.SUNDAY -> stringResource(R.string.preferred_day_sunday)
        VisitPreferredDay.MONDAY -> stringResource(R.string.preferred_day_monday)
        VisitPreferredDay.TUESDAY -> stringResource(R.string.preferred_day_tuesday)
        VisitPreferredDay.WEDNESDAY -> stringResource(R.string.preferred_day_wednesday)
        VisitPreferredDay.THURSDAY -> stringResource(R.string.preferred_day_thursday)
        VisitPreferredDay.FRIDAY -> stringResource(R.string.preferred_day_friday)
        VisitPreferredDay.SATURDAY -> stringResource(R.string.preferred_day_saturday)
        VisitPreferredDay.WEEKDAYS -> stringResource(R.string.preferred_day_weekdays)
        VisitPreferredDay.WEEKENDS -> stringResource(R.string.preferred_day_weekends)
    }

    Column(modifier = modifier) {
        TextField(
            modifier = Modifier
                .fillMaxWidth()
                .clickable { expanded = true },
            value = displayText,
            onValueChange = {},
            readOnly = true,
            enabled = false,
            label = { Text(text = stringResource(id = R.string.preferred_day)) },
            trailingIcon = {
                Icon(
                    imageVector = Icons.Rounded.ArrowDropDown,
                    contentDescription = stringResource(id = R.string.expand_preferred_day_list_content_description)
                )
            },
            colors = ReadOnlyTextFieldColors,
            shape = MaterialTheme.shapes.sharp
        )
        PreviewCompatDropdownMenu(
            expanded = expanded,
            onDismissRequest = { expanded = false }
        ) {
            VisitPreferredDay.entries.forEach { day ->
                val itemText = when (day) {
                    VisitPreferredDay.ANY -> stringResource(R.string.preferred_day_any)
                    VisitPreferredDay.SUNDAY -> stringResource(R.string.preferred_day_sunday)
                    VisitPreferredDay.MONDAY -> stringResource(R.string.preferred_day_monday)
                    VisitPreferredDay.TUESDAY -> stringResource(R.string.preferred_day_tuesday)
                    VisitPreferredDay.WEDNESDAY -> stringResource(R.string.preferred_day_wednesday)
                    VisitPreferredDay.THURSDAY -> stringResource(R.string.preferred_day_thursday)
                    VisitPreferredDay.FRIDAY -> stringResource(R.string.preferred_day_friday)
                    VisitPreferredDay.SATURDAY -> stringResource(R.string.preferred_day_saturday)
                    VisitPreferredDay.WEEKDAYS -> stringResource(R.string.preferred_day_weekdays)
                    VisitPreferredDay.WEEKENDS -> stringResource(R.string.preferred_day_weekends)
                }
                DropdownMenuItem(
                    text = { Text(text = itemText) },
                    onClick = {
                        onEvent(VisitDetailViewModel.UiEvent.PreferredDayChanged(day))
                        expanded = false
                    }
                )
            }
        }
    }
}

@Composable
private fun PreferredTimeDropdown(
    modifier: Modifier = Modifier,
    householder: VisitDetailViewModel.HouseholderState,
    onEvent: (VisitDetailViewModel.UiEvent) -> Unit
) {
    var expanded by remember { mutableStateOf(false) }
    val selectedTime = householder.preferredTime
    val displayText = when (selectedTime) {
        VisitPreferredTime.ANY -> stringResource(R.string.preferred_time_any)
        VisitPreferredTime.MORNING -> stringResource(R.string.preferred_time_morning)
        VisitPreferredTime.AFTERNOON -> stringResource(R.string.preferred_time_afternoon)
        VisitPreferredTime.EVENING -> stringResource(R.string.preferred_time_evening)
    }

    Column(modifier = modifier) {
        TextField(
            modifier = Modifier
                .fillMaxWidth()
                .clickable { expanded = true },
            value = displayText,
            onValueChange = {},
            readOnly = true,
            enabled = false,
            label = { Text(text = stringResource(id = R.string.preferred_time)) },
            trailingIcon = {
                Icon(
                    imageVector = Icons.Rounded.ArrowDropDown,
                    contentDescription = stringResource(id = R.string.expand_preferred_time_list_content_description)
                )
            },
            colors = ReadOnlyTextFieldColors,
            shape = MaterialTheme.shapes.sharp
        )
        PreviewCompatDropdownMenu(
            expanded = expanded,
            onDismissRequest = { expanded = false }
        ) {
            VisitPreferredTime.entries.forEach { time ->
                val itemText = when (time) {
                    VisitPreferredTime.ANY -> stringResource(R.string.preferred_time_any)
                    VisitPreferredTime.MORNING -> stringResource(R.string.preferred_time_morning)
                    VisitPreferredTime.AFTERNOON -> stringResource(R.string.preferred_time_afternoon)
                    VisitPreferredTime.EVENING -> stringResource(R.string.preferred_time_evening)
                }
                DropdownMenuItem(
                    text = { Text(text = itemText) },
                    onClick = {
                        onEvent(VisitDetailViewModel.UiEvent.PreferredTimeChanged(time))
                        expanded = false
                    }
                )
            }
        }
    }
}

@Composable
private fun LazyItemScope.VisitItem(
    visit: VisitDetailViewModel.VisitState,
    householderName: String,
    isOverdue: Boolean,
    conversationList: List<VisitDetailViewModel.ConversationState>,
    visitTypeList: List<VisitDetailViewModel.VisitTypeState>,
    onEvent: (VisitDetailViewModel.UiEvent) -> Unit
) {
    val dateFocusRequester = remember { FocusRequester() }
    var hasRequestedFocus by remember { mutableStateOf(false) }

    LaunchedEffect(visit.hasVisitTimeError) {
        if (visit.hasVisitTimeError && !hasRequestedFocus) {
            dateFocusRequester.requestFocus()
            hasRequestedFocus = true
        }
    }

    Column {
        VisitSubjectDropdownList(
            modifier = Modifier.fillMaxWidth(),
            visit = visit,
            conversationList = conversationList,
            onEvent = onEvent
        )
        HorizontalDivider()
        TextField(
            modifier = Modifier
                .fillMaxWidth()
                .focusRequester(dateFocusRequester)
                .clickable {
                    onEvent(VisitDetailViewModel.UiEvent.VisitDateClicked(visit))
                },
            value = visit.date.toString(LocalLocale.current.platformLocale),
            onValueChange = {},
            readOnly = true,
            enabled = false,
            isError = visit.hasVisitTimeError,
            shape = MaterialTheme.shapes.sharp,
            colors = ReadOnlyTextFieldColors,
            trailingIcon = {
                Icon(
                    imageVector = Icons.Rounded.DateRange,
                    contentDescription = stringResource(
                        id = R.string.visit_date
                    )
                )
            }
        )
        if (visit.hasVisitTimeError) {
            Text(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(color = MaterialTheme.colorScheme.surfaceContainer)
                    .padding(horizontal = horizontalFieldPadding),
                text = stringResource(id = R.string.visit_time_error),
                color = MaterialTheme.colorScheme.error,
                style = MaterialTheme.typography.bodySmall
            )
        }
        HorizontalDivider()
        VisitAgreedRow(
            visit = visit,
            householderName = householderName,
            isOverdue = isOverdue,
            onEvent = onEvent
        )
        HorizontalDivider()
        VisitTypeDropdownList(
            modifier = Modifier.fillMaxWidth(),
            visit = visit,
            visitTypeList = visitTypeList,
            onEvent = onEvent
        )
        HorizontalDivider()
        Row(
            modifier = Modifier
                .heightIn(min = TextFieldDefaults.MinHeight)
                .background(
                    color = ReadOnlyTextFieldColors.unfocusedContainerColor,
                    shape = MaterialTheme.shapes.textField.removeTopCorner(),
                ),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Checkbox(checked = visit.isDone, onCheckedChange = { value ->
                onEvent(VisitDetailViewModel.UiEvent.VisitDoneChanged(visit, value))
            })
            Text(
                modifier = Modifier
                    .weight(1f)
                    .clickable {
                        onEvent(
                            VisitDetailViewModel.UiEvent.VisitDoneChanged(
                                visit,
                                !visit.isDone
                            )
                        )
                    }, text = stringResource(id = R.string.visit_is_done)
            )

            if (visit.canBeRemoved) {
                IconButton(onClick = {
                    onEvent(
                        VisitDetailViewModel.UiEvent.RemoveVisitClicked(
                            visit
                        )
                    )
                }) {
                    Icon(
                        imageVector = Icons.Outlined.Delete,
                        contentDescription = stringResource(id = R.string.remove_visit)
                    )
                }
            }
        }
    }
}

@Composable
private fun LazyItemScope.VisitSubjectDropdownList(
    modifier: Modifier,
    visit: VisitDetailViewModel.VisitState,
    conversationList: List<VisitDetailViewModel.ConversationState>,
    onEvent: (VisitDetailViewModel.UiEvent) -> Unit
) {
    // TextFieldValue state maintained locally for IME compatibility
    var textFieldValueState by remember(visit.id) {
        mutableStateOf(
            TextFieldValue(
                text = visit.subject,
                selection = TextRange(visit.caretPosition)
            )
        )
    }

    // Track external changes to visit.subject (from conversation selection, clear button, etc)
    // and update TextFieldValue only when the change didn't originate from user typing
    LaunchedEffect(visit.subject) {
        if (textFieldValueState.text != visit.subject) {
            textFieldValueState = TextFieldValue(
                text = visit.subject,
                selection = TextRange(visit.caretPosition)
            )
        }
    }

    val context = LocalContext.current
    val linkColor = MaterialTheme.colorScheme.primary
    val markerColor = MaterialTheme.colorScheme.outline
    val markdownTransformation = remember(linkColor, markerColor) {
        MarkdownVisualTransformation(
            linkColor = linkColor,
            markerColor = markerColor
        )
    }

    Column(modifier = modifier) {
        TextField(
            modifier = modifier.onFocusChanged { focusState ->
                onEvent(
                    VisitDetailViewModel.UiEvent.VisitSubjectFocusChanged(
                        focusState.hasFocus,
                        visit
                    )
                )
            },
            value = textFieldValueState,
            shape = MaterialTheme.shapes.textField.removeBottomCorner(),
            keyboardOptions = KeyboardOptions(
                capitalization = KeyboardCapitalization.Sentences,
                autoCorrectEnabled = true
            ),
            trailingIcon = {
                TextFieldClearButton(show = visit.showClearSubject) {
                    onEvent(
                        VisitDetailViewModel.UiEvent.ClearSubjectClicked(visit = visit)
                    )
                }
                NextVisitSuggestionButton(
                    show = visit.showNextVisitSuggestion,
                    onClick = {
                        onEvent(
                            VisitDetailViewModel.UiEvent.NextVisitSuggestionClicked(
                                visit
                            )
                        )
                    }
                )
            },
            label = {
                Text(text = stringResource(id = R.string.visit_subject))
            },
            colors = EditableTextFieldColors,
            visualTransformation = markdownTransformation,
            onValueChange = { value ->
                val result = interceptMarkdownLinkEdit(textFieldValueState, value)

                // Update local state immediately for smooth typing
                textFieldValueState = result.value

                result.clickedUrl?.let { url -> context.launchUrl(url) }

                // Send to ViewModel
                onEvent(
                    VisitDetailViewModel.UiEvent.VisitSubjectChanged(
                        visit = visit,
                        value = result.value.text,
                        caretPosition = result.value.selection.start
                    )
                )
            })
        PreviewCompatDropdownMenu(
            modifier = Modifier
                .heightIn(max = 300.dp)
                .fillParentMaxWidth(),
            expanded = visit.isConversationListExpanded,
            properties = PopupProperties(focusable = false),
            onDismissRequest = {
                onEvent(VisitDetailViewModel.UiEvent.ConversationListDismissed(visit))
            }) {
            Text(
                modifier = Modifier.padding(horizontalFieldPadding),
                text = stringResource(id = R.string.conversations)
            )
            HorizontalDivider()
            conversationList.map { conversation ->
                if (conversation.show) {
                    DropdownMenuItem(
                        contentPadding = PaddingValues(
                            vertical = verticalFieldPadding,
                            horizontal = horizontalFieldPadding
                        ),
                        text = { Text(text = conversation.question) },
                        onClick = {
                            onEvent(
                                VisitDetailViewModel.UiEvent.ConversationSelected(
                                    visit = visit,
                                    conversation = conversation,
                                    caretPosition = textFieldValueState.selection.start
                                )
                            )
                        })
                }
            }
        }
    }
}

/**
 * Tells a time settled with the householder, which has to be kept, from one the user just planned.
 * It turns red when an agreed visit is overdue.
 */
@Composable
private fun VisitAgreedRow(
    visit: VisitDetailViewModel.VisitState,
    householderName: String,
    isOverdue: Boolean,
    onEvent: (VisitDetailViewModel.UiEvent) -> Unit
) {
    val containerColor = when {
        visit.isAgreed && isOverdue -> MaterialTheme.colorScheme.errorContainer
        visit.isAgreed -> MaterialTheme.colorScheme.primaryContainer
        else -> MaterialTheme.colorScheme.surfaceContainer
    }
    val titleColor = when {
        visit.isAgreed && isOverdue -> MaterialTheme.colorScheme.onErrorContainer
        visit.isAgreed -> MaterialTheme.colorScheme.onPrimaryContainer
        else -> MaterialTheme.colorScheme.onSurface
    }
    val supportingColor = when {
        visit.isAgreed && isOverdue -> MaterialTheme.colorScheme.onErrorContainer
        visit.isAgreed -> MaterialTheme.colorScheme.onPrimaryContainer
        else -> MaterialTheme.colorScheme.onSurfaceVariant
    }
    val switchColors = if (isOverdue) {
        SwitchDefaults.colors(
            checkedTrackColor = MaterialTheme.colorScheme.error,
            checkedThumbColor = MaterialTheme.colorScheme.onError
        )
    } else {
        SwitchDefaults.colors()
    }
    val supportingText = when {
        // Nobody is waiting for a visit that already happened.
        visit.isDone -> null
        visit.isAgreed -> householderExpectingYou(householderName, isOverdue)
        else -> stringResource(R.string.visit_not_agreed_hint)
    }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = TextFieldDefaults.MinHeight)
            .background(containerColor)
            .toggleable(
                value = visit.isAgreed,
                role = Role.Switch,
                onValueChange = { value ->
                    onEvent(VisitDetailViewModel.UiEvent.VisitAgreedChanged(visit, value))
                }
            )
            .padding(horizontal = 16.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Icon(
            imageVector = Icons.Rounded.Handshake,
            contentDescription = null,
            tint = supportingColor
        )
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = stringResource(R.string.visit_agreed),
                color = titleColor,
                fontWeight = if (visit.isAgreed) FontWeight.Bold else null
            )
            if (supportingText != null) {
                Text(
                    text = supportingText,
                    color = supportingColor,
                    style = MaterialTheme.typography.bodyMedium
                )
            }
        }
        Switch(checked = visit.isAgreed, onCheckedChange = null, colors = switchColors)
    }
}

@Composable
private fun LazyItemScope.VisitTypeDropdownList(
    modifier: Modifier,
    visit: VisitDetailViewModel.VisitState,
    visitTypeList: List<VisitDetailViewModel.VisitTypeState>,
    onEvent: (VisitDetailViewModel.UiEvent) -> Unit
) {
    Column(modifier = modifier) {
        TextField(
            modifier = Modifier
                .fillMaxWidth()
                .clickable {
                    onEvent(VisitDetailViewModel.UiEvent.VisitTypeClicked(visit))
                },
            value = stringResource(resource = visit.visitType.description),
            onValueChange = {},
            readOnly = true,
            enabled = false,
            colors = ReadOnlyTextFieldColors,
            trailingIcon = {
                Icon(
                    imageVector = Icons.Rounded.ArrowDropDown,
                    contentDescription = stringResource(
                        id = R.string.expand_visit_type_list
                    )
                )
            }
        )
        PreviewCompatDropdownMenu(
            modifier = Modifier
                .heightIn(max = 300.dp)
                .fillParentMaxWidth(),
            expanded = visit.isVisitTypeListExpanded,
            properties = PopupProperties(focusable = false),
            onDismissRequest = {
                onEvent(VisitDetailViewModel.UiEvent.VisitTypeListDismissed(visit))
            }) {
            Text(
                modifier = Modifier.padding(horizontalFieldPadding),
                text = stringResource(id = R.string.visit_type)
            )
            HorizontalDivider()
            visitTypeList.map { visitType ->
                DropdownMenuItem(
                    contentPadding = PaddingValues(
                        vertical = verticalFieldPadding,
                        horizontal = horizontalFieldPadding
                    ),
                    text = { Text(text = stringResource(resource = visitType.description)) },
                    onClick = {
                        onEvent(
                            VisitDetailViewModel.UiEvent.VisitTypeSelected(
                                visit,
                                visitType
                            )
                        )
                    })
            }
        }
    }
}

@Composable
private fun StateHandler(
    uiState: VisitDetailViewModel.UiState,
    onNavigateUp: () -> Unit,
    onEvent: (VisitDetailViewModel.UiEvent) -> Unit
) {
    when (val eventState = uiState.eventState) {
        is VisitDetailViewModel.UiEventState.SaveSucceeded,
        is VisitDetailViewModel.UiEventState.Deleted -> {
            LaunchedEffect(eventState) {
                onNavigateUp()
            }
        }

        is VisitDetailViewModel.UiEventState.Idle,
        is VisitDetailViewModel.UiEventState.Saving,
        is VisitDetailViewModel.UiEventState.Deleting,
        is VisitDetailViewModel.UiEventState.ValidationError -> {
        }

        is VisitDetailViewModel.UiEventState.VisitDateExpanded -> {
            DateTimePicker(
                dateTime = eventState.visit.date,
                onDateSelected = { dateTime ->
                    onEvent(
                        VisitDetailViewModel.UiEvent.VisitDateAccepted(
                            eventState.visit,
                            dateTime
                        )
                    )
                }, onDismiss = {
                    onEvent(VisitDetailViewModel.UiEvent.VisitDateDismissed)
                }
            )
        }

        is VisitDetailViewModel.UiEventState.NextVisitSuggestionShowing -> {
            AlertDialog(
                onDismissRequest = {
                    onEvent(VisitDetailViewModel.UiEvent.NextVisitSuggestionDismissed)
                },
                title = {
                    Text(text = stringResource(id = R.string.next_visit_suggestion))
                },
                text = {
                    Text(text = eventState.visit.nextConversationSuggestion?.question ?: "")
                },
                confirmButton = {
                    TextButton(
                        onClick = {
                            onEvent(
                                VisitDetailViewModel.UiEvent.NextVisitSuggestionAccepted(
                                    eventState.visit
                                )
                            )
                        }
                    ) {
                        Text(stringResource(id = R.string.add_visit))
                    }
                },
                dismissButton = {
                    TextButton(
                        onClick = {
                            onEvent(VisitDetailViewModel.UiEvent.NextVisitSuggestionDismissed)
                        }
                    ) {
                        Text(stringResource(id = R.string.cancel))
                    }
                }
            )
        }

        is VisitDetailViewModel.UiEventState.DeleteConfirmation -> {
            DeleteMessage(onEvent)
        }

        is VisitDetailViewModel.UiEventState.UndoChangesConfirmation -> {
            DiscardChangesConfirmation(onEvent)
        }

        is VisitDetailViewModel.UiEventState.NoAddressFound -> {
            AddressMessageSnackbar(
                modifier = Modifier.snackbarPadding(),
                message = stringResource(R.string.houlseholder_no_address_found),
                onSnackbarDismissed = {
                    onEvent(VisitDetailViewModel.UiEvent.SnackbarDismissed)
                }
            )
        }

        is VisitDetailViewModel.UiEventState.AddressLookupDisabled -> {
            AddressMessageSnackbar(
                modifier = Modifier.snackbarPadding(),
                message = stringResource(R.string.address_lookup_disabled_message),
                onSnackbarDismissed = {
                    onEvent(VisitDetailViewModel.UiEvent.SnackbarDismissed)
                }
            )
        }

        is VisitDetailViewModel.UiEventState.CopiedToClipboard -> {
            CopiedToClipboardSnackbar(
                modifier = Modifier.snackbarPadding(),
                onSnackbarDismissed = {
                    onEvent(VisitDetailViewModel.UiEvent.SnackbarDismissed)
                }
            )
        }
    }
}

@Composable
private fun DeleteMessage(onEvent: (VisitDetailViewModel.UiEvent) -> Unit) {
    AlertDialog(
        onDismissRequest = {
            onEvent(VisitDetailViewModel.UiEvent.DeleteDismissed)
        },
        title = {
            Text(text = stringResource(id = R.string.delete_title))
        },
        text = {
            Text(text = stringResource(id = R.string.would_you_like_to_delete_this))
        },
        confirmButton = {
            TextButton(
                onClick = {
                    onEvent(VisitDetailViewModel.UiEvent.DeleteAccepted)
                }
            ) {
                Text(stringResource(id = R.string.confirm))
            }
        },
        dismissButton = {
            TextButton(
                onClick = {
                    onEvent(VisitDetailViewModel.UiEvent.DeleteDismissed)
                }
            ) {
                Text(stringResource(id = R.string.cancel))
            }
        }
    )
}

@Composable
private fun AddressMessageSnackbar(
    modifier: Modifier,
    message: String,
    onSnackbarDismissed: () -> Unit
) {
    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.BottomCenter) {
        Snackbar(
            modifier = modifier,
            containerColor = MaterialTheme.colorScheme.secondaryContainer,
            dismissAction = {
                IconButton(onClick = onSnackbarDismissed) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = stringResource(R.string.close_icon_content_description),
                        tint = MaterialTheme.colorScheme.onSurface
                    )
                }
            }) {
            Text(
                text = message,
                color = MaterialTheme.colorScheme.onSecondaryContainer
            )
        }
    }
}

/**
 * One-time nudge telling the user visits can be mirrored to the device calendar. Both actions
 * retire the message: "learn more" hands off to the settings screen where the feature is enabled.
 */
@Composable
private fun AddVisitToCalendarSnackbar(
    modifier: Modifier,
    onLearnMore: () -> Unit,
    onDismiss: () -> Unit
) {
    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.BottomCenter) {
        Snackbar(
            modifier = modifier,
            containerColor = MaterialTheme.colorScheme.secondaryContainer,
            action = {
                TextButton(onClick = onLearnMore) {
                    Text(
                        text = stringResource(R.string.learn_more),
                        color = MaterialTheme.colorScheme.onSecondaryContainer
                    )
                }
            },
            dismissAction = {
                IconButton(onClick = onDismiss) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = stringResource(R.string.close_icon_content_description),
                        tint = MaterialTheme.colorScheme.onSurface
                    )
                }
            }) {
            Text(
                text = stringResource(R.string.add_visit_to_calendar_message),
                color = MaterialTheme.colorScheme.onSecondaryContainer
            )
        }
    }
}

@Composable
private fun CopiedToClipboardSnackbar(
    modifier: Modifier,
    onSnackbarDismissed: () -> Unit
) {
    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.BottomCenter) {
        Snackbar(
            modifier = modifier,
            containerColor = MaterialTheme.colorScheme.secondaryContainer,
            dismissAction = {
                IconButton(onClick = onSnackbarDismissed) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = stringResource(R.string.close_icon_content_description),
                        tint = MaterialTheme.colorScheme.onSurface
                    )
                }
            }) {
            Text(
                text = stringResource(R.string.copied_to_clipboard),
                color = MaterialTheme.colorScheme.onSecondaryContainer
            )
        }
    }
}

@Composable
private fun NextVisitSuggestionButton(show: Boolean, onClick: () -> Unit) {
    AnimatedVisibility(show) {
        IconButton(
            onClick = onClick
        ) {
            Icon(
                imageVector = Icons.Outlined.Info,
                contentDescription = stringResource(id = R.string.conversation_suggestion)
            )
        }
    }
}

@Composable
private fun visitDetailSubtitleString(showSubtitle: Boolean): String? {
    return if (showSubtitle) {
        stringResource(R.string.draft)
    } else {
        null
    }
}

@VisibleForTesting
@PreviewPhone
@Composable
internal fun VisitDetailScreenPreview(
    @PreviewParameter(VisitDetailPreviewConfigProvider::class) config: VisitDetailPreviewConfig
) {
    VisitasTheme {
        PreviewOverlayHost {
            AppScaffold(
                uiState = config.mainActivityUiState,
                currentDestination = AppDestination.VisitDetail(),
                onEvent = {},
                onNavigateToTab = {},
                onNavigate = {},
                topNavigationActions = visitDetailTopNavigationActions(onNavigateUp = {}),
                topBarActions = visitDetailTopBarActions(onEvent = {}),
                detailFooterActions = visitDetailFooterActions(
                    shouldEnableDiscardButton = config.uiState.hasDrafts,
                    onEvent = {},
                ),
                floatingActionButtonActions = visitDetailFloatingActionButtonActions(onEvent = {}),
                subtitle = visitDetailSubtitleString(showSubtitle = config.uiState.hasDrafts)
            ) {
                VisitDetailScreenContent(
                    householderId = config.householderId,
                    uiState = config.uiState,
                    appScaffoldState = remember { AppScaffoldState() }, // TODO: config.appScaffoldState
                    onEvent = {},
                    onNavigateUp = {},
                    onNavigateToSettings = {},
                )
            }
        }
    }
}
