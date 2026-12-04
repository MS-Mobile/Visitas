package com.msmobile.visitas.privacy

import com.msmobile.visitas.di.ApplicationScope
import com.msmobile.visitas.util.DispatcherProvider
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.withContext
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Keeps Sentry running only while the user allows crash reporting.
 *
 * The switch lives in the database, but opening the database runs Room's migrations, and a crash
 * there must be reported too. So [start] first reads [CrashReportingSharedPreferences], a copy
 * kept outside the database, and starts Sentry right away if it allows; then it follows the
 * database value, copying it into that copy and starting or stopping Sentry when it differs from
 * what was applied.
 */
@Singleton
class CrashReportingManager @Inject constructor(
    private val privacyPreferences: PrivacyPreferences,
    private val sentryController: SentryController,
    private val crashReportingSharedPreferences: CrashReportingSharedPreferences,
    private val dispatchers: DispatcherProvider,
    @param:ApplicationScope private val scope: CoroutineScope
) {
    /** Call on the main thread before anything touches the database. */
    fun start(): Job {
        val startedFromSharedPreferences = crashReportingSharedPreferences.isEnabled()
        if (startedFromSharedPreferences) sentryController.start()
        var applied: Boolean? = if (startedFromSharedPreferences) true else null

        return privacyPreferences.settings
            .map { it.crashReportingEnabled }
            .distinctUntilChanged()
            .onEach { enabled ->
                crashReportingSharedPreferences.setEnabled(enabled)
                if (enabled == applied) return@onEach
                applied = enabled
                if (enabled) {
                    withContext(dispatchers.main) { sentryController.start() }
                } else {
                    // Closing Sentry flushes and can block for seconds: keep it off the main thread.
                    sentryController.stop()
                }
            }
            .launchIn(scope)
    }
}
