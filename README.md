# POCKET

**100% local, offline-first BDT (`৳`) Personal Finance & AI Ledger for Android.**

Built with **Kotlin** and **Jetpack Compose**, POCKET keeps all financial records locally on-device in SQLite (Room) with optional, user-controlled **Groq AI** voice/text entry and spoken briefings.

---

## Download APK

Pre-built debug APKs are compiled automatically in GitHub Actions and published to GitHub Releases:

- **Latest APK (Direct Download):** [Download `POCKET-debug.apk`](https://github.com/mahimurrahman/pocket/releases/download/latest-debug/POCKET-debug.apk)
- **Releases Page:** [All Releases (`latest-debug`)](https://github.com/mahimurrahman/pocket/releases/tag/latest-debug)
- **Cloud Build Status & Logs:** [GitHub Actions](https://github.com/mahimurrahman/pocket/actions)

> **Installing on Android:** Download `POCKET-debug.apk` on your phone, open it, and allow **Install unknown apps** for your browser or file manager if prompted.  
> **Quick Tip:** Open **Settings → Demo Mode** inside the app to explore pre-populated Bangladeshi sample data in an isolated demo database (`pocket_demo.db`) without touching your real ledger (`pocket_ledger.db`).

---

## What POCKET Does

- **6-Wallet BDT Accounting (`৳`):**
  - **4 Core Active Wallets** summed into your Home Hero Active Balance: **Cash**, **bKash**, **Nagad**, and **Bank**.
  - **2 Separate Accounts:** **Savings** (managed through the dedicated Savings Vault) and **Others** (e.g., cards/other accounts).
  - Supports **Expense**, **Income**, and **Transfer** (wallet-to-wallet moves, excluded from earned/spent cashflow totals).
- **Bilingual People Ledger (`দেনা / পাওনা`):**
  - Track money **Lent (`পাওনা`)** and **Borrowed (`দেনা`)** per person with optional origin-wallet balance adjustments, partial or full repayments, edit history, and soft-delete reversal.
- **Dhaka Commute Hub:**
  - Dedicated one-tap transport logger for **Rickshaw**, **Bus**, **Metro**, **CNG / Auto**, **Leguna**, **Ride / Bike**, and **On Foot**, plus monthly transport calendar, modal breakdown, and fare-bracket analytics.
  - Remembers your last transport wallet and fares, and automatically synchronizes transport trips with `"Transport"` expenses (`Invariant 3`).
- **Savings Vault:**
  - Track your **Savings Vault** balance, deposits/withdrawals from active wallets, monthly net savings progress, and customizable savings goal (`৳500,000` default).
- **Visual Analytics & Health Score:**
  - Period breakdowns (**This Month**, **90 Days**, **All** / **Day–Week–Month–Year–All** on Home), savings rate, safe-to-spend-per-day, monthly earning target progress, and a 0–100 financial health score.
- **User-Controlled Groq AI & Voice (Optional, Bring Your Own Key):**
  - **AI Copilot:** Parse multi-entry natural-language notes or voice recordings in **English, Bangla, or Banglish** into reviewable draft cards (transactions, transfers, commutes, people entries) and confirmable edit/delete/vault/profile actions. Nothing executes without explicit confirmation.
  - **Groq Whisper STT:** `whisper-large-v3` and `whisper-large-v3-turbo` voice transcription (16 kHz mono AAC recording).
  - **Groq LLM Routing:** User-selectable `openai/gpt-oss-120b` or Qwen (`qwen/qwen3.8-27b` / auto-discovered Qwen slug).
  - **Orpheus English Daily Voice Brief:** Spoken daily financial briefing using `canopylabs/orpheus-v1-english` (voices: `troy`, `daniel`, `austin`, `diana`, `hannah`, `autumn`), cached locally in `filesDir/briefs/` for 7 days, with a deterministic offline fallback when AI is off.
- **Bilingual UI, Theme & Privacy:**
  - Instant switching between **English** and **বাংলা** (`PocketStrings`), **Light / Dark** Sapphire glassmorphic theme (`DESIGN_SYSTEM.md`), and **Privacy Mask** to hide balances.
- **Separated Local Backup, Restore & Trash:**
  - Preview-first import with SHA/fingerprint duplicate detection, review queue, and one-tap **Undo Import Batch** (`ImportPipeline`).
  - Export/Share via Android SAF & `FileProvider` as a **Separated ZIP Pack**, full JSON snapshot, or per-scope JSON/CSV (**Cash**, **bKash**, **Nagad**, **Bank**, **Savings**, **Others**, **Transport**, **People**).
  - Recoverable **Trash Bin** for soft-deleted transactions, people entries, commutes, and vault activities, plus **Run Debug Reconcile Check** to verify 0-paisa drift across all 4 mathematical invariants.

---

## How It Works (Architecture)

```
app/src/main/java/com/example/
├── MainActivity.kt                  # Navigation shell, SAF/FileProvider launchers, global sheets & modals
├── data/
│   ├── local/
│   │   ├── PocketEntities.kt        # Room entities & bilingual taxonomy/inference (PocketTaxonomy)
│   │   ├── PocketDao.kt             # Reactive Flow queries & atomic mutations
│   │   ├── PocketDatabase.kt        # Isolated real (pocket_ledger.db) & demo (pocket_demo.db) Room DBs
│   │   └── PocketPreferencesStore.kt# EncryptedSharedPreferences (Android Keystore AES-256)
│   ├── PocketRepository.kt          # Single data source, demo seeding, scoped ZIP/JSON/CSV backup & restore
│   ├── PocketLedgerCalculator.kt    # Integer-paisa (1 BDT = 100 paisa) math & 4-invariant verifier
│   ├── ImportPipeline.kt            # ZIP/JSON/CSV parser, duplicate detection, and preview staging
│   ├── AiRepository.kt              # Groq API client (key verification, Whisper STT, LLM action planner, briefings)
│   ├── AudioRecorderManager.kt      # 16kHz mono AAC voice capture for Whisper
│   └── OrpheusTtsClient.kt          # Chunked WAV synthesis & local cache for Orpheus TTS
└── ui/
    ├── PocketViewModel.kt           # Unified PocketUiState, coroutines, MediaPlayer brief playback
    ├── screens/                     # 8 Compose screens (Dashboard, Ledger, Commute, Vault, Analytics, AI Dashboard, AI Copilot, Settings)
    ├── components/                  # FloatingGlassDock, PocketNavigationRail, QuickEntry, ImportPreview & Security modals
    └── theme/                       # Sapphire light/dark Color tokens, Typography (Plus Jakarta Sans, Spline Sans Mono, Noto Sans Bengali), Strings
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
- **Build & SDK:** AGP `9.1.1`, Gradle `9.3.1`, `minSdk = 24`, `compileSdk = 36` (minor 1), `targetSdk = 36`
- **Persistence & Security:** Room `2.7.0` (KSP), `androidx.security:security-crypto:1.1.0` (AES-256 Keystore)
- **Networking:** OkHttp `4.10.0` (used only when the user enables Groq AI and provides their own API key)
- **Testing:** JUnit 4, Kotlin Coroutines Test, Robolectric `4.16.1`, Compose UI Test

---

## Automated Cloud Build (GitHub Actions)

Every push to `main` (or manual `workflow_dispatch`) runs [`.github/workflows/build-apk.yml`](.github/workflows/build-apk.yml) on `ubuntu-latest`:

1. Sets up **Temurin JDK 21** and caches Gradle.
2. Installs **Android SDK `platforms;android-36.1`**, **`platforms;android-36`**, and **`build-tools;36.1.0`**.
3. Generates an ephemeral `debug.keystore` and empty `.env` on the runner.
4. Compiles `./gradlew :app:assembleDebug` and packages `POCKET-debug.apk`.
5. Uploads `POCKET-debug-apk` as a workflow artifact and updates the **`latest-debug`** GitHub Release.

### Building Locally (Optional)

If you want to build on your own machine with JDK 21 and Android SDK 36.1 installed:

```bash
# 1. Generate a local debug keystore (if not present)
keytool -genkeypair -v -keystore debug.keystore -storepass android \
  -alias androiddebugkey -keypass android -keyalg RSA -keysize 2048 \
  -validity 10000 -dname "CN=Android Debug,O=Android,C=US"

# 2. Build the debug APK
./gradlew :app:assembleDebug

# 3. Run unit & invariant tests
./gradlew :app:testDebugUnitTest
```
