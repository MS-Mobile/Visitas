package com.msmobile.visitas.preference

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.PrimaryKey
import com.msmobile.visitas.util.CalendarIdentity
import com.msmobile.visitas.visit.VisitListDateFilterOption
import com.msmobile.visitas.visit.VisitListDistanceFilterOption
import com.msmobile.visitas.visit.VisitMapEngineOption
import java.util.UUID

@Entity(tableName = "preference")
data class Preference(
    @PrimaryKey
    val id: UUID = UUID.randomUUID(),
    val visitListDateFilterOption: VisitListDateFilterOption,
    val visitListDistanceFilterOption: VisitListDistanceFilterOption,
    val visitMapEngineOption: VisitMapEngineOption = VisitMapEngineOption.MapLibre,
    val addVisitsToCalendar: Boolean = false,
    val hasSeenAddVisitToCalendarMessage: Boolean = false,
    // The chosen calendar is stored as its account identity rather than its CalendarContract row
    // id, which the provider reuses and which means something else on another device. Read and
    // write these through preferredCalendar / withPreferredCalendar rather than directly.
    val preferredCalendarAccountType: String? = null,
    val preferredCalendarAccountName: String? = null,
    val preferredCalendarOwnerAccount: String? = null,
    // How long the calendar event written for each visit type lasts.
    @ColumnInfo(defaultValue = "1800000")
    val returnVisitDurationMillis: Long = DEFAULT_RETURN_VISIT_DURATION_MILLIS,
    @ColumnInfo(defaultValue = "3600000")
    val bibleStudyDurationMillis: Long = DEFAULT_BIBLE_STUDY_DURATION_MILLIS,
    // The privacy switches are null until the user chooses, and null behaves as on. Keeping
    // "never chosen" apart from an explicit choice lets a restore keep a choice made on this
    // device when the backup carries none. Read them through PrivacyPreferences.
    val crashReportingEnabled: Boolean? = null,
    val addressLookupEnabled: Boolean? = null,
    val onlineMapEnabled: Boolean? = null,
    @ColumnInfo(defaultValue = "0")
    val hasSeenPrivacyNotice: Boolean = false
)

/** The row the app behaves as while none is stored. */
fun defaultPreference(): Preference = Preference(
    visitListDateFilterOption = VisitListDateFilterOption.All,
    visitListDistanceFilterOption = VisitListDistanceFilterOption.All
)

/** 30 minutes. Mirrored by the `@ColumnInfo` default above and in `MIGRATION_15_16`. */
const val DEFAULT_RETURN_VISIT_DURATION_MILLIS = 1_800_000L

/** 60 minutes. Mirrored by the `@ColumnInfo` default above and in `MIGRATION_15_16`. */
const val DEFAULT_BIBLE_STUDY_DURATION_MILLIS = 3_600_000L

/** The calendar the user chose, or null to let the app pick automatically. */
val Preference.preferredCalendar: CalendarIdentity?
    get() {
        val accountType = preferredCalendarAccountType
        val accountName = preferredCalendarAccountName
        val ownerAccount = preferredCalendarOwnerAccount
        if (accountType == null || accountName == null || ownerAccount == null) return null
        return CalendarIdentity(accountType, accountName, ownerAccount)
    }

/** A copy with [calendar] as the chosen calendar; null restores the automatic pick. */
fun Preference.withPreferredCalendar(calendar: CalendarIdentity?): Preference = copy(
    preferredCalendarAccountType = calendar?.accountType,
    preferredCalendarAccountName = calendar?.accountName,
    preferredCalendarOwnerAccount = calendar?.ownerAccount
)
/**
 * This backup row as it should land on a device whose row is [current]. A privacy switch the
 * backup never chose keeps the device's value, so restoring an old backup does not undo a choice
 * made here; an explicit choice in the backup is applied. The privacy notice stays seen if either
 * side has seen it.
 */
fun Preference.restoredOver(current: Preference?): Preference {
    if (current == null) return this
    return copy(
        crashReportingEnabled = crashReportingEnabled ?: current.crashReportingEnabled,
        addressLookupEnabled = addressLookupEnabled ?: current.addressLookupEnabled,
        onlineMapEnabled = onlineMapEnabled ?: current.onlineMapEnabled,
        hasSeenPrivacyNotice = hasSeenPrivacyNotice || current.hasSeenPrivacyNotice
    )
}

/**
 * The preference rows to write when restoring [backupRows] over a device whose row is
 * [currentRow]. A backup without a row restores the defaults, which choose no privacy switch, so
 * the device's choices still survive it.
 */
fun restoredPreferences(backupRows: List<Preference>, currentRow: Preference?): List<Preference> {
    val rows = backupRows.ifEmpty { listOfNotNull(currentRow?.let { defaultPreference() }) }
    return rows.map { it.restoredOver(currentRow) }
}
