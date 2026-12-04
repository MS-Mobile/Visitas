package com.msmobile.visitas.preference

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

class PreferenceRepository(private val preferenceDao: PreferenceDao) {
    suspend fun get(): Preference {
        return preferenceDao.getPreference() ?: defaultPreference()
    }

    /** The preference row as it changes; the default until a row is first saved. */
    fun observe(): Flow<Preference> {
        return preferenceDao.observePreference().map { it ?: defaultPreference() }
    }

    suspend fun save(preference: Preference) {
        preferenceDao.save(preference)
    }
}
