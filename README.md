# Zuno — Android NFC Access Wallet (v0.2)

**Feasibility-First Engineering Repository · Phase 0 & Phase 1**

Zuno adalah inisiatif aplikasi native Android untuk menyimpan, memilih, dan menggunakan kartu akses gedung (dimulai dari **MIFARE Classic 1K** untuk akses lift) yang dirancang untuk berkembang menjadi *centralized smart home platform*.

---

## Repository Structure

```text
zuno/
├── app/                          # Android Multi-Module Project (Gradle Kotlin DSL)
│   ├── app/                      # :app — Application entrypoint & NFC Foreground Dispatch
│   ├── core/
│   │   ├── model/                # :core:model — Serializable Capability & Card Report schemas
│   │   └── nfc/                  # :core:nfc — NfcCapabilityDetector, MifareTagInspector, ZunoProbeApduService
│   └── feature/
│       └── diagnostics/          # :feature:diagnostics — Compose UI & ViewModel for NFC Capability Probe
├── card/                         # Physical card forensic dumps (UID_72F96B51)
├── docs/
│   ├── product-requirements.md   # PRD v0.2 & Go/No-Go gate criteria
│   ├── nfc-feasibility.md        # Phase 0 Android NFC & MIFARE Classic 1K technical research
│   ├── reader-compatibility.md   # Phase 2 Forensic analysis of UID_72F96B51 & reader protocol
│   └── device-compatibility.md   # Phase 1 Device matrix & JSON report logs (S24 Ultra & POCO X8 Pro Max)
└── README.md
```

---

## Building & Running `zuno-nfc-probe`

Masuk ke direktori project Android (`/Users/fernandojulian/project/zuno/app`) atau buka folder `/Users/fernandojulian/project/zuno/app` langsung di **Android Studio**:

```bash
cd app
./gradlew testDebugUnitTest assembleDebug
```

Hasil build APK diagnostik akan tersedia di:
`app/app/build/outputs/apk/debug/app-debug.apk`
