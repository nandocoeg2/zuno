package id.fjulian.zuno.core.nfc

import org.junit.Assert.assertEquals
import org.junit.Test

class ReaderProbeEventBusTest {
    @Test
    fun `polling callbacks are logged only during reader capture`() {
        ReaderProbeEventBus.clear()
        try {
            ReaderProbeEventBus.setPollingCaptureActive(false)
            ReaderProbeEventBus.recordPollingFrame("inactive", "00", "")
            ReaderProbeEventBus.setPollingCaptureActive(true)
            ReaderProbeEventBus.recordPollingFrame("active", "01", "")
            ReaderProbeEventBus.setPollingCaptureActive(false)
            ReaderProbeEventBus.recordPollingFrame("inactive again", "02", "")

            assertEquals(listOf("active"), ReaderProbeEventBus.events.value.map { it.eventType })
        } finally {
            ReaderProbeEventBus.setPollingCaptureActive(false)
            ReaderProbeEventBus.clear()
        }
    }
}
