package com.msmobile.visitas.visit

import com.msmobile.visitas.navigation.AppDestination

/**
 * Opens Calendar settings from the visit detail's calendar message. The Settings hub is pushed
 * first so that Back from Calendar lands on the hub, then on the visit.
 */
internal fun navigateToCalendarSettings(onNavigate: (AppDestination) -> Unit) {
    onNavigate(AppDestination.Settings)
    onNavigate(AppDestination.SettingsCalendar)
}
