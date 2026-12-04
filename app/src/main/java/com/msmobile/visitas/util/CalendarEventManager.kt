package com.msmobile.visitas.util

import android.Manifest
import android.content.ContentUris
import android.content.ContentValues
import android.content.Context
import android.provider.CalendarContract
import kotlinx.coroutines.withContext
import java.time.Duration
import java.time.LocalDateTime
import java.time.ZoneId
import kotlin.coroutines.cancellation.CancellationException

/** What [CalendarEventManager.deleteEvent] did with an event id. */
enum class DeleteEventResult {
    /** The app's event was removed from the calendar. */
    DELETED,

    /** There was nothing of the app's to delete: no event has that id, or it isn't the app's. */
    NOT_OURS_OR_MISSING,

    /** The app's event could not be removed, or the calendar could not be read. */
    FAILED
}

class CalendarEventManager(
    private val context: Context,
    private val permissionChecker: PermissionChecker,
    private val logger: Logger,
    private val dispatchers: DispatcherProvider
) {
    fun hasCalendarPermission(): Boolean {
        return permissionChecker.hasPermissions(
            Manifest.permission.READ_CALENDAR,
            Manifest.permission.WRITE_CALENDAR
        )
    }

    /**
     * Updates the event [eventId] when it is one of the app's (see [isOwnedCalendarEvent], which
     * [householderNames] feeds), and otherwise adds a new event. Returns the id of the event written,
     * which differs from [eventId] whenever a new one was added, or null when nothing was written.
     */
    suspend fun saveEvent(
        eventId: Long? = null,
        calendar: CalendarIdentity? = null,
        title: String,
        description: String,
        startTime: LocalDateTime,
        duration: Duration = DEFAULT_DURATION,
        isDone: Boolean = false,
        householderNames: Collection<String>
    ): Long? = withContext(dispatchers.io) {
        if (!hasCalendarPermission()) {
            return@withContext null
        }

        val resolvedCalendar = resolveCalendar(calendar) ?: return@withContext null
        val eventTitle = if (isDone) "$CALENDAR_EVENT_DONE_PREFIX$title" else title
        val startMillis = startTime.atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
        val endMillis = startMillis + duration.toMillis()

        // EVENT_COLOR_KEY is deliberately not written: an event with no color of its own renders
        // in the color of the calendar it belongs to. Note this block also feeds updateEvent, and
        // omitting the column leaves any key an existing event already carries untouched — events
        // created before this change keep their old color, which is intended.
        //
        // CUSTOM_APP_PACKAGE marks the event as the app's (see isOwnedCalendarEvent). It is written
        // on updates too, so an event added before the marker existed carries it from then on.
        val values = ContentValues().apply {
            put(CalendarContract.Events.CALENDAR_ID, resolvedCalendar.id)
            put(CalendarContract.Events.TITLE, eventTitle)
            put(CalendarContract.Events.DESCRIPTION, description)
            put(CalendarContract.Events.DTSTART, startMillis)
            put(CalendarContract.Events.DTEND, endMillis)
            put(CalendarContract.Events.EVENT_TIMEZONE, ZoneId.systemDefault().id)
            put(CalendarContract.Events.CUSTOM_APP_PACKAGE, context.packageName)
        }

        // An id that points at someone else's event (a restored backup, a reused id) gets a new
        // event of the app's instead, so the user's event is never overwritten.
        val isOwnExistingEvent = eventId != null && try {
            findEvent(eventId)?.isOwned(householderNames) == true
        } catch (e: Exception) {
            if (e is CancellationException) {
                throw e
            }
            logger.error(TAG, "Failed to read calendar event $eventId", e)
            false
        }
        return@withContext if (eventId != null && isOwnExistingEvent) {
            updateEvent(eventId, values)
        } else {
            insertEvent(values)
        }
    }

    /**
     * The calendars the app may write to, ordered best-candidate-first. Empty without calendar
     * permission, and also on a provider error, which is logged.
     */
    suspend fun getAvailableCalendars(): List<CalendarInfo> = withContext(dispatchers.io) {
        if (!hasCalendarPermission()) {
            return@withContext emptyList()
        }
        queryWritableCalendars()
    }

    /**
     * Deletes the event [eventId] only if it is one of the app's (see [isOwnedCalendarEvent], which
     * [householderNames] feeds). Any other event is left alone and reported as
     * [DeleteEventResult.NOT_OURS_OR_MISSING].
     */
    suspend fun deleteEvent(
        eventId: Long,
        householderNames: Collection<String>
    ): DeleteEventResult = withContext(dispatchers.io) {
        if (!hasCalendarPermission()) {
            return@withContext DeleteEventResult.FAILED
        }

        try {
            val event = findEvent(eventId)
            if (event == null || !event.isOwned(householderNames)) {
                return@withContext DeleteEventResult.NOT_OURS_OR_MISSING
            }
            val uri = ContentUris.withAppendedId(CalendarContract.Events.CONTENT_URI, eventId)
            val rowsDeleted = context.contentResolver.delete(uri, null, null)
            if (rowsDeleted > 0) DeleteEventResult.DELETED else DeleteEventResult.FAILED
        } catch (e: Exception) {
            if (e is CancellationException) {
                throw e
            }
            logger.error(TAG, "Failed to delete calendar event $eventId", e)
            DeleteEventResult.FAILED
        }
    }

    private fun insertEvent(values: ContentValues): Long? {
        return try {
            val uri = context.contentResolver.insert(CalendarContract.Events.CONTENT_URI, values)
            uri?.lastPathSegment?.toLongOrNull()
        } catch (e: Exception) {
            logger.error(TAG, "Failed to insert calendar event", e)
            null
        }
    }

    private fun updateEvent(eventId: Long, values: ContentValues): Long? {
        return try {
            val uri = ContentUris.withAppendedId(CalendarContract.Events.CONTENT_URI, eventId)
            val rowsUpdated = context.contentResolver.update(uri, values, null, null)
            if (rowsUpdated > 0) eventId else null
        } catch (e: Exception) {
            logger.error(TAG, "Failed to update calendar event $eventId", e)
            null
        }
    }

    private fun resolveCalendar(preferred: CalendarIdentity?): CalendarInfo? =
        queryWritableCalendars().resolvePreferred(preferred)

    /**
     * The writable calendars, ranked by [orderedByAutoPickPreference]. The ordering is the contract:
     * [resolvePreferred] falls back to the first entry, so returning these unranked would silently
     * change which calendar events land in.
     */
    private fun queryWritableCalendars(): List<CalendarInfo> {
        return try {
            context.contentResolver.query(
                CalendarContract.Calendars.CONTENT_URI,
                WRITABLE_CALENDAR_PROJECTION,
                WRITABLE_CALENDAR_SELECTION,
                WRITABLE_CALENDAR_SELECTION_ARGS,
                null
            )?.use { cursor ->
                val idIndex = cursor.getColumnIndex(CalendarContract.Calendars._ID)
                if (idIndex < 0) return@use emptyList()

                val displayNameIndex =
                    cursor.getColumnIndex(CalendarContract.Calendars.CALENDAR_DISPLAY_NAME)
                val isPrimaryIndex = cursor.getColumnIndex(CalendarContract.Calendars.IS_PRIMARY)
                val accountNameIndex =
                    cursor.getColumnIndex(CalendarContract.Calendars.ACCOUNT_NAME)
                val ownerAccountIndex =
                    cursor.getColumnIndex(CalendarContract.Calendars.OWNER_ACCOUNT)
                val accountTypeIndex =
                    cursor.getColumnIndex(CalendarContract.Calendars.ACCOUNT_TYPE)
                val visibleIndex = cursor.getColumnIndex(CalendarContract.Calendars.VISIBLE)

                buildList {
                    while (cursor.moveToNext()) {
                        add(
                            CalendarInfo(
                                id = cursor.getLong(idIndex),
                                displayName = if (displayNameIndex >= 0) {
                                    cursor.getString(displayNameIndex).orEmpty()
                                } else {
                                    ""
                                },
                                accountName = if (accountNameIndex >= 0) {
                                    cursor.getString(accountNameIndex)
                                } else {
                                    null
                                },
                                ownerAccount = if (ownerAccountIndex >= 0) {
                                    cursor.getString(ownerAccountIndex)
                                } else {
                                    null
                                },
                                accountType = if (accountTypeIndex >= 0) {
                                    cursor.getString(accountTypeIndex)
                                } else {
                                    null
                                },
                                isPrimary = isPrimaryIndex >= 0 && cursor.getInt(isPrimaryIndex) == 1,
                                // A missing column defaults to visible, so an unknown calendar ranks
                                // exactly as it would have before VISIBLE was read at all.
                                isVisible = visibleIndex < 0 || cursor.getInt(visibleIndex) == 1
                            )
                        )
                    }
                }.orderedByAutoPickPreference()
            } ?: emptyList()
        } catch (e: Exception) {
            if (e is CancellationException) {
                throw e
            }
            logger.error(TAG, "Failed to query calendars", e)
            emptyList()
        }
    }

    /** The event [eventId], or null when there is none. Throws when the calendar can't be read. */
    private fun findEvent(eventId: Long): StoredEvent? {
        val uri = ContentUris.withAppendedId(CalendarContract.Events.CONTENT_URI, eventId)
        return context.contentResolver.query(
            /* uri = */ uri,
            /* projection = */ STORED_EVENT_PROJECTION,
            /* selection = */ null,
            /* selectionArgs = */ null,
            /* sortOrder = */ null
        )?.use { cursor ->
            if (!cursor.moveToFirst()) return@use null
            val customAppPackageIndex =
                cursor.getColumnIndex(CalendarContract.Events.CUSTOM_APP_PACKAGE)
            val titleIndex = cursor.getColumnIndex(CalendarContract.Events.TITLE)
            StoredEvent(
                customAppPackage = if (customAppPackageIndex >= 0) {
                    cursor.getString(customAppPackageIndex)
                } else {
                    null
                },
                title = if (titleIndex >= 0) cursor.getString(titleIndex) else null
            )
        }
    }

    private fun StoredEvent.isOwned(householderNames: Collection<String>): Boolean =
        isOwnedCalendarEvent(
            customAppPackage = customAppPackage,
            title = title,
            ourPackage = context.packageName,
            householderNames = householderNames
        )

    private data class StoredEvent(val customAppPackage: String?, val title: String?)

    companion object {
        private const val TAG = "CalendarEventManager"
        private val DEFAULT_DURATION: Duration = Duration.ofMinutes(30)

        private val STORED_EVENT_PROJECTION = arrayOf(
            CalendarContract.Events._ID,
            CalendarContract.Events.CUSTOM_APP_PACKAGE,
            CalendarContract.Events.TITLE
        )

        private val WRITABLE_CALENDAR_PROJECTION = arrayOf(
            CalendarContract.Calendars._ID,
            CalendarContract.Calendars.CALENDAR_DISPLAY_NAME,
            CalendarContract.Calendars.IS_PRIMARY,
            CalendarContract.Calendars.ACCOUNT_NAME,
            CalendarContract.Calendars.OWNER_ACCOUNT,
            CalendarContract.Calendars.ACCOUNT_TYPE,
            CalendarContract.Calendars.VISIBLE
        )

        // VISIBLE is deliberately not part of the selection: it is a display preference in the
        // user's calendar app, not a permission, so it has no business gating which calendars the
        // app may offer for an explicit choice. It is still read into CalendarInfo.isVisible below,
        // because it dominates the automatic-pick ranking (see orderedByAutoPickPreference).
        private val WRITABLE_CALENDAR_SELECTION = """
            ${CalendarContract.Calendars.CALENDAR_ACCESS_LEVEL} >= ? AND
            ${CalendarContract.Calendars.SYNC_EVENTS} = ?
        """.trimIndent()

        private val WRITABLE_CALENDAR_SELECTION_ARGS = arrayOf(
            CalendarContract.Calendars.CAL_ACCESS_CONTRIBUTOR.toString(),
            "1"   // Sync events enabled
        )
    }
}
