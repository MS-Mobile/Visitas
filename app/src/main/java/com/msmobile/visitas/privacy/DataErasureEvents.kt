package com.msmobile.visitas.privacy

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Tells the app that Delete all data has erased everything, wherever the user is by then: screens
 * still open on a deleted visit or conversation must close, or saving them would write the rows back.
 *
 * A counter rather than an event stream, so an erasure that happens while nobody is collecting (the
 * app in the background, Settings already closed) is still seen by the next collector.
 */
@Singleton
class DataErasureEvents @Inject constructor() {
    private val _generation = MutableStateFlow(0)

    /** How many times all data has been erased since the process started. */
    val generation: StateFlow<Int> = _generation.asStateFlow()

    fun allDataErased() {
        _generation.update { it + 1 }
    }
}
