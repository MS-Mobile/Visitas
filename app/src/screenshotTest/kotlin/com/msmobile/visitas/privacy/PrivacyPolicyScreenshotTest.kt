package com.msmobile.visitas.privacy

import androidx.compose.runtime.Composable
import com.android.tools.screenshot.PreviewTest
import com.msmobile.visitas.ui.theme.PreviewPhone

class PrivacyPolicyScreenshotTest {

    @PreviewTest
    @PreviewPhone
    @Composable
    internal fun PrivacyPolicyScreenPreviewTest() {
        PrivacyPolicyScreenPreview()
    }
}
