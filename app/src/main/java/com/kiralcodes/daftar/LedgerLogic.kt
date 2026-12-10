package com.kiralcodes.daftar

import org.json.JSONArray
import org.json.JSONObject
import java.time.LocalDate
import java.time.LocalDateTime
import java.util.Locale

/** The two currencies. Amounts are whole minor units: cents for dollars, lira for lira. They are never converted. */
enum class Cur(val id: String, val symbol: String, val label: String) {
    USD("usd", "$", "الدولار"),
    LBP("lbp", "ل.ل", "الليرة");

    companion object {
        fun of(id: String?): Cur? = entries.firstOrNull { it.id == id }
    }
}

data class Person(val id: String, val name: String)

/** s = 1: he owes me ("لي عنده"). s = -1: I owe him ("له عندي"). a is always positive. */
data class Entry(
    val id: String, val p: String, val c: Cur, val a: Long, val s: Int, val d: String, val n: String = "", val due: String = "",
    /** The account this debt moved money on (1.7), empty when it did not touch any account. The account balance changes by -s*a. */
    val acc: String = "",
    /** "HH:mm", 24 hours, empty for entries saved before 1.7. */
    val tm: String = "",
    /** What the user pressed (see [DebtKind]), empty for entries saved before 1.7. */
    val k: String = "",
    /** 1.20: the time the debt is due, "HH:mm" in 24 hours, empty when only the day matters or the row is older. */
    val dueTm: String = "",
)

/** The four debt actions. Lend and repay-by-me give s = 1 (his side grows or mine shrinks); borrow and paid-back-to-me give s = -1. The account always moves by -s*a. */
object DebtKind {
    const val LEND = "l"
    const val BORROW = "b"
    const val GOT = "g"
    const val PAID = "p"
    fun valid(k: String): Boolean = k == LEND || k == BORROW || k == GOT || k == PAID
    fun dir(k: String): Int = if (k == LEND || k == PAID) 1 else -1
    fun label(k: String): String? = when (k) { LEND -> "سلّفت"; BORROW -> "استلفت"; GOT -> "سدّد لي"; PAID -> "سدّدت"; else -> null }

    /** The movement title with the person: "سلّفت خالد", "استلفت من مجد", "سدّد لي خالد", "سدّدت لمجد". Built when shown, never stored. */
    fun title(k: String, person: String): String? {
        val n = person.trim()
        return when (k) {
            LEND -> "سلّفت $n"
            BORROW -> "استلفت من $n"
            GOT -> "سدّد لي $n"
            PAID -> "سدّدت " + (if (n.startsWith("ال")) "لل" + n.drop(2) else "ل$n")
            else -> null
        }?.trim()
    }
}

/** The next due date among open debts: who and when. */
data class DueItem(val pid: String, val date: String, val tm: String = "")

/** Everything the app keeps. The debts part (people, entries) is unchanged since 1.0; accounts, txs and cats arrived in 1.4. */
data class LedgerData(
    val people: List<Person> = emptyList(),
    val entries: List<Entry> = emptyList(),
    val accounts: List<Account> = emptyList(),
    val txs: List<Tx> = emptyList(),
    val cats: List<Category> = emptyList(),
    /** Lebanese lira per one US dollar, used only for the optional combined total. 0 means no rate set. */
    val rate: Long = 0L,
    val showTotal: Boolean = true,
    /** Monthly caps and savings goals, new in 1.6. */
    val budgets: List<Budget> = emptyList(),
    val goals: List<Goal> = emptyList(),
    /** Repeating expenses and income, new in 1.12. */
    val recurring: List<Recurring> = emptyList(),
    /** Money trail (1.18): movement id to the income id the user tied it to by hand. Everything else is linked automatically. */
    val pins: Map<String, String> = emptyMap(),
    /** Tags (1.24): the movements point at their ids. A file without them reads as no tags. */
    val labels: List<Tag> = emptyList(),
)

data class Totals(val owed: Long, val owe: Long, val net: Long)

enum class SortBy { NAME, BALANCE, DATE }

/** The span the home balance chart covers, counted back from today. */
enum class ChartRange(val days: Int) { MONTH(28), THREE_MONTHS(91), YEAR(365) }

