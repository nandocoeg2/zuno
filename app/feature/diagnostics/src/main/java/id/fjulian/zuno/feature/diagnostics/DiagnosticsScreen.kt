package id.fjulian.zuno.feature.diagnostics

import android.content.ActivityNotFoundException
import android.content.ClipData
import android.content.ClipDescription
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.PersistableBundle
import android.provider.Settings
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SecondaryTabRow
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import id.fjulian.zuno.core.model.CardInspectionInfo
import id.fjulian.zuno.core.model.NfcCapabilityInfo
import id.fjulian.zuno.core.model.ReaderProbeEvent
import java.text.DateFormat
import java.util.Date
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DiagnosticsScreen(
    uiState: DiagnosticsUiState,
    onModeChange: (ProbeMode) -> Unit,
    onRefreshCapabilities: () -> Unit,
    onClearReaderEvents: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val snackbar = remember { SnackbarHostState() }
    val report = uiState.report
    val availability = report.nfc.availabilityFor(uiState.probeMode)
    var showCapabilities by rememberSaveable { mutableStateOf(false) }
    var showJson by rememberSaveable { mutableStateOf(false) }

    fun showFeedback(message: String) {
        scope.launch {
            snackbar.currentSnackbarData?.dismiss()
            snackbar.showSnackbar(message)
        }
    }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        topBar = { TopAppBar(title = { Text("Zuno", fontWeight = FontWeight.Bold) }) },
        snackbarHost = { SnackbarHost(snackbar) }
    ) { innerPadding ->
        Box(Modifier.fillMaxSize().padding(innerPadding), contentAlignment = Alignment.TopCenter) {
            Column(Modifier.widthIn(max = 640.dp).fillMaxWidth()) {
                SecondaryTabRow(selectedTabIndex = uiState.probeMode.ordinal) {
                    ProbeMode.entries.forEach { mode ->
                        Tab(
                            selected = uiState.probeMode == mode,
                            onClick = { onModeChange(mode) },
                            text = { Text(mode.title) }
                        )
                    }
                }
                key(uiState.probeMode) {
                    Column(
                        modifier = Modifier.fillMaxWidth()
                            .verticalScroll(rememberScrollState())
                            .padding(start = 20.dp, top = 20.dp, end = 20.dp, bottom = 28.dp),
                        verticalArrangement = Arrangement.spacedBy(16.dp)
                    ) {
                        ProbeStatus(
                            mode = uiState.probeMode,
                            availability = availability,
                            startStatus = uiState.probeStartStatus,
                            onOpenSettings = {
                                if (!context.tryStartActivity(Intent(Settings.ACTION_NFC_SETTINGS)) &&
                                    !context.tryStartActivity(Intent(Settings.ACTION_WIRELESS_SETTINGS))
                                ) {
                                    showFeedback("Open Android Settings and look for NFC.")
                                }
                            },
                            onRetry = onRefreshCapabilities
                        )

                        when (uiState.probeMode) {
                            ProbeMode.CARD_INSPECTOR -> CardInspectionSection(
                                card = report.card,
                                readFailed = uiState.cardReadFailed
                            )
                            ProbeMode.READER_SNIFFER -> ReaderSnifferSection(report.readerProbeEvents) {
                                onClearReaderEvents()
                                showFeedback("Reader log cleared.")
                            }
                        }

                        DeviceNfcSection(
                            device = report.device,
                            sdk = report.sdkInt,
                            nfc = report.nfc,
                            expanded = showCapabilities,
                            onToggle = { showCapabilities = !showCapabilities },
                            onRefresh = {
                                onRefreshCapabilities()
                                showFeedback("Device capabilities refreshed.")
                            }
                        )

                        JsonReportSection(
                            jsonText = if (showJson) remember(report) { report.toPrettyJson() } else null,
                            onToggle = { showJson = !showJson },
                            onCopy = {
                                val copied = context.copyReport(report.toPrettyJson())
                                if (!copied) showFeedback("Couldn’t copy the report.")
                                else if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) {
                                    showFeedback("JSON report copied.")
                                }
                            },
                            onShare = {
                                val json = report.toPrettyJson()
                                if (!context.shareReport(report.device, json)) {
                                    showFeedback(
                                        if (context.copyReport(json)) "No sharing app found. JSON copied instead."
                                        else "No sharing app found. Open the JSON preview to select the text."
                                    )
                                }
                            }
                        )
                    }
                }
            }
        }
    }
}

private val ProbeMode.title: String
    get() = when (this) {
        ProbeMode.CARD_INSPECTOR -> "Card inspector"
        ProbeMode.READER_SNIFFER -> "Reader log"
    }

