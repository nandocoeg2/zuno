package id.fjulian.zuno

import android.content.BroadcastReceiver
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.nfc.NfcAdapter
import android.nfc.cardemulation.CardEmulation
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.core.content.ContextCompat
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import id.fjulian.zuno.core.nfc.NfcCapabilityDetector
import id.fjulian.zuno.core.nfc.ReaderProbeEventBus
import id.fjulian.zuno.core.nfc.ZunoProbeApduService
import id.fjulian.zuno.feature.diagnostics.DiagnosticsScreen
import id.fjulian.zuno.feature.diagnostics.DiagnosticsViewModel
import id.fjulian.zuno.feature.diagnostics.ProbeMode
import id.fjulian.zuno.ui.theme.ZunoTheme

class MainActivity : ComponentActivity() {

    private val viewModel: DiagnosticsViewModel by viewModels {
        object : ViewModelProvider.Factory {
            @Suppress("UNCHECKED_CAST")
            override fun <T : ViewModel> create(modelClass: Class<T>): T {
                return DiagnosticsViewModel(
                    capabilityDetector = NfcCapabilityDetector(applicationContext)
                ) as T
            }
        }
    }

    private var nfcAdapter: NfcAdapter? = null
    private var rfFieldReceiverRegistered = false
    private var lastRfFieldOnTimestampMs: Long = 0L

    private val readerCallback = NfcAdapter.ReaderCallback { tag ->
        viewModel.onTagDiscovered(tag)
    }

    private val rfFieldReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            when (intent?.action) {
                ACTION_RF_FIELD_ON_DETECTED -> {
                    lastRfFieldOnTimestampMs = System.currentTimeMillis()
                    ReaderProbeEventBus.record(
                        eventType = "RF_FIELD_ON",
                        detailHex = "NfcA_Listen",
                        description = "External reader RF field detected (Layer-3 anti-collision active; awaiting ISO-DEP or UID check)"
                    )
                }
                ACTION_RF_FIELD_OFF_DETECTED -> {
                    val now = System.currentTimeMillis()
                    val durationHex = if (lastRfFieldOnTimestampMs > 0L) {
                        "${now - lastRfFieldOnTimestampMs}ms"
                    } else {
                        "-"
                    }
                    lastRfFieldOnTimestampMs = 0L
                    ReaderProbeEventBus.record(
                        eventType = "RF_FIELD_OFF",
                        detailHex = durationHex,
                        description = "External reader RF field dropped (Layer-3 UID interaction ended)"
                    )
                }
            }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        nfcAdapter = NfcAdapter.getDefaultAdapter(this)
        enableEdgeToEdge()
        setContent {
            ZunoTheme {
                val uiState by viewModel.uiState.collectAsState()

                LaunchedEffect(uiState.probeMode) {
                    applyNfcMode(uiState.probeMode)
                }

                DiagnosticsScreen(
                    uiState = uiState,
                    onModeChange = { mode -> viewModel.setProbeMode(mode) },
                    onRefreshCapabilities = { viewModel.refreshDeviceCapabilities() },
                    onClearReaderEvents = { viewModel.clearReaderEvents() }
                )
            }
        }
    }

    override fun onResume() {
        super.onResume()
        viewModel.refreshDeviceCapabilities()
        applyNfcMode(viewModel.uiState.value.probeMode)
    }

    override fun onPause() {
        disableReaderSnifferHooks()
        disableCardReaderMode()
        super.onPause()
    }

    private fun applyNfcMode(mode: ProbeMode) {
        when (mode) {
            ProbeMode.CARD_INSPECTOR -> {
                disableReaderSnifferHooks()
                enableCardReaderMode()
            }
            ProbeMode.READER_SNIFFER -> {
                disableCardReaderMode()
                enableReaderSnifferHooks()
            }
        }
    }

    private fun enableCardReaderMode() {
        val adapter = nfcAdapter ?: return
        if (!adapter.isEnabled) return
        val flags = NfcAdapter.FLAG_READER_NFC_A or
            NfcAdapter.FLAG_READER_NFC_B or
            NfcAdapter.FLAG_READER_NFC_F or
            NfcAdapter.FLAG_READER_NFC_V or
            NfcAdapter.FLAG_READER_SKIP_NDEF_CHECK
        adapter.enableReaderMode(this, readerCallback, flags, null)
    }

    private fun disableCardReaderMode() {
        val adapter = nfcAdapter ?: return
        runCatching { adapter.disableReaderMode(this) }
    }

    private fun enableReaderSnifferHooks() {
        val adapter = nfcAdapter ?: return
        if (!adapter.isEnabled) return

        runCatching {
            val cardEmulation = CardEmulation.getInstance(adapter)
            val serviceComponent = ComponentName(this, ZunoProbeApduService::class.java)
            cardEmulation.setPreferredService(this, serviceComponent)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.VANILLA_ICE_CREAM) {
                cardEmulation.registerPollingLoopPatternFilterForService(
                    serviceComponent,
                    ".*",
                    false
                )
            }
        }

        if (!rfFieldReceiverRegistered) {
            val filter = IntentFilter().apply {
                addAction(ACTION_RF_FIELD_ON_DETECTED)
                addAction(ACTION_RF_FIELD_OFF_DETECTED)
            }
            runCatching {
                ContextCompat.registerReceiver(
                    this,
                    rfFieldReceiver,
                    filter,
                    ContextCompat.RECEIVER_EXPORTED
                )
                rfFieldReceiverRegistered = true
            }
        }
    }

    private fun disableReaderSnifferHooks() {
        if (rfFieldReceiverRegistered) {
            runCatching { unregisterReceiver(rfFieldReceiver) }
            rfFieldReceiverRegistered = false
        }
        val adapter = nfcAdapter ?: return
        runCatching {
            val cardEmulation = CardEmulation.getInstance(adapter)
            cardEmulation.unsetPreferredService(this)
        }
    }

    companion object {
        private const val ACTION_RF_FIELD_ON_DETECTED =
            "com.android.nfc_extras.action.RF_FIELD_ON_DETECTED"
        private const val ACTION_RF_FIELD_OFF_DETECTED =
            "com.android.nfc_extras.action.RF_FIELD_OFF_DETECTED"
    }
}