/** One person's open balance in one currency, for the debts donut. [owed] is true when he owes me. */
data class DebtShare(val pid: String, val amount: Long, val owed: Boolean)

/** Pure rules, no Android: the same as web/logic.js, both run docs/vectors.json. */
object Ledger {
    const val CARRY = "رصيد مُغلق"
    private const val MAX_UNITS = 999_999_999_999L

    fun group(n: Long): String = String.format(Locale.US, "%,d", n)

    fun formatAmount(minor: Long, cur: Cur): String {
        if (cur == Cur.USD) {
            val whole = minor / 100
            val cents = (minor % 100).toInt()
            return if (cents == 0) group(whole) else group(whole) + "." + cents.toString().padStart(2, '0')
        }
        return group(minor)
    }

    /** What stays of text typed into the amount box: Western digits, and for dollars one dot with at most two decimals. No commas, no leading zeros. */
    fun cleanTyping(text: String, cur: Cur): String {
        val digits = StringBuilder()
        var dot = false
        var decimals = 0
        var intDigits = 0
        for (ch in text) {
            val d = when (ch) {
                in '0'..'9' -> ch
                in '\u0660'..'\u0669' -> '0' + (ch - '\u0660')
                in '\u06F0'..'\u06F9' -> '0' + (ch - '\u06F0')
                else -> null
            }
            if (d != null) {
                if (dot) { if (decimals < 2) { digits.append(d); decimals++ } }
                else if (intDigits < 12) {
                    if (digits.toString() == "0") digits.setLength(0)
                    digits.append(d); intDigits++
                }
            } else if ((ch == '.' || ch == '\u066B') && cur == Cur.USD && !dot) {
                if (digits.isEmpty()) digits.append('0')
                digits.append('.'); dot = true
            }
        }
        return digits.toString()
    }

    /** The clean text with thousands commas in the whole part, for showing while typing. */
    fun groupTyping(clean: String): String {
        val dot = clean.indexOf('.')
        val whole = if (dot < 0) clean else clean.substring(0, dot)
        val rest = if (dot < 0) "" else clean.substring(dot)
        val sb = StringBuilder()
        for ((i, ch) in whole.withIndex()) {
            if (i > 0 && (whole.length - i) % 3 == 0) sb.append(',')
            sb.append(ch)
        }
        return sb.toString() + rest
    }

    /** Text from the keyboard to minor units; null when it is not a positive amount this currency can hold. */
    fun parseAmount(text: String, cur: Cur): Long? {
        val sb = StringBuilder()
        for (ch in text) {
            when {
                ch in '\u0660'..'\u0669' -> sb.append(('0' + (ch - '\u0660')))
                ch in '\u06F0'..'\u06F9' -> sb.append(('0' + (ch - '\u06F0')))
                ch == '\u066B' -> sb.append('.')
                ch == '\u060C' || ch == '\u066C' || ch == ',' || ch == ' ' || ch == '\u00A0' -> {}
                else -> sb.append(ch)
            }
        }
        val t = sb.toString()
        val minor: Long
        if (cur == Cur.USD) {
            val m = Regex("^(\\d+)(?:\\.(\\d{1,2}))?$").find(t) ?: return null
            val whole = m.groupValues[1].toBigInteger()
            if (whole > MAX_UNITS.toBigInteger()) return null
            minor = whole.toLong() * 100 + m.groupValues[2].padEnd(2, '0').let { if (it.isEmpty()) 0L else it.toLong() }
        } else {
            if (!Regex("^\\d+$").matches(t)) return null
            val v = t.toBigInteger()
            if (v > MAX_UNITS.toBigInteger()) return null
            minor = v.toLong()
        }
        return if (minor > 0) minor else null
    }

    fun balance(entries: List<Entry>, pid: String, cur: Cur): Long {
        var sum = 0L
        for (e in entries) if (e.p == pid && e.c == cur) sum += e.s * e.a
        return sum
    }

    fun totals(entries: List<Entry>, cur: Cur): Totals {
        var owed = 0L
        var owe = 0L
        for (p in entries.map { it.p }.toSet()) {
            val b = balance(entries, p, cur)
            if (b > 0) owed += b
            if (b < 0) owe += -b
        }
        return Totals(owed, owe, owed - owe)
    }

