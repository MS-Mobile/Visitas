package com.msmobile.visitas.preference

import com.msmobile.visitas.util.MainDispatcherRule
import com.msmobile.visitas.visit.VisitListDateFilterOption
import com.msmobile.visitas.visit.VisitListDistanceFilterOption
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

class PreferenceRestoreTest {
    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    @Test
    fun `a switch never chosen in the backup keeps the device choice`() {
        val backup = basePreference.copy(crashReportingEnabled = null, addressLookupEnabled = null, onlineMapEnabled = null)
        val current = basePreference.copy(crashReportingEnabled = false, addressLookupEnabled = false, onlineMapEnabled = false)

        val restored = backup.restoredOver(current)

        assertEquals(false, restored.crashReportingEnabled)
        assertEquals(false, restored.addressLookupEnabled)
        assertEquals(false, restored.onlineMapEnabled)
    }

    @Test
    fun `a switch never chosen on either side stays never chosen`() {
        val restored = basePreference.restoredOver(basePreference)

        assertNull(restored.crashReportingEnabled)
        assertNull(restored.addressLookupEnabled)
        assertNull(restored.onlineMapEnabled)
    }

    @Test
    fun `an explicit choice in the backup wins over the device choice`() {
        val backup = basePreference.copy(crashReportingEnabled = false, addressLookupEnabled = true, onlineMapEnabled = false)
        val current = basePreference.copy(crashReportingEnabled = true, addressLookupEnabled = false, onlineMapEnabled = true)

        val restored = backup.restoredOver(current)

        assertEquals(false, restored.crashReportingEnabled)
        assertEquals(true, restored.addressLookupEnabled)
        assertEquals(false, restored.onlineMapEnabled)
    }

    @Test
    fun `the privacy notice stays seen when the device has seen it`() {
        val backup = basePreference.copy(hasSeenPrivacyNotice = false)
        val current = basePreference.copy(hasSeenPrivacyNotice = true)

        assertTrue(backup.restoredOver(current).hasSeenPrivacyNotice)
    }

    @Test
    fun `the privacy notice stays seen when the backup has seen it`() {
        val backup = basePreference.copy(hasSeenPrivacyNotice = true)
        val current = basePreference.copy(hasSeenPrivacyNotice = false)

        assertTrue(backup.restoredOver(current).hasSeenPrivacyNotice)
    }

    @Test
    fun `the rest of the row comes from the backup`() {
        val backup = basePreference.copy(
            visitListDateFilterOption = VisitListDateFilterOption.PastDue,
            returnVisitDurationMillis = 42L
        )
        val current = basePreference.copy(addVisitsToCalendar = true, crashReportingEnabled = false)

        assertEquals(backup.copy(crashReportingEnabled = false), backup.restoredOver(current))
    }

    @Test
    fun `without a device row the backup is restored unchanged`() {
        val backup = basePreference.copy(onlineMapEnabled = false)

        assertEquals(backup, backup.restoredOver(null))
    }

    @Test
    fun `restoredPreferences merges every backup row over the device row`() {
        val backup = basePreference.copy(crashReportingEnabled = null)
        val current = basePreference.copy(crashReportingEnabled = false)

        assertEquals(
            listOf(backup.copy(crashReportingEnabled = false)),
            restoredPreferences(backupRows = listOf(backup), currentRow = current)
        )
    }

    @Test
    fun `restoredPreferences restores the defaults with the device choices when the backup has no row`() {
        val current = basePreference.copy(
            visitListDateFilterOption = VisitListDateFilterOption.PastDue,
            crashReportingEnabled = false,
            hasSeenPrivacyNotice = true
        )

        val restored = restoredPreferences(backupRows = emptyList(), currentRow = current).single()

        assertEquals(VisitListDateFilterOption.All, restored.visitListDateFilterOption)
        assertEquals(false, restored.crashReportingEnabled)
        assertNull(restored.onlineMapEnabled)
        assertTrue(restored.hasSeenPrivacyNotice)
    }

    @Test
    fun `restoredPreferences writes nothing when neither side has a row`() {
        assertTrue(restoredPreferences(backupRows = emptyList(), currentRow = null).isEmpty())
    }

    private companion object {
        val basePreference = Preference(
            visitListDateFilterOption = VisitListDateFilterOption.All,
            visitListDistanceFilterOption = VisitListDistanceFilterOption.All
        )
    }
}
