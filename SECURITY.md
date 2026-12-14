# Security Policy

## Supported Versions

Security fixes are applied to the latest release on the `main` branch.

| Version | Supported |
| --- | --- |
| `1.3.x` (current `main`) | Yes |
| `< 1.3.0` | No — please upgrade to the latest release |

---

## Security & Privacy Model

POCKET is designed with a local-first security posture:

- **On-Device Financial Storage:** All ledgers are stored locally in Room SQLite (`pocket_ledger.db` and isolated `pocket_demo.db`), with Android cloud backup disabled (`android:allowBackup="false"`).
- **Encrypted Credentials:** Optional user-supplied Groq API keys and sensitive preferences are stored via `EncryptedSharedPreferences` backed by **Android Keystore AES-256** (`AES256_SIV` keys / `AES256_GCM` values).
- **Zero Telemetry / Zero Bundled Keys:** No analytics SDKs, no remote servers, and no hardcoded API keys exist in the APK. Network calls are only made to `https://api.groq.com/openai/v1` when the user explicitly enables AI and supplies their own key.
- **Human-in-the-Loop AI:** AI-parsed actions require explicit user confirmation before any database mutation occurs.

---

## Reporting a Vulnerability

If you discover a security vulnerability (for example, key exposure, SQL injection, unsafe file-provider sharing, backup/import parser flaws, or prompt-injection leading to unconfirmed writes), please **do not open a public GitHub issue**.

Instead, please report it privately using **GitHub Private Vulnerability Reporting** (*Security → Advisories → Report a vulnerability*) on this repository:

- `https://github.com/mahimurrahman/pocket/security/advisories/new`

Please include:
1. A clear description of the vulnerability and its potential impact.
2. Steps to reproduce or a proof-of-concept.
3. Any affected files, app version, or Android API level.

We aim to acknowledge reports within **72 hours** and work with you on a coordinated fix before public disclosure.
