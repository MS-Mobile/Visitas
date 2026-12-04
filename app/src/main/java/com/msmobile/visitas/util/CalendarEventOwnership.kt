package com.msmobile.visitas.util

/** Put in front of the title of a visit's event once the visit is done. */
internal const val CALENDAR_EVENT_DONE_PREFIX = "✅ "

/**
 * Whether a calendar event is one the app added, and so one it may update or delete.
 *
 * A stored event id alone is not proof: after a backup is restored on another phone, or once the
 * calendar provider reuses an id, it can point at an unrelated event of the user's.
 *
 * - Events the app adds carry its package in `CUSTOM_APP_PACKAGE`. An event carrying our package is
 *   ours; one carrying any other package is not.
 * - Events added before that marker existed carry none. For those the title decides: the app
 *   titles a visit's event `"<householder name>"` or `"<householder name> - <subject's first line>"`,
 *   prefixed with [CALENDAR_EVENT_DONE_PREFIX] once the visit is done. Only the name is matched, so
 *   a changed subject or done state still matches; a renamed householder is covered by passing
 *   every name the event may have been saved under in [householderNames].
 */
internal fun isOwnedCalendarEvent(
    customAppPackage: String?,
    title: String?,
    ourPackage: String,
    householderNames: Collection<String>
): Boolean {
    if (!customAppPackage.isNullOrEmpty()) return customAppPackage == ourPackage
    val bareTitle = title?.removePrefix(CALENDAR_EVENT_DONE_PREFIX) ?: return false
    return householderNames.any { name ->
        name.isNotBlank() && (bareTitle == name || bareTitle.startsWith("$name - "))
    }
}
