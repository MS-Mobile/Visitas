package com.msmobile.visitas.util.scaffold

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

/**
 * Relays navigation chrome from the screen that owns it up to the single app-level `AppScaffold`.
 *
 * There is one Scaffold in the app, hosted by `Main`; screens are plain composables that fill its
 * content slot. A screen that needs a back arrow, app-bar actions, an overflow item, a detail
 * footer, a FAB or a subtitle publishes them here instead of nesting a Scaffold of its own.
 *
 * There is one per back-stack entry, kept by [AppScaffoldStateHolder] and handed to each screen
 * through [LocalAppScaffoldState]; the scaffold shows the top entry's. It lives exactly as long as
 * the entry, so only that entry's screen ever writes it and nothing needs clearing when the screen
 * leaves composition. Deliberately a plain holder rather than a ViewModel: it carries no logic, has
 * no injected dependencies, and need not survive configuration change, since every screen
 * re-publishes when it re-enters composition. Do not reintroduce a `UiEvent`/`onEvent` reducer
 * over it.
 *
 * Screens publish with [PublishChrome].
 */
@Stable
class AppScaffoldState {
    /** The chrome the scaffold shows while this entry is on top. Set it through [PublishChrome]. */
    var uiState: UiState by mutableStateOf(UiState())

    /**
     * The whole of a screen's chrome, published atomically. The five action lists stay distinct
     * types because each renders in a different slot — do not merge them into one generic list.
     */
    data class UiState(
        val topNavigationActions: List<TopNavigationAction> = emptyList(),
        val topBarActions: List<TopBarAction> = emptyList(),
        val topMenuActions: List<TopMenuAction> = emptyList(),
        val detailFooterActions: List<DetailFooterAction> = emptyList(),
        val floatingActionButtonActions: List<FloatingActionButtonAction> = emptyList(),
        // Optional accent-styled supporting line shown under the top bar title that any
        // screen can set (e.g. to surface a status like "Draft").
        val subtitle: String? = null,
    )
}

/**
 * Publishes a screen's chrome to [appScaffoldState] when the screen enters composition, and again
 * whenever [key] changes.
 *
 * Key it on whatever derived state the published actions close over, not on `Unit`, or the scaffold
 * keeps stale lambdas — see `VisitDetailScreen`, which keys on its "Draft" subtitle.
 *
 * Nothing is cleared when the screen leaves composition: the state belongs to the back-stack entry
 * and is dropped with it, and keeping it means a screen reused mid-transition (popped and pushed
 * again before its exit animation ends) still has its chrome.
 */
@Composable
fun PublishChrome(
    appScaffoldState: AppScaffoldState,
    key: Any? = Unit,
    uiState: () -> AppScaffoldState.UiState
) {
    DisposableEffect(appScaffoldState, key) {
        appScaffoldState.uiState = uiState()
        onDispose { }
    }
}
