package id.fjulian.zuno.feature.diagnostics

import android.nfc.Tag
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import id.fjulian.zuno.core.model.CardInspectionInfo
import id.fjulian.zuno.core.model.DeviceCapabilityReport
import id.fjulian.zuno.core.model.NfcCapabilityInfo
import id.fjulian.zuno.core.nfc.MifareTagInspector
import id.fjulian.zuno.core.nfc.NfcCapabilityDetector
import id.fjulian.zuno.core.nfc.ReaderProbeEventBus
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

enum class ProbeMode {
    /**
     * Enables NfcAdapter.enableReaderMode() so the phone acts as an NFC reader
     * to inspect the physical MIFARE Classic 1K card (UID_72F96B51).
     */
    CARD_INSPECTOR,

    /**
     * Disables ReaderMode so the phone enters NFC Listen Mode (HCE / PollingFrame Sniffer)
     * when tapped against the elevator NFC reader.
     */
    READER_SNIFFER
}

data class DiagnosticsUiState(
    val probeMode: ProbeMode = ProbeMode.CARD_INSPECTOR,
    val report: DeviceCapabilityReport = DeviceCapabilityReport(
        device = "Detecting...",
        nfc = NfcCapabilityInfo(available = false, enabled = false, androidHce = false)
    ),
    val lastStatusMessage: String = "Tap your MIFARE Classic 1K card to the back of the phone."
)

class DiagnosticsViewModel(
    private val capabilityDetector: NfcCapabilityDetector,
    private val tagInspector: MifareTagInspector = MifareTagInspector()
) : ViewModel() {

    private val _probeMode = MutableStateFlow(ProbeMode.CARD_INSPECTOR)
    private val _baseReport = MutableStateFlow(capabilityDetector.detectDeviceCapabilities())
    private val _cardInfo = MutableStateFlow<CardInspectionInfo?>(null)
    private val _statusMessage = MutableStateFlow(
        "Card Inspector active: Tap your MIFARE Classic 1K access card to the phone."
    )

    val uiState: StateFlow<DiagnosticsUiState> = combine(
        _probeMode,
        _baseReport,
        _cardInfo,
        ReaderProbeEventBus.events,
        _statusMessage
    ) { mode, base, card, readerEvents, message ->
        val mergedReport = base.copy(
            card = card,
            readerProbeEvents = readerEvents
        )
        DiagnosticsUiState(
            probeMode = mode,
            report = mergedReport,
            lastStatusMessage = message
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = DiagnosticsUiState(report = _baseReport.value)
    )

    fun refreshDeviceCapabilities() {
        _baseReport.value = capabilityDetector.detectDeviceCapabilities()
    }

    fun setProbeMode(mode: ProbeMode) {
        _probeMode.value = mode
        _statusMessage.value = when (mode) {
            ProbeMode.CARD_INSPECTOR ->
                "Card Inspector active: Tap physical MIFARE Classic 1K card to phone."
            ProbeMode.READER_SNIFFER ->
                "Reader Sniffer (Listen Mode) active: Hold phone against elevator reader."
        }
    }

    fun onTagDiscovered(tag: Tag) {
        viewModelScope.launch(Dispatchers.IO) {
            val inspected = tagInspector.inspectTag(tag)
            _cardInfo.value = inspected
            _statusMessage.value =
                "Scanned ${inspected.technology} (UID: ${inspected.uidHex}, Profile: ${inspected.authProfile})"
        }
    }

    fun clearReaderEvents() {
        ReaderProbeEventBus.clear()
        _statusMessage.value = "Cleared Reader Sniffer log."
    }
}
