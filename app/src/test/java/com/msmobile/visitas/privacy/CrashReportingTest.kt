package com.msmobile.visitas.privacy

import com.msmobile.visitas.util.DispatcherProvider
import com.msmobile.visitas.util.MainDispatcherRule
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.mockito.kotlin.doReturn
import org.mockito.kotlin.mock

class CrashReportingTest {
    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    @Test
    fun `starts Sentry when crash reporting is on`() = runTest {
        val controller = RecordingSentryController()
        createCrashReporting(MutableStateFlow(settings(crashReporting = true)), controller, backgroundScope)
            .start()
        runCurrent()

        assertEquals(listOf("start"), controller.calls)
    }

    @Test
    fun `stops Sentry when the switch is turned off and starts it again when turned on`() = runTest {
        val controller = RecordingSentryController()
        val flow = MutableStateFlow(settings(crashReporting = true))
        createCrashReporting(flow, controller, backgroundScope).start()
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
        createCrashReporting(flow, controller, backgroundScope).start()
        runCurrent()

        flow.value = settings(crashReporting = true).copy(onlineMapEnabled = false)
        runCurrent()

        assertEquals(listOf("start"), controller.calls)
    }

    @Test
    fun `stops Sentry without starting it when crash reporting is off`() = runTest {
        val controller = RecordingSentryController()
        createCrashReporting(MutableStateFlow(settings(crashReporting = false)), controller, backgroundScope)
            .start()
        runCurrent()

        assertEquals(listOf("stop"), controller.calls)
    }

    private fun createCrashReporting(
        settings: MutableStateFlow<PrivacySettings>,
        controller: SentryController,
        scope: CoroutineScope
    ): CrashReporting {
        val privacyPreferences = mock<PrivacyPreferences> {
            on { this.settings } doReturn settings
        }
        val dispatchers = DispatcherProvider(io = mainDispatcherRule.dispatcher, main = mainDispatcherRule.dispatcher)
        return CrashReporting(privacyPreferences, controller, dispatchers, scope)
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
