package id.fjulian.zuno.core.nfc

import android.nfc.Tag
import android.nfc.tech.MifareClassic
import android.nfc.tech.NfcA
import id.fjulian.zuno.core.model.AuthProfile
import id.fjulian.zuno.core.model.CardInspectionInfo

/**
 * Performs safe, read-only inspection of a tapped NFC tag.
 *
 * Security & Compliance Constraint:
 * - Never brute-forces or extracts custom keys.
 * - Only checks Sector 0 against standard MIFARE factory default key (FFFFFFFFFFFF)
 *   to verify whether the card matches the unencrypted UID-only profile (like UID_72F96B51).
 */
class MifareTagInspector {

    fun inspectTag(tag: Tag): CardInspectionInfo {
        val uidHex = tag.id.toHexString()
        val techList = tag.techList.toList()

        var atqaHex: String? = null
        var sakHex: String? = null
        var sakInt: Int? = null

        val nfcA = NfcA.get(tag)
        if (nfcA != null) {
            runCatching {
                atqaHex = nfcA.atqa?.toHexString()
                sakInt = nfcA.sak.toInt() and 0xFF
                sakHex = String.format("%02X", sakInt)
            }
        }

        val mifare = MifareClassic.get(tag)
        if (mifare == null) {
            val inferredTech = inferTechnologyName(techList, sakInt, null)
            return CardInspectionInfo(
                technology = inferredTech,
                techList = techList,
                uidHex = uidHex,
                atqaHex = atqaHex,
                sakHex = sakHex,
                authProfile = AuthProfile.METADATA_ONLY.name
            )
        }

        var sizeBytes: Int? = null
        var sectorCount: Int? = null
        var blockCount: Int? = null
        var sector0DefaultKeyA: Boolean? = null
        var sector0DataAllZero: Boolean? = null

        try {
            sizeBytes = mifare.size
            sectorCount = mifare.sectorCount
            blockCount = mifare.blockCount

            mifare.connect()
            val authenticated = mifare.authenticateSectorWithKeyA(0, MifareClassic.KEY_DEFAULT)
            sector0DefaultKeyA = authenticated
            if (authenticated) {
                val block1 = mifare.readBlock(1)
                val block2 = mifare.readBlock(2)
                sector0DataAllZero = isAllZeroBlock(block1) && isAllZeroBlock(block2)
            }
        } catch (_: Exception) {
            // Tag moved away or I/O interrupted; preserve metadata gathered so far
        } finally {
            runCatching { mifare.close() }
        }

        val authProfile = classifyAuthProfile(
            sector0DefaultKeyA = sector0DefaultKeyA,
            sector0DataAllZero = sector0DataAllZero
        )

        val technologyName = inferTechnologyName(techList, sakInt, sizeBytes)

        return CardInspectionInfo(
            technology = technologyName,
            techList = techList,
            uidHex = uidHex,
            atqaHex = atqaHex,
            sakHex = sakHex,
            sizeBytes = sizeBytes,
            sectorCount = sectorCount,
            blockCount = blockCount,
            sector0DefaultKeyA = sector0DefaultKeyA,
            sector0DataAllZero = sector0DataAllZero,
            authProfile = authProfile.name
        )
    }

    companion object {
        internal fun ByteArray.toHexString(): String =
            joinToString(separator = "") { byte -> String.format("%02X", byte.toInt() and 0xFF) }

        internal fun isAllZeroBlock(block: ByteArray): Boolean =
            block.isNotEmpty() && block.all { it == 0.toByte() }

        internal fun classifyAuthProfile(
            sector0DefaultKeyA: Boolean?,
            sector0DataAllZero: Boolean?
        ): AuthProfile = when {
            sector0DefaultKeyA == true && sector0DataAllZero == true -> AuthProfile.UID_ONLY_UNENCRYPTED
            sector0DefaultKeyA == false || sector0DataAllZero == false -> AuthProfile.CUSTOM_KEY_OR_PAYLOAD
            else -> AuthProfile.METADATA_ONLY
        }

        internal fun inferTechnologyName(
            techList: List<String>,
            sak: Int?,
            sizeBytes: Int?
        ): String {
            val hasMifareClassic = techList.any { it.endsWith("MifareClassic") }
            if (hasMifareClassic || sak == 0x08 || sak == 0x18 || sak == 0x09) {
                return when (sizeBytes) {
                    MifareClassic.SIZE_1K -> "MIFARE Classic 1K"
                    MifareClassic.SIZE_2K -> "MIFARE Classic 2K"
                    MifareClassic.SIZE_4K -> "MIFARE Classic 4K"
                    MifareClassic.SIZE_MINI -> "MIFARE Classic Mini"
                    else -> if (sak == 0x08) "MIFARE Classic 1K" else "MIFARE Classic"
                }
            }
            if (techList.any { it.endsWith("IsoDep") }) {
                return "ISO-DEP (ISO 14443-4)"
            }
            if (techList.any { it.endsWith("NfcA") }) {
                return "NFC-A (ISO 14443-3A)"
            }
            return "Unknown NFC Tag"
        }
    }
}
