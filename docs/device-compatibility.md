# Zuno — Device Compatibility Matrix & Probe Reports

**Document ID**: `docs/device-compatibility.md`  
**Phase**: Phase 1 — NFC Capability Probe (P0)  
**Date**: 23 October 2026  

---

## 1. Target Device Matrix

| Capability / Feature | Samsung Galaxy S24 Ultra (`SM-S928B`) | POCO X8 Pro Max (`Xiaomi 2602BPC18G`) | Verification Method |
| :--- | :--- | :--- | :--- |
| **OS / UI** | Android 15/16 (One UI 7+) | **Android 16 (`sdkInt = 36`)** `[VERIFIED]` | `Build.VERSION.RELEASE` / `SDK_INT` |
| **NFC Hardware (`FEATURE_NFC`)** | Expected `true` | **`true`** `[VERIFIED]` | `PackageManager.hasSystemFeature` |
| **Host Card Emulation (`androidHce`)** | Expected `true` | **`true`** `[VERIFIED]` | `FEATURE_NFC_HOST_CARD_EMULATION` |
| **NFC-F HCE (`androidHceNfcF`)** | Expected `true` | **`true`** `[VERIFIED]` | `FEATURE_NFC_HOST_CARD_EMULATION_NFCF` |
| **Off-Host eSE (`offHostEse`)** | Expected `true` | **`true`** `[VERIFIED]` | `FEATURE_NFC_OFF_HOST_CARD_EMULATION_ESE` |
| **Off-Host UICC (`offHostUicc`)** | Expected `true` | **`true`** `[VERIFIED]` | `FEATURE_NFC_OFF_HOST_CARD_EMULATION_UICC` |
| **Android 15+ Observe Mode** | Pending Probe | **`false`** `[VERIFIED]` | `NfcAdapter.isObserveModeSupported()` |
| **`MifareClassic` Tag Tech** | Expected `true` (NXP SN220) | **`true`** (`MifareClassic` + `NfcA`) `[VERIFIED]` | Tap card `72F96B51` in Probe APK |
| **Card Auth Profile (`72F96B51`)** | Pending Probe | **`UID_ONLY_UNENCRYPTED`** `[VERIFIED]` | Sector 0 `KEY_DEFAULT` + Zero Blocks |
| **3rd-Party MIFARE Classic Emulation** | `unverified` (Blocked in AOSP HCE) | `unverified` (Blocked in AOSP HCE) | Phase 1–2 Gate |

---

## 2. Captured Device Capability Reports

> [!NOTE]
> Install `zuno-nfc-probe.apk` on each device, tap the elevator access card (`UID: 72F96B51`), test Reader Sniffer mode against the elevator reader, click **Copy JSON**, and paste the output below.

### 2.1 Samsung Galaxy S24 Ultra — Report (Pending Execution)
```json
{
  "device": "Samsung Galaxy S24 Ultra",
  "nfc": {
    "available": true,
    "enabled": true,
    "androidHce": true
  },
  "card": {
    "technology": "MIFARE Classic 1K",
    "techList": [
      "android.nfc.tech.NfcA",
      "android.nfc.tech.MifareClassic"
    ]
  },
  "emulation": {
    "mifareClassic": "unverified"
  }
}
```

### 2.2 POCO X8 Pro Max Indonesia (`Xiaomi 2602BPC18G`) — Report (`[VERIFIED]`)
```json
{
    "device": "Xiaomi 2602BPC18G",
    "manufacturer": "Xiaomi",
    "model": "2602BPC18G",
    "androidVersion": "16",
    "sdkInt": 36,
    "nfc": {
        "available": true,
        "enabled": true,
        "androidHce": true,
        "androidHceNfcF": true,
        "offHostEse": true,
        "offHostUicc": true,
        "observeModeSupported": false
    },
    "card": {
        "technology": "MIFARE Classic 1K",
        "techList": [
            "android.nfc.tech.MifareClassic",
            "android.nfc.tech.NfcA"
        ],
        "uidHex": "72F96B51",
        "atqaHex": "0400",
        "sakHex": "08",
        "sizeBytes": 1024,
        "sectorCount": 16,
        "blockCount": 64,
        "sector0DefaultKeyA": true,
        "sector0DataAllZero": true,
        "authProfile": "UID_ONLY_UNENCRYPTED"
    },
    "emulation": {
        "mifareClassic": "unverified",
        "isoDepHceReady": true
    },
    "readerProbeEvents": []
}
```
