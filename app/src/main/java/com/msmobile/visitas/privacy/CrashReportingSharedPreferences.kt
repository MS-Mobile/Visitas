package com.msmobile.visitas.privacy

import android.content.SharedPreferences
import androidx.core.content.edit

/**
 * A copy of the crash reporting switch that can be read before the database opens, so Sentry can
 * start before Room runs its migrations. The database stays the source of truth:
 * [CrashReportingManager] writes every value it reads there into this copy.
 */
class CrashReportingSharedPreferences(private val preferences: SharedPreferences) {
    /** The last value written, or true if none was: a switch never chosen behaves as on. */
    fun isEnabled(): Boolean = preferences.getBoolean(KEY_CRASH_REPORTING_ENABLED, true)

    fun setEnabled(enabled: Boolean) = preferences.edit { putBoolean(KEY_CRASH_REPORTING_ENABLED, enabled) }

    private companion object {
        private const val KEY_CRASH_REPORTING_ENABLED = "crashReportingEnabled"
    }
}