    /** Arabic-friendly name search: ignores diacritics, tatweel, hamza forms of alef, ى/ي and ة/ه, and case. */
    fun foldName(s: String): String {
        val sb = StringBuilder()
        for (ch in s.trim().lowercase()) {
            when {
                ch in '\u064B'..'\u065F' || ch == '\u0670' || ch == '\u0640' -> {}
                ch == 'أ' || ch == 'إ' || ch == 'آ' || ch == 'ٱ' -> sb.append('ا')
                ch == 'ى' -> sb.append('ي')
                ch == 'ة' -> sb.append('ه')
                else -> sb.append(ch)
            }
        }
        return sb.toString()
    }

    fun nameMatches(name: String, query: String): Boolean {
        val q = foldName(query)
        return q.isEmpty() || foldName(name).contains(q)
    }

    private fun plain(e: Entry): String = formatAmount(e.a, e.c).replace(",", "")

    /** The people to show: matching the search, in the chosen currency (null = all), in the chosen order. */
    fun order(people: List<Person>, entries: List<Entry>, query: String, cur: Cur?, sort: SortBy): List<String> {
        val q = query.trim().lowercase()
        val qn = q.replace(",", "")
        val list = people.filter { p ->
            val mine = entries.filter { it.p == p.id }
            if (q.isNotEmpty()) {
                val ok = p.name.lowercase().contains(q) ||
                    mine.any { it.n.lowercase().contains(q) || it.d.contains(q) || plain(it).contains(qn) }
                if (!ok) return@filter false
            }
            if (cur != null && mine.none { it.c == cur }) return@filter false
            true
        }
        fun abs(p: Person, c: Cur): Long = Math.abs(balance(entries, p.id, c))
        fun last(p: Person): String = entries.filter { it.p == p.id && (cur == null || it.c == cur) }.maxOfOrNull { it.d } ?: ""
        val tie = compareBy<Person>({ it.name.lowercase() }, { it.id })
        val sorted = when (sort) {
            SortBy.NAME -> list.sortedWith(tie)
            SortBy.BALANCE ->
                if (cur == null) list.sortedWith(compareBy<Person>({ -abs(it, Cur.USD) }, { -abs(it, Cur.LBP) }).then(tie))
                else list.sortedWith(compareBy<Person> { -abs(it, cur) }.then(tie))
            SortBy.DATE -> list.sortedWith(Comparator { a, b ->
                val la = last(a)
                val lb = last(b)
                if (la.isEmpty() != lb.isEmpty()) return@Comparator if (la.isEmpty()) 1 else -1
                val c = lb.compareTo(la)
                if (c != 0) c else tie.compare(a, b)
            })
        }
        return sorted.map { it.id }
    }

    /** Everyone with an open balance in [cur], biggest first (ties by name, then id). Sizes ignore direction: the donut shows who the money is with. */
    fun debtShares(people: List<Person>, entries: List<Entry>, cur: Cur): List<DebtShare> =
        people.mapNotNull { p ->
            val b = balance(entries, p.id, cur)
            if (b == 0L) null else Triple(p, Math.abs(b), b > 0)
        }
            .sortedWith(compareBy<Triple<Person, Long, Boolean>>({ -it.second }, { it.first.name.lowercase() }, { it.first.id }))
            .map { DebtShare(it.first.id, it.second, it.third) }

    const val CHART_POINTS = 6

    /**
     * The running balance in [cur] at [CHART_POINTS] evenly spaced days, the last one being [today]. Entries before the window count,
     * so the line starts from what was already owed. [pids] null means everyone. Net sign: positive = owed to me.
     */
    fun balanceSeries(entries: List<Entry>, pids: Set<String>?, cur: Cur, today: LocalDate, range: ChartRange): List<Long> {
        val mine = entries.filter { it.c == cur && (pids == null || it.p in pids) && validDate(it.d) }
            .map { LocalDate.parse(it.d) to it.s * it.a }
        val out = ArrayList<Long>(CHART_POINTS)
        for (i in 0 until CHART_POINTS) {
            val back = Math.round(range.days.toDouble() * (CHART_POINTS - 1 - i) / (CHART_POINTS - 1)).toInt()
            val day = today.minusDays(back.toLong())
            out.add(mine.filter { !it.first.isAfter(day) }.sumOf { it.second })
        }
        return out
    }

