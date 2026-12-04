package com.msmobile.visitas.ui.theme

import android.content.res.Configuration
import androidx.compose.ui.tooling.preview.Preview

@Preview(
    name = "Foldable",
    device = "spec:parent=pixel_9_pro_fold,orientation=landscape",
    uiMode = Configuration.UI_MODE_NIGHT_NO
)
@Preview(
    name = "Foldable",
    device = "spec:parent=pixel_9_pro_fold,orientation=landscape",
    uiMode = Configuration.UI_MODE_NIGHT_YES
)
annotation class PreviewFoldable

@Preview(
    name = "Phone",
    device = "id:pixel_9",
    uiMode = Configuration.UI_MODE_NIGHT_NO
)
@Preview(
    name = "Phone",
    device = "id:pixel_9",
    uiMode = Configuration.UI_MODE_NIGHT_YES
)
annotation class PreviewPhone

/**
 * [PreviewPhone] stretched to [PREVIEW_PHONE_TALL_HEIGHT_DP], for screenshot tests of scrolling
 * screens whose content runs past a phone's height: the screenshot then shows all of it instead of
 * only the first screenful, so a change further down still alters the reference image.
 */
@Preview(
    name = "PhoneTall",
    device = "id:pixel_9",
    heightDp = PREVIEW_PHONE_TALL_HEIGHT_DP,
    uiMode = Configuration.UI_MODE_NIGHT_NO
)
@Preview(
    name = "PhoneTall",
    device = "id:pixel_9",
    heightDp = PREVIEW_PHONE_TALL_HEIGHT_DP,
    uiMode = Configuration.UI_MODE_NIGHT_YES
)
annotation class PreviewPhoneTall

const val PREVIEW_PHONE_TALL_HEIGHT_DP = 1500
