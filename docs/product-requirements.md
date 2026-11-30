# Zuno — Product Requirements Document (PRD) v0.2

**Status**: Phase 0 & Phase 1 Active (Feasibility-First)  
**Date**: 23 October 2026  
**Target Platform**: Native Android (`minSdk = 29`, `targetSdk = 36`)

---

## 1. Product Vision & Target User Experience

**Vision**: One unified Android application to store, select, and present building access credentials—starting with a **MIFARE Classic 1K** elevator access card—and evolving into a centralized smart home & IoT automation platform (lighting, AC, room automation).

**Target User Flow** *(Target UX — subject to Phase 0–3 feasibility validation)*:
1. **Open Zuno**
2. **Select Card**
3. **Tap Reader**
4. **Access Granted**

---

## 2. Hard Constraints & Non-Goals

| Area | Requirement / Constraint | Verification Status |
| :--- | :--- | :--- |
| **Application** | Zuno (`id.fjulian.zuno`) | `[VERIFIED]` |
| **Platform** | Native Android (Kotlin, Jetpack Compose, Material 3) | `[VERIFIED]` |
| **Primary Device** | Samsung Galaxy S24 Ultra (`SM-S928B` / One UI) | Target Device |
| **Secondary Device** | POCO X8 Pro Max Indonesia (Xiaomi HyperOS) | Target Device |
| **Target Credential** | MIFARE Classic 1K (`UID: 72F96B51`, `SAK: 08`, `ATQA: 0400`) | `[VERIFIED]` via `card/UID_72F96B51_2026-10-23_21-55-27.json` |
| **Access System** | Existing elevator NFC reader | Hardware changes prohibited |
| **External Wallet** | Must operate independently of Samsung Wallet / Mi Wallet | Core constraint |
| **Device Integrity** | No root, no unlocked bootloader, no custom ROM/firmware | Core constraint |
| **Connectivity** | 100% Offline-first for credential presentation | Core constraint |

---

## 3. Phased Development & Feasibility Gates

### Phase 0 — Technical Research (P0, Days 1–2)
- Analyze Android NFC APIs (`NfcAdapter`, `HostApduService`, `HostNfcFService`, Android 15+ `PollingFrame`), Samsung eSE/NFC capabilities, and POCO/HyperOS NFC capabilities.
- Inspect the target MIFARE Classic 1K card structure (`UID_72F96B51`).
- **Deliverable**: `docs/nfc-feasibility.md`

### Phase 1 — NFC Capability Probe (P0, Days 3–4)
- Build `zuno-nfc-probe.apk` (Modular Kotlin + Compose diagnostic app).
- Detect hardware NFC flags (`FEATURE_NFC`, `HCE`, `HCE-F`, `eSE`, `UICC`, Android 15+ `ObserveMode` / `PollingFrame`).
- Inspect physical card metadata (`NfcA`, `MifareClassic`) and verify the `UID_ONLY_UNENCRYPTED` authentication profile without extracting private keys.
- Provide a passive **Reader Sniffer Mode** (`HostApduService` + `PollingFrame` logger) to capture what the elevator reader sends when tapped by a phone.
- **Deliverable**: `zuno-nfc-probe.apk` and per-device JSON reports in `docs/device-compatibility.md`.

### Phase 2 — Reader Compatibility Analysis (P0, Day 5)
- Determine whether the elevator reader strictly requires Layer-3 anti-collision UID (`72F96B51`) + Crypto-1 (`SAK=08`), or whether it also polls ISO-DEP (`SAK=20` / `SELECT AID`) or accepts dynamic HCE routing.
- **Deliverable**: `docs/reader-compatibility.md`

### Phase 3 — Emulation PoC (Conditional, Days 6–8)
- Executed **only** if a supported, non-root emulation path is confirmed in Phases 0–2.
- Implement credential provider and test authorized access on Samsung Galaxy S24 Ultra and POCO X8 Pro Max.
- **Deliverable**: Working PoC or documented hardware/OS blocker.

### Phase 4 — Zuno MVP (Conditional, Days 9–14)
- Card wallet UI, card selection, credential lifecycle, Android Keystore encryption, and Room local storage.
- **Deliverable**: Zuno v0.1 APK.

---

## 4. Go / No-Go Decision Matrix

All 4 criteria must be validated before proceeding from Phase 2/3 to Phase 4:
- [ ] **Criterion 1**: Supported MIFARE Classic / UID-compatible emulation mechanism available on Samsung Galaxy S24 Ultra.
- [ ] **Criterion 2**: Supported MIFARE Classic / UID-compatible emulation mechanism available on POCO X8 Pro Max.
- [ ] **Criterion 3**: Credential can be activated and presented by Zuno without delegating to Samsung Wallet.
- [ ] **Criterion 4**: Existing elevator reader accepts the credential via an authorized, non-root mechanism.

If no supported mechanism exists across the target devices without root or hardware modifications, the MIFARE Classic emulation scope is declared **NO-GO**, and architectural alternatives (e.g., ISO-DEP DESFire/HCE reader upgrade or BLE/Smart Home gateway) will be evaluated.