    /** "آخر قيد" age: like the backup text, but a whole week reads "منذ أسبوع". */
    fun agoText(days: Int): String = if (days == 7) "منذ أسبوع" else backupAgeText(days)

    /** Replaces one person's entries in one currency with a single carried balance (or nothing when it is zero). */
    fun closeBalance(entries: List<Entry>, pid: String, cur: Cur, date: String, newId: String): List<Entry> {
        // Entries tied to an account stay: removing them would change that account's balance. Only the others are carried.
        val loose = entries.filter { it.acc.isEmpty() }
        val b = balance(loose, pid, cur)
        val rest = entries.filterNot { it.p == pid && it.c == cur && it.acc.isEmpty() }.toMutableList()
        if (b != 0L) rest.add(Entry(newId, pid, cur, Math.abs(b), if (b > 0) 1 else -1, date, CARRY))
        return rest
    }

    /** The earliest due date among entries of people who still have an open balance in that entry's currency. Overdue ones count. */
    fun nextDue(people: List<Person>, entries: List<Entry>): DueItem? {
        val ids = people.map { it.id }.toSet()
        return entries
            .filter { it.due.isNotEmpty() && validDate(it.due) && it.p in ids && balance(entries, it.p, it.c) != 0L }
            .minWithOrNull(compareBy<Entry>({ it.due }, { it.dueTm }, { it.p }))
            ?.let { DueItem(it.p, it.due, it.dueTm) }
    }

    /** 1.20: the moment a debt comes due, date and time together, or null when it has no time (or a broken one). */
    fun dueMoment(e: Entry): LocalDateTime? =
        if (e.due.isEmpty() || e.dueTm.isEmpty() || !validDate(e.due) || !Finance.validTime(e.dueTm)) null
        else runCatching { LocalDateTime.parse(e.due + "T" + e.dueTm) }.getOrNull()

    fun validDate(iso: String): Boolean {
        if (!Regex("^\\d{4}-\\d{2}-\\d{2}$").matches(iso)) return false
        return try {
            val d = LocalDate.parse(iso)
            d.year in 1990..2100
        } catch (e: Exception) {
            false
        }
    }

    /** One row of a printed statement: the entry plus the running balance right after it. */
    data class StatementRow(val d: String, val n: String, val a: Long, val s: Int, val run: Long, val due: String, val dueTm: String = "")

    /** A person's entries in one currency, oldest first, each with the running balance after it. */
    fun statementRows(entries: List<Entry>, pid: String, cur: Cur): List<StatementRow> {
        val mine = entries.filter { it.p == pid && it.c == cur }.sortedWith(compareBy({ it.d }, { it.id }))
        var run = 0L
        return mine.map { e -> run += e.s * e.a; StatementRow(e.d, e.n, e.a, e.s, run, e.due, e.dueTm) }
    }

    /** The people with entries, most recent activity first, for the quick-add chips. */
    fun recentPeople(people: List<Person>, entries: List<Entry>, limit: Int): List<String> {
        fun last(p: Person): String = entries.filter { it.p == p.id }.maxOfOrNull { it.d } ?: ""
        return people.filter { p -> entries.any { it.p == p.id } }
            .sortedWith(Comparator { a, b ->
                val la = last(a); val lb = last(b)
                if (la.isEmpty() != lb.isEmpty()) return@Comparator if (la.isEmpty()) 1 else -1
                val c = lb.compareTo(la)
                if (c != 0) c else { val t = a.name.lowercase().compareTo(b.name.lowercase()); if (t != 0) t else a.id.compareTo(b.id) }
            })
            .take(limit).map { it.id }
    }

    /** Amount with its currency mark, the way it reads in messages: "$320" or "1,500,000 ل.ل". */
    fun money(minor: Long, cur: Cur): String = if (cur == Cur.USD) "$" + formatAmount(minor, cur) else formatAmount(minor, cur) + " ل.ل"

