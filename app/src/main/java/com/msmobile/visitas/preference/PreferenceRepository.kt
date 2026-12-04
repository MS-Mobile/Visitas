package com.msmobile.visitas.preference

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/**
 * The single preference row. Provided as a singleton so every writer shares [writeLock]: the row is
 * always saved whole, so an unserialized read-modify-write would overwrite a field another writer
 * changed in between.
 */
class PreferenceRepository(private val preferenceDao: PreferenceDao) {
    private val writeLock = Mutex()

    suspend fun get(): Preference {
        return preferenceDao.getPreference() ?: defaultPreference()
    }

    /** The preference row as it changes; the default until a row is first saved. */
    fun observe(): Flow<Preference> {
        return preferenceDao.observePreference().map { it ?: defaultPreference() }
    }

    /** Saves [transform] applied to the current row, serialized with every other update. */
    suspend fun update(transform: (Preference) -> Preference) {
        writeLock.withLock {
            preferenceDao.save(transform(get()))
        }
    }
}