@Composable
private fun ProbeStatus(
    mode: ProbeMode,
    availability: ProbeAvailability,
    startStatus: ProbeStartStatus,
    onOpenSettings: () -> Unit,
    onRetry: () -> Unit
) {
    val (status, description) = when (availability) {
        ProbeAvailability.UNAVAILABLE ->
            "NFC unavailable" to "No NFC adapter is available on this device. You can still view and export its diagnostics."
        ProbeAvailability.DISABLED ->
            "NFC is off" to "Turn on NFC in Android settings, then return to Zuno."
        ProbeAvailability.UNSUPPORTED ->
            "Reader log not supported" to "This mode needs host card emulation (HCE), which this device does not support."
        ProbeAvailability.READY -> when {
            startStatus == ProbeStartStatus.FAILED ->
                "Couldn’t start NFC" to "Check that NFC is enabled and try starting this mode again."
            startStatus == ProbeStartStatus.FOREGROUND_PREFERENCE_UNAVAILABLE ->
                "Reader log may be limited" to
                    "Android didn’t give Zuno foreground priority. Reader events may still appear below."
            startStatus == ProbeStartStatus.POLLING_FILTERS_INCOMPLETE ->
                "Reader log may be limited" to
                    "Android couldn’t register all polling filters. Events Android still delivers will appear below."
            startStatus == ProbeStartStatus.POLLING_FILTERS_UNVERIFIED ->
                "Reader log may be limited" to
                    "Android 15 can reset polling filters without notifying Zuno. If reader frames stop appearing, try turning NFC off and back on."
            mode == ProbeMode.CARD_INSPECTOR ->
                "Ready to scan" to "Hold your NFC card against the back of your phone until a result appears."
            else -> "Ready for reader events" to "Hold your phone against the NFC reader. Events Android exposes will appear below."
        }
    }
    val failed = availability == ProbeAvailability.READY && startStatus == ProbeStartStatus.FAILED
    val colors = MaterialTheme.colorScheme
    val contentColor = if (failed) colors.onErrorContainer else colors.onPrimaryContainer
    Card(
        modifier = Modifier.fillMaxWidth().semantics { liveRegion = LiveRegionMode.Polite },
        shape = RoundedCornerShape(26.dp),
        colors = CardDefaults.cardColors(
            containerColor = if (failed) colors.errorContainer else colors.primaryContainer,
            contentColor = contentColor
        )
    ) {
        Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("DEVICE DIAGNOSTICS", style = MaterialTheme.typography.labelMedium)
                Canvas(Modifier.size(28.dp)) {
                    val step = size.height / 4f
                    repeat(3) { index ->
                        val radius = step * (index + 1)
                        drawArc(
                            color = contentColor,
                            startAngle = -48f,
                            sweepAngle = 96f,
                            useCenter = false,
                            topLeft = Offset(step - radius, center.y - radius),
                            size = Size(radius * 2, radius * 2),
                            style = Stroke(width = 1.6.dp.toPx())
                        )
                    }
                }
            }
            Text(status, Modifier.semantics { heading() }, style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.SemiBold)
            Text(description, style = MaterialTheme.typography.bodyMedium)
            if (availability == ProbeAvailability.DISABLED) {
                Button(onClick = onOpenSettings) { Text("Open NFC settings") }
            } else if (failed) {
                Button(onClick = onRetry) { Text("Try again") }
            }
        }
    }
}

@Composable
private fun DeviceNfcSection(
    device: String,
    sdk: Int,
    nfc: NfcCapabilityInfo,
    expanded: Boolean,
    onToggle: () -> Unit,
    onRefresh: () -> Unit
) {
    DiagnosticPanel("This device") {
        SupportingText("$device · Android API $sdk")
        if (expanded) {
            HorizontalDivider()
            KeyValueRow("NFC hardware", nfc.available.yesNo())
            KeyValueRow("NFC enabled", nfc.enabled.yesNo())
            KeyValueRow("Host card emulation", nfc.androidHce.yesNo())
            KeyValueRow("HCE-F (FeliCa)", nfc.androidHceNfcF.yesNo())
            KeyValueRow("Off-host eSE", nfc.offHostEse.yesNo())
            KeyValueRow("Off-host UICC", nfc.offHostUicc.yesNo())
            KeyValueRow("Observe mode", nfc.observeModeSupported.yesNo())
        }
        TextButton(onClick = onToggle) { Text(if (expanded) "Hide capabilities" else "Show capabilities") }
        if (expanded) OutlinedButton(onClick = onRefresh) { Text("Refresh capabilities") }
    }
}

@Composable
private fun CardInspectionSection(card: CardInspectionInfo?, readFailed: Boolean) {
    DiagnosticPanel(if (card == null) "Card result" else "Latest card result") {
        if (readFailed) {
            Text("The latest scan couldn’t be read.", color = MaterialTheme.colorScheme.error,
                modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite })
        }
        if (card == null) {
            SupportingText("No card scanned yet. Card details will appear here after a successful scan.")
        } else {
            KeyValueRow("Technology", card.technology)
            KeyValueRow("UID (hex)", card.uidHex)
            KeyValueRow("ATQA / SAK", "${card.atqaHex ?: "—"} / ${card.sakHex ?: "—"}")
            card.sizeBytes?.let { size ->
                KeyValueRow("Memory", "$size B · ${card.sectorCount ?: "—"} sectors · ${card.blockCount ?: "—"} blocks")
            }
            KeyValueRow("Sector 0 default key A", card.sector0DefaultKeyA?.yesNo() ?: "Not tested")
            KeyValueRow("Sector 0 data all zero", card.sector0DataAllZero?.yesNo() ?: "Not tested")
            KeyValueRow("Authentication profile", card.authProfile.replace('_', ' ').lowercase())
            KeyValueRow("Technologies", card.techList.joinToString("\n") { it.substringAfterLast('.') })
        }
    }
}

