package com.msmobile.visitas.privacy

import com.msmobile.visitas.util.DispatcherProvider
import com.msmobile.visitas.util.MainDispatcherRule
import com.msmobile.visitas.util.MockReferenceHolder
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.mockito.kotlin.doReturn
import org.mockito.kotlin.inOrder
import org.mockito.kotlin.mock

class CrashReportingManagerTest {
    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    @Test
    fun `starts Sentry when crash reporting is on`() = runTest {
        val controller = RecordingSentryController()
        createCrashReportingManager(MutableStateFlow(settings(crashReporting = true)), controller, backgroundScope)
            .start()
        runCurrent()

        assertEquals(listOf("start"), controller.calls)
    }

    @Test
    fun `stops Sentry when the switch is turned off and starts it again when turned on`() = runTest {
        val controller = RecordingSentryController()
        val flow = MutableStateFlow(settings(crashReporting = true))
        createCrashReportingManager(flow, controller, backgroundScope).start()
        runCurrent()

        // StateFlow conflates: let the collector see each value before setting the next.
        flow.value = settings(crashReporting = false)
        runCurrent()
        flow.value = settings(crashReporting = true)
        runCurrent()

        assertEquals(listOf("start", "stop", "start"), controller.calls)
    }

    @Test
    fun `ignores changes to other privacy settings`() = runTest {
        val controller = RecordingSentryController()
        val flow = MutableStateFlow(settings(crashReporting = true))
        createCrashReportingManager(flow, controller, backgroundScope).start()
        runCurrent()

        flow.value = settings(crashReporting = true).copy(onlineMapEnabled = false)
        runCurrent()

        assertEquals(listOf("start"), controller.calls)
    }

    @Test
    fun `stops Sentry without starting it when crash reporting is off`() = runTest {
        val controller = RecordingSentryController()
        createCrashReportingManager(
            MutableStateFlow(settings(crashReporting = false)),
            controller,
            backgroundScope,
            sharedPreferencesEnabled = false
        ).start()
        runCurrent()

        assertEquals(listOf("stop"), controller.calls)
    }

    @Test
    fun `starts Sentry from the sharedPreferences before reading the database`() = runTest {
        val controller = RecordingSentryController()
        createCrashReportingManager(MutableStateFlow(settings(crashReporting = true)), controller, backgroundScope)
            .start()

        // Nothing has collected the database flow yet: the start came from the sharedPreferences.
        assertEquals(listOf("start"), controller.calls)

        runCurrent()

        // The database agreeing does not start Sentry a second time.
        assertEquals(listOf("start"), controller.calls)
    }

    @Test
    fun `waits for the database when the sharedPreferences says crash reporting is off`() = runTest {
        val controller = RecordingSentryController()
        createCrashReportingManager(
            MutableStateFlow(settings(crashReporting = true)),
            controller,
            backgroundScope,
            sharedPreferencesEnabled = false
        ).start()

        assertEquals(emptyList<String>(), controller.calls)

        runCurrent()

        assertEquals(listOf("start"), controller.calls)
    }

    @Test
    fun `stops Sentry started from the sharedPreferences when the database says off`() = runTest {
        val controller = RecordingSentryController()
        createCrashReportingManager(MutableStateFlow(settings(crashReporting = false)), controller, backgroundScope)
            .start()
        runCurrent()

        assertEquals(listOf("start", "stop"), controller.calls)
    }

    @Test
    fun `writes every database value into CrashReportingSharedPreferences`() = runTest {
        val sharedPreferencesRef = MockReferenceHolder<CrashReportingSharedPreferences>()
        val flow = MutableStateFlow(settings(crashReporting = true))
        createCrashReportingManager(flow, RecordingSentryController(), backgroundScope, sharedPreferencesRef = sharedPreferencesRef).start()
        runCurrent()

        flow.value = settings(crashReporting = false)
        runCurrent()
        flow.value = settings(crashReporting = true)
        runCurrent()

        val sharedPreferences = requireNotNull(sharedPreferencesRef.value)
        inOrder(sharedPreferences) {
            verify(sharedPreferences).setEnabled(true)
            verify(sharedPreferences).setEnabled(false)
            verify(sharedPreferences).setEnabled(true)
        }
    }

    private fun createCrashReportingManager(
        settings: MutableStateFlow<PrivacySettings>,
        controller: SentryController,
        scope: CoroutineScope,
        sharedPreferencesEnabled: Boolean = true,
        sharedPreferencesRef: MockReferenceHolder<CrashReportingSharedPreferences>? = null
    ): CrashReportingManager {
        val privacyPreferences = mock<PrivacyPreferences> {
            on { this.settings } doReturn settings
        }
        val sharedPreferences = mock<CrashReportingSharedPreferences> {
            on { isEnabled() } doReturn sharedPreferencesEnabled
        }
        sharedPreferencesRef?.value = sharedPreferences
        val dispatchers = DispatcherProvider(io = mainDispatcherRule.dispatcher, main = mainDispatcherRule.dispatcher)
        return CrashReportingManager(privacyPreferences, controller, sharedPreferences, dispatchers, scope)
    }

    private fun settings(crashReporting: Boolean) = PrivacySettings(
        crashReportingEnabled = crashReporting,
        addressLookupEnabled = true,
        onlineMapEnabled = true,
        hasSeenPrivacyNotice = true
    )

    private class RecordingSentryController : SentryController {
        val calls = mutableListOf<String>()
        override fun start() { calls += "start" }
        override fun stop() { calls += "stop" }
    }
}
