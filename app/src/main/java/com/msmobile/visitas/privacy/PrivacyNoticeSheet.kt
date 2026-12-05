package com.msmobile.visitas.privacy

import androidx.annotation.VisibleForTesting
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.navigation3.runtime.NavKey
import com.msmobile.visitas.R
import com.msmobile.visitas.navigation.AppDestination
import com.msmobile.visitas.ui.theme.PreviewPhone
import com.msmobile.visitas.ui.theme.VisitasTheme
import com.msmobile.visitas.ui.views.PreviewCompatModalSheet
import com.msmobile.visitas.ui.views.PreviewOverlayHost

/**
 * One-time explanation of what stays on the phone and what doesn't. Every way of closing it —
 * a button, swipe-down or back — counts as seen.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PrivacyNoticeSheet(
    onDismiss: () -> Unit,
    onOpenPrivacySettings: () -> Unit,
    onReadPrivacyPolicy: () -> Unit
) {
    // PreviewCompatModalSheet, not ModalBottomSheet: the real sheet's window isn't painted in
    // previews/screenshots.
    PreviewCompatModalSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ) {
        PrivacyNoticeContent(
            onDismiss = onDismiss,
            onOpenPrivacySettings = onOpenPrivacySettings,
            onReadPrivacyPolicy = onReadPrivacyPolicy
        )
    }
}

@Composable
private fun PrivacyNoticeContent(
    onDismiss: () -> Unit,
    onOpenPrivacySettings: () -> Unit,
    onReadPrivacyPolicy: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 24.dp)
            .navigationBarsPadding()
    ) {
        Text(
            modifier = Modifier.semantics { heading() },
            text = stringResource(R.string.privacy_notice_title),
            style = MaterialTheme.typography.headlineSmall
        )
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = stringResource(R.string.privacy_notice_subtitle),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(modifier = Modifier.height(16.dp))
        listOf(
            R.string.privacy_notice_point_storage,
            R.string.privacy_notice_point_services,
            R.string.privacy_notice_point_controls
        ).forEach { point ->
            Text(
                modifier = Modifier.padding(bottom = 8.dp),
                text = "• " + stringResource(point),
                style = MaterialTheme.typography.bodyLarge
            )
        }
        Spacer(modifier = Modifier.height(16.dp))
        Button(modifier = Modifier.fillMaxWidth(), onClick = onDismiss) {
            Text(text = stringResource(R.string.privacy_notice_got_it))
        }
        OutlinedButton(modifier = Modifier.fillMaxWidth(), onClick = onOpenPrivacySettings) {
            Text(text = stringResource(R.string.privacy_notice_open_settings))
        }
        TextButton(modifier = Modifier.fillMaxWidth(), onClick = onReadPrivacyPolicy) {
            Text(text = stringResource(R.string.privacy_notice_read_policy))
        }
        Spacer(modifier = Modifier.height(16.dp))
    }
}

/**
 * What the notice's Privacy settings button does: opens the Privacy screen over the Settings hub,
 * so Back from Privacy lands on the hub.
 *
 * A key may appear only once in a back stack (Navigation 3 keys entry state by key), so a hub
 * already in the stack is reused: the screens above it are dropped and Privacy goes on top of it.
 * Only Settings screens and the privacy policy are ever pushed above the hub.
 */
internal fun MutableList<NavKey>.openPrivacySettings() {
    val hubIndex = indexOf(AppDestination.Settings)
    if (hubIndex == -1) {
        add(AppDestination.Settings)
        add(AppDestination.SettingsPrivacy)
        return
    }
    // Keep Privacy if it is already right above the hub, so its state survives.
    val privacyIndex = hubIndex + 1
    val keepCount = if (getOrNull(privacyIndex) == AppDestination.SettingsPrivacy) {
        privacyIndex + 1
    } else {
        hubIndex + 1
    }
    while (size > keepCount) {
        removeAt(lastIndex)
    }
    if (last() != AppDestination.SettingsPrivacy) {
        add(AppDestination.SettingsPrivacy)
    }
}

@VisibleForTesting
@PreviewPhone
@Composable
internal fun PrivacyNoticeSheetPreview() {
    VisitasTheme {
        PreviewOverlayHost {
            PrivacyNoticeSheet(onDismiss = {}, onOpenPrivacySettings = {}, onReadPrivacyPolicy = {})
        }
    }
}
