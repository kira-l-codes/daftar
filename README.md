# Daftar (دفتر)

A simple Arabic ledger for tracking who owes you and who you owe. Android app, written in Kotlin with Jetpack Compose. Right-to-left, paper-like look, Western digits.

- Accounts and money: cash, wallets and bank accounts with a balance per currency, income and expense with categories and sub-categories, transfers between accounts, a month summary, an optional combined total at one typed exchange rate, an expenses donut, an account page and a side drawer. Debts stay one tap away on the home screen.
- Money trail ("مسار الدخل"): for each income, a bar and a detail page showing what was spent, what was moved and what is left. Expenses and transfers draw on the oldest income that still has money (or one you pick), in the income's own currency.
- Two currencies: US dollars and Lebanese lira. Each person has a separate balance per currency. Nothing is ever converted.
- Add entries as "لي عنده" (he owes me) or "له عندي" (I owe him), edit them, delete with undo, close a balance.
- Quick add: amount focused, direction preset, last currency remembered, one-tap settle ("تسديد سريع") that prefills from the person's balance, recent-people chips, optional due dates.
- Quick entry (1.22.0): "إضافة سريعة" for an income or an expense with the calculator keypad always open, category chips in one row, a category suggested by the note, a category made in place, and a movement that may be saved with no category ("بدون فئة") and classified later in one tap from the movements list.
- Tags (1.24.0): "الوسوم" puts a short label on a movement (عيد، سفر، بيت) across categories and accounts. Paper tabs above the movements list filter to a tag in one tap, the list can group by tag instead of by week, and deleting a tag never deletes a movement.
- Receipts (1.25.0): a photo or a screenshot attached to a movement (up to three), kept in the app's own folder, shown as a print on the movement row, opened full screen, and carried inside the Drive backup. The JSON/CSV/PDF exports stay text only, and every screen says so.
- Settled people show a green "مسدّد ✓" badge.
- Share an account statement as text or save it as a PDF with the running balance after each entry.
- Remind a person over WhatsApp with a ready polite text of the open balances.
- Person screen: a balance card per currency, a balance line for that person, entries grouped by month, and a fixed bar with add, settle, WhatsApp reminder and statement.
- Backup to Google Drive (hidden app folder, one-time link, daily automatic copy (only the latest 7 are kept), "back up now", restore on a new phone, safety copy before every restore). Privacy policy: https://kira-l-codes.github.io/privacy.html
- Backup to a JSON file, restore from one (with a preview), export all entries as CSV. The home screen shows a red line when a backup is overdue.
- Optional app lock: a PIN (4-8 digits, stored as a salted hash) or the fingerprint. Off by default.
- Home-screen widget (1.21.0): the nearest debt with its date and time, the amount and which way it goes, how many debts are due today, and the time Daftar last checked. Its refresh also sets the alarms again and catches up on what came due while the phone had the app frozen (HiOS does that to a background app).
- Local crash reports: if the app crashes, a screen in its own process offers to share a small technical report by hand (error type and its place in the code, app and Android versions, phone model; never amounts or names). The saved report also sits in the settings under "تقرير الأعطال". Nothing is sent by itself; no new permissions.
- Single user, all data stays on the phone. No accounts, ads or analytics.
- Checks GitHub Releases for a newer version every time the app opens and installs it in place.

## Review web build

`web/` is a plain HTML copy of the same flows and rules, published with GitHub Pages for looking at the design in a browser. It is for review only. It keeps data in that browser's local storage.

## Layout

- `app/` Android app. `LedgerLogic.kt` holds the rules, `Ui.kt` the screens, `Updater.kt` the update check, `FinanceLogic.kt` and `Finance.kt` the accounts, movements, categories and keypad, `QuickAdd.kt` the quick entry and the classify sheet, `Labels.kt` the tags (screen, tabs, colours), `Receipts.kt` and `ReceiptLogic.kt` the receipt photos (shelf, viewer, sheet, files, backup zip), `Notifier.kt` the alarms and the background checks, `Widget.kt` the home-screen widget.
- `web/` review build. `logic.js` is the same rules in JavaScript.
- `docs/vectors.json` shared test cases, run by both the Kotlin and the JavaScript tests. Regenerate with `docs/gen_vectors.py`.
- `docs/CONTRACT.md` the rules in words. `docs/DECISIONS.md` why things are the way they are.

## Build and test

```
npm ci --prefix web && node --test web/tests/*.test.mjs
./gradlew testDebugUnitTest     # also writes screenshots to app/build/outputs/screens
./gradlew assembleRelease
```

Release builds are signed with a key supplied by the CI secrets. Pushing a `v*` tag builds and publishes the APK.
