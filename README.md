# POCKET

[![License: MIT](https://img.shields.io/badge/License-MIT-blue.svg)](LICENSE)
[![Build & Test APK](https://github.com/mahimurrahman/pocket/actions/workflows/build-apk.yml/badge.svg)](https://github.com/mahimurrahman/pocket/actions/workflows/build-apk.yml)
[![Android](https://img.shields.io/badge/Android-7.0%2B%20(API%2024)-3DDC84?logo=android&logoColor=white)](app/build.gradle.kts)
[![Kotlin](https://img.shields.io/badge/Kotlin-2.4-7F52FF?logo=kotlin&logoColor=white)](gradle/libs.versions.toml)
[![Offline First](https://img.shields.io/badge/Offline--First-100%25%20Local-0A3D9E)](#what-pocket-does)

**100% local, offline-first BDT (`৳`) Personal Finance & AI Ledger for Android.**

Built with **Kotlin** and **Jetpack Compose**, POCKET stores every financial record locally on your device in SQLite (Room). It works completely offline out of the box, with optional, user-controlled **Groq AI** voice/text entry and spoken daily briefings using your own API key (Bring Your Own Key).

> **Quick Tip:** Open **Settings → Demo Mode** inside the app to explore pre-populated Bangladeshi sample data in an isolated database (`pocket_demo.db`) without touching your real ledger (`pocket_ledger.db`).

---

## Download & Install (Android APK)

1. Go to the latest automated build on GitHub Releases:  
   **[Download POCKET-debug.apk (`latest-debug`)](https://github.com/mahimurrahman/pocket/releases/tag/latest-debug)**  
   *(You can also grab build artifacts from the [GitHub Actions](https://github.com/mahimurrahman/pocket/actions/workflows/build-apk.yml) tab.)*
2. Download `POCKET-debug.apk` onto your Android device (`minSdk 24` / Android 7.0+).
3. Open the APK and allow **Install from unknown sources** if prompted.
4. Launch **POCKET** — no account, login, or server setup required.

---

## Setting Up Groq AI (Optional)

AI features are **100% optional** and **off by default**. Your API key is **not** baked into the APK; you enter your own key in the app and it is stored locally with **Android Keystore AES-256 (`EncryptedSharedPreferences`)**.

### 1. Create a Groq API Key
1. Visit **[https://console.groq.com/keys](https://console.groq.com/keys)** (sign in or create a free Groq account).
2. Click **Create API Key**, give it a name (e.g. `POCKET`), and copy the generated key (starts with `gsk_...`).

### 2. Add & Verify the Key in POCKET
1. Open **POCKET** and go to **Settings** (gear icon).
2. Find the **Groq API Configuration** card.
3. Paste your key into the **Groq API Key** field.
4. Tap **Verify API** — POCKET pings Groq, verifies the key, updates the health status badge, and auto-discovers available Qwen model slugs.
5. Toggle **AI Enabled** **On**.
6. *(Optional)* Choose your preferred models:
   - **Language Model (LLM):** `openai/gpt-oss-120b` or Qwen (`qwen/qwen3.8-27b` / auto-discovered Qwen slug)
   - **Voice Transcription (Whisper STT):** `whisper-large-v3` or `whisper-large-v3-turbo`
   - **Daily Voice Brief (Orpheus TTS):** `canopylabs/orpheus-v1-english` with voices `troy`, `daniel`, `austin`, `diana`, `hannah`, or `autumn`

### How AI Behaves
- **Human-in-the-loop safety:** Nothing the AI parses or suggests (transactions, transfers, commutes, edits, deletes, vault moves, or profile updates) is written to your database until you explicitly tap **Confirm**.
- **Voice input:** Hold the mic in **AI Copilot** to record 16 kHz mono AAC audio, transcribe it with Groq Whisper, and turn English, Bangla, or Banglish notes into reviewable draft cards.
- **Offline fallback:** When **AI Enabled** is off or no key is configured, the daily briefing falls back to a deterministic offline summary (`buildLocalBriefing`) and **no network requests are made**.

---

## What POCKET Does

- **6-Wallet BDT Accounting (`৳`):**
  - **4 Core Active Wallets** summed into the Home Hero Active Balance: **Cash**, **bKash**, **Nagad**, and **Bank**.
  - **2 Separate Accounts:** **Savings** (managed through the Savings Vault) and **Others** (e.g., cards/other accounts).
  - Supports **Expense**, **Income**, and **Transfer** (wallet-to-wallet moves excluded from earned/spent cashflow totals).
- **Bilingual People Ledger (`দেনা / পাওনা`):**
  - Track money **Lent (`পাওনা`)** and **Borrowed (`দেনা`)** per person with optional origin-wallet balance adjustments, partial or full repayments, edit history, and soft-delete reversal.
- **Dhaka Commute Hub:**
  - One-tap transport logger for **Rickshaw**, **Bus**, **Metro**, **CNG / Auto**, **Leguna**, **Ride / Bike**, and **On Foot**, with monthly calendar, modal breakdown, and fare-bracket analytics.
  - Automatically remembers your last transport wallet and fares, and keeps commute trips synchronized with `"Transport"` expenses (**Invariant 3**).
- **Savings Vault:**
  - Track your **Savings Vault** balance, deposits/withdrawals from active wallets, monthly net savings progress, and customizable savings goal (`৳500,000` default).
- **Visual Analytics & Health Score:**
  - Period breakdowns (**This Month**, **90 Days**, **All** / **Day–Week–Month–Year–All** on Home), savings rate, safe-to-spend-per-day, monthly earning target progress, and a 0–100 financial health score.
- **Bilingual UI, Theme & Privacy:**
  - Instant switching between **English** and **বাংলা** (`PocketStrings`), **Light / Dark** Sapphire glassmorphic theme (`DESIGN_SYSTEM.md`), and **Privacy Mask** to hide balances across screens.
- **Separated Local Backup, Restore & Trash:**
  - Preview-first import with SHA/fingerprint duplicate detection, review queue, and one-tap **Undo Import Batch** (`ImportPipeline`).
  - Export/Share via Android SAF & `FileProvider` as a **Separated ZIP Pack**, full JSON snapshot, or per-scope JSON/CSV (**Cash**, **bKash**, **Nagad**, **Bank**, **Savings**, **Others**, **Transport**, **People**).
  - Recoverable **Trash Bin** for soft-deleted transactions, people entries, commutes, and vault activities, plus **Run Debug Reconcile Check** to verify 0-paisa drift across all 4 mathematical invariants.

---

## Visual Mind Map: How Everything Connects

GitHub renders the Mermaid diagrams below directly so you can see how every screen, setting, database table, and service is wired together.

### 1. Big-Picture Architecture

```mermaid
flowchart TD
    USER(("User"))

    subgraph UI["UI Layer (Jetpack Compose)"]
        MA["MainActivity: Nav shell, SAF & FileProvider launchers, global sheets"]
        SCREENS["8 Screens: Dashboard, Ledger, Commute, Vault, Analytics, AI Dashboard, AI Copilot, Settings"]
        COMP["Components: FloatingGlassDock, NavigationRail, QuickEntry, Modals, ImportPreview, VoiceBriefCard"]
        THEME["Theme: Sapphire colors, Type, PocketStrings EN/BN, AdaptiveLayout"]
    end

    VM["PocketViewModel: Single coordinator holding PocketUiState"]

    subgraph DATA["Data Layer (100% Local)"]
        REPO["PocketRepository: Single data source"]
        CALC["PocketLedgerCalculator: Integer-paisa math & 4 invariants"]
        IMP["ImportPipeline: ZIP/JSON/CSV parser & fingerprint dedup"]
        PREFS["PocketPreferencesStore: EncryptedSharedPreferences (AES-256)"]
        REALDB[("pocket_ledger.db")]
        DEMODB[("pocket_demo.db")]
    end

    subgraph AI["Optional AI Services (BYOK Groq)"]
        GROQ["GroqAiEngine (AiRepository.kt)"]
        ORPH["OrpheusTtsClient: Daily voice brief WAV cache"]
        REC["AudioRecorderManager: 16 kHz mono AAC capture"]
        CLOUD{{"api.groq.com/openai/v1"}}
    end

    USER --> MA
    MA --> SCREENS
    MA --> COMP
    SCREENS --> THEME
    SCREENS -- "User actions" --> VM
    VM -- "StateFlow updates" --> SCREENS
    VM --> REPO
    VM --> PREFS
    VM --> CALC
    VM --> GROQ
    VM --> ORPH
    SCREENS -. "AI Copilot only" .-> REC
    REPO --> REALDB
    REPO --> DEMODB
    REPO --> PREFS
    REPO --> CALC
    REPO --> IMP
    GROQ --> CLOUD
    ORPH --> CLOUD
```

> Every screen communicates through `PocketViewModel`. No screen talks directly to Room or Groq. The sole exception is `AiCopilotScreen`, which instantiates `AudioRecorderManager` for microphone capture.

### 2. Settings → Where Each Setting Goes

```mermaid
flowchart LR
    S["Settings Screen"]

    subgraph GEN["General"]
        LANG["Language EN / BN"]
        DARK["Dark / Light Theme"]
        PRIV["Privacy Mask"]
        NAME["Display Name"]
        TARGET["Monthly Earning Target"]
        DEMO["Demo Mode"]
    end

    subgraph AIS["AI Settings"]
        AION["AI Enabled"]
        KEY["Groq API Key: Save & Verify"]
        LLM["LLM Model: gpt-oss-120b or Qwen"]
        QWEN["Qwen Slug"]
        WHIS["Whisper Model: v3 or v3-turbo"]
        VOICE["Orpheus Voice"]
    end

    subgraph DATAS["Data & Backup"]
        EXP["Export / Share (ZIP, JSON, CSV)"]
        IMPB["Import Backup"]
        UNDO["Undo Import Batch"]
        TRASH["Trash: Recover / Delete / Empty"]
        RESET["Reset All Data"]
        RECON["Run Debug Reconcile Check"]
    end

    S --> GEN
    S --> AIS
    S --> DATAS

    LANG --> STR["PocketStrings (all screens)"]
    DARK --> TH["Theme.kt colors"]
    PRIV --> BAL["Balance masking everywhere"]
    NAME --> CHROME["PocketChrome header & AI prompts"]
    TARGET --> DASH["Dashboard, Analytics & Health Score"]
    DEMO --> DBSW{"Active DB"}
    DBSW -- "Off" --> RDB[("pocket_ledger.db")]
    DBSW -- "On" --> DDB[("pocket_demo.db")]
    DEMO --> BRIEFC["Isolated brief audio cache"]

    AION --> GATE{"AI Gate"}
    KEY --> VERIFY["verifyApiKey → health status"]
    VERIFY --> GATE
    VERIFY -. "auto-discovers" .-> QWEN
    GATE --> COP["AI Copilot & Q&A"]
    GATE --> BRIEF["Daily Voice Brief"]
    GATE -. "AI off" .-> LOCAL["Offline buildLocalBriefing"]
    LLM --> COP
    LLM --> BRIEF
    QWEN --> LLM
    WHIS --> STT["Whisper transcription"]
    VOICE --> ORP["Orpheus TTS WAV"]

    EXP --> SAF["Android SAF & FileProvider"]
    IMPB --> PIPE["ImportPipeline preview → commit"]
    UNDO --> BATCH[("import_batches")]
    TRASH --> SOFT["Soft-deleted rows across tables"]
    RECON --> INV["4 Invariants check"]
```

#### Settings Quick Reference (`PocketPreferencesStore`)

| Setting | Stored Key | Used By |
|---|---|---|
| Language | `app_language` | `PocketStrings` (all screens) |
| Dark theme | `dark_theme` | `Theme.kt`, `PocketChrome` |
| Privacy mask | `privacy_masked` | All balance displays, AI context |
| Display name | `display_name` | Header, AI briefings, exports |
| Earning target | `monthly_earning_target` | Dashboard, Analytics, Calculator |
| Vault goal *(set in Savings Vault)* | `vault_goal` | Savings Vault, AI |
| Demo mode | `demo_mode_debug_only` | Repository DB switch, Orpheus cache |
| AI enabled | `ai_enabled` | Copilot, QuickEntry modal, briefings |
| Groq key & health | `groq_api_key`, `api_health_*` | `GroqAiEngine`, `OrpheusTtsClient` |
| LLM / Qwen slug | `selected_llm_model`, `qwen_model_slug` | Copilot, Q&A, briefing script |
| Whisper model | `selected_whisper_model` | `transcribeAudio` |
| Orpheus voice | `selected_orpheus_voice` | Dashboard brief card, AI Dashboard |
| Last transport | `last_transport_wallet`, `last_transport_fares_json` | Commute Hub (auto-saved) |

### 3. Screens, Navigation & Global Sheets

```mermaid
flowchart TD
    DOCK["FloatingGlassDock (phone) / NavigationRail (tablet)"]
    DOCK --> D["Dashboard (home)"]
    DOCK --> L["Ledger"]
    DOCK --> AD["AI Dashboard"]
    DOCK --> V["Savings Vault"]
    DOCK --> C["Commute Hub"]
    DOCK --> AN["Visual Analytics"]

    D & L & AD & C & AN --> COP["AI Copilot (full screen, no dock)"]
    D & L & AD & V & C & AN & COP --> SET["Settings (full screen, no dock)"]

    D -- "See all" --> L
    L -- "Transport row" --> C
    AN -- "Transport card" --> C
    AN -- "Vault card" --> V

    subgraph SHEETS["Global Sheets & Modals (MainActivity)"]
        QE["QuickEntryBottomSheet"]
        CE["CommuteEditBottomSheet"]
        ET["EarningTargetDialog"]
        PS["PeopleSettlementSheet / PeopleEditSheet"]
        SD["SoftDeleteTwoStepModal"]
        QS["QuickSettingsModal"]
        IP["ImportPreviewModal"]
    end

    QE --> COP
    QE --> C
    QS --> SET
```

### 4. Data Tables, Wallets & the 4 Invariants

```mermaid
flowchart LR
    subgraph ROOM["Room Database v4 (identical schema in real & demo DB)"]
        W[("wallets: Cash, bKash, Nagad, Bank, Savings, Others")]
        T[("transactions: Expense, Income, Transfer")]
        P[("people_ledger: lent / borrowed")]
        PR[("people_repayments")]
        CL[("commute_logs: 7 modes")]
        VA[("vault_activity: deposit / withdraw")]
        IB[("import_batches")]
        CH[("ai_chat_messages")]
    end

    DAO["PocketDao (reactive Flows)"] --> ROOM
    REPO["PocketRepository"] --> DAO

    T -- "updates balance" --> W
    P -- "optional wallet effect" --> W
    PR --> P
    CL -- "auto-syncs Transport expense" --> T
    VA -- "moves funds" --> W
    IB -- "tracks batch for undo" --> T

    CALC["PocketLedgerCalculator"]
    REPO --> CALC
    CALC --> I1["1. Net = Income - Expense"]
    CALC --> I2["2. Wallet Conservation"]
    CALC --> I3["3. Commute Fares = Transport Expenses"]
    CALC --> I4["4. Vault = Opening + Deposits - Withdrawals"]
    I3 -.-> CL
    I4 -.-> VA

    W -- "Cash + bKash + Nagad + Bank" --> HERO["Home Hero: Active Balance"]
    W -- "Savings" --> VAULT["Savings Vault Screen"]
```

### 5. AI & Voice Request Flow

```mermaid
sequenceDiagram
    participant U as User
    participant CS as AiCopilotScreen
    participant AR as AudioRecorderManager
    participant VM as PocketViewModel
    participant G as GroqAiEngine
    participant API as api.groq.com
    participant R as PocketRepository
    participant O as OrpheusTtsClient

    U->>CS: Hold mic or type note
    CS->>AR: Record 16 kHz mono AAC
    AR-->>CS: Audio file
    CS->>VM: Send audio or text
    VM->>G: transcribeAudio (Whisper)
    G->>API: POST /audio/transcriptions
    API-->>G: Transcript
    VM->>G: planCopilotTurnWithGroq (LLM)
    G->>API: POST /chat/completions
    API-->>G: Draft cards & pending actions
    G-->>VM: Plan
    VM-->>CS: Review queue
    U->>CS: Tap Confirm
    CS->>VM: Execute confirmed actions
    VM->>R: Commit to Room DB
    Note over VM,O: Daily Voice Brief
    VM->>G: generateDailyVoiceBriefScript
    VM->>O: synthesizeAndCacheBrief (Orpheus voice)
    O->>API: POST /audio/speech
    O-->>VM: WAV cached in filesDir/briefs/ (7 days)
    VM->>VM: Play via MediaPlayer
```

---

## Repository Structure

```text
app/src/main/java/com/example/
├── MainActivity.kt                  # Navigation shell, SAF/FileProvider launchers, global sheets & modals
├── data/
│   ├── local/
│   │   ├── PocketEntities.kt        # Room v4 entities & bilingual taxonomy/inference (PocketTaxonomy)
│   │   ├── PocketDao.kt             # Reactive Flow queries & atomic mutations
│   │   ├── PocketDatabase.kt        # Isolated real (pocket_ledger.db) & demo (pocket_demo.db) Room DBs
│   │   └── PocketPreferencesStore.kt# EncryptedSharedPreferences (Android Keystore AES-256)
│   ├── PocketRepository.kt          # Single data source, demo seeding, scoped ZIP/JSON/CSV backup & restore
│   ├── PocketLedgerCalculator.kt    # Integer-paisa (1 BDT = 100 paisa) math & 4-invariant verifier
│   ├── ImportPipeline.kt            # ZIP/JSON/CSV parser, duplicate detection, and preview staging
│   ├── AiRepository.kt              # Groq API client (verifyApiKey, Whisper STT, LLM action planner, briefings)
│   ├── AudioRecorderManager.kt      # 16 kHz mono AAC voice capture for Whisper
│   └── OrpheusTtsClient.kt          # Chunked WAV synthesis & 7-day local cache for Orpheus TTS
└── ui/
    ├── PocketViewModel.kt           # Unified PocketUiState, coroutines, MediaPlayer brief playback
    ├── screens/                     # 8 Compose screens (Dashboard, Ledger, Commute, Vault, Analytics, AI Dashboard, AI Copilot, Settings)
    ├── components/                  # FloatingGlassDock, PocketNavigationRail, QuickEntry, ImportPreview, VoiceBriefCard & modals
    └── theme/                       # Sapphire light/dark Color tokens, Typography, AdaptiveLayout & EN/BN PocketStrings
design/                              # HTML design mockups for reference
```

### Core Mathematical Invariants (`PocketLedgerCalculator`)

All financial math runs internally in **integer paisa** (`1 BDT = 100 paisa`) to eliminate floating-point rounding drift and enforces four verifiable invariants:

1. **Net Cashflow:** $\text{Net} = \sum \text{Income} - \sum \text{Expense}$ (transfers and deleted rows excluded).
2. **Wallet Conservation:** $\sum \text{All Wallet Balances} = \text{Opening} + \sum \text{Income} - \sum \text{Expense} + \text{People Ledger Net Wallet Effect}$.
3. **Transport Consistency:** $\sum \text{Active Commute Fares} = \sum \text{Active Expense Transactions in Category "Transport"}$.
4. **Vault Consistency:** $\text{Vault Balance} = \text{Opening} + \sum \text{Deposits} - \sum \text{Withdrawals}$.

---

## Tech Stack

- **Language & UI:** Kotlin `2.4.21`, Jetpack Compose (BOM `2024.09.00`), Material 3, Navigation Compose `2.8.9`
- **Build & SDK:** AGP `9.1.1`, Gradle `9.3.1`, `minSdk = 24`, `compileSdk = 36` (minor 1), `targetSdk = 36`, `applicationId = com.aistudio.pocketledger.k7m2xp` (`v1.3`)
- **Persistence & Security:** Room `2.7.0` (KSP), `androidx.security:security-crypto:1.1.0` (AES-256 Keystore)
- **Networking:** OkHttp `4.10.0` (used only when AI is enabled with a user-supplied Groq API key)
- **Testing:** JUnit 4, Kotlin Coroutines Test, Robolectric `4.16.1`, Compose UI Test

---

## Automated Cloud Build (GitHub Actions)

Every push to `main` (or manual `workflow_dispatch`) runs [`.github/workflows/build-apk.yml`](.github/workflows/build-apk.yml) on `ubuntu-latest`:

1. Sets up **Temurin JDK 21** and caches Gradle.
2. Installs **Android SDK `platforms;android-36.1`**, **`platforms;android-36`**, and **`build-tools;36.1.0`**.
3. Generates an ephemeral `debug.keystore` and empty `.env` on the runner.
4. Runs `./gradlew :app:testDebugUnitTest :app:assembleDebug` and packages `POCKET-debug.apk`.
5. Uploads `POCKET-debug-apk` as a workflow artifact and updates the **[`latest-debug`](https://github.com/mahimurrahman/pocket/releases/tag/latest-debug)** GitHub Release.

### Building Locally (Optional)

With **JDK 21** and **Android SDK 36.1** installed:

```bash
# 1. Generate a local debug keystore (if not present)
keytool -genkeypair -v -keystore debug.keystore -storepass android \
  -alias androiddebugkey -keypass android -keyalg RSA -keysize 2048 \
  -validity 10000 -dname "CN=Android Debug,O=Android,C=US"

# 2. Create an empty .env file (Groq keys are entered in-app, never baked in)
touch .env

# 3. Run unit & invariant tests
./gradlew :app:testDebugUnitTest

# 4. Build the debug APK
./gradlew :app:assembleDebug
```

---

## Contributing, Security & License

- **Contributing:** Pull requests, bug reports, Bangla localization improvements, and invariant test coverage are welcome! See [CONTRIBUTING.md](CONTRIBUTING.md) and our [Code of Conduct](CODE_OF_CONDUCT.md).
- **Security:** Please report security vulnerabilities privately via [SECURITY.md](SECURITY.md).
- **Changelog:** See [CHANGELOG.md](CHANGELOG.md) for release history.
- **License:** Released under the [MIT License](LICENSE) — free to use, modify, and distribute.
