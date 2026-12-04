package com.msmobile.visitas.settings

import androidx.annotation.VisibleForTesting
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenu
import androidx.compose.material3.ExposedDropdownMenuAnchorType
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.PreviewParameter
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.msmobile.visitas.AppScaffold
import com.msmobile.visitas.R
import com.msmobile.visitas.navigation.AppDestination
import com.msmobile.visitas.ui.theme.PreviewPhone
import com.msmobile.visitas.ui.theme.VisitasTheme
import com.msmobile.visitas.util.scaffold.AppScaffoldState
import com.msmobile.visitas.util.scaffold.topNavigationActions
import com.msmobile.visitas.visit.VisitMapEngineOption

@Composable
fun MapSettingsScreen(
    onNavigateUp: () -> Unit,
    appScaffoldState: AppScaffoldState,
    viewModel: MapSettingsViewModel = hiltViewModel()
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val onEvent = viewModel::onEvent
    SettingsChrome(appScaffoldState = appScaffoldState, onNavigateUp = onNavigateUp)
    LaunchedEffect(Unit) {
        onEvent(MapSettingsViewModel.UiEvent.ViewCreated)
    }
    MapSettingsContent(uiState = uiState, onEvent = onEvent)
}

@Composable
private fun MapSettingsContent(
    uiState: MapSettingsViewModel.UiState,
    onEvent: (MapSettingsViewModel.UiEvent) -> Unit
) {
    SettingsSubScreenColumn {
        MapEngineDropdown(
            selectedEngine = uiState.selectedMapEngine,
            onEngineSelected = { engine ->
                onEvent(MapSettingsViewModel.UiEvent.MapEngineSelected(engine))
            }
        )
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

@VisibleForTesting
@PreviewPhone
@Composable
internal fun MapSettingsScreenPreview(
    @PreviewParameter(MapSettingsPreviewConfigProvider::class)
    config: SettingsPreviewConfig<MapSettingsViewModel.UiState>
) {
    VisitasTheme {
        AppScaffold(
            uiState = previewMainActivityUiState,
            currentDestination = AppDestination.SettingsMap,
            onEvent = {},
            onNavigateToTab = {},
            onNavigate = {},
            topNavigationActions = topNavigationActions(onNavigateUp = {})
        ) {
            MapSettingsContent(uiState = config.uiState, onEvent = {})
        }
    }
}
