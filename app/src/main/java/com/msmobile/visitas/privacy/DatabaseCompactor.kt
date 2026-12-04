package com.msmobile.visitas.privacy

import com.msmobile.visitas.VisitasDatabase
import com.msmobile.visitas.util.DispatcherProvider
import kotlinx.coroutines.withContext
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Rewrites the database files so deleted rows no longer linger in free pages or in the write-ahead
 * log, where a file-level copy of the app's data could still read them.
 */
@Singleton
class DatabaseCompactor @Inject constructor(
    private val database: VisitasDatabase,
    private val dispatcherProvider: DispatcherProvider
) {
    /**
     * Must run outside any transaction (VACUUM cannot run inside one). The order matters in WAL
     * mode: VACUUM writes the rebuilt pages to the log, so the database file only loses the old
     * pages at the checkpoint after it, and that TRUNCATE checkpoint also empties the log.
     */
    suspend fun compact() {
        withContext(dispatcherProvider.io) {
            val db = database.openHelper.writableDatabase
            // PRAGMA wal_checkpoint returns a row, which execSQL rejects; reading it runs the pragma.
            db.query(CHECKPOINT).use { it.moveToFirst() }
            db.execSQL("VACUUM")
            db.query(CHECKPOINT).use { it.moveToFirst() }
        }
    }

    private companion object {
        const val CHECKPOINT = "PRAGMA wal_checkpoint(TRUNCATE)"
    }
}
