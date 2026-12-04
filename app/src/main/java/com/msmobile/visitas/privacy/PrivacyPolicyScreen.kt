package com.msmobile.visitas.privacy

import androidx.annotation.StringRes
import androidx.annotation.VisibleForTesting
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.msmobile.visitas.AppScaffold
import com.msmobile.visitas.MainActivityViewModel
import com.msmobile.visitas.R
import com.msmobile.visitas.navigation.AppDestination
import com.msmobile.visitas.ui.theme.PreviewPhone
import com.msmobile.visitas.ui.theme.VisitasTheme
import com.msmobile.visitas.util.IntentState
import com.msmobile.visitas.util.borderPadding
import com.msmobile.visitas.util.cardInnerPadding
import com.msmobile.visitas.util.scaffold.AppScaffoldState
import com.msmobile.visitas.util.scaffold.topNavigationActions

private data class PolicySection(@StringRes val heading: Int, @StringRes val body: Int)

private val POLICY_SECTIONS = listOf(
    PolicySection(R.string.privacy_policy_who_heading, R.string.privacy_policy_who_body),
    PolicySection(R.string.privacy_policy_stays_heading, R.string.privacy_policy_stays_body),
    PolicySection(R.string.privacy_policy_location_heading, R.string.privacy_policy_location_body),
    PolicySection(R.string.privacy_policy_leaves_heading, R.string.privacy_policy_leaves_body),
    PolicySection(R.string.privacy_policy_controls_heading, R.string.privacy_policy_controls_body),
    PolicySection(R.string.privacy_policy_people_heading, R.string.privacy_policy_people_body),
    PolicySection(R.string.privacy_policy_rights_heading, R.string.privacy_policy_rights_body),
    PolicySection(R.string.privacy_policy_changes_heading, R.string.privacy_policy_changes_body)
)

@Composable
fun PrivacyPolicyScreen(
    onNavigateUp: () -> Unit,
    appScaffoldState: AppScaffoldState
) {
    val topNavigationActions = topNavigationActions(onNavigateUp = onNavigateUp)
    val chromeOwner = remember { Any() }
    DisposableEffect(Unit) {
        appScaffoldState.setUiState(
            owner = chromeOwner,
            uiState = AppScaffoldState.UiState(topNavigationActions = topNavigationActions)
        )
        onDispose { appScaffoldState.clearUiState(chromeOwner) }
    }
    PrivacyPolicyContent()
}

@Composable
private fun PrivacyPolicyContent() {
    val contactEmail = stringResource(R.string.privacy_contact_email)
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = borderPadding + cardInnerPadding)
    ) {
        Text(
            modifier = Modifier.padding(top = 16.dp),
            text = stringResource(R.string.privacy_policy_last_updated),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        POLICY_SECTIONS.forEach { section ->
            Text(
                modifier = Modifier
                    .padding(top = 24.dp, bottom = 8.dp)
                    .semantics { heading() },
                text = stringResource(section.heading),
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.primary
            )
            // Bodies without a placeholder ignore the extra argument.
            Text(
                text = stringResource(section.body, contactEmail),
                style = MaterialTheme.typography.bodyLarge
            )
        }
        Spacer(modifier = Modifier.navigationBarsPadding().height(24.dp))
    }
}

@VisibleForTesting
@PreviewPhone
@Composable
internal fun PrivacyPolicyScreenPreview() {
    VisitasTheme {
        AppScaffold(
            uiState = MainActivityViewModel.UiState(
                intentState = IntentState.None,
                eventState = MainActivityViewModel.UiEventState.Idle
            ),
            currentDestination = AppDestination.PrivacyPolicy,
            onEvent = {},
            onNavigateToTab = {},
            onNavigate = {},
            topNavigationActions = topNavigationActions(onNavigateUp = {})
        ) {
            PrivacyPolicyContent()
        }
    }
}
