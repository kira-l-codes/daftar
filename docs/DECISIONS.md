# Decisions

- **Android only.** The web build exists only so the design can be reviewed in a browser.
- **Two currencies, no conversion.** Exchange rates move and a forced total would be wrong. Each person gets one balance per currency.
- **Western digits.** Easier to read next to bank statements.
- **Single user, local data.** No accounts and no server. Backup and export cover the risk of losing the phone.
- **No app lock in 1.0.** Left out on purpose until the core flows are checked on a real phone.
- **Public repository.** Needed for the in-app update check, which reads GitHub Releases without a token.
- **Shared test vectors.** One JSON file runs in Kotlin and JavaScript so the two implementations cannot drift.
- **Design.** Made in Google Stitch, then simplified: Stitch's extra screens and widgets were removed.
