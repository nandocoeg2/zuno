package id.fjulian.zuno.core.model

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

/**
 * Root JSON schema for the Zuno NFC Capability Probe report.
 * Directly backwards-compatible with Section 5 of the Technical Development Plan v0.2,
 * while adding non-breaking diagnostic fields for physical card and reader inspection.
 */
@Serializable
data class DeviceCapabilityReport(
    val device: String,
    val manufacturer: String = "",
    val model: String = "",
    val androidVersion: String = "",
    val sdkInt: Int = 0,
    val nfc: NfcCapabilityInfo,
    val card: CardInspectionInfo? = null,
    val emulation: EmulationCapabilityInfo = EmulationCapabilityInfo(),
    val readerProbeEvents: List<ReaderProbeEvent> = emptyList()
) {
    fun toPrettyJson(): String = PRETTY_JSON.encodeToString(serializer(), this)

    companion object {
        val PRETTY_JSON = Json {
            prettyPrint = true
            encodeDefaults = true
            ignoreUnknownKeys = true
        }
    }
}

@Serializable
data class NfcCapabilityInfo(
    val available: Boolean,
    val enabled: Boolean,
    val androidHce: Boolean,
    val androidHceNfcF: Boolean = false,
    val offHostEse: Boolean = false,
    val offHostUicc: Boolean = false,
    val observeModeSupported: Boolean = false
)

@Serializable
data class CardInspectionInfo(
    val technology: String,
    val techList: List<String>,
    val uidHex: String = "",
    val atqaHex: String? = null,
    val sakHex: String? = null,
    val sizeBytes: Int? = null,
    val sectorCount: Int? = null,
    val blockCount: Int? = null,
    val sector0DefaultKeyA: Boolean? = null,
    val sector0DataAllZero: Boolean? = null,
    val authProfile: String = AuthProfile.METADATA_ONLY.name
)

enum class AuthProfile {
    /**
     * Sector 0 authenticates with factory default key FFFFFFFFFFFF and data blocks are all zeros,
     * matching the elevator card UID_72F96B51 profile.
     */
    UID_ONLY_UNENCRYPTED,

    /**
     * Sector 0 either rejected default key FFFFFFFFFFFF or contains non-zero application payload.
     */
    CUSTOM_KEY_OR_PAYLOAD,

    /**
     * Only ISO 14443-3A metadata (UID/ATQA/SAK) was read without sector authentication.
     */
    METADATA_ONLY
}

@Serializable
data class EmulationCapabilityInfo(
    val mifareClassic: String = "unverified",
    val isoDepHceReady: Boolean = false
)

@Serializable
data class ReaderProbeEvent(
    val timestampMs: Long,
    val eventType: String,
    val detailHex: String = "",
    val description: String = ""
)
