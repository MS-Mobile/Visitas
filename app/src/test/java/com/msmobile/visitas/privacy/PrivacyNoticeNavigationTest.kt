package com.msmobile.visitas.privacy

import androidx.navigation3.runtime.NavKey
import com.msmobile.visitas.navigation.AppDestination
import junit.framework.TestCase.assertEquals
import org.junit.Test

class PrivacyNoticeNavigationTest {

    @Test
    fun `opens Privacy over the Settings hub so Back lands on the hub`() {
        // Arrange
        val backStack = mutableListOf<NavKey>(AppDestination.VisitList)

        // Act
        backStack.openPrivacySettings()

        // Assert
        assertEquals(
            listOf(AppDestination.VisitList, AppDestination.Settings, AppDestination.SettingsPrivacy),
            backStack
        )
    }

    @Test
    fun `pushes only Privacy when the hub is on top`() {
        // Arrange
        val backStack = mutableListOf<NavKey>(AppDestination.ConversationList, AppDestination.Settings)

        // Act
        backStack.openPrivacySettings()

        // Assert
        assertEquals(
            listOf(AppDestination.ConversationList, AppDestination.Settings, AppDestination.SettingsPrivacy),
            backStack
        )
    }

    @Test
    fun `leaves the stack alone when Privacy is already shown`() {
        // Arrange
        val backStack = mutableListOf<NavKey>(
            AppDestination.VisitList,
            AppDestination.Settings,
            AppDestination.SettingsPrivacy
        )

        // Act
        backStack.openPrivacySettings()

        // Assert
        assertEquals(
            listOf(AppDestination.VisitList, AppDestination.Settings, AppDestination.SettingsPrivacy),
            backStack
        )
    }

    @Test
    fun `reuses a hub lower in the stack instead of pushing it twice`() {
        // Arrange
        val backStack = mutableListOf<NavKey>(
            AppDestination.VisitList,
            AppDestination.Settings,
            AppDestination.SettingsCalendar
        )

        // Act
        backStack.openPrivacySettings()

        // Assert
        assertEquals(
            listOf(AppDestination.VisitList, AppDestination.Settings, AppDestination.SettingsPrivacy),
            backStack
        )
    }

    @Test
    fun `returns to an open Privacy screen from a screen above it`() {
        // Arrange
        val backStack = mutableListOf<NavKey>(
            AppDestination.VisitList,
            AppDestination.Settings,
            AppDestination.SettingsPrivacy,
            AppDestination.PrivacyPolicy
        )

        // Act
        backStack.openPrivacySettings()

        // Assert
        assertEquals(
            listOf(AppDestination.VisitList, AppDestination.Settings, AppDestination.SettingsPrivacy),
            backStack
        )
    }
}