    /** The ready WhatsApp reminder text for one person, one line per open currency. */
    fun reminderText(person: Person, entries: List<Entry>): String {
        val lines = ArrayList<String>()
        for (cur in Cur.entries) {
            val b = balance(entries, person.id, cur)
            if (b > 0) lines.add("لي عندك: " + money(b, cur))
            else if (b < 0) lines.add("لك عندي: " + money(-b, cur))
        }
        val body = if (lines.isEmpty()) "الحساب بيننا مسدّد بالكامل." else lines.joinToString("\n")
        return "مرحباً " + person.name + "،\nتذكير ودّي بالحساب بيننا:\n" + body + "\nشكراً لك."
    }

    /** "اليوم" / "أمس" / "منذ يومين" / "منذ N أيام" / "منذ N يوم" for the backup indicator. */
    fun backupAgeText(days: Int): String = when {
        days <= 0 -> "اليوم"
        days == 1 -> "أمس"
        days == 2 -> "منذ يومين"
        days in 3..10 -> "منذ $days أيام"
        else -> "منذ $days يوم"
    }

    /** A readable account statement to share. */
    fun statement(person: Person, entries: List<Entry>, today: String): String {
        val lines = ArrayList<String>()
        lines.add("كشف حساب: " + person.name)
        lines.add(today)
        for (cur in Cur.entries) {
            val mine = entries.filter { it.p == person.id && it.c == cur }.sortedWith(compareBy({ it.d }, { it.id }))
            if (mine.isEmpty()) continue
            lines.add("")
            lines.add(if (cur == Cur.USD) "الدولار ($)" else "الليرة اللبنانية (ل.ل)")
            for (e in mine) lines.add(e.d + "  " + (if (e.s > 0) "+" else "-") + formatAmount(e.a, cur) + (if (e.n.isNotEmpty()) "  " + e.n else ""))
            val b = balance(entries, person.id, cur)
            lines.add(
                when {
                    b == 0L -> "الرصيد: صفر"
                    b > 0 -> "الرصيد: لي عنده " + formatAmount(b, cur) + " " + cur.symbol
                    else -> "الرصيد: له عندي " + formatAmount(-b, cur) + " " + cur.symbol
                },
            )
        }
        return lines.joinToString("\n")
    }

    fun csv(data: LedgerData): String {
        fun esc(s: String) = "\"" + s.replace("\"", "\"\"") + "\""
        val names = data.people.associate { it.id to it.name }
        val rows = ArrayList<String>()
        rows.add("person,date,currency,direction,amount,note")
        for (e in data.entries.sortedWith(compareBy({ it.d }, { it.id }))) {
            rows.add(listOf(esc(names[e.p] ?: ""), e.d, e.c.id, if (e.s > 0) "owed_to_me" else "i_owe", formatAmount(e.a, e.c).replace(",", ""), esc(e.n)).joinToString(","))
        }
        return rows.joinToString("\n") + "\n"
    }

