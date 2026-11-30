package id.fjulian.zuno

import id.fjulian.zuno.feature.diagnostics.ProbeStartStatus
import org.junit.Assert.assertEquals
import org.junit.Test

class ReaderSnifferHooksTest {
    @Test
    fun `denied foreground preference does not prevent capture registration`() {
        assertCaptureRegistration(ProbeStartStatus.FOREGROUND_PREFERENCE_UNAVAILABLE) { false }
    }

    @Test
    fun `failed foreground preference request does not prevent capture registration`() {
        assertCaptureRegistration(ProbeStartStatus.FOREGROUND_PREFERENCE_UNAVAILABLE) {
            throw IllegalStateException("Activity is not in the foreground")
        }
    }

    @Test
    fun `granted foreground preference reports ready and registers capture`() {
        assertCaptureRegistration(ProbeStartStatus.READY) { true }
    }

    private fun assertCaptureRegistration(status: ProbeStartStatus, requestPreference: () -> Boolean) {
        val registeredHooks = mutableListOf<String>()
        val actual = startReaderSnifferHooks(
            requestPreference = requestPreference,
            registerPollingFilter = { registeredHooks.add("polling filter") },
            registerRfReceiver = { registeredHooks.add("RF receiver") }
        )

        assertEquals(listOf("polling filter", "RF receiver"), registeredHooks)
        assertEquals(status, actual)
    }
}
