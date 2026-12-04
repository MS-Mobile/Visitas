package com.msmobile.visitas.settings

import androidx.compose.runtime.Composable
import androidx.compose.ui.tooling.preview.PreviewParameter
import com.android.tools.screenshot.PreviewTest
import com.msmobile.visitas.ui.theme.PreviewPhone

class SettingsScreenshotTest {

    @PreviewTest
    @PreviewPhone
    @Composable
    internal fun SettingsScreenPreviewTest(
        @PreviewParameter(SettingsPreviewConfigProvider::class)
        config: SettingsPreviewConfig<SettingsViewModel.UiState>
    ) {
        SettingsScreenPreview(config)
    }

    @PreviewTest
    @PreviewPhone
    @Composable
    internal fun PrivacySettingsScreenPreviewTest(
        @PreviewParameter(PrivacySettingsPreviewConfigProvider::class)
        config: SettingsPreviewConfig<PrivacySettingsViewModel.UiState>
    ) {
        PrivacySettingsScreenPreview(config)
    }

    @PreviewTest
    @PreviewPhone
    @Composable
    internal fun DeleteAllDataScreenPreviewTest(
        @PreviewParameter(DeleteAllDataPreviewConfigProvider::class)
        config: SettingsPreviewConfig<DeleteAllDataViewModel.UiState>
    ) {
        DeleteAllDataScreenPreview(config)
    }

    @PreviewTest
    @PreviewPhone
    @Composable
    internal fun BackupSettingsScreenPreviewTest(
        @PreviewParameter(BackupSettingsPreviewConfigProvider::class)
        config: SettingsPreviewConfig<BackupSettingsViewModel.UiState>
    ) {
        BackupSettingsScreenPreview(config)
    }

    @PreviewTest
    @PreviewPhone
    @Composable
    internal fun MapSettingsScreenPreviewTest(
        @PreviewParameter(MapSettingsPreviewConfigProvider::class)
        config: SettingsPreviewConfig<MapSettingsViewModel.UiState>
    ) {
        MapSettingsScreenPreview(config)
    }

    @PreviewTest
    @PreviewPhone
    @Composable
    internal fun CalendarSettingsScreenPreviewTest(
        @PreviewParameter(CalendarSettingsPreviewConfigProvider::class)
        config: SettingsPreviewConfig<CalendarSettingsViewModel.UiState>
    ) {
        CalendarSettingsScreenPreview(config)
    }
}
