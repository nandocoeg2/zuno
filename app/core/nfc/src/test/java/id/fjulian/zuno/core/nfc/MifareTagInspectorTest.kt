package id.fjulian.zuno.core.nfc

import id.fjulian.zuno.core.model.AuthProfile
import id.fjulian.zuno.core.nfc.MifareTagInspector.Companion.classifyAuthProfile
import id.fjulian.zuno.core.nfc.MifareTagInspector.Companion.inferTechnologyName
import id.fjulian.zuno.core.nfc.MifareTagInspector.Companion.isAllZeroBlock
import id.fjulian.zuno.core.nfc.MifareTagInspector.Companion.toHexString
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class MifareTagInspectorTest {

    @Test
    fun `converts UID 72F96B51 bytes to uppercase hex string`() {
        val uidBytes = byteArrayOf(0x72.toByte(), 0xF9.toByte(), 0x6B.toByte(), 0x51.toByte())
        assertEquals("72F96B51", uidBytes.toHexString())
    }

    @Test
    fun `classifies UID_ONLY_UNENCRYPTED when Sector 0 uses default key and zero data blocks`() {
        val profile = classifyAuthProfile(
            sector0DefaultKeyA = true,
            sector0DataAllZero = true
        )
        assertEquals(AuthProfile.UID_ONLY_UNENCRYPTED, profile)
    }

    @Test
    fun `classifies CUSTOM_KEY_OR_PAYLOAD when Sector 0 rejects default key or has payload`() {
        assertEquals(
            AuthProfile.CUSTOM_KEY_OR_PAYLOAD,
            classifyAuthProfile(sector0DefaultKeyA = false, sector0DataAllZero = null)
        )
        assertEquals(
            AuthProfile.CUSTOM_KEY_OR_PAYLOAD,
            classifyAuthProfile(sector0DefaultKeyA = true, sector0DataAllZero = false)
        )
    }

    @Test
    fun `infers MIFARE Classic 1K from SAK 08 even if MifareClassic tech is omitted by non-NXP chip`() {
        val techName = inferTechnologyName(
            techList = listOf("android.nfc.tech.NfcA"),
            sak = 0x08,
            sizeBytes = null
        )
        assertEquals("MIFARE Classic 1K", techName)
    }

    @Test
    fun `verifies all-zero 16-byte block detection`() {
        val zeroBlock = ByteArray(16) { 0x00 }
        val nonZeroBlock = ByteArray(16) { if (it == 5) 0x01 else 0x00 }

        assertTrue(isAllZeroBlock(zeroBlock))
        assertFalse(isAllZeroBlock(nonZeroBlock))
    }
}