    fun encode(data: LedgerData): String {
        val people = JSONArray()
        data.people.forEach { people.put(JSONObject().put("id", it.id).put("name", it.name)) }
        val entries = JSONArray()
        data.entries.forEach { e ->
            entries.put(JSONObject().put("id", e.id).put("p", e.p).put("c", e.c.id).put("a", e.a).put("s", e.s).put("d", e.d).put("n", e.n).put("due", e.due).apply {
                if (e.acc.isNotEmpty()) put("acc", e.acc)
                if (e.tm.isNotEmpty()) put("tm", e.tm)
                if (e.k.isNotEmpty()) put("k", e.k)
                if (e.dueTm.isNotEmpty()) put("dueTm", e.dueTm)
            })
        }
        val accounts = JSONArray()
        data.accounts.forEach { a -> accounts.put(JSONObject().put("id", a.id).put("name", a.name).put("ou", a.openUsd).put("ol", a.openLbp).apply { if (a.ic.isNotEmpty()) put("ic", a.ic); if (a.col in 0 until AccountColors.size) put("co", a.col) }) }
        val txs = JSONArray()
        data.txs.forEach { t ->
            txs.put(JSONObject().put("id", t.id).put("k", t.kind.id).put("acc", t.acc).put("to", t.to).put("c", t.c.id).put("a", t.a).put("cat", t.cat).put("d", t.d).put("n", t.n).apply {
                if (t.tm.isNotEmpty()) put("tm", t.tm)
                if (t.labels.isNotEmpty()) { val la = JSONArray(); t.labels.forEach { id -> la.put(id) }; put("lbl", la) }
                if (t.pics.isNotEmpty()) { val pa = JSONArray(); t.pics.forEach { n -> pa.put(n) }; put("pic", pa) }
            })
        }
        val labels = JSONArray()
        data.labels.forEach { l -> labels.put(JSONObject().put("id", l.id).put("name", l.name).put("col", l.col)) }
        val cats = JSONArray()
        data.cats.forEach { c -> cats.put(JSONObject().put("id", c.id).put("name", c.name).put("parent", c.parent).put("inc", c.income).apply { if (c.ic.isNotEmpty()) put("ic", c.ic); if (c.col >= 0) put("col", c.col); if (c.nat.isNotEmpty()) put("nat", c.nat); if (c.hide) put("hide", true) }) }
        val budgets = JSONArray()
        data.budgets.forEach { b -> budgets.put(JSONObject().put("id", b.id).put("cat", b.cat).put("c", b.c.id).put("l", b.limit)) }
        val goals = JSONArray()
        data.goals.forEach { g ->
            val cs = JSONArray()
            g.contribs.forEach { c -> cs.put(JSONObject().put("id", c.id).put("acc", c.acc).put("c", c.c.id).put("a", c.a).put("d", c.d).put("v", c.v).put("r", c.r).apply { if (c.lk) put("lk", true) }) }
            goals.put(JSONObject().put("id", g.id).put("name", g.name).put("icon", g.icon).put("c", g.c.id).put("t", g.target).put("d", g.date).put("cs", cs))
        }
        val recurring = JSONArray()
        data.recurring.forEach { r -> recurring.put(JSONObject().put("id", r.id).put("k", r.kind.id).put("acc", r.acc).put("c", r.c.id).put("a", r.a).put("cat", r.cat).put("n", r.n).put("w", r.weekly).put("day", r.day).put("next", r.next).put("on", r.on)) }
        // "v" stays 1: the debts part is read the same way by every version, and older apps ignore the extra lists.
        return JSONObject().put("v", 1).put("people", people).put("entries", entries).put("accounts", accounts).put("txs", txs).put("cats", cats).put("labels", labels).put("rate", data.rate).put("showTotal", data.showTotal).put("budgets", budgets).put("goals", goals).put("recurring", recurring).apply {
            val pc = Trail.cleanPins(data)
            if (pc.isNotEmpty()) { val po = JSONObject(); pc.forEach { (k, v) -> po.put(k, v) }; put("pins", po) }
        }.toString()
    }

