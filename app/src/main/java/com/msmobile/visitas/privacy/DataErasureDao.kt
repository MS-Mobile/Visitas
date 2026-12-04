package com.msmobile.visitas.privacy

import androidx.room.Dao
import androidx.room.Query
import androidx.room.Transaction

/** A visit's calendar event, with what is needed to tell whether the event is the app's. */
data class VisitCalendarEvent(
    val calendarEventId: Long,
    val householderName: String,
    val savedHouseholderName: String?
) {
    val householderNames: Set<String>
        get() = setOfNotNull(householderName, savedHouseholderName)
}

/** Counts and erases everything the user recorded. Settings (`preference`) are never touched. */
@Dao
abstract class DataErasureDao {
    @Query("SELECT COUNT(*) FROM visit")
    abstract suspend fun countVisits(): Int

    @Query("SELECT COUNT(*) FROM householder")
    abstract suspend fun countHouseholders(): Int

    @Query("SELECT COUNT(*) FROM conversation")
    abstract suspend fun countConversations(): Int

    /**
     * Every calendar event id a visit holds, with the names its householder may have given the
     * event's title: the live name, and the last saved one while an unsaved edit is in progress.
     */
    @Query(
        """
        SELECT visit.calendarEventId AS calendarEventId,
               householder.name AS householderName,
               householder_snapshot.name AS savedHouseholderName
        FROM visit
        JOIN householder ON householder.id = visit.householderId
        LEFT JOIN householder_snapshot ON householder_snapshot.id = householder.id
        WHERE visit.calendarEventId IS NOT NULL
        """
    )
    abstract suspend fun listCalendarEvents(): List<VisitCalendarEvent>

    @Query("DELETE FROM visit_snapshot")
    protected abstract suspend fun deleteVisitSnapshots()

    @Query("DELETE FROM householder_snapshot")
    protected abstract suspend fun deleteHouseholderSnapshots()

    @Query("DELETE FROM conversation_snapshot")
    protected abstract suspend fun deleteConversationSnapshots()

    @Query("DELETE FROM visit")
    protected abstract suspend fun deleteVisits()

    @Query("DELETE FROM conversation")
    protected abstract suspend fun deleteConversations()

    @Query("DELETE FROM householder")
    protected abstract suspend fun deleteHouseholders()

    /** Children before parents, in one transaction: a failure deletes nothing. */
    @Transaction
    open suspend fun deleteAll() {
        deleteVisitSnapshots()
        deleteHouseholderSnapshots()
        deleteConversationSnapshots()
        deleteVisits()
        deleteConversations()
        deleteHouseholders()
    }
}
