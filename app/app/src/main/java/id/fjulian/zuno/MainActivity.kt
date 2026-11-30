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
import android.util.Log
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.annotation.RequiresApi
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
import id.fjulian.zuno.feature.diagnostics.ProbeAvailability
import id.fjulian.zuno.feature.diagnostics.ProbeMode
import id.fjulian.zuno.feature.diagnostics.ProbeStartStatus
import id.fjulian.zuno.feature.diagnostics.availabilityFor
import id.fjulian.zuno.ui.theme.ZunoTheme
import java.util.concurrent.Executors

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
    private var appliedMode: ProbeMode? = null
    private var adapterStateReceiverRegistered = false
    private var rfFieldReceiverRegistered = false
    private class PollingFilterSession(val filters: ReaderPollingFilters, val reuse: Boolean)
    private var pollingFilterSession: PollingFilterSession? = null
    private var lastRfFieldOnTimestampMs: Long = 0L

    private val readerCallback = NfcAdapter.ReaderCallback { tag ->
        mainExecutor.execute {
            if (appliedMode == ProbeMode.CARD_INSPECTOR) viewModel.onTagDiscovered(tag)
        }
    }

    private val adapterStateReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            if (adapterStateReceiverRegistered && intent?.action == NfcAdapter.ACTION_ADAPTER_STATE_CHANGED) {
                refreshAndApplyNfcMode()
            }
        }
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

                DiagnosticsScreen(
                    uiState = uiState,
                    onModeChange = { mode ->
                        viewModel.setProbeMode(mode)
                        refreshAndApplyNfcMode()
                    },
                    onRefreshCapabilities = ::refreshAndApplyNfcMode,
                    onClearReaderEvents = { viewModel.clearReaderEvents() }
                )
            }
        }
    }

    override fun onResume() {
        super.onResume()
        if (nfcAdapter != null) {
            ContextCompat.registerReceiver(
                this,
                adapterStateReceiver,
                IntentFilter(NfcAdapter.ACTION_ADAPTER_STATE_CHANGED),
                ContextCompat.RECEIVER_EXPORTED
            )
            adapterStateReceiverRegistered = true
        }
        refreshAndApplyNfcMode()
    }

    override fun onPause() {
        if (adapterStateReceiverRegistered) {
            adapterStateReceiverRegistered = false
            unregisterReceiver(adapterStateReceiver)
        }
        stopNfcMode()
        super.onPause()
    }

    private fun refreshAndApplyNfcMode() {
        val capabilities = viewModel.refreshDeviceCapabilities().nfc
        val mode = viewModel.probeMode
        if (capabilities.availabilityFor(mode) != ProbeAvailability.READY) {
            stopNfcMode()
            viewModel.setProbeStartStatus(ProbeStartStatus.READY)
            return
        }
        if (appliedMode == mode) return
        stopNfcMode()
        val status = when (mode) {
            ProbeMode.CARD_INSPECTOR ->
                if (enableCardReaderMode()) ProbeStartStatus.READY else ProbeStartStatus.FAILED
            ProbeMode.READER_SNIFFER -> enableReaderSnifferHooks()
        }
        appliedMode = mode.takeIf { status != ProbeStartStatus.FAILED }
        viewModel.setProbeStartStatus(status)
    }

    private fun stopNfcMode() {
        when (appliedMode) {
            ProbeMode.CARD_INSPECTOR -> {
                disableCardReaderMode()
                viewModel.cancelTagInspection()
            }
            ProbeMode.READER_SNIFFER -> disableReaderSnifferHooks()
            null -> Unit
        }
        appliedMode = null
    }

    private fun enableCardReaderMode(): Boolean {
        val adapter = nfcAdapter ?: return false
        if (!adapter.isEnabled) return false
        val flags = NfcAdapter.FLAG_READER_NFC_A or
            NfcAdapter.FLAG_READER_NFC_B or
            NfcAdapter.FLAG_READER_NFC_F or
            NfcAdapter.FLAG_READER_NFC_V or
            NfcAdapter.FLAG_READER_SKIP_NDEF_CHECK
        return runCatching { adapter.enableReaderMode(this, readerCallback, flags, null) }.isSuccess
    }

    private fun disableCardReaderMode() {
        val adapter = nfcAdapter ?: return
        runCatching { adapter.disableReaderMode(this) }
    }

    private fun enableReaderSnifferHooks(): ProbeStartStatus {
        val adapter = nfcAdapter ?: return ProbeStartStatus.FAILED
        if (!adapter.isEnabled) return ProbeStartStatus.FAILED

        val serviceComponent = ComponentName(this, ZunoProbeApduService::class.java)
        ReaderProbeEventBus.setPollingCaptureActive(true)
        return startReaderSnifferHooks(
            requestPreference = {
                CardEmulation.getInstance(adapter).setPreferredService(this, serviceComponent)
            },
            registerPollingFilter = {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.VANILLA_ICE_CREAM) {
                    startPollingFilters(adapter, serviceComponent)
                }
            },
            registerRfReceiver = ::registerRfFieldReceiver
        )
    }

    @RequiresApi(Build.VERSION_CODES.VANILLA_ICE_CREAM)
    private fun startPollingFilters(adapter: NfcAdapter, serviceComponent: ComponentName) {
        val reuse = Build.VERSION.SDK_INT == Build.VERSION_CODES.VANILLA_ICE_CREAM
        val filters = if (reuse) android15PollingFilters else ReaderPollingFilters()
        val session = PollingFilterSession(filters, reuse)
        pollingFilterSession = session
        pollingFilterExecutor.execute {
            val emulation = runCatching { CardEmulation.getInstance(adapter) }.getOrNull()
            val count = filters.register { pattern ->
                emulation?.registerPollingLoopPatternFilterForService(serviceComponent, pattern, false) == true
            }
            mainExecutor.execute {
                if (pollingFilterSession === session) {
                    val total = ReaderPollingFilters.patterns.size
                    if (count < total) {
                        Log.w(TAG, "Registered $count of $total reader polling filters; capture may be limited")
                        viewModel.setProbeStartStatus(ProbeStartStatus.POLLING_FILTERS_INCOMPLETE)
                    } else {
                        Log.d(TAG, "Registered all $total reader polling filters")
                    }
                }
            }
        }
    }

    private fun registerRfFieldReceiver() {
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
        ReaderProbeEventBus.setPollingCaptureActive(false)
        lastRfFieldOnTimestampMs = 0L
        if (rfFieldReceiverRegistered) {
            runCatching { unregisterReceiver(rfFieldReceiver) }
            rfFieldReceiverRegistered = false
        }
        val adapter = nfcAdapter ?: return
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.VANILLA_ICE_CREAM) {
            val session = pollingFilterSession
            pollingFilterSession = null
            if (session != null && !session.reuse) {
                val filters = session.filters
                filters.cancel()
                val serviceComponent = ComponentName(this, ZunoProbeApduService::class.java)
                pollingFilterExecutor.execute {
                    val emulation = runCatching { CardEmulation.getInstance(adapter) }.getOrNull()
                    val failures = filters.unregister { pattern ->
                        emulation?.removePollingLoopPatternFilterForService(serviceComponent, pattern) == true
                    }
                    if (failures > 0) Log.w(TAG, "Could not remove $failures reader polling filters")
                }
            }
        }
        runCatching {
            val cardEmulation = CardEmulation.getInstance(adapter)
            cardEmulation.unsetPreferredService(this)
        }
    }

    companion object {
        private val pollingFilterExecutor = Executors.newSingleThreadExecutor()
        private val android15PollingFilters = ReaderPollingFilters()
        private const val TAG = "ZunoReaderLog"
        private const val ACTION_RF_FIELD_ON_DETECTED =
            "com.android.nfc_extras.action.RF_FIELD_ON_DETECTED"
        private const val ACTION_RF_FIELD_OFF_DETECTED =
            "com.android.nfc_extras.action.RF_FIELD_OFF_DETECTED"
    }
}
