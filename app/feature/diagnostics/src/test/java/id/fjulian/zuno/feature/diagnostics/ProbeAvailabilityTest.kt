package id.fjulian.zuno.feature.diagnostics

import id.fjulian.zuno.core.model.NfcCapabilityInfo
import org.junit.Assert.assertEquals
import org.junit.Test

class ProbeAvailabilityTest {

    @Test
    fun `no hardware takes priority over other flags in both modes`() {
        val nfc = NfcCapabilityInfo(available = false, enabled = false, androidHce = false)

        ProbeMode.entries.forEach { mode ->
            assertEquals(ProbeAvailability.UNAVAILABLE, nfc.availabilityFor(mode))
        }
    }

    @Test
    fun `disabled NFC can be enabled for either supported mode`() {
        val nfc = NfcCapabilityInfo(available = true, enabled = false, androidHce = true)

        ProbeMode.entries.forEach { mode ->
            assertEquals(ProbeAvailability.DISABLED, nfc.availabilityFor(mode))
        }
    }

    @Test
    fun `card inspection does not require HCE but reader log does`() {
        val nfc = NfcCapabilityInfo(available = true, enabled = true, androidHce = false)

        assertEquals(ProbeAvailability.READY, nfc.availabilityFor(ProbeMode.CARD_INSPECTOR))
        assertEquals(ProbeAvailability.UNSUPPORTED, nfc.availabilityFor(ProbeMode.READER_SNIFFER))
        assertEquals(
            ProbeAvailability.UNSUPPORTED,
            nfc.copy(enabled = false).availabilityFor(ProbeMode.READER_SNIFFER)
        )
    }

    @Test
    fun `enabled NFC and HCE are ready for both modes`() {
        val nfc = NfcCapabilityInfo(available = true, enabled = true, androidHce = true)

        ProbeMode.entries.forEach { mode ->
            assertEquals(ProbeAvailability.READY, nfc.availabilityFor(mode))
        }
    }
}
