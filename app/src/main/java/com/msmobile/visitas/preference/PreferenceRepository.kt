package com.msmobile.visitas.preference

import com.msmobile.visitas.visit.VisitListDateFilterOption
import com.msmobile.visitas.visit.VisitListDistanceFilterOption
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

    private fun defaultPreference(): Preference = Preference(
        visitListDateFilterOption = VisitListDateFilterOption.All,
        visitListDistanceFilterOption = VisitListDistanceFilterOption.All
    )
}
