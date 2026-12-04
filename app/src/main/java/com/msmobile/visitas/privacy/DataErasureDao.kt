package com.msmobile.visitas.privacy

import androidx.room.Dao
import androidx.room.Query
import androidx.room.Transaction

/** Counts and erases everything the user recorded. Settings (`preference`) are never touched. */
@Dao
abstract class DataErasureDao {
    @Query("SELECT COUNT(*) FROM visit")
    abstract suspend fun countVisits(): Int

    @Query("SELECT COUNT(*) FROM householder")
    abstract suspend fun countHouseholders(): Int

    @Query("SELECT COUNT(*) FROM conversation")
    abstract suspend fun countConversations(): Int

    @Query("SELECT calendarEventId FROM visit WHERE calendarEventId IS NOT NULL")
    abstract suspend fun listCalendarEventIds(): List<Long>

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
