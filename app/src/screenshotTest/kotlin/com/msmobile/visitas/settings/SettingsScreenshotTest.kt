package com.msmobile.visitas.settings

import androidx.compose.runtime.Composable
import androidx.compose.ui.tooling.preview.PreviewParameter
import com.android.tools.screenshot.PreviewTest
import com.msmobile.visitas.ui.theme.PreviewPhoneTall

class SettingsScreenshotTest {

    @PreviewTest
    // Tall: the settings column scrolls past a phone's height, and every section must show.
    @PreviewPhoneTall
    @Composable
    internal fun SettingsScreenPreviewTest(
        @PreviewParameter(SettingsPreviewConfigProvider::class) config: SettingsPreviewConfig
    ) {
        SettingsScreenPreview(config)
    }
}
