package id.fjulian.zuno.core.nfc

import android.nfc.cardemulation.HostApduService
import android.nfc.cardemulation.PollingFrame
import android.os.Build
import android.os.Bundle
import id.fjulian.zuno.core.model.ReaderProbeEvent
import id.fjulian.zuno.core.nfc.MifareTagInspector.Companion.toHexString
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

/**
 * In-memory event bus for capturing passive HCE & PollingFrame events when the phone
 * is held against the elevator NFC reader in Reader Sniffer Mode.
 */
object ReaderProbeEventBus {
    private val _events = MutableStateFlow<List<ReaderProbeEvent>>(emptyList())
    val events: StateFlow<List<ReaderProbeEvent>> = _events.asStateFlow()

    @Volatile
    private var pollingCaptureActive = false

    fun setPollingCaptureActive(active: Boolean) {
        pollingCaptureActive = active
    }

    internal fun recordPollingFrame(eventType: String, detailHex: String, description: String) {
        if (pollingCaptureActive) record(eventType, detailHex, description)
    }

    fun record(eventType: String, detailHex: String = "", description: String = "") {
        val event = ReaderProbeEvent(
            timestampMs = System.currentTimeMillis(),
            eventType = eventType,
            detailHex = detailHex,
            description = description
        )
        _events.update { current -> (current + event).takeLast(50) }
    }

    fun clear() {
        _events.value = emptyList()
    }
}

/**
 * Passive diagnostic HostApduService to inspect whether the elevator reader:
 * 1. Emits Type-A polling frames (via Android 15+ processPollingFrames), and
 * 2. Sends ISO-DEP SELECT AID / APDU commands or drops the link right after anti-collision.
 */
class ZunoProbeApduService : HostApduService() {

    override fun processCommandApdu(commandApdu: ByteArray?, extras: Bundle?): ByteArray {
        val hex = commandApdu?.toHexString().orEmpty()
        ReaderProbeEventBus.record(
            eventType = "COMMAND_APDU",
            detailHex = hex,
            description = "Reader sent ISO-DEP APDU (${commandApdu?.size ?: 0} bytes)"
        )
        // Return ISO 7816-4 '6A 82' (File / Application not found) as a safe read-only probe response
        return byteArrayOf(0x6A.toByte(), 0x82.toByte())
    }

    override fun onDeactivated(reason: Int) {
        val reasonText = when (reason) {
            DEACTIVATION_LINK_LOSS -> "DEACTIVATION_LINK_LOSS (RF field dropped / UID-only reader)"
            DEACTIVATION_DESELECTED -> "DEACTIVATION_DESELECTED (AID deselected by reader)"
            else -> "UNKNOWN_REASON ($reason)"
        }
        ReaderProbeEventBus.record(
            eventType = "DEACTIVATED",
            detailHex = reason.toString(),
            description = reasonText
        )
    }

    override fun processPollingFrames(frames: List<PollingFrame>) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.VANILLA_ICE_CREAM) {
            for (frame in frames) {
                val typeLabel = when (frame.type) {
                    PollingFrame.POLLING_LOOP_TYPE_A -> "TYPE_A"
                    PollingFrame.POLLING_LOOP_TYPE_B -> "TYPE_B"
                    PollingFrame.POLLING_LOOP_TYPE_F -> "TYPE_F"
                    PollingFrame.POLLING_LOOP_TYPE_ON -> "RF_FIELD_ON"
                    PollingFrame.POLLING_LOOP_TYPE_OFF -> "RF_FIELD_OFF"
                    PollingFrame.POLLING_LOOP_TYPE_UNKNOWN -> "TYPE_UNKNOWN"
                    else -> "TYPE_${frame.type}"
                }
                val dataHex = frame.data.toHexString()
                ReaderProbeEventBus.recordPollingFrame(
                    eventType = "POLLING_FRAME_$typeLabel",
                    detailHex = dataHex,
                    description = "VendorGain=${frame.vendorSpecificGain}, TriggeredAutoTransact=${frame.triggeredAutoTransact}"
                )
            }
        }
    }
}
