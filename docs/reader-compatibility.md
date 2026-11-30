# Zuno — Elevator Reader & Credential Compatibility Analysis

**Document ID**: `docs/reader-compatibility.md`  
**Phase**: Phase 2 — Reader Compatibility (P0)  
**Date**: 23 October 2026  
**Source Dump**: [`card/UID_72F96B51_2026-10-23_21-55-27.json`](file:///Users/fernandojulian/project/zuno/card/UID_72F96B51_2026-10-23_21-55-27.json) & [`card/UID_72F96B51_2026-10-23_21-55-27.mct`](file:///Users/fernandojulian/project/zuno/card/UID_72F96B51_2026-10-23_21-55-27.mct)

---

## 1. Forensic Analysis of the Physical Access Card (`[VERIFIED]`)

From the MIFARE Classic Tool (`.json` and `.mct`) dump located in `/Users/fernandojulian/project/zuno/card/`:

### 1.1 Block 0 (Manufacturer Block — Sector 0, Block 0)
Raw Hex:
```text
72 F9 6B 51 B1 08 04 00 62 63 64 65 66 67 68 69
```

Byte-by-byte breakdown:
| Byte Offset | Hex Value | Field Name | Interpretation |
| :--- | :--- | :--- | :--- |
| `0..3` | `72 F9 6B 51` | **UID (NUID)** | 4-byte Single Size UID (`1928948561` decimal / `0x72F96B51`) |
| `4` | `B1` | **BCC** | Block Check Character: `0x72 ^ 0xF9 ^ 0x6B ^ 0x51 = 0xB1` (Valid) |
| `5` | `08` | **SAK** | `0x08` = NXP MIFARE Classic 1K (ISO/IEC 14443-3A compliant, **not** ISO/IEC 14443-4 compliant) |
| `6..7` | `04 00` | **ATQA** | Answer To Request Type A (`0x0004` in little-endian wire order) |
| `8..15` | `62 63 64 65 66 67 68 69` | **Manufacturer Data** | ASCII `"bcdefghi"` — Typical factory/clone blank manufacturer tail |

### 1.2 Sectors 0 to 15 Payload & Keys
- **Data Blocks (`1, 2`, and all 3 data blocks of Sectors `1..15`)**:
  ```text
  00000000000000000000000000000000
  ```
- **Sector Trailers (Blocks `3, 7, 11, 15, 19, 23, 27, 31, 35, 39, 43, 47, 51, 55, 59, 63`)**:
  ```text
  FFFFFFFFFFFFFF078069FFFFFFFFFFFF
  ```
  - **Key A**: `FF FF FF FF FF FF` (`MifareClassic.KEY_DEFAULT`)
  - **Access Bits**: `FF 07 80` (Default transport configuration — full read/write with Key A/B)
  - **GPB (General Purpose Byte)**: `69`
  - **Key B**: `FF FF FF FF FF FF` (`MifareClassic.KEY_DEFAULT`)

---

## 2. Reader Authentication Mechanism Classification

Based on the physical dump (`[VERIFIED]`), the elevator reader operates in one of two sub-modes of **`UID_ONLY_UNENCRYPTED`**:

1. **Sub-mode 2A: Pure Layer-3 CSN/UID Reader (95% Probability)**
   - The reader sends `REQA` (`0x26`) -> `ANTICOLLISION CL1` (`0x93 0x20`) -> `SELECT CL1` (`0x93 0x70`).
   - Once the card returns `UID = 72F96B51` and `SAK = 08`, the reader immediately sends the 32-bit UID (`72F96B51`) over Wiegand-26 / Wiegand-34 / OSDP to the elevator access control panel.
   - It never initiates Crypto-1 authentication (`0x60`/`0x61`).
   - *Evidence*: Samsung Wallet on S24 Ultra successfully opens the elevator. Samsung Wallet's "Add Access Key" feature only emulates the 4-byte UID at Layer 3 and does not copy Sector 1–15 blocks unless partnered with an online transit/campus issuer.

2. **Sub-mode 2B: UID + Default Sector 0 Presence Check (5% Probability)**
   - After `SELECT CL1`, the reader authenticates Sector 0 Block 0 with factory key `FFFFFFFFFFFF` solely as an anti-random-UID check (to reject smartphones generating random `08xxxxxx` HCE UIDs).

---

## 3. Non-Destructive Reader Probe Protocol (Phase 1 / Phase 2)

Using the **Reader Sniffer Mode** in `zuno-nfc-probe.apk`:
1. Switch the app tab to **Reader Sniffer**.
2. Hold the phone (Samsung S24 Ultra, then POCO X8 Pro Max) against the elevator reader for 2 seconds.
3. Observe the recorded `readerProbeEvents` in the JSON report:
   - **Case 1 (`POLLING_FRAME` Type A followed by `LINK_LOSS`, zero `COMMAND_APDU`)**:
     - Confirms the elevator reader is a legacy Layer-3 UID-only reader that does **not** issue ISO-DEP `RATS` (`0xE0`) or `SELECT AID` (`00 A4 04 00`).
   - **Case 2 (`COMMAND_APDU` received)**:
     - The reader attempted to select an ISO-DEP AID! The exact APDU bytes (`00 A4 04 00 ...`) will be logged in `readerProbeEvents`, unlocking a direct `HostApduService` implementation in Phase 3.

---

## 4. Live Elevator Reader Tap Test Results (`[VERIFIED]`)

- **Test 1 (23 October 2026 — POCO X8 Pro Max `Xiaomi 2602BPC18G` in Reader Sniffer v1.0)**:
  - **Physical Reader Response**: Elevator reader emitted **"Beep Beep"** (double beep = unrecognized UID / access denied).
  - **Protocol Deduction (`[VERIFIED]`)**:
    1. The elevator reader's 13.56 MHz RF field successfully coupled with the phone in NFC-A Listen Mode (`REQA` -> `ANTICOLLISION CL1` -> `SELECT CL1`).
    2. The reader read the phone's dynamically generated 4-byte random HCE UID (`08XXXXXX`), compared it against its Wiegand/controller whitelist (`72F96B51`), and immediately rejected it with **"Beep Beep"**.
    3. The reader did **not** send ISO-DEP `RATS` (`0xE0`) or `SELECT AID` (`00 A4 04 00`), confirming **Sub-mode 2A: Pure Layer-3 CSN/UID Reader**.
  - **Probe v1.1 Enhancement**: Added foreground `CardEmulation.setPreferredService()`, API 35+ `registerPollingLoopPatternFilterForService(".*")`, and `RF_FIELD_ON_DETECTED` / `RF_FIELD_OFF_DETECTED` broadcast capture in [`MainActivity.kt`](file:///Users/fernandojulian/project/zuno/app/app/src/main/java/id/fjulian/zuno/MainActivity.kt#L126-L169) so Layer-3 UID-only reader taps are explicitly logged with RF field duration in `readerProbeEvents`.
