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
- (Android, 1.4) An account has a name and an opening balance per currency (never negative). Its balance in a currency is the opening balance plus income into it, minus expense out of it, minus transfers out, plus transfers in.
- A movement has a kind (`e` expense, `i` income, `t` transfer), an account (`acc`), a destination account (`to`, transfers only, different from `acc`), a currency, a positive amount in minor units, a category id (empty on transfers), a date and an optional note. A row pointing to a missing account, with a zero amount or a bad date is dropped on read.
- The month summary adds income and expense of the movements dated in that month in one currency. Transfers count as neither.
- Backup file: the `v:1` keys above plus `accounts`, `txs` and `cats`. A file without them restores with no accounts, and every debt row is read exactly as before.
- The keypad expression: digits, one dot per number (two decimals), + - × ÷, × and ÷ first, a trailing operator ignored, division by zero is not an amount, the result is rounded half up to cents or whole lira and must be above zero.
- (Android, 1.5) `rate` is whole Lebanese lira per one US dollar, 0 = not set, clamped to 0..100,000,000. `showTotal` (default true) turns the combined total off. Both are in the backup file next to `accounts`, `txs` and `cats`; a file without them reads as rate 0 and showTotal true.
- Conversion: lira to US cents = lira x 100 / rate, rounded half up. The combined total is dollars plus converted lira. It is shown only when rate > 0 and showTotal is true. Month income and expense and the expenses donut (top-level categories, biggest first) use the same rule; without a rate the donut counts dollars only.

- (Android, 1.6) A budget has an id, a category id (a group or a sub-category), a currency and a positive monthly limit in minor units (`budgets`: `id`, `cat`, `c`, `l`). Spent is the expenses of that month in that currency in the category (a group includes its sub-categories). State: over when spent is above the limit, near from 80% of it. The month total adds dollar budgets and, only with a rate, lira budgets at the rate.
- A goal has an id, a name, an icon, a currency, a positive target, a target date and contributions (`goals`: `id`, `name`, `icon`, `c`, `t`, `d`, `cs`). A contribution has an id, an account, a currency, an amount, a date, the value it counts for in the goal's currency (`v`) and the rate used (`r`, 0 when same currency). Rows with a missing account, a bad date, a zero amount, or another currency without value and rate are dropped on read. Progress is the sum of `v` over the target, capped at 100% for bars. Monthly amount is the remaining divided by the months left (at least 1), rounded up.
- (Android, 1.6.1) A movement kind `g` takes `amount` out of `acc` (the currency typed) and has `to` = a goal id. It is not income or expense and is left out of budgets, reports and the month in/out lines. A contribution with `lk` true has a movement of kind `g` with the same id, account, currency and amount; without one `lk` is read as false (a record only, as in 1.6.0). Deleting the contribution or the movement removes both; deleting a goal removes the movements of its linked contributions. Accounts and categories may carry `ic` (an icon id, up to 20 characters); unknown ids show a generic icon.
- (Android, 1.6.1) A movement may carry `tm`, "HH:mm" in 24 hours; anything else is read as none. Old backups have none. Debt entries have no time. Dates are shown as DD/MM/YYYY but stored and exported as YYYY-MM-DD.
