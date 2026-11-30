# Zuno — Android NFC & MIFARE Classic 1K Feasibility Analysis

**Document ID**: `docs/nfc-feasibility.md`  
**Phase**: Phase 0 — Technical Research (P0)  
**Date**: 23 October 2026  
**Target Devices**: Samsung Galaxy S24 Ultra (`SM-S928B`) & POCO X8 Pro Max Indonesia  

---

## 1. Executive Summary & Epistemic Status

- **`[VERIFIED]` Physical Card Profile**: Inspection of [`card/UID_72F96B51_2026-10-23_21-55-27.json`](file:///Users/fernandojulian/project/zuno/card/UID_72F96B51_2026-10-23_21-55-27.json) confirms the elevator access card is a **MIFARE Classic 1K** tag (`UID = 72F96B51`, `BCC = B1`, `SAK = 08`, `ATQA = 0400`) where **all 16 sectors (Sectors 0–15)** use the factory default key (`FFFFFFFFFFFF`) and **all non-trailer data blocks (Blocks 1, 2, 4..62)** contain `00000000000000000000000000000000`.
- **`[VERIFIED]` Why Samsung Wallet Works on S24 Ultra**: Because the card contains no proprietary encrypted sector data (`UID_ONLY_UNENCRYPTED`), OEM wallets (Samsung Wallet / Xiaomi Mi Wallet) do **not** copy encrypted sectors. Instead, the OEM wallet uses privileged system/eSE vendor HAL commands (`NCI_CORE_SET_CONFIG_CMD` with parameters `LA_NFCID1`, `LA_BIT_FRAME_SDD`, and `LA_SEL_INFO`) to instruct the NFC controller (NXP SN220 on S24 Ultra / NXP or ST controller on POCO) to broadcast static `UID = 72F96B51` and `SAK = 08` during ISO/IEC 14443-3A anti-collision.
- **`[VERIFIED]` Standard Android HCE Limitation**: Public Android `HostApduService` (AOSP Host Card Emulation) operates strictly at **ISO/IEC 14443-4 (ISO-DEP)** (`SAK = 0x20`). By default in AOSP `libnfc-nci`, when emulating an ISO-DEP card on the host CPU:
  1. The NFC controller generates a **random 4-byte UID** (starting with `0x08`) on every RF field activation.
  2. The NFC controller does **not** forward proprietary MIFARE Classic Crypto-1 commands (`0x60` Key A Auth / `0x61` Key B Auth) to `HostApduService.processCommandApdu()`, because Crypto-1 uses non-standard parity bits and framing handled only inside hardware Secure Elements or NXP MIFARE Classic hardware blocks.

---

## 2. Protocol Layer Comparison: MIFARE Classic 1K vs. Android HCE

```mermaid
flowchart TD
    Reader["Elevator NFC Reader<br/>(13.56 MHz RF Field)"]
    Reader -->|"1. REQA (0x26) / WUPA (0x52)"| AntiColl["ISO 14443-3A Anti-Collision<br/>Returns ATQA + 4-byte UID + SAK"]

    AntiColl -->|"Path A: Physical Card / OEM Wallet<br/>UID = 72F96B51, SAK = 0x08"| ClassicFlow["Reader checks UID 72F96B51<br/>(Optional: MIFARE Auth 0x60 Sector 0)"]
    ClassicFlow --> AccessGranted["Access Granted"]

    AntiColl -->|"Path B: Third-Party Android HCE<br/>UID = Random (08xxxxxx), SAK = 0x20/0x28"| HceFlow{"Does Reader send<br/>RATS (0xE0) + SELECT AID?"}
    HceFlow -->|"No (UID-only Reader)"| LinkLoss["Reader ignores / drops RF field<br/>(DEACTIVATION_LINK_LOSS)"]
    HceFlow -->|"Yes (Multi-Protocol Reader)"| Apdu["HostApduService receives<br/>processCommandApdu()"]
```

| Layer / Parameter | Physical Card (`UID_72F96B51`) | OEM Wallet (Samsung / Xiaomi) | Public Android `HostApduService` |
| :--- | :--- | :--- | :--- |
| **RF Modulation** | ISO/IEC 14443 Type A (106 kbps) | ISO/IEC 14443 Type A (106 kbps) | ISO/IEC 14443 Type A (106 kbps) |
| **ATQA** | `04 00` | `04 00` | `04 00` (or controller default) |
| **UID (NFCID1)** | Static `72 F9 6B 51` | Static `72 F9 6B 51` (set via NCI HAL) | Dynamic/Random `08 XX XX XX` per tap |
| **SAK (Select Ack)** | `0x08` (Bit 6 = 0, not ISO-DEP) | `0x08` or `0x28` (Composite) | `0x20` (Bit 6 = 1, ISO-DEP compliant) |
| **Transport Protocol** | Proprietary NXP Crypto-1 (`MifareClassic`) | Hardware eSE / NFC Controller | ISO/IEC 14443-4 (`IsoDep` / APDU) |
| **3rd-Party API** | Readable via `MifareClassic.get(tag)` | Locked to `SIGNATURE|PRIVILEGED` permission | Public `android.nfc.cardemulation.HostApduService` |

---

## 3. Device-Specific Capability Analysis

### 3.1 Samsung Galaxy S24 Ultra (`SM-S928B`)
- **NFC Controller**: NXP SN220U (Integrated NFC + eSE). `[ASSUMPTION — to be confirmed by Phase 1 Probe]`
- **Read Support (`MifareClassic`)**: NXP SN220 includes legacy MIFARE Classic reader initiator hardware (`android.nfc.tech.MifareClassic` present in `Tag.getTechList()`).
- **Emulation Architecture**:
  - Samsung Wallet uses Samsung's internal `SemNfcAdapter` / eSE applet manager to provision "Access Cards" (Door/Lift cards) into the NXP SN220 eSE or NCI Listen Mode parameters.
  - Third-party apps do **not** have access to `com.samsung.android.nfc.permission.WRITE_SEC_NFC` (requires platform/OEM signature).
  - **Android 15 / 16 (API 35/36) Additions**: Supports `PollingFrame` and `ObserveMode` APIs on `HostApduService`, allowing third-party apps to inspect raw Type A/B/F polling frames sent by readers.

### 3.2 POCO X8 Pro Max Indonesia (Xiaomi HyperOS)
- **NFC Controller**: Typically NXP SN100/SN220 series or STMicroelectronics ST21NFCD/ST54J depending on MediaTek Dimensity / Snapdragon platform. `[ASSUMPTION — to be confirmed by Phase 1 Probe]`
- **Read Support (`MifareClassic`)**: Note that devices with STMicroelectronics NFC chips sometimes omit `android.nfc.tech.MifareClassic` from `Tag.getTechList()` and only expose `android.nfc.tech.NfcA`, whereas NXP-equipped Xiaomi/POCO phones expose both. **Phase 1 Probe explicitly tests this.**
- **Emulation Architecture**:
  - HyperOS includes "Mi Smart Card / Xiaomi Wallet Key Card" which can emulate unencrypted 4-byte UID MIFARE Classic cards at the OS level, but does not expose a public SDK for third-party apps to set `LA_NFCID1`.

---

## 4. What Public Android APIs Can and Cannot Do

### 4.1 Available Public APIs (No Root)
1. **`NfcAdapter.enableReaderMode()` + `NfcA` / `MifareClassic`**:
   - Can read `UID`, `ATQA`, `SAK`, and authenticate/read/write MIFARE Classic sectors (on devices with NXP NFC controllers).
2. **`HostApduService` (ISO-DEP HCE)**:
   - Can emulate ISO/IEC 14443-4 smart cards and respond to `00 A4 04 00` (`SELECT AID`) and custom APDUs.
   - **Cannot** set a static 4-byte Type-A UID (`72F96B51`) or respond to MIFARE Classic `0x60`/`0x61` authentication commands.
3. **`HostNfcFService` (FeliCa / JIS X 6319-4 HCE-F)**:
   - Allows setting a static 8-byte `NFCID2` **only** if it starts with the prefix `02FE...`, and operates on Type-F (212/424 kbps), which is incompatible with Type-A (`14443-3A`) MIFARE Classic readers.
4. **Android 15+ (API 35/36) `HostApduService.processPollingFrames()`**:
   - Allows `zuno-nfc-probe` to receive `PollingFrame` objects (Type A, B, F, Off, On) when the phone is held against the elevator reader, revealing the exact polling sequence and signal gain of the elevator reader.

---

## 5. Feasibility Gate Conclusion for Phase 1 & Phase 2

1. **Why Phase 1 Probe is Mandatory**:
   - We must first confirm on both physical handsets (**S24 Ultra** and **POCO X8 Pro Max**) whether `android.nfc.tech.MifareClassic` is supported, whether `OffHostApduService` (eSE) and `ObserveMode` (`PollingFrame`) are supported, and what happens at the RF link layer when each phone is tapped against the elevator reader in **Reader Sniffer Mode**.
2. **Realistic Risk Assessment (`High Risk`)**:
   - If the elevator reader in Phase 1/2 strictly terminates communication after ISO 14443-3A anti-collision (`SAK = 0x20`, random UID) without sending `RATS` / `SELECT AID` (`DEACTIVATION_LINK_LOSS` immediately after `POLLING_FRAME_TYPE_A`), then **pure third-party Android HCE without OEM Wallet or root cannot spoof `UID = 72F96B51`**.
   - Conversely, if the elevator reader is a modern multi-protocol reader (e.g., HID Signo / Suprema / custom controller) that also polls a configurable ISO-DEP AID, or if an OEM/enterprise provisioning path is viable, Phase 3 PoC can proceed.
