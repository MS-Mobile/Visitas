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
 * Keeps Sentry running only while the user allows crash reporting. Sentry starts after the
 * preference is first read, so a crash in that first moment of startup is not reported.
 */
@Singleton
class CrashReporting @Inject constructor(
    private val privacyPreferences: PrivacyPreferences,
    private val sentryController: SentryController,
    private val dispatchers: DispatcherProvider,
    @param:ApplicationScope private val scope: CoroutineScope
) {
    fun start(): Job {
        return privacyPreferences.settings
            .map { it.crashReportingEnabled }
            .distinctUntilChanged()
            .onEach { enabled ->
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
