package com.msmobile.visitas.privacy

import com.msmobile.visitas.util.CalendarEventManager
import com.msmobile.visitas.util.Logger
import javax.inject.Inject
import kotlin.coroutines.cancellation.CancellationException

data class DataCounts(val visits: Int, val householders: Int, val conversations: Int)

class DeleteAllDataUseCase @Inject constructor(
    private val dataErasureDao: DataErasureDao,
    private val calendarEventManager: CalendarEventManager,
    private val logger: Logger
) {
    suspend fun counts(): DataCounts = DataCounts(
        visits = dataErasureDao.countVisits(),
        householders = dataErasureDao.countHouseholders(),
        conversations = dataErasureDao.countConversations()
    )

    /**
     * Removes the calendar events the app created, then every visit, householder and conversation.
     * A calendar event that cannot be removed is logged and skipped; a database failure deletes
     * nothing and is returned as a failure.
     */
    suspend operator fun invoke(): Result<Unit> {
        return try {
            if (calendarEventManager.hasCalendarPermission()) {
                dataErasureDao.listCalendarEventIds().forEach { eventId ->
                    if (!calendarEventManager.deleteEvent(eventId)) {
                        logger.error(TAG, "Calendar event was not deleted")
                    }
                }
            }
            dataErasureDao.deleteAll()
            Result.success(Unit)
        } catch (error: Exception) {
            if (error is CancellationException) throw error
            logger.error(TAG, "Failed to delete all data", error)
            Result.failure(error)
        }
    }

    private companion object {
        const val TAG = "DeleteAllDataUseCase"
    }
}
