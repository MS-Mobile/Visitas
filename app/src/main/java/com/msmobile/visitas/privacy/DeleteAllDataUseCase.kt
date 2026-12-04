package com.msmobile.visitas.privacy

import com.msmobile.visitas.util.BackupHandler
import com.msmobile.visitas.util.CalendarEventManager
import com.msmobile.visitas.util.Logger
import javax.inject.Inject
import kotlin.coroutines.cancellation.CancellationException

data class DataCounts(val visits: Int, val householders: Int, val conversations: Int)

/** How a successful Delete all data went for the calendar events the app had added. */
sealed class DeleteAllDataOutcome {
    /** Everything is gone, calendar events included. */
    data object Deleted : DeleteAllDataOutcome()

    /** The data is gone, but [count] calendar events could not be removed from the calendar. */
    data class DeletedCalendarEventsLeft(val count: Int) : DeleteAllDataOutcome()
}

class DeleteAllDataUseCase @Inject constructor(
    private val dataErasureDao: DataErasureDao,
    private val calendarEventManager: CalendarEventManager,
    private val backupHandler: BackupHandler,
    private val databaseCompactor: DatabaseCompactor,
    private val dataErasureEvents: DataErasureEvents,
    private val logger: Logger
) {
    suspend fun counts(): DataCounts = DataCounts(
        visits = dataErasureDao.countVisits(),
        householders = dataErasureDao.countHouseholders(),
        conversations = dataErasureDao.countConversations()
    )

    /**
     * Deletes every visit, householder and conversation in one transaction, so a database failure
     * removes nothing and is returned as a failure. Only once that has succeeded does it remove the
     * calendar events the app added, the backup copies left in the app's cache, and the deleted
     * rows' traces in the database files. Those steps are best effort: they are logged, never turned
     * into a failure, since by then the data is already gone.
     */
    suspend operator fun invoke(): Result<DeleteAllDataOutcome> {
        val calendarEventIds = try {
            // Read first: once the rows are deleted, the ids of their events are lost.
            dataErasureDao.listCalendarEventIds().also { dataErasureDao.deleteAll() }
        } catch (error: Exception) {
            if (error is CancellationException) throw error
            logger.error(TAG, "Failed to delete all data", error)
            return Result.failure(error)
        }
        dataErasureEvents.allDataErased()
        val calendarEventsLeft = deleteCalendarEvents(calendarEventIds)
        deleteLocalBackupCopies()
        compactDatabase()
        return Result.success(
            if (calendarEventsLeft == 0) {
                DeleteAllDataOutcome.Deleted
            } else {
                DeleteAllDataOutcome.DeletedCalendarEventsLeft(calendarEventsLeft)
            }
        )
    }

    /** Returns how many of the events could not be removed. */
    private suspend fun deleteCalendarEvents(eventIds: List<Long>): Int {
        if (eventIds.isEmpty()) return 0
        if (!calendarEventManager.hasCalendarPermission()) return eventIds.size
        return eventIds.count { eventId ->
            val deleted = try {
                calendarEventManager.deleteEvent(eventId)
            } catch (error: Exception) {
                if (error is CancellationException) throw error
                logger.error(TAG, "Calendar event could not be deleted", error)
                false
            }
            !deleted
        }
    }

    private suspend fun deleteLocalBackupCopies() {
        try {
            if (!backupHandler.deleteLocalCopies()) {
                logger.error(TAG, "Some local backup copies were not deleted")
            }
        } catch (error: Exception) {
            if (error is CancellationException) throw error
            logger.error(TAG, "Failed to delete local backup copies", error)
        }
    }

    private suspend fun compactDatabase() {
        try {
            databaseCompactor.compact()
        } catch (error: Exception) {
            if (error is CancellationException) throw error
            logger.error(TAG, "Failed to compact the database after deleting all data", error)
        }
    }

    private companion object {
        const val TAG = "DeleteAllDataUseCase"
    }
}
