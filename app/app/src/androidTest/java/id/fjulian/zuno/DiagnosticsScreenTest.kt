package id.fjulian.zuno

import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import id.fjulian.zuno.core.model.DeviceCapabilityReport
import id.fjulian.zuno.core.model.NfcCapabilityInfo
import id.fjulian.zuno.core.model.ReaderProbeEvent
import id.fjulian.zuno.feature.diagnostics.DiagnosticsScreen
import id.fjulian.zuno.feature.diagnostics.DiagnosticsUiState
import id.fjulian.zuno.feature.diagnostics.ProbeMode
import id.fjulian.zuno.feature.diagnostics.ProbeStartStatus
import id.fjulian.zuno.ui.theme.ZunoTheme
import org.junit.Rule
import org.junit.Test

class DiagnosticsScreenTest {

    @get:Rule
    val compose = createComposeRule()

    @Test
    fun unavailableNfcDoesNotOfferActiveProbesAndStillShowsTheReport() {
        showDiagnostics(DiagnosticsUiState(report = report(available = false, enabled = false)))

        compose.onNodeWithText("NFC unavailable").assertExists()
        compose.onNodeWithText("Ready to scan").assertDoesNotExist()
        compose.onNodeWithText("Reader log").performClick()
        compose.onNodeWithText("NFC unavailable").assertExists()
        compose.onNodeWithText("Ready for reader events").assertDoesNotExist()
        compose.onNodeWithText("Clear log").assertIsNotEnabled()
        compose.onNodeWithText("Show JSON").performScrollTo().performClick()
        compose.onNodeWithText("\"available\": false", substring = true).assertExists()
    }

    @Test
    fun disabledNfcShowsASettingsActionInsteadOfScanInstructions() {
        showDiagnostics(DiagnosticsUiState(report = report(available = true, enabled = false)))

        compose.onNodeWithText("NFC is off").assertExists()
        compose.onNodeWithText("Open NFC settings").assertExists()
        compose.onNodeWithText("Ready to scan").assertDoesNotExist()
    }

    @Test
    fun pollingFilterWarningDoesNotHideCapturedEvents() {
        val readerReport = report(available = true, enabled = true).copy(
            readerProbeEvents = listOf(ReaderProbeEvent(1L, "MOCK_READER_EVENT"))
        )
        showDiagnostics(DiagnosticsUiState(
            probeMode = ProbeMode.READER_SNIFFER,
            report = readerReport,
            probeStartStatus = ProbeStartStatus.POLLING_FILTERS_INCOMPLETE
        ))

        compose.onNodeWithText("Reader log may be limited").assertExists()
        compose.onNodeWithText("MOCK READER EVENT").assertExists()
    }

    @Test
    fun unverifiedPollingFiltersShowRecoveryAdviceInsteadOfReadyStatus() {
        showDiagnostics(DiagnosticsUiState(
            probeMode = ProbeMode.READER_SNIFFER,
            report = report(available = true, enabled = true).copy(sdkInt = 35),
            probeStartStatus = ProbeStartStatus.POLLING_FILTERS_UNVERIFIED
        ))

        compose.onNodeWithText("Reader log may be limited").assertExists()
        compose.onNodeWithText("try turning NFC off and back on", substring = true).assertExists()
        compose.onNodeWithText("Ready for reader events").assertDoesNotExist()
    }

    @Test
    fun populatedReaderLogRequiresConfirmationBeforeClearing() {
        val initialReport = report(available = true, enabled = true).copy(
            readerProbeEvents = listOf(ReaderProbeEvent(1L, "MOCK_READER_EVENT"))
        )
        showDiagnostics(DiagnosticsUiState(probeMode = ProbeMode.READER_SNIFFER, report = initialReport))

        compose.onNodeWithText("Clear log").performScrollTo().performClick()
        compose.onNodeWithText("Clear reader log?").assertExists()
        compose.onNodeWithText("Cancel").performClick()
        compose.onNodeWithText("MOCK READER EVENT").assertExists()
        compose.onNodeWithText("Clear log").performScrollTo().performClick()
        compose.onNodeWithText("Clear events").performClick()
        compose.onNodeWithText("MOCK READER EVENT").assertDoesNotExist()
        compose.onNodeWithText("Clear log").assertIsNotEnabled()
    }

    private fun showDiagnostics(initialState: DiagnosticsUiState) {
        val state = mutableStateOf(initialState)
        compose.setContent {
            ZunoTheme {
                DiagnosticsScreen(
                    uiState = state.value,
                    onModeChange = { state.value = state.value.copy(probeMode = it) },
                    onRefreshCapabilities = {},
                    onClearReaderEvents = {
                        state.value = state.value.copy(report = state.value.report.copy(readerProbeEvents = emptyList()))
                    }
                )
            }
        }
    }

    private fun report(available: Boolean, enabled: Boolean) = DeviceCapabilityReport(
        device = "Test device",
        sdkInt = 36,
        nfc = NfcCapabilityInfo(available = available, enabled = enabled, androidHce = available)
    )
}
