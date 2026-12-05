package com.msmobile.visitas.util.scaffold

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Stable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.navigation3.runtime.NavEntry
import androidx.navigation3.runtime.NavEntryDecorator
import androidx.navigation3.runtime.NavKey

/**
 * The [AppScaffoldState] of the back-stack entry being composed, provided by
 * [AppScaffoldStateHolder.entryDecorator]. Entry content passes it to its screen.
 */
val LocalAppScaffoldState = staticCompositionLocalOf<AppScaffoldState> {
    error("No AppScaffoldState: decorate the entries with AppScaffoldStateHolder.entryDecorator")
}

/**
 * Keeps one [AppScaffoldState] per back-stack entry of one back stack, so the app-level
 * `AppScaffold` shows the chrome of the entry on top of the stack rather than that of whichever
 * screen composed last (during the predictive back gesture the screen underneath composes too).
 *
 * The state's lifetime is the entry's, managed by Navigation 3 through [entryDecorator], like the
 * entry's ViewModels: it is created when the entry is first composed (or first read by the scaffold)
 * and removed only once the entry has left the back stack **and** its content has left composition.
 * So a screen popped and pushed again before its exit animation ends is reused together with the
 * chrome it already published, and a popped screen keeps its chrome until it is gone.
 *
 * Use one holder per back stack: entries are told apart by [NavEntry.contentKey], which is derived
 * from the key, so two tabs holding the same key (e.g. `Settings`) would otherwise share a state.
 */
@Stable
class AppScaffoldStateHolder {
    private val states = HashMap<Any, AppScaffoldState>()

    /** The chrome state of the entry with [contentKey]: the one its screen publishes to. */
    fun stateFor(contentKey: Any): AppScaffoldState {
        return states.getOrPut(contentKey) { AppScaffoldState() }
    }

    /** Drops the state of the entry with [contentKey]; called once that entry has been popped. */
    fun remove(contentKey: Any) {
        states.remove(contentKey)
    }

    /**
     * Provides each entry's [AppScaffoldState] as [LocalAppScaffoldState] and drops it when
     * Navigation 3 pops the entry (see [NavEntryDecorator]'s `onPop` for exactly when).
     */
    val entryDecorator: NavEntryDecorator<NavKey> = NavEntryDecorator(
        onPop = { contentKey -> remove(contentKey) }
    ) { entry ->
        CompositionLocalProvider(LocalAppScaffoldState provides stateFor(entry.contentKey)) {
            entry.Content()
        }
    }
}
