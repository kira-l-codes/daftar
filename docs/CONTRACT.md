# Contract

Shared by the Android app and the web build. `docs/vectors.json` checks it.

- An entry has a person, a currency (`usd` or `lbp`), a positive amount in minor units (USD cents, LBP whole lira), a direction, a date (YYYY-MM-DD) and an optional note.
- Direction `1` means he owes me ("لي عنده", green). Direction `-1` means I owe him ("له عندي", red).
- Balance of a person in one currency is the sum of amount times direction. Currencies are never mixed or converted.
- Totals per currency: owed to me (sum of positive balances), I owe (sum of negative balances), net.
- USD amounts show cents only when not zero. Both use grouping commas and Western digits. Input accepts Arabic-Indic digits and common separators.
- Closing a balance replaces that person's entries in that currency with one entry of the net amount, noted "رصيد مُغلق". A zero balance leaves nothing.
- Search matches the name, notes, dates and amounts. Sort: newest entry, name, or biggest balance.
- Backup file: `{"v":1,"people":[...],"entries":[...]}`. Bad rows are dropped on restore, unreadable files are refused.
