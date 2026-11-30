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
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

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

enum class ProbeStartStatus {
    READY,
    FAILED,
    FOREGROUND_PREFERENCE_UNAVAILABLE,
    POLLING_FILTERS_INCOMPLETE,
    POLLING_FILTERS_UNVERIFIED
}

data class DiagnosticsUiState(
    val probeMode: ProbeMode = ProbeMode.CARD_INSPECTOR,
    val report: DeviceCapabilityReport = DeviceCapabilityReport(
        device = "Detecting...",
        nfc = NfcCapabilityInfo(available = false, enabled = false, androidHce = false)
    ),
    val probeStartStatus: ProbeStartStatus = ProbeStartStatus.READY,
    val cardReadFailed: Boolean = false
)

class DiagnosticsViewModel(
    private val capabilityDetector: NfcCapabilityDetector,
    private val tagInspector: MifareTagInspector = MifareTagInspector()
) : ViewModel() {

    private val _probeMode = MutableStateFlow(ProbeMode.CARD_INSPECTOR)
    private val _baseReport = MutableStateFlow(capabilityDetector.detectDeviceCapabilities())
    private data class CardResult(
        val card: CardInspectionInfo? = null,
        val readFailed: Boolean = false
    )

    private val _cardResult = MutableStateFlow(CardResult())
    private val _probeStartStatus = MutableStateFlow(ProbeStartStatus.READY)
    private var tagInspection: Job? = null

    val probeMode: ProbeMode get() = _probeMode.value

    val uiState: StateFlow<DiagnosticsUiState> = combine(
        _probeMode,
        _baseReport,
        _cardResult,
        ReaderProbeEventBus.events,
        _probeStartStatus
    ) { mode, base, cardResult, readerEvents, startStatus ->
        val mergedReport = base.copy(
            card = cardResult.card,
            readerProbeEvents = readerEvents
        )
        DiagnosticsUiState(
            probeMode = mode,
            report = mergedReport,
            probeStartStatus = startStatus,
            cardReadFailed = cardResult.readFailed
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = DiagnosticsUiState(report = _baseReport.value)
    )

    fun refreshDeviceCapabilities(): DeviceCapabilityReport =
        capabilityDetector.detectDeviceCapabilities().also { _baseReport.value = it }

    fun setProbeMode(mode: ProbeMode) {
        _probeMode.value = mode
    }

    fun setProbeStartStatus(status: ProbeStartStatus) {
        _probeStartStatus.value = status
    }

    fun onTagDiscovered(tag: Tag) {
        if (probeMode != ProbeMode.CARD_INSPECTOR || tagInspection?.isActive == true) return
        tagInspection = viewModelScope.launch {
            val card = withContext(Dispatchers.IO) {
                try {
                    tagInspector.inspectTag(tag)
                } catch (_: SecurityException) {
                    null
                } catch (_: IllegalStateException) {
                    null
                }
            }
            _cardResult.value = if (card == null) {
                _cardResult.value.copy(readFailed = true)
            } else {
                CardResult(card)
            }
        }
    }

    fun cancelTagInspection() {
        tagInspection?.cancel()
    }

    fun clearReaderEvents() {
        ReaderProbeEventBus.clear()
    }
}
