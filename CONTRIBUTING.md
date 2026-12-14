# Contributing to POCKET

Thank you for your interest in contributing to **POCKET**! Whether you are fixing a bug, adding a bilingual translation improvement, strengthening financial invariant tests, or proposing a new feature, your contributions are welcome.

---

## Ground Rules & Core Principles

POCKET is built around four non-negotiable engineering principles. All pull requests must preserve them:

1. **100% Local & Offline-First:** Core ledger, wallets, commute, vault, analytics, backup, and restore features must never require an internet connection, account login, or backend server.
2. **Zero-Paisa Drift (4 Mathematical Invariants):** All accounting runs internally in **integer paisa** (`1 BDT = 100 paisa`). Never introduce floating-point accumulation drift. Every financial mutation must preserve all 4 invariants verified by `PocketLedgerCalculator` and `ImportPipelineAndInvariantsTest`.
3. **Human-in-the-Loop AI:** Any Groq AI feature must remain strictly optional (BYOK via `EncryptedSharedPreferences`) and must never mutate Room database records without explicit user confirmation.
4. **Demo Isolation:** Demo Mode (`pocket_demo.db`) and Real Mode (`pocket_ledger.db`) must stay strictly isolated.

---

## Development Setup

### Prerequisites
- **JDK 21** (Temurin recommended)
- **Android SDK 36.1** (`platforms;android-36.1`, `platforms;android-36`, `build-tools;36.1.0`)
- Android Studio (optional, CLI Gradle works out of the box)

### Getting Started

```bash
# 1. Fork and clone the repository
git clone https://github.com/<your-username>/pocket.git
cd pocket

# 2. Create an empty .env file (Groq keys are entered in-app, never committed)
touch .env

# 3. Generate a local debug keystore (if not present)
keytool -genkeypair -v -keystore debug.keystore -storepass android \
  -alias androiddebugkey -keypass android -keyalg RSA -keysize 2048 \
  -validity 10000 -dname "CN=Android Debug,O=Android,C=US"

# 4. Run unit & invariant tests
./gradlew :app:testDebugUnitTest

# 5. Build the debug APK
./gradlew :app:assembleDebug
```

---

## Branching & Commit Guidelines

1. Create a topic branch from `main`:
   - `feat/<short-name>` for new features
   - `fix/<short-name>` for bug fixes
   - `docs/<short-name>` for documentation updates
   - `test/<short-name>` for test improvements
2. Use clear, conventional commit messages (e.g., `feat: add recurring monthly bills reminder`, `fix: preserve transport link on CSV round-trip`).
3. Keep pull requests focused on a single logical change.

---

## Testing & Verification Checklist

Before opening a Pull Request:

- [ ] `./gradlew :app:testDebugUnitTest` passes with zero failures.
- [ ] `./gradlew :app:assembleDebug` compiles cleanly.
- [ ] Any change to ledger math, wallets, people ledger, commute sync, vault, or import/export includes corresponding unit tests in `app/src/test/java/com/example/`.
- [ ] UI changes support both **Light & Dark** themes (`DESIGN_SYSTEM.md`), **English & বাংলা** (`PocketStrings.kt`), and **Privacy Mask** mode.
- [ ] No real API keys, keystores, or personal database exports are included in the diff.

---

## Good Areas to Contribute

- **Unit & Robolectric Tests:** Expanding edge-case coverage for `PocketLedgerCalculator`, `ImportPipeline`, and `PocketRepository`.
- **Accessibility & Localization:** Improving Bangla (`বাংলা`) phrasing, screen-reader semantics, and tablet/foldable layouts (`PocketAdaptiveLayout`).
- **Import/Export Adapters:** Supporting additional CSV/statement formats via `ImportPipeline` while preserving duplicate detection and undo batches.
- **Documentation:** Improving architecture docs, screenshots, or developer guides.

---

## Code of Conduct

By participating in this project, you agree to abide by our [Code of Conduct](CODE_OF_CONDUCT.md).
