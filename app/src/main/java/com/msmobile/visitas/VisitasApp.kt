package com.msmobile.visitas

import android.app.Application
import androidx.appfunctions.service.AppFunctionConfiguration
import com.msmobile.visitas.appfunctions.VisitAppFunctions
import com.msmobile.visitas.householder.HouseholderLocalityBackfill
import com.msmobile.visitas.privacy.CrashReportingManager
import dagger.hilt.android.HiltAndroidApp
import javax.inject.Inject

@HiltAndroidApp
class VisitasApp : Application(), AppFunctionConfiguration.Provider {

    @Inject lateinit var visitAppFunctions: VisitAppFunctions

    @Inject lateinit var householderLocalityBackfill: HouseholderLocalityBackfill

    @Inject lateinit var crashReportingManager: CrashReportingManager

    override val appFunctionConfiguration: AppFunctionConfiguration
        get() = AppFunctionConfiguration.Builder()
            .addEnclosingClassFactory(VisitAppFunctions::class.java) { visitAppFunctions }
            .build()

    override fun onCreate() {
        super.onCreate()
        // First, before anything opens the database: a crash in a Room migration must be reported.
        crashReportingManager.start()
        householderLocalityBackfill.start()
    }
}
