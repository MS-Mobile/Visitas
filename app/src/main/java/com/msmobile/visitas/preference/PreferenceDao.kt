package com.msmobile.visitas.preference

import androidx.room.Dao
import androidx.room.Query
import androidx.room.Upsert
import kotlinx.coroutines.flow.Flow

@Dao
interface PreferenceDao {
    @Query("SELECT * FROM preference LIMIT 1")
    suspend fun getPreference(): Preference?

    @Query("SELECT * FROM preference LIMIT 1")
    fun observePreference(): Flow<Preference?>

    @Upsert
    suspend fun save(preference: Preference)

    @Query("SELECT * FROM preference")
    suspend fun listAll(): List<Preference>
}