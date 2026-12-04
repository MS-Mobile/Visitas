package com.msmobile.visitas

import android.app.Application
import androidx.appfunctions.service.AppFunctionConfiguration
import com.msmobile.visitas.appfunctions.VisitAppFunctions
import com.msmobile.visitas.householder.HouseholderLocalityBackfill
import dagger.hilt.android.HiltAndroidApp
import io.sentry.android.core.SentryAndroid
import javax.inject.Inject

@HiltAndroidApp
class VisitasApp : Application(), AppFunctionConfiguration.Provider {

    @Inject lateinit var visitAppFunctions: VisitAppFunctions

    @Inject lateinit var householderLocalityBackfill: HouseholderLocalityBackfill

    override val appFunctionConfiguration: AppFunctionConfiguration
        get() = AppFunctionConfiguration.Builder()
            .addEnclosingClassFactory(VisitAppFunctions::class.java) { visitAppFunctions }
            .build()

    override fun onCreate() {
        super.onCreate()
        initSentry()
        householderLocalityBackfill.start()
    }

    private fun initSentry() {
        val dsn = BuildConfig.SENTRY_DSN
        if (dsn.isBlank()) return

        SentryAndroid.init(this) { options ->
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
}

