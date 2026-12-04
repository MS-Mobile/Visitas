package com.msmobile.visitas.privacy

import com.msmobile.visitas.preference.Preference
import com.msmobile.visitas.preference.PreferenceRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import javax.inject.Inject
import javax.inject.Singleton

data class PrivacySettings(
    val crashReportingEnabled: Boolean,
    val addressLookupEnabled: Boolean,
    val onlineMapEnabled: Boolean,
    val hasSeenPrivacyNotice: Boolean
)

/**
 * The single place the app reads and writes the user's privacy choices. Every feature that sends
 * data off the device checks it before doing so.
 */
@Singleton
class PrivacyPreferences @Inject constructor(
    private val preferenceRepository: PreferenceRepository
) {
    val settings: Flow<PrivacySettings> = preferenceRepository.observe()
        .map { it.privacySettings }
        .distinctUntilChanged()

    suspend fun get(): PrivacySettings = preferenceRepository.get().privacySettings

    suspend fun setCrashReportingEnabled(enabled: Boolean) =
        preferenceRepository.update { it.copy(crashReportingEnabled = enabled) }

    suspend fun setAddressLookupEnabled(enabled: Boolean) =
        preferenceRepository.update { it.copy(addressLookupEnabled = enabled) }

    suspend fun setOnlineMapEnabled(enabled: Boolean) =
        preferenceRepository.update { it.copy(onlineMapEnabled = enabled) }

    suspend fun markPrivacyNoticeSeen() =
        preferenceRepository.update { it.copy(hasSeenPrivacyNotice = true) }

    private val Preference.privacySettings: PrivacySettings
        // A switch the user never chose behaves as on.
        get() = PrivacySettings(
            crashReportingEnabled = crashReportingEnabled ?: true,
            addressLookupEnabled = addressLookupEnabled ?: true,
            onlineMapEnabled = onlineMapEnabled ?: true,
            hasSeenPrivacyNotice = hasSeenPrivacyNotice
        )
}
