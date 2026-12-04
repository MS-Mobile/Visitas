package com.msmobile.visitas.visit

import com.msmobile.visitas.navigation.AppDestination
import org.junit.Assert.assertEquals
import org.junit.Test

class VisitDetailNavigationTest {
    @Test
    fun `navigateToCalendarSettings pushes the settings hub and then calendar settings`() {
        // Arrange
        val pushed = mutableListOf<AppDestination>()

        // Act
        navigateToCalendarSettings(onNavigate = { pushed.add(it) })

        // Assert
        assertEquals(
            listOf(AppDestination.Settings, AppDestination.SettingsCalendar),
            pushed
        )
    }
}
