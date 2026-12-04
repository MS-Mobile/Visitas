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
        createCrashReporting(
            MutableStateFlow(settings(crashReporting = false)),
            controller,
            backgroundScope,
            mirrorEnabled = false
        ).start()
        runCurrent()

        assertEquals(listOf("stop"), controller.calls)
    }

    @Test
    fun `starts Sentry from the mirror before reading the database`() = runTest {
        val controller = RecordingSentryController()
        createCrashReporting(MutableStateFlow(settings(crashReporting = true)), controller, backgroundScope)
            .start()

        // Nothing has collected the database flow yet: the start came from the mirror.
        assertEquals(listOf("start"), controller.calls)

        runCurrent()

        // The database agreeing does not start Sentry a second time.
        assertEquals(listOf("start"), controller.calls)
    }

    @Test
    fun `waits for the database when the mirror says crash reporting is off`() = runTest {
        val controller = RecordingSentryController()
        createCrashReporting(
            MutableStateFlow(settings(crashReporting = true)),
            controller,
            backgroundScope,
            mirrorEnabled = false
        ).start()

        assertEquals(emptyList<String>(), controller.calls)

        runCurrent()

        assertEquals(listOf("start"), controller.calls)
    }

    @Test
    fun `stops Sentry started from the mirror when the database says off`() = runTest {
        val controller = RecordingSentryController()
        createCrashReporting(MutableStateFlow(settings(crashReporting = false)), controller, backgroundScope)
            .start()
        runCurrent()

        assertEquals(listOf("start", "stop"), controller.calls)
    }

    @Test
    fun `writes every database value into the mirror`() = runTest {
        val mirrorRef = MockReferenceHolder<CrashReportingMirror>()
        val flow = MutableStateFlow(settings(crashReporting = true))
        createCrashReporting(flow, RecordingSentryController(), backgroundScope, mirrorRef = mirrorRef).start()
        runCurrent()

        flow.value = settings(crashReporting = false)
        runCurrent()
        flow.value = settings(crashReporting = true)
        runCurrent()

        val mirror = requireNotNull(mirrorRef.value)
        inOrder(mirror) {
            verify(mirror).setEnabled(true)
            verify(mirror).setEnabled(false)
            verify(mirror).setEnabled(true)
        }
    }

    private fun createCrashReporting(
        settings: MutableStateFlow<PrivacySettings>,
        controller: SentryController,
        scope: CoroutineScope,
        mirrorEnabled: Boolean = true,
        mirrorRef: MockReferenceHolder<CrashReportingMirror>? = null
    ): CrashReporting {
        val privacyPreferences = mock<PrivacyPreferences> {
            on { this.settings } doReturn settings
        }
        val mirror = mock<CrashReportingMirror> {
            on { isEnabled() } doReturn mirrorEnabled
        }
        mirrorRef?.value = mirror
        val dispatchers = DispatcherProvider(io = mainDispatcherRule.dispatcher, main = mainDispatcherRule.dispatcher)
        return CrashReporting(privacyPreferences, controller, mirror, dispatchers, scope)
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
