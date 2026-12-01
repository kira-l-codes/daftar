# Decisions

- **Android only.** The web build exists only so the design can be reviewed in a browser.
- **Two currencies, no conversion.** Exchange rates move and a forced total would be wrong. Each person gets one balance per currency.
- **Western digits.** Easier to read next to bank statements.
- **Single user, local data.** No accounts and no server. Backup and export cover the risk of losing the phone.
- **App lock added in 1.1, off by default.** A ledger is often handed around; the lock is there for those who want it, not imposed. The PIN is kept as a salted SHA-256 hash, so a lost PIN means wiping app data: the backup file is the recovery path. The fingerprint rides on the PIN through the system prompt, no biometric data is stored by the app.
- **WhatsApp reminders go through the share sheet.** No contact numbers are stored and no WhatsApp account is needed inside the app: the person picks the chat, the text is already written.
- **PDF via PdfDocument, web via print view.** Android writes an A4 PDF with `PdfDocument` (no new dependency). The web build opens a print window, which every browser can save as PDF.
- **Delete is instant with undo.** A snackbar for a few seconds replaces the old confirm dialog for entries. Deleting a whole person still asks first.
- **Settled state is derived, never stored.** Zero in every currency means "مسدّد"; nothing to keep in sync.
- **Terminology stays "لي عنده / له عندي".** The 1.1 mock said "له / عليه"; the established wording won because existing users know it. The design intent was the layout and features, not new words.
- **Public repository.** Needed for the in-app update check, which reads GitHub Releases without a token.
- **Shared test vectors.** One JSON file runs in Kotlin and JavaScript so the two implementations cannot drift.
- **Design.** Made in Google Stitch, then simplified: Stitch's extra screens and widgets were removed.
