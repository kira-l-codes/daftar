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
- **Home dashboard follows the Stitch screen exactly (1.2).** People strip, two currency cards, debts donut, balance line, accounts list, one add button. Search, sort chips and quick-add chips left the home screen because the design has none of them. The donut and line share one $ / ل.ل switch so currencies never mix. The donut ranks people by the size of their open balance; green or red shows the side. The line starts from what was already owed before the period.
- **Web build not updated for the dashboard.** The web build only exists to review designs and the design review now happens in Stitch and in the CI screenshots.
- **Person screen follows the Stitch screen exactly (1.3).** Header with back arrow, name and pencil; a balance card per currency; the balance line for that person with its own currency switch; entries by month; an action bar fixed at the bottom. The add buttons keep the design's light green and light red fills. Rename, close account and delete person moved behind the pencil because the design has no room for them. The entries are no longer filtered by currency, since the design lists them together. The design's dimmed "settled entry" row is not built: entries have no settled flag, and the app derives settled state per person only.
- **Person screen add buttons keep the established words (1.3).** The Stitch screen says "قيد له / قيد عليه", but "له" is easy to read as the opposite direction. Kira chose "لي عنده / له عندي" (as in the entry form), with the design's light green and light red fills.
- **Accounts and expenses live in the same app and the same file (1.4).** One JSON state, one backup. The debts keys (`people`, `entries`) did not change and `v` stays 1, so older apps and older backups keep working: missing finance lists read as empty. Bad finance rows are dropped on restore, like bad debt rows.
- **The first screen is the new home, debts moved one step in (1.4).** Follows the approved Stitch home: accounts, month summary, last movements, a debts card. The old dashboard is the "الديون" screen, reached from that card.
- **An account balance is an opening balance plus its movements.** Nothing is stored twice, so deleting or editing a movement fixes the balance by itself. Opening balances are never negative.
- **Transfers stay in one currency.** Same rule as debts: no exchange rate, no merged totals. A transfer needs two different accounts.
- **Deleting an account deletes its movements, including transfers into it.** Otherwise the other account would keep money that left nowhere. The dialog says how many movements go. Debts are not affected.
- **Categories are ids, not names.** Built-in ones are fixed ids; custom ones are stored with a parent id. A movement that points to a missing category shows "أخرى".
- **Keypad keeps the Wallet-style layout the design showed.** The amount is an expression: × and ÷ before + and -, result rounded half up to cents or whole lira. The check key shows the result first when there is an operator.
- **Month summary leaves transfers out.** A transfer is neither income nor expense.
- **Web build not updated for accounts.** Same reason as the dashboard: review happens in Stitch and in the CI screenshots.