    /** Null when the text cannot be read at all. Bad rows are dropped. */
    fun decode(text: String?): LedgerData? {
        if (text.isNullOrBlank()) return LedgerData()
        return try {
            val root = JSONObject(text)
            val people = ArrayList<Person>()
            val seen = HashSet<String>()
            val pa = root.optJSONArray("people") ?: JSONArray()
            for (i in 0 until pa.length()) {
                val o = pa.optJSONObject(i) ?: continue
                val id = o.optString("id", "")
                if (id.isEmpty() || !o.has("name") || o.opt("name") !is String || !seen.add(id)) continue
                people.add(Person(id, o.getString("name").take(60)))
            }
            val entries = ArrayList<Entry>()
            val ea = root.optJSONArray("entries") ?: JSONArray()
            for (i in 0 until ea.length()) {
                val o = ea.optJSONObject(i) ?: continue
                val id = o.optString("id", "")
                val cur = Cur.of(o.optString("c", "")) ?: continue
                val a = o.optLong("a", 0L)
                val s = o.optInt("s", 0)
                val d = o.optString("d", "")
                if (id.isEmpty() || o.optString("p", "") !in seen || a <= 0 || (s != 1 && s != -1) || !validDate(d)) continue
                val due = o.optString("due", "")
                if (due.isNotEmpty() && !validDate(due)) continue
                entries.add(
                    Entry(
                        id, o.getString("p"), cur, a, s, d, o.optString("n", "").take(200), due,
                        o.optString("acc", "").take(60), o.optString("tm", "").takeIf { Finance.validTime(it) } ?: "", o.optString("k", "").takeIf { DebtKind.valid(it) } ?: "",
                        if (due.isEmpty()) "" else o.optString("dueTm", "").takeIf { Finance.validTime(it) } ?: "",
                    ),
                )
            }
            val accounts = ArrayList<Account>()
            val accIds = HashSet<String>()
            val aa = root.optJSONArray("accounts") ?: JSONArray()
            for (i in 0 until aa.length()) {
                val o = aa.optJSONObject(i) ?: continue
                val id = o.optString("id", "")
                val name = o.optString("name", "").trim()
                if (id.isEmpty() || name.isEmpty() || !accIds.add(id)) continue
                accounts.add(Account(id, name.take(40), o.optLong("ou", 0L).coerceAtLeast(0L), o.optLong("ol", 0L).coerceAtLeast(0L), o.optString("ic", "").take(20), o.optInt("co", -1).takeIf { it in 0 until AccountColors.size } ?: -1))
            }
            // A debt tied to an account that is not in the file is read as not tied to any (older apps never wrote the link).
            val entriesChecked = entries.map { if (it.acc.isNotEmpty() && it.acc !in accIds) it.copy(acc = "") else it }
            // 1.24: tags are read before the movements, so a movement can only keep ids that still exist.
            val labels = ArrayList<Tag>()
            val labelIds = HashSet<String>()
            val la = root.optJSONArray("labels") ?: JSONArray()
            for (i in 0 until la.length()) {
                val o = la.optJSONObject(i) ?: continue
                val id = o.optString("id", "")
                val name = Tags.clean(o.optString("name", ""))
                if (id.isEmpty() || name.isEmpty() || !labelIds.add(id)) continue
                labels.add(Tag(id, name, o.optInt("col", 0).let { if (it in 0 until TagColors.COUNT) it else 0 }))
            }
            val txs = ArrayList<Tx>()
            val txIds = HashSet<String>()
            val ta = root.optJSONArray("txs") ?: JSONArray()
            for (i in 0 until ta.length()) {
                val o = ta.optJSONObject(i) ?: continue
                val id = o.optString("id", "")
                val kind = TxKind.of(o.optString("k", "")) ?: continue
                val cur = Cur.of(o.optString("c", "")) ?: continue
                val acc = o.optString("acc", "")
                val to = o.optString("to", "")
                val a = o.optLong("a", 0L)
                val d = o.optString("d", "")
                if (id.isEmpty() || id in txIds || acc !in accIds || a <= 0 || !validDate(d)) continue
                if (kind == TxKind.TRANSFER && (to !in accIds || to == acc)) continue
                txIds.add(id)
                val lbls = ArrayList<String>()
                o.optJSONArray("lbl")?.let { arr -> for (j in 0 until arr.length()) { val v = arr.optString(j, ""); if (v in labelIds && v !in lbls) lbls.add(v) } }
                // 1.25.0: the receipt photos. A name that is not the app's own kind of name is dropped, so a file
                // from somewhere else can never be opened through the ledger.
                val pics = ArrayList<String>()
                o.optJSONArray("pic")?.let { arr ->
                    for (j in 0 until arr.length()) {
                        val v = arr.optString(j, "")
                        if (ReceiptLogic.validName(v) && v !in pics && pics.size < ReceiptLogic.MAX_PICS) pics.add(v)
                    }
                }
                txs.add(Tx(id, kind, acc, if (kind == TxKind.TRANSFER || kind == TxKind.GOAL) to.take(60) else "", cur, a, if (kind == TxKind.TRANSFER || kind == TxKind.GOAL) "" else o.optString("cat", "").take(60), d, o.optString("n", "").take(200), o.optString("tm", "").takeIf { Finance.validTime(it) } ?: "", lbls, pics))
            }
            val cats = ArrayList<Category>()
            val catIds = HashSet<String>()
            val ca = root.optJSONArray("cats") ?: JSONArray()
            for (i in 0 until ca.length()) {
                val o = ca.optJSONObject(i) ?: continue
                val id = o.optString("id", "")
                val name = o.optString("name", "").trim()
                if (id.isEmpty() || name.isEmpty() || !catIds.add(id)) continue
                cats.add(Category(id, name.take(40), o.optString("parent", ""), o.optBoolean("inc", false), o.optString("ic", "").take(32), o.optInt("col", -1).let { if (it in 0..63) it else -1 }, o.optString("nat", "").takeIf { it == "n" || it == "w" || it == "l" } ?: "", o.optBoolean("hide", false)))
            }
            val budgets = ArrayList<Budget>()
            val budIds = HashSet<String>()
            val ba = root.optJSONArray("budgets") ?: JSONArray()
            for (i in 0 until ba.length()) {
                val o = ba.optJSONObject(i) ?: continue
                val id = o.optString("id", "")
                val cur = Cur.of(o.optString("c", "")) ?: continue
                val cat = o.optString("cat", "")
                val l = o.optLong("l", 0L)
                if (id.isEmpty() || cat.isEmpty() || l <= 0 || !budIds.add(id)) continue
                budgets.add(Budget(id, cat.take(60), cur, l))
            }
            val goals = ArrayList<Goal>()
            val goalIds = HashSet<String>()
            val ga = root.optJSONArray("goals") ?: JSONArray()
            for (i in 0 until ga.length()) {
                val o = ga.optJSONObject(i) ?: continue
                val id = o.optString("id", "")
                val name = o.optString("name", "").trim()
                val cur = Cur.of(o.optString("c", "")) ?: continue
                val t = o.optLong("t", 0L)
                val d = o.optString("d", "")
                if (id.isEmpty() || name.isEmpty() || t <= 0 || !validDate(d) || !goalIds.add(id)) continue
                val cs = ArrayList<Contribution>()
                val csIds = HashSet<String>()
                val ca2 = o.optJSONArray("cs") ?: JSONArray()
                for (j in 0 until ca2.length()) {
                    val q = ca2.optJSONObject(j) ?: continue
                    val cid = q.optString("id", "")
                    val cc = Cur.of(q.optString("c", "")) ?: continue
                    val acc = q.optString("acc", "")
                    val a = q.optLong("a", 0L)
                    val cd = q.optString("d", "")
                    val r = q.optLong("r", 0L).coerceIn(0L, 100_000_000L)
                    val v = if (cc == cur) a else q.optLong("v", 0L)
                    if (cid.isEmpty() || acc !in accIds || a <= 0 || v <= 0 || (cc != cur && r <= 0) || !validDate(cd) || !csIds.add(cid)) continue
                    val linked = q.optBoolean("lk", false) && txs.any { it.id == cid && it.kind == TxKind.GOAL && it.acc == acc && it.c == cc && it.a == a }
                    cs.add(Contribution(cid, acc, cc, a, cd, v, if (cc == cur) 0L else r, linked))
                }
                goals.add(Goal(id, name.take(40), o.optString("icon", "other").take(20), cur, t, d, cs))
            }
            val recurring = ArrayList<Recurring>()
            val recIds = HashSet<String>()
            val ra = root.optJSONArray("recurring") ?: JSONArray()
            for (i in 0 until ra.length()) {
                val o = ra.optJSONObject(i) ?: continue
                val id = o.optString("id", "")
                val kind = TxKind.of(o.optString("k", "")) ?: continue
                val cur = Cur.of(o.optString("c", "")) ?: continue
                val acc = o.optString("acc", "")
                val a = o.optLong("a", 0L)
                val weekly = o.optBoolean("w", false)
                val day = o.optInt("day", 0)
                val next = o.optString("next", "")
                if (id.isEmpty() || !recIds.add(id) || (kind != TxKind.EXPENSE && kind != TxKind.INCOME) || acc !in accIds || a <= 0 || !Recurrence.validDay(weekly, day) || !validDate(next)) continue
                recurring.add(Recurring(id, kind, acc, cur, a, o.optString("cat", "").take(60), o.optString("n", "").take(200), weekly, day, next, o.optBoolean("on", true)))
            }
            val pinsRaw = LinkedHashMap<String, String>()
            root.optJSONObject("pins")?.let { po -> po.keys().forEach { k -> val v = po.optString(k, ""); if (v.isNotEmpty()) pinsRaw[k] = v } }
            val base = LedgerData(people, entriesChecked, accounts, txs, cats, root.optLong("rate", 0L).coerceIn(0L, 100_000_000L), root.optBoolean("showTotal", true), budgets, goals, recurring, pinsRaw, labels)
            base.copy(pins = Trail.cleanPins(base))
        } catch (e: Exception) {
            null
        }
    }
}
