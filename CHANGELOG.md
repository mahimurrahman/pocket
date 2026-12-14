# Changelog

All notable changes to **POCKET** are documented in this file.

The format follows [Keep a Changelog](https://keepachangelog.com/en/1.1.0/), and this project adheres to [Semantic Versioning](https://semver.org/spec/v2.0.0.html).

---

## [Unreleased]

### Added
- Full open-source repository scaffolding: MIT `LICENSE`, `CONTRIBUTING.md`, `CODE_OF_CONDUCT.md`, `SECURITY.md`, `CHANGELOG.md`, GitHub Issue/PR templates, Dependabot configuration, and automated Pull Request unit-test CI workflow.
- Visual Mermaid architecture & wiring mind map in `README.md`, direct APK download instructions, and step-by-step BYOK Groq API setup guide.

### Changed
- Scrubbed placeholder mock API keys from `design/*.html` reference files and removed leftover editor template files.

---

## [1.3.0] — Premier Banking UI & Algorithmic Analytics

### Added
- Premier banking Sapphire glassmorphic UI refresh across light and dark themes (`Color.kt`, `PocketChrome.kt`, `PocketAdaptiveLayout.kt`).
- Algorithmic STATS money-flow overhaul in `VisualAnalyticsScreen` and `PocketLedgerCalculator`.
- Consolidation of compound generic transport labels (`Mode - Trip`) across analytics breakdowns, covered by unit invariant tests.

### Fixed
- Fixed `remainingDays` reference in `computeAnalyticsSummary`.

---

## [1.2.0] — Deep Analytics & Transport Improvements

### Added
- Deep analytics dashboard cards, visible custom transport fare input, and non-sticky CTA layouts.
- Clean ledger cards and popup-only calendar experience.

---

## [1.1.0] — Day Inspector & AI Note Edits

### Added
- Day Inspector popup for inspecting daily cashflow and transport activity.
- Handwritten description display and confirmable AI note edits.
- Full daily calendar list view.

### Fixed
- Fixed JSON, CSV, and separated ZIP backup round-trip fidelity in `ImportPipeline` and `PocketRepository`.

---

## [1.0.0] — Initial Release

### Added
- 100% local, offline-first BDT (`৳`) Personal Finance Android app built with Kotlin & Jetpack Compose.
- 6-wallet accounting (Cash, bKash, Nagad, Bank + Savings Vault & Others) backed by Room SQLite v4 with isolated `pocket_ledger.db` and `pocket_demo.db`.
- Integer-paisa (`1 BDT = 100 paisa`) calculation engine enforcing 4 verifiable mathematical invariants (`PocketLedgerCalculator`).
- Bilingual English & বাংলা (`PocketStrings`) UI, People Ledger (`দেনা / পাওনা`), Dhaka Commute Hub (7 transport modes), and Savings Vault.
- Optional user-controlled Groq AI integration (`GroqAiEngine`, Whisper STT, Orpheus TTS daily voice briefs) stored encrypted via Android Keystore AES-256 (`EncryptedSharedPreferences`).
- Automated GitHub Actions debug APK build & test pipeline (`.github/workflows/build-apk.yml`).
