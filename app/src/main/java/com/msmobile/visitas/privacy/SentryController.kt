package com.msmobile.visitas.privacy

import android.content.Context
import com.msmobile.visitas.BuildConfig
import io.sentry.Sentry
import io.sentry.android.core.SentryAndroid

/** Starts and stops the Sentry SDK. An interface so [CrashReportingManager] can be tested without it. */
interface SentryController {
    fun start()
    fun stop()
}

class AndroidSentryController(private val context: Context) : SentryController {
    override fun start() {
        val dsn = BuildConfig.SENTRY_DSN
        if (dsn.isBlank() || Sentry.isEnabled()) return

        SentryAndroid.init(context) { options ->
            options.dsn = dsn
            options.environment = BuildConfig.BUILD_TYPE
            options.tracesSampleRate = if (BuildConfig.DEBUG) 1.0 else 0.2
            options.profileSessionSampleRate = if (BuildConfig.DEBUG) 1.0 else 0.1
            // Householder names, addresses, notes and the visits map are on screen most of the time.
            // Nothing that captures the screen may be sent, so they never leave the device.
            options.sessionReplay.sessionSampleRate = 0.0
            options.sessionReplay.onErrorSampleRate = 0.0
            options.isAttachScreenshot = false
            options.isAttachViewHierarchy = false
            options.logs.isEnabled = true
            options.isDebug = BuildConfig.DEBUG
        }
    }

    override fun stop() {
        if (Sentry.isEnabled()) Sentry.close()
    }
}
