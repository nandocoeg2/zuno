package id.fjulian.zuno.core.nfc

import android.content.Context
import android.content.pm.PackageManager
import android.nfc.NfcAdapter
import android.os.Build
import id.fjulian.zuno.core.model.DeviceCapabilityReport
import id.fjulian.zuno.core.model.EmulationCapabilityInfo
import id.fjulian.zuno.core.model.NfcCapabilityInfo

/**
 * Inspects Android NFC hardware & OS capabilities using public Android APIs.
 */
class NfcCapabilityDetector(private val context: Context) {

    fun detectDeviceCapabilities(): DeviceCapabilityReport {
        val pm = context.packageManager
        val nfcAdapter = NfcAdapter.getDefaultAdapter(context)

        val hasNfcFeature = pm.hasSystemFeature(PackageManager.FEATURE_NFC)
        val nfcAvailable = hasNfcFeature && nfcAdapter != null
        val nfcEnabled = nfcAdapter?.isEnabled == true

        val hasHce = pm.hasSystemFeature(PackageManager.FEATURE_NFC_HOST_CARD_EMULATION)
        val hasHceNfcF = pm.hasSystemFeature(PackageManager.FEATURE_NFC_HOST_CARD_EMULATION_NFCF)
        val hasOffHostEse = pm.hasSystemFeature(PackageManager.FEATURE_NFC_OFF_HOST_CARD_EMULATION_ESE)
        val hasOffHostUicc = pm.hasSystemFeature(PackageManager.FEATURE_NFC_OFF_HOST_CARD_EMULATION_UICC)

        val observeModeSupported = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.VANILLA_ICE_CREAM && nfcAdapter != null) {
            runCatching { nfcAdapter.isObserveModeSupported }.getOrDefault(false)
        } else {
            false
        }

        val friendlyDeviceName = buildFriendlyDeviceName(Build.MANUFACTURER, Build.MODEL)

        return DeviceCapabilityReport(
            device = friendlyDeviceName,
            manufacturer = Build.MANUFACTURER.orEmpty(),
            model = Build.MODEL.orEmpty(),
            androidVersion = Build.VERSION.RELEASE.orEmpty(),
            sdkInt = Build.VERSION.SDK_INT,
            nfc = NfcCapabilityInfo(
                available = nfcAvailable,
                enabled = nfcEnabled,
                androidHce = hasHce,
                androidHceNfcF = hasHceNfcF,
                offHostEse = hasOffHostEse,
                offHostUicc = hasOffHostUicc,
                observeModeSupported = observeModeSupported
            ),
            card = null,
            emulation = EmulationCapabilityInfo(
                mifareClassic = "unverified",
                isoDepHceReady = nfcAvailable && hasHce
            )
        )
    }

    companion object {
        internal fun buildFriendlyDeviceName(manufacturer: String?, model: String?): String {
            val cleanManufacturer = manufacturer?.trim().orEmpty()
            val cleanModel = model?.trim().orEmpty()
            if (cleanModel.isEmpty()) return cleanManufacturer.ifEmpty { "Unknown Android Device" }
            if (cleanModel.startsWith(cleanManufacturer, ignoreCase = true)) {
                return cleanModel
            }
            return "$cleanManufacturer $cleanModel".trim()
        }
    }
}
