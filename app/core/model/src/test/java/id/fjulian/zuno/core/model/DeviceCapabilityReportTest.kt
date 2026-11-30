package id.fjulian.zuno.core.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class DeviceCapabilityReportTest {

    @Test
    fun `serializes Samsung S24 Ultra report with UID_72F96B51 card profile`() {
        val report = DeviceCapabilityReport(
            device = "Samsung Galaxy S24 Ultra",
            manufacturer = "samsung",
            model = "SM-S928B",
            androidVersion = "15",
            sdkInt = 35,
            nfc = NfcCapabilityInfo(
                available = true,
                enabled = true,
                androidHce = true,
                androidHceNfcF = true,
                offHostEse = true,
                offHostUicc = true,
                observeModeSupported = true
            ),
            card = CardInspectionInfo(
                technology = "MIFARE Classic 1K",
                techList = listOf(
                    "android.nfc.tech.NfcA",
                    "android.nfc.tech.MifareClassic"
                ),
                uidHex = "72F96B51",
                atqaHex = "0400",
                sakHex = "08",
                sizeBytes = 1024,
                sectorCount = 16,
                blockCount = 64,
                sector0DefaultKeyA = true,
                sector0DataAllZero = true,
                authProfile = AuthProfile.UID_ONLY_UNENCRYPTED.name
            ),
            emulation = EmulationCapabilityInfo(
                mifareClassic = "unverified",
                isoDepHceReady = true
            )
        )

        val jsonString = report.toPrettyJson()
        assertTrue(jsonString.contains("\"device\": \"Samsung Galaxy S24 Ultra\""))
        assertTrue(jsonString.contains("\"technology\": \"MIFARE Classic 1K\""))
        assertTrue(jsonString.contains("\"uidHex\": \"72F96B51\""))
        assertTrue(jsonString.contains("\"authProfile\": \"UID_ONLY_UNENCRYPTED\""))
        assertTrue(jsonString.contains("\"mifareClassic\": \"unverified\""))

        val decoded = DeviceCapabilityReport.PRETTY_JSON.decodeFromString<DeviceCapabilityReport>(jsonString)
        assertEquals(report, decoded)
    }
}
