package com.msmobile.visitas.visit

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Snackbar
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import com.msmobile.visitas.R
import com.msmobile.visitas.util.snackbarPadding
import kotlinx.coroutines.delay

// Matches SnackbarDuration.Long, which the snackbar would get from a SnackbarHostState.
private const val RESCHEDULED_NOTICE_MILLIS = 10_000L

/**
 * Reminds the user to tell the householder that a visit they had agreed on was moved. Shared by the
 * visit list and the visit detail, the two places a visit can be moved from.
 */
@Composable
internal fun RescheduledNoticeSnackbar(onDismiss: () -> Unit) {
    val currentOnDismiss by rememberUpdatedState(onDismiss)
    LaunchedEffect(Unit) {
        delay(RESCHEDULED_NOTICE_MILLIS)
        currentOnDismiss()
    }
    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.BottomCenter) {
        Snackbar(
            modifier = Modifier.snackbarPadding(),
            containerColor = MaterialTheme.colorScheme.secondaryContainer,
            dismissAction = {
                IconButton(onClick = onDismiss) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = stringResource(R.string.close_icon_content_description),
                        tint = MaterialTheme.colorScheme.onSurface
                    )
                }
            }
        ) {
            Text(
                text = stringResource(R.string.agreed_visit_rescheduled_notice),
                color = MaterialTheme.colorScheme.onSecondaryContainer
            )
        }
    }
}

/**
 * "Joseph is expecting you", or "was" once the agreed date has passed. Leaves the name out while the
 * householder has none.
 */
@Composable
internal fun householderExpectingYou(householderName: String, isOverdue: Boolean): String {
    return when {
        householderName.isBlank() && isOverdue ->
            stringResource(R.string.unnamed_householder_was_expecting_you)

        householderName.isBlank() -> stringResource(R.string.unnamed_householder_expecting_you)
        isOverdue -> stringResource(R.string.householder_was_expecting_you, householderName)
        else -> stringResource(R.string.householder_expecting_you, householderName)
    }
}
