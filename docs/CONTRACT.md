# Contract

Shared by the Android app and the web build. `docs/vectors.json` checks it.

- An entry has a person, a currency (`usd` or `lbp`), a positive amount in minor units (USD cents, LBP whole lira), a direction, a date (YYYY-MM-DD), an optional note, and an optional due date (`due`, YYYY-MM-DD, empty when unset). A stored row with a bad due date is dropped on read.
- Direction `1` means he owes me ("لي عنده", green). Direction `-1` means I owe him ("له عندي", red).
- Balance of a person in one currency is the sum of amount times direction. Currencies are never mixed or converted.
- Totals per currency: owed to me (sum of positive balances), I owe (sum of negative balances), net.
- USD amounts show cents only when not zero. Both use grouping commas and Western digits. Input accepts Arabic-Indic digits and common separators.
- Closing a balance replaces that person's entries in that currency with one entry of the net amount, noted "رصيد مُغلق". A zero balance leaves nothing.
- Search matches the name, notes, dates and amounts. Sort: newest entry, name, or biggest balance.
- Backup file: `{"v":1,"people":[...],"entries":[...]}`. Bad rows are dropped on restore, unreadable files are refused.
- A person whose balance is zero in every currency is settled ("مسدّد"): green badge, dimmed on the home list.
- A statement is the person's entries in one currency, oldest first, each with the running balance after it. The PDF is this table per currency plus the final balance.
- The WhatsApp reminder is one ready text: greeting, one line per open currency ("لي عندك: …" / "إلك عندي: …"), thanks. It opens the phone's share sheet; no numbers are stored.
- The backup age reads "اليوم" / "منبارح" / "منذ يومين" / "منذ N أيام" (3-10) / "منذ N يوم" (11+). The home line turns red when there are entries and the last backup is older than 7 days or never happened.
- The lock PIN is 4-8 digits, stored as SHA-256 over a random salt plus the PIN. Lock is off by default; the fingerprint is an optional faster unlock on top of the PIN.