@Composable
private fun ReaderSnifferSection(events: List<ReaderProbeEvent>, onClear: () -> Unit) {
    var confirmClear by rememberSaveable { mutableStateOf(false) }
    DiagnosticPanel("Captured events") {
        if (events.isEmpty()) {
            SupportingText("No events captured yet. Reader activity reported by Android will appear here.")
        } else {
            SupportingText("Showing ${events.size} · newest first")
            val timeFormat = remember { DateFormat.getTimeInstance(DateFormat.MEDIUM) }
            SelectionContainer {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    events.asReversed().forEach { event ->
                        Column(
                            modifier = Modifier.fillMaxWidth()
                                .background(MaterialTheme.colorScheme.surfaceVariant, RoundedCornerShape(12.dp))
                                .padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text(event.eventType.replace('_', ' '),
                                style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
                            SupportingText(timeFormat.format(Date(event.timestampMs)))
                            if (event.detailHex.isNotEmpty()) {
                                Text(event.detailHex, fontFamily = FontFamily.Monospace,
                                    style = MaterialTheme.typography.bodySmall)
                            }
                            if (event.description.isNotEmpty()) SupportingText(event.description)
                        }
                    }
                }
            }
        }
        OutlinedButton(onClick = { confirmClear = true }, enabled = events.isNotEmpty()) { Text("Clear log") }
    }
    if (confirmClear && events.isNotEmpty()) {
        AlertDialog(
            onDismissRequest = { confirmClear = false },
            title = { Text("Clear reader log?") },
            text = { Text("This removes the captured reader events from the current report.") },
            confirmButton = {
                TextButton(onClick = {
                    confirmClear = false
                    onClear()
                }) { Text("Clear events") }
            },
            dismissButton = { TextButton(onClick = { confirmClear = false }) { Text("Cancel") } }
        )
    }
}

@Composable
private fun JsonReportSection(jsonText: String?, onToggle: () -> Unit, onCopy: () -> Unit, onShare: () -> Unit) {
    DiagnosticPanel("Diagnostic report") {
        SupportingText("Export device capabilities, the latest card result, and reader events as JSON text.")
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(onClick = onCopy, modifier = Modifier.weight(1f)) { Text("Copy JSON") }
            Button(onClick = onShare, modifier = Modifier.weight(1f)) { Text("Share JSON") }
        }
        TextButton(onClick = onToggle) { Text(if (jsonText == null) "Show JSON" else "Hide JSON") }
        if (jsonText != null) {
            SelectionContainer {
                Text(
                    text = jsonText,
                    modifier = Modifier.fillMaxWidth()
                        .background(MaterialTheme.colorScheme.surfaceVariant, RoundedCornerShape(12.dp))
                        .padding(12.dp),
                    style = MaterialTheme.typography.bodySmall,
                    fontFamily = FontFamily.Monospace
                )
            }
        }
    }
}

@Composable
private fun DiagnosticPanel(title: String, content: @Composable ColumnScope.() -> Unit) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer)
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(title, Modifier.semantics { heading() }, style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold)
            content()
        }
    }
}

@Composable
private fun SupportingText(text: String) {
    Text(text, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
}

@Composable
private fun KeyValueRow(label: String, value: String) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(label, Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(value, Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium,
            fontWeight = FontWeight.Medium)
    }
}

private fun Boolean.yesNo(): String = if (this) "Yes" else "No"

private fun Context.copyReport(json: String): Boolean {
    val clipboard = getSystemService(ClipboardManager::class.java) ?: return false
    val clip = ClipData.newPlainText("Zuno diagnostic report", json)
    clip.description.extras = PersistableBundle().apply {
        putBoolean(ClipDescription.EXTRA_IS_SENSITIVE, true)
    }
    clipboard.setPrimaryClip(clip)
    return true
}

private fun Context.shareReport(device: String, json: String): Boolean {
    val send = Intent(Intent.ACTION_SEND).apply {
        type = "text/plain"
        putExtra(Intent.EXTRA_SUBJECT, "Zuno diagnostic report — $device")
        putExtra(Intent.EXTRA_TEXT, json)
    }
    if (packageManager.queryIntentActivities(send, PackageManager.MATCH_DEFAULT_ONLY).isEmpty()) return false
    return tryStartActivity(Intent.createChooser(send, "Share diagnostic report"))
}

private fun Context.tryStartActivity(intent: Intent): Boolean = try {
    startActivity(intent)
    true
} catch (_: ActivityNotFoundException) {
    false
}
