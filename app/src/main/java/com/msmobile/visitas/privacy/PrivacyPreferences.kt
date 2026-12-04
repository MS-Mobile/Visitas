package com.msmobile.visitas.privacy

import com.msmobile.visitas.preference.Preference
import com.msmobile.visitas.preference.PreferenceRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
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
    private val writeLock = Mutex()

    val settings: Flow<PrivacySettings> = preferenceRepository.observe()
        .map { it.privacySettings }
        .distinctUntilChanged()

    suspend fun get(): PrivacySettings = preferenceRepository.get().privacySettings

    suspend fun setCrashReportingEnabled(enabled: Boolean) = update { copy(crashReportingEnabled = enabled) }

    suspend fun setAddressLookupEnabled(enabled: Boolean) = update { copy(addressLookupEnabled = enabled) }

    suspend fun setOnlineMapEnabled(enabled: Boolean) = update { copy(onlineMapEnabled = enabled) }

    suspend fun markPrivacyNoticeSeen() = update { copy(hasSeenPrivacyNotice = true) }

    private suspend fun update(change: Preference.() -> Preference) {
        writeLock.withLock {
            preferenceRepository.save(preferenceRepository.get().change())
        }
    }

    private val Preference.privacySettings: PrivacySettings
        // A switch the user never chose behaves as on.
        get() = PrivacySettings(
            crashReportingEnabled = crashReportingEnabled ?: true,
            addressLookupEnabled = addressLookupEnabled ?: true,
            onlineMapEnabled = onlineMapEnabled ?: true,
            hasSeenPrivacyNotice = hasSeenPrivacyNotice
        )
}
