# Changelog

## 1.3.0 

- New person screen, built to match the approved Stitch design: a balance card per currency (net, plus what is owed to me and what I owe), a balance-over-time line for this person with its own $ / ل.ل switch and month / 3 months / year, the entries grouped by month with Arabic month names, and a fixed action bar
- Action bar: "لي عنده" (light green) and "له عندي" (light red) open a new entry in that direction, then "تسديد", "تذكير واتساب" and a share icon for the account statement
- The pencil in the header opens a small menu: rename, close the account, delete the person
- Removed from the person screen to match the design: the currency filter chips above the entries

## 1.2.0 

- New home screen, built to match the approved Stitch design: a strip of people (tap one to focus the whole screen on them), a dollar card and a lira card side by side, a donut of how the debts split between people, a balance-over-time line (month, 3 months, year) and the list of accounts
- The donut and the line follow the $ / ل.ل switch on the donut card, so the two currencies are never mixed. The line title shows which currency it is
- Header icons: the book opens the reports, the gear opens the settings
- Removed from the home screen to match the design: the search box, the sort chips, the currency filter and the quick-add chips. The backup line now shows only when a backup is overdue
- Total cards no longer show a net figure

## 1.1.1 

- The home list scrolls fully clear of the quick-add chips, so the last person is no longer hidden behind them

## 1.1.0 

- App lock: a PIN (4-8 digits) or the fingerprint, off by default, relocks after 2 minutes away
- Backup reminder: the home screen shows "last backup N days ago" and turns red when a backup is overdue
- Per-person WhatsApp reminder with a ready polite text of the open balances
- Deleting an entry is instant, with a few seconds to undo
- Settled people (zero in every currency) show a green "مسدّد ✓" badge and dim on the home list
- PDF account statement per person: entries oldest first with the running balance after each, on Android as a saved PDF and in the web build as a print view
- Quick add: the amount box is focused right away, the direction is preset to "لي عنده", the last used currency is remembered, a "تسديد سريع" mode prefills the direction and amount from the person's balance, recent people appear as chips, and an optional due date can be set on any entry (shown in red once it passes)

## 1.0.1 

- Long lira amounts on the person page shrink to fit instead of being cut with "..."
- The net on the home summary shows an explicit minus or plus sign, kept in place in right-to-left text
- The amount box shows thousands separators while typing (100,000), keeps the cursor in place, and saves the plain number

## 1.0.0 

First version.

- Ledger of people and entries in US dollars and Lebanese lira, balances kept per currency
- Add, edit and delete entries, close a balance, search and sort
- Totals on the home screen, simple reports
- Share an account statement
- Backup, restore with preview, CSV export
- In-app update check on every open
