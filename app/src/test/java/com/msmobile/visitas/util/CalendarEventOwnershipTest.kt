package com.msmobile.visitas.util

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

class CalendarEventOwnershipTest {
    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    @Test
    fun `an event marked with our package is ours whatever its title`() {
        assertTrue(
            isOwnedCalendarEvent(
                customAppPackage = OUR_PACKAGE,
                title = "Renamed in the calendar app",
                ourPackage = OUR_PACKAGE,
                householderNames = listOf("Maria")
            )
        )
    }

    @Test
    fun `an event marked with another package is not ours even when the title matches`() {
        assertFalse(
            isOwnedCalendarEvent(
                customAppPackage = "com.other.app",
                title = "Maria - Bible reading",
                ourPackage = OUR_PACKAGE,
                householderNames = listOf("Maria")
            )
        )
    }

    @Test
    fun `an unmarked event titled with just the householder name is ours`() {
        assertTrue(isUnmarkedEventOwned(title = "Maria"))
    }

    @Test
    fun `an unmarked event titled with the householder name and a subject is ours`() {
        assertTrue(isUnmarkedEventOwned(title = "Maria - Bible reading"))
    }

    @Test
    fun `an unmarked done event keeps matching through its checkmark`() {
        assertTrue(isUnmarkedEventOwned(title = "✅ Maria - Bible reading"))
        assertTrue(isUnmarkedEventOwned(title = "✅ Maria"))
    }

    @Test
    fun `an empty marker counts as no marker`() {
        assertTrue(isUnmarkedEventOwned(title = "Maria - Bible reading", customAppPackage = ""))
    }

    @Test
    fun `an unmarked event matches any of the names it may have been saved under`() {
        assertTrue(
            isUnmarkedEventOwned(
                title = "Maria Silva - Bible reading",
                householderNames = listOf("Maria", "Maria Silva")
            )
        )
    }

    @Test
    fun `an unmarked unrelated event is not ours`() {
        assertFalse(isUnmarkedEventOwned(title = "Dentist"))
    }

    @Test
    fun `a title that only starts with the name is not ours`() {
        assertFalse(isUnmarkedEventOwned(title = "Mariana - Lunch"))
        assertFalse(isUnmarkedEventOwned(title = "Maria's birthday"))
    }

    @Test
    fun `a blank householder name never matches`() {
        assertFalse(isUnmarkedEventOwned(title = "", householderNames = listOf("")))
        assertFalse(isUnmarkedEventOwned(title = " - Lunch", householderNames = listOf(" ")))
    }

    @Test
    fun `an unmarked event without a title is not ours`() {
        assertFalse(isUnmarkedEventOwned(title = null))
    }

    @Test
    fun `an unmarked event is not ours when no householder name is known`() {
        assertFalse(isUnmarkedEventOwned(title = "Maria", householderNames = emptyList()))
    }

    private fun isUnmarkedEventOwned(
        title: String?,
        customAppPackage: String? = null,
        householderNames: List<String> = listOf("Maria")
    ): Boolean = isOwnedCalendarEvent(
        customAppPackage = customAppPackage,
        title = title,
        ourPackage = OUR_PACKAGE,
        householderNames = householderNames
    )

    private companion object {
        const val OUR_PACKAGE = "com.msmobile.visitas"
    }
}
