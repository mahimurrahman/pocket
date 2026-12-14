## Summary

<!-- Describe what this pull request changes and why. -->

Fixes #(issue number, if applicable)

## Type of Change

- [ ] Bug fix (non-breaking change that fixes an issue)
- [ ] New feature (non-breaking change that adds functionality)
- [ ] Refactor / Performance improvement
- [ ] Documentation / Tests / CI

## Verification Checklist

- [ ] `./gradlew :app:testDebugUnitTest` passes locally
- [ ] `./gradlew :app:assembleDebug` builds cleanly
- [ ] All 4 `PocketLedgerCalculator` mathematical invariants remain intact (0-paisa drift)
- [ ] Tested in both Light & Dark themes and English & বাংলা (if UI changed)
- [ ] Works completely offline when Groq AI is disabled
- [ ] No secrets, API keys, or personal data included in the diff

## Screenshots / Screen Recordings (if UI changed)

<!-- Attach before/after screenshots if applicable. -->
