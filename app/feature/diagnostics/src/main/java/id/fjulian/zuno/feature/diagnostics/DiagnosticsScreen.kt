package id.fjulian.zuno.feature.diagnostics

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import id.fjulian.zuno.core.model.CardInspectionInfo
import id.fjulian.zuno.core.model.NfcCapabilityInfo
import id.fjulian.zuno.core.model.ReaderProbeEvent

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
    val jsonReport = uiState.report.toPrettyJson()

    Scaffold(
        modifier = modifier.fillMaxSize(),
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(
                            text = "Zuno NFC Capability Probe",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "${uiState.report.device} (API ${uiState.report.sdkInt})",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            )
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .padding(horizontal = 16.dp)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            ModeSelectorBar(
                currentMode = uiState.probeMode,
                onModeChange = onModeChange
            )

            StatusBanner(statusMessage = uiState.lastStatusMessage)

            DeviceNfcSection(
                nfc = uiState.report.nfc,
                onRefresh = onRefreshCapabilities
            )

            if (uiState.probeMode == ProbeMode.CARD_INSPECTOR) {
                CardInspectionSection(card = uiState.report.card)
            } else {
                ReaderSnifferSection(
                    events = uiState.report.readerProbeEvents,
                    onClear = onClearReaderEvents
                )
            }

            JsonReportSection(
                jsonText = jsonReport,
                onCopyJson = { copyToClipboard(context, jsonReport) },
                onShareJson = { shareJsonReport(context, uiState.report.device, jsonReport) }
            )

            Spacer(modifier = Modifier.height(24.dp))
        }
    }
}

@Composable
private fun ModeSelectorBar(
    currentMode: ProbeMode,
    onModeChange: (ProbeMode) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        FilterChip(
            selected = currentMode == ProbeMode.CARD_INSPECTOR,
            onClick = { onModeChange(ProbeMode.CARD_INSPECTOR) },
            label = { Text("1. Card Inspector (Read Tag)") },
            modifier = Modifier.weight(1f)
        )
        FilterChip(
            selected = currentMode == ProbeMode.READER_SNIFFER,
            onClick = { onModeChange(ProbeMode.READER_SNIFFER) },
            label = { Text("2. Reader Sniffer (Tap Lift)") },
            modifier = Modifier.weight(1f)
        )
    }
}

@Composable
private fun StatusBanner(statusMessage: String) {
    Card(
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.secondaryContainer
        ),
        modifier = Modifier.fillMaxWidth()
    ) {
        Text(
            text = statusMessage,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSecondaryContainer,
            modifier = Modifier.padding(12.dp)
        )
    }
}

@Composable
private fun DeviceNfcSection(
    nfc: NfcCapabilityInfo,
    onRefresh: () -> Unit
) {
    Card(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Device NFC Capabilities",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold
                )
                OutlinedButton(onClick = onRefresh) {
                    Text("Refresh")
                }
            }
            HorizontalDivider()
            KeyValueRow("NFC Hardware Available", nfc.available.toString())
            KeyValueRow("NFC Enabled", nfc.enabled.toString())
            KeyValueRow("Android HCE (ISO-DEP)", nfc.androidHce.toString())
            KeyValueRow("Android HCE-F (FeliCa)", nfc.androidHceNfcF.toString())
            KeyValueRow("Off-Host eSE Support", nfc.offHostEse.toString())
            KeyValueRow("Off-Host UICC Support", nfc.offHostUicc.toString())
            KeyValueRow("API 35+ Observe Mode", nfc.observeModeSupported.toString())
        }
    }
}

@Composable
private fun CardInspectionSection(card: CardInspectionInfo?) {
    Card(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Text(
                text = "Tapped Card Inspection",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold
            )
            HorizontalDivider()
            if (card == null) {
                Text(
                    text = "No card tapped yet. Hold your MIFARE Classic 1K card against the back of the phone.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            } else {
                KeyValueRow("Technology", card.technology)
                KeyValueRow("UID (Hex)", card.uidHex)
                KeyValueRow("ATQA / SAK", "${card.atqaHex ?: "-"} / ${card.sakHex ?: "-"}")
                KeyValueRow(
                    "Memory Layout",
                    "${card.sizeBytes ?: "-"}B (${card.sectorCount ?: "-"} sectors, ${card.blockCount ?: "-"} blocks)"
                )
                KeyValueRow("Sector 0 Default Key A", card.sector0DefaultKeyA?.toString() ?: "Not tested")
                KeyValueRow("Sector 0 Data All-Zero", card.sector0DataAllZero?.toString() ?: "Not tested")
                KeyValueRow("Auth Profile", card.authProfile)
                KeyValueRow("Tech List", card.techList.joinToString("\n"))
            }
        }
    }
}

@Composable
private fun ReaderSnifferSection(
    events: List<ReaderProbeEvent>,
    onClear: () -> Unit
) {
    Card(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Elevator Reader Sniffer Log (${events.size})",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold
                )
                OutlinedButton(onClick = onClear) {
                    Text("Clear")
                }
            }
            HorizontalDivider()
            if (events.isEmpty()) {
                Text(
                    text = "Listening for RF polling frames & ISO-DEP APDUs... Hold phone to the elevator reader.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            } else {
                events.forEach { ev ->
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(
                                MaterialTheme.colorScheme.surfaceVariant,
                                RoundedCornerShape(6.dp)
                            )
                            .padding(8.dp)
                    ) {
                        Text(
                            text = "${ev.eventType} [Hex: ${ev.detailHex.ifEmpty { "-" }}]",
                            style = MaterialTheme.typography.labelMedium,
                            fontFamily = FontFamily.Monospace,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = ev.description,
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun JsonReportSection(
    jsonText: String,
    onCopyJson: () -> Unit,
    onShareJson: () -> Unit
) {
    Card(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(
                text = "Device Capability JSON Report",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedButton(
                    onClick = onCopyJson,
                    modifier = Modifier.weight(1f)
                ) {
                    Text("Copy JSON")
                }
                Button(
                    onClick = onShareJson,
                    modifier = Modifier.weight(1f)
                ) {
                    Text("Share")
                }
            }
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(
                        MaterialTheme.colorScheme.surfaceVariant,
                        RoundedCornerShape(8.dp)
                    )
                    .padding(12.dp)
                    .horizontalScroll(rememberScrollState())
            ) {
                Text(
                    text = jsonText,
                    fontFamily = FontFamily.Monospace,
                    style = MaterialTheme.typography.bodySmall
                )
            }
        }
    }
}

@Composable
private fun KeyValueRow(label: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.weight(0.45f)
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodySmall,
            fontFamily = FontFamily.Monospace,
            fontWeight = FontWeight.Medium,
            modifier = Modifier.weight(0.55f)
        )
    }
}

private fun copyToClipboard(context: Context, jsonText: String) {
    val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
    clipboard?.setPrimaryClip(ClipData.newPlainText("Zuno NFC Report", jsonText))
    Toast.makeText(context, "JSON report copied to clipboard", Toast.LENGTH_SHORT).show()
}

private fun shareJsonReport(context: Context, deviceName: String, jsonText: String) {
    val sendIntent = Intent(Intent.ACTION_SEND).apply {
        type = "application/json"
        putExtra(Intent.EXTRA_SUBJECT, "Zuno NFC Capability Report — $deviceName")
        putExtra(Intent.EXTRA_TEXT, jsonText)
    }
    context.startActivity(Intent.createChooser(sendIntent, "Share NFC Capability Report"))
}
