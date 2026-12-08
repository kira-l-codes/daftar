package com.kiralcodes.daftar

import java.math.BigDecimal
import java.math.RoundingMode
import java.time.LocalDate

/** A place money sits: cash, a wallet like Whish, a bank account. The opening balance is what it held when it was added. */
data class Account(val id: String, val name: String, val openUsd: Long = 0L, val openLbp: Long = 0L, val ic: String = "", val col: Int = -1) {
    fun open(c: Cur): Long = if (c == Cur.USD) openUsd else openLbp
}

enum class TxKind(val id: String) {
    EXPENSE("e"), INCOME("i"), TRANSFER("t"),
    /** Money put towards a goal (1.6.1): an outflow from [Tx.acc], with [Tx.to] the goal id. Not an expense, so budgets and reports ignore it. */
    GOAL("g");

    companion object {
        fun of(id: String?): TxKind? = entries.firstOrNull { it.id == id }
    }
}

/**
 * One money movement. [acc] is the account it comes out of (expense, transfer) or goes into (income).
 * [to] is only set on a transfer. The amount is positive, in minor units like debt entries, and the currency never changes on a transfer.
 */
data class Tx(
    val id: String, val kind: TxKind, val acc: String, val to: String, val c: Cur, val a: Long,
    val cat: String, val d: String, val n: String = "", val tm: String = "",
)

/**
 * What the all-movements screen shows (1.8.0). Nothing here is saved: it starts empty each time the screen opens.
 * [type] is "" (all), "i" income, "e" expense, "t" transfer or "d" debt. [accs] and [cats] match any of the chosen ones
 * (a category is a top-level group and takes its sub-categories). [from] and [to] are ISO dates, either may be empty.
 * [min] and [max] are minor units of [cur], so they only count when a currency is chosen. 0 means no limit.
 */
data class TxFilter(
    val q: String = "", val type: String = "", val cur: Cur? = null,
    val accs: Set<String> = emptySet(), val cats: Set<String> = emptySet(),
    val from: String = "", val to: String = "", val min: Long = 0L, val max: Long = 0L,
) {
    /** How many of the sheet's filters are on (the text search is not counted). */
    val count: Int get() = listOf(type.isNotEmpty(), cur != null, accs.isNotEmpty(), cats.isNotEmpty(), from.isNotEmpty() || to.isNotEmpty(), (min > 0 || max > 0) && cur != null).count { it }
    val active: Boolean get() = count > 0 || q.isNotBlank()
}

/** A category the user added. [parent] is the id of a top-level category (built in or custom), empty for a top-level one. */
data class Category(val id: String, val name: String, val parent: String = "", val income: Boolean = false, val ic: String = "")

/** A built-in category with its sub-categories (id to name). The "عام" row of a group is the group itself. */
class CatNode(val id: String, val name: String, val icon: String, val subs: List<Pair<String, String>>)

object Cats {
    private val expense = listOf(
        CatNode("food", "طعام وشراب", "food", listOf("food" to "عام", "food.grocery" to "بقالة", "food.restaurant" to "مطاعم ووجبات سريعة", "food.cafe" to "مقهى")),
        CatNode("shop", "تسوق", "shop", emptyList()),
        CatNode("home", "سكن", "home", emptyList()),
        CatNode("transport", "مواصلات", "transport", emptyList()),
        CatNode("car", "سيارة", "car", emptyList()),
        CatNode("fun", "ترفيه", "fun", emptyList()),
        CatNode("net", "اتصالات وانترنت", "net", emptyList()),
        CatNode("bills", "فواتير", "bills", emptyList()),
        CatNode("fees", "مصاريف مالية", "fees", emptyList()),
        CatNode("health", "صحة", "health", emptyList()),
        CatNode("edu", "تعليم", "edu", emptyList()),
        CatNode("other", "أخرى", "other", emptyList()),
    )
    private val income = listOf(
        CatNode("salary", "راتب", "money", emptyList()),
        CatNode("freelance", "عمل حر", "money", emptyList()),
        CatNode("gift", "هدية", "money", emptyList()),
        CatNode("in.other", "أخرى", "other", emptyList()),
    )

    /** The short names the "most used" chips use. */
    private val chipNames = mapOf("food.restaurant" to "مطاعم")

    /** What the chips show before the user has history. */
    fun defaults(kind: TxKind): List<String> =
        if (kind == TxKind.INCOME) listOf("salary", "freelance", "gift") else listOf("food.grocery", "transport", "food.restaurant", "bills")

    /** The groups for a tab: built-in first, then the user's own, each with its sub-categories. */
    fun groups(kind: TxKind, custom: List<Category>): List<CatNode> {
        val inc = kind == TxKind.INCOME
        val base = if (inc) income else expense
        val mine = custom.filter { it.income == inc }
        val out = base.map { b ->
            val extra = mine.filter { it.parent == b.id }.map { it.id to it.name }
            if (extra.isEmpty()) b else CatNode(b.id, b.name, b.icon, (if (b.subs.isEmpty()) listOf(b.id to "عام") else b.subs) + extra)
        }.toMutableList()
        for (c in mine.filter { it.parent.isEmpty() || base.none { b -> b.id == it.parent } && mine.none { m -> m.id == it.parent } }) {
            val extra = mine.filter { it.parent == c.id }.map { it.id to it.name }
            out.add(CatNode(c.id, c.name, c.ic.ifEmpty { "other" }, if (extra.isEmpty()) emptyList() else listOf(c.id to "عام") + extra))
        }
        return out
    }

    private fun find(id: String, custom: List<Category>): Pair<String, String>? {
        for (n in expense + income) {
            if (n.id == id) return n.name to n.icon
            n.subs.firstOrNull { it.first == id }?.let { return it.second to n.icon }
        }
        val c = custom.firstOrNull { it.id == id } ?: return null
        val parentIcon = (expense + income).firstOrNull { it.id == c.parent }?.icon
        return c.name to (c.ic.ifEmpty { parentIcon ?: "other" })
    }

    fun name(id: String, custom: List<Category>): String = if (id.isEmpty()) "بدون فئة" else find(id, custom)?.first ?: "أخرى"
    fun chipName(id: String, custom: List<Category>): String = chipNames[id] ?: name(id, custom)
    fun icon(id: String, custom: List<Category>): String = if (id.isEmpty()) "other" else find(id, custom)?.second ?: "other"
    fun exists(id: String, custom: List<Category>): Boolean = find(id, custom) != null

    /** The top-level category an id belongs to (a sub-category maps to its group); empty id stays empty. */
    fun top(id: String, custom: List<Category>): String {
        if (id.isEmpty()) return ""
        for (n in expense + income) if (n.id == id || n.subs.any { it.first == id }) return n.id
        var cur = custom.firstOrNull { it.id == id } ?: return id
        var guard = 0
        while (cur.parent.isNotEmpty() && guard++ < 5) cur = custom.firstOrNull { it.id == cur.parent } ?: return cur.parent
        return cur.id
    }
}

/** The calculator keypad: pure text in, text out, so it can be tested without a screen. */
object Calc {
    private val ops = setOf('+', '-', '×', '÷')

    private fun isOp(c: Char) = c in ops

    private fun lastNumber(expr: String): String {
        var i = expr.length
        while (i > 0 && !isOp(expr[i - 1])) i--
        return expr.substring(i)
    }

    fun press(expr: String, key: String): String {
        if (key == "⌫") return expr.dropLast(1)
        if (key.length != 1) return expr
        val k = key[0]
        val last = lastNumber(expr)
        return when {
            k in '0'..'9' -> {
                val dot = last.indexOf('.')
                if (dot >= 0) { if (last.length - dot - 1 >= 2) expr else expr + k }
                else if (last.length >= 12) expr
                else if (last == "0") expr.dropLast(1) + k
                else expr + k
            }
            k == '.' -> if (last.contains('.')) expr else if (last.isEmpty()) expr + "0." else "$expr."
            isOp(k) -> when {
                expr.isEmpty() -> expr
                isOp(expr.last()) -> expr.dropLast(1) + k
                else -> expr + k
            }
            else -> expr
        }
    }

    /** True when the text has an operator between numbers (a trailing one does not count). */
    fun hasOperator(expr: String): Boolean = expr.trimEnd { isOp(it) }.any { isOp(it) }

    /** × and ÷ first, then + and -. Null for nothing to compute or a division by zero. A trailing operator is ignored. */
    fun evaluate(expr: String): BigDecimal? {
        val text = expr.trimEnd { isOp(it) }
        if (text.isEmpty()) return null
        val nums = ArrayList<BigDecimal>()
        val opList = ArrayList<Char>()
        val sb = StringBuilder()
        for (ch in text) {
            if (isOp(ch)) {
                nums.add(sb.toString().toBigDecimalOrNull() ?: return null)
                sb.setLength(0)
                opList.add(ch)
            } else sb.append(ch)
        }
        nums.add(sb.toString().toBigDecimalOrNull() ?: return null)
        // First pass: × and ÷.
        val n2 = ArrayList<BigDecimal>()
        val o2 = ArrayList<Char>()
        n2.add(nums[0])
        for (i in opList.indices) {
            val op = opList[i]
            val next = nums[i + 1]
            if (op == '×') n2[n2.size - 1] = n2.last().multiply(next)
            else if (op == '÷') {
                if (next.signum() == 0) return null
                n2[n2.size - 1] = n2.last().divide(next, 10, RoundingMode.HALF_UP)
            } else { o2.add(op); n2.add(next) }
        }
        var total = n2[0]
        for (i in o2.indices) total = if (o2[i] == '+') total.add(n2[i + 1]) else total.subtract(n2[i + 1])
        return total
    }

    private val MAX_UNITS = BigDecimal("999999999999")

    /** The result in minor units for [cur] (cents or whole lira, rounded half up); null when it is not a positive amount that fits. */
    fun toMinor(v: BigDecimal, cur: Cur): Long? {
        if (v.signum() <= 0 || v > MAX_UNITS) return null
        val minor = if (cur == Cur.USD) v.setScale(2, RoundingMode.HALF_UP).movePointRight(2) else v.setScale(0, RoundingMode.HALF_UP)
        val l = minor.toLong()
        return if (l > 0) l else null
    }

    fun minor(expr: String, cur: Cur): Long? = evaluate(expr)?.let { toMinor(it, cur) }

    /** The plain text of an amount, to put back into the keypad. */
    fun fromMinor(minor: Long, cur: Cur): String = Ledger.formatAmount(minor, cur).replace(",", "")

    /** What the big amount shows: thousands commas in every number. Empty is "0". */
    fun display(expr: String): String {
        if (expr.isEmpty()) return "0"
        val sb = StringBuilder()
        val num = StringBuilder()
        fun flush() { if (num.isNotEmpty()) { sb.append(Ledger.groupTyping(num.toString())); num.setLength(0) } }
        for (ch in expr) if (isOp(ch)) { flush(); sb.append(' ').append(ch).append(' ') } else num.append(ch)
        flush()
        return sb.toString()
    }
}

/** Pure rules for accounts and money movements. No Android. */
object Finance {
    fun balance(data: LedgerData, accId: String, c: Cur): Long {
        val acc = data.accounts.firstOrNull { it.id == accId } ?: return 0L
        var sum = acc.open(c)
        for (t in data.txs) {
            if (t.c != c) continue
            when (t.kind) {
                TxKind.INCOME -> if (t.acc == accId) sum += t.a
                TxKind.EXPENSE, TxKind.GOAL -> if (t.acc == accId) sum -= t.a
                TxKind.TRANSFER -> { if (t.acc == accId) sum -= t.a; if (t.to == accId) sum += t.a }
            }
        }
        // A debt tied to this account moved its money: lending or repaying takes it out, borrowing or being repaid puts it in.
        for (e in data.entries) if (e.acc == accId && e.c == c) sum -= e.s * e.a
        return sum
    }

    const val DEBT_PREFIX = "debt:"

    /** The debts tied to an account, shown as movements next to the others: money in (s = -1) or money out (s = 1). Never counted as income or expense. */
    fun debtTxs(data: LedgerData): List<Tx> {
        val ids = data.accounts.map { it.id }.toSet()
        return data.entries.filter { it.acc.isNotEmpty() && it.acc in ids }
            .map { e -> Tx(DEBT_PREFIX + e.id, if (e.s < 0) TxKind.INCOME else TxKind.EXPENSE, e.acc, "", e.c, e.a, "", e.d, e.n, e.tm) }
    }

    /** The text a movement is searched by and shown with: category, "تحويل", the goal, or the debt action and the person. */
    fun titleOf(t: Tx, data: LedgerData): String {
        val debt = if (t.id.startsWith(DEBT_PREFIX)) data.entries.firstOrNull { it.id == t.id.removePrefix(DEBT_PREFIX) } else null
        if (debt != null) {
            val person = data.people.firstOrNull { it.id == debt.p }?.name ?: ""
            return (DebtKind.label(debt.k) ?: (if (debt.s > 0) "لي عنده" else "له عندي")) + " " + person
        }
        return when (t.kind) {
            TxKind.TRANSFER -> "تحويل"
            TxKind.GOAL -> "مساهمة في هدف: " + (data.goals.firstOrNull { it.id == t.to }?.name ?: "هدف محذوف")
            else -> Cats.name(t.cat, data.cats)
        }
    }

    fun isDebt(t: Tx): Boolean = t.id.startsWith(DEBT_PREFIX)

    /** Lower case, no diacritics, one form of alef, ya and ta marbuta, Western digits: so typing "احمد" finds "أحمد". */
    fun norm(s: String): String {
        val b = StringBuilder()
        for (ch in s) if (ch !in '\u064B'..'\u065F' && ch != '\u0640' && ch != '\u0670') b.append(normCh(ch))
        return b.toString().trim()
    }

    /** One character to one character, so a position in the normalised text is a position in the original. */
    fun normCh(ch: Char): Char = when (ch) {
        'أ', 'إ', 'آ', 'ٱ' -> 'ا'
        'ى' -> 'ي'
        'ة' -> 'ه'
        in '\u0660'..'\u0669' -> '0' + (ch - '\u0660')
        in '\u06F0'..'\u06F9' -> '0' + (ch - '\u06F0')
        else -> ch.lowercaseChar()
    }

    private fun searchText(t: Tx, data: LedgerData): String {
        val acc = data.accounts.firstOrNull { it.id == t.acc }?.name ?: ""
        val to = if (t.kind == TxKind.TRANSFER) data.accounts.firstOrNull { it.id == t.to }?.name ?: "" else ""
        val kind = when { isDebt(t) -> "دين"; t.kind == TxKind.INCOME -> "دخل"; t.kind == TxKind.EXPENSE -> "مصروف"; t.kind == TxKind.TRANSFER -> "تحويل"; else -> "هدف" }
        val group = if (t.cat.isNotEmpty() && !isDebt(t)) Cats.name(Cats.top(t.cat, data.cats), data.cats) else ""
        return norm(listOf(titleOf(t, data), group, acc, to, t.n, kind, Ledger.formatAmount(t.a, t.c), Plans.dmy(t.d)).joinToString(" "))
    }

    fun matches(t: Tx, data: LedgerData, f: TxFilter): Boolean {
        val debt = isDebt(t)
        when (f.type) {
            "i" -> if (debt || t.kind != TxKind.INCOME) return false
            "e" -> if (debt || t.kind != TxKind.EXPENSE) return false
            "t" -> if (t.kind != TxKind.TRANSFER) return false
            "d" -> if (!debt) return false
        }
        if (f.cur != null && t.c != f.cur) return false
        if (f.accs.isNotEmpty() && t.acc !in f.accs && !(t.kind == TxKind.TRANSFER && t.to in f.accs)) return false
        if (f.cats.isNotEmpty() && (debt || t.cat.isEmpty() || Cats.top(t.cat, data.cats) !in f.cats)) return false
        if (f.from.isNotEmpty() && t.d < f.from) return false
        if (f.to.isNotEmpty() && t.d > f.to) return false
        if (f.cur != null) {
            if (f.min > 0 && t.a < f.min) return false
            if (f.max > 0 && t.a > f.max) return false
        }
        val words = norm(f.q).split(' ', '\u00A0').filter { it.isNotEmpty() }
        if (words.isNotEmpty()) {
            val hay = searchText(t, data)
            if (!words.all { hay.contains(it) }) return false
        }
        return true
    }

    /** Every movement (money movements and linked debts), newest first, that passes the filter. */
    fun search(data: LedgerData, f: TxFilter): List<Tx> = newestFirst(data.txs + debtTxs(data)).filter { matches(it, data, f) }

    /** Income and expense of the shown movements in one currency. Transfers, debts and goal money are neither. */
    fun resultTotals(list: List<Tx>, c: Cur): Pair<Long, Long> = monthTotals(list.filter { !isDebt(it) }, "", c)

    /** Income and expense in one month ("2026-12") and currency. Transfers are neither. */
    fun monthTotals(txs: List<Tx>, month: String, c: Cur): Pair<Long, Long> {
        var inc = 0L
        var exp = 0L
        for (t in txs) {
            if (t.c != c || !t.d.startsWith(month)) continue
            if (t.kind == TxKind.INCOME) inc += t.a else if (t.kind == TxKind.EXPENSE) exp += t.a
        }
        return inc to exp
    }

    /** Newest date first; on the same day the one added last comes first. */
    fun newestFirst(txs: List<Tx>): List<Tx> = txs.reversed().sortedWith(compareByDescending<Tx> { it.d }.thenByDescending { it.tm })

    /** "HH:mm" 24 hour, or empty for a movement saved before 1.6.1 (it has a date only). */
    fun validTime(s: String): Boolean = s.length == 5 && s[2] == ':' && s.substring(0, 2).toIntOrNull()?.let { it in 0..23 } == true && s.substring(3).toIntOrNull()?.let { it in 0..59 } == true

    /** Digits "1842" typed to "18:42", or null when not a time. */
    fun timeFromDigits(d: String): String? = if (d.length == 4 && d.all { it in '0'..'9' }) (d.substring(0, 2) + ":" + d.substring(2)).takeIf { validTime(it) } else null

    fun recent(txs: List<Tx>, n: Int): List<Tx> = newestFirst(txs).take(n)

    /** The categories used most for this tab, most used first, filled up from the defaults. */
    fun mostUsed(txs: List<Tx>, kind: TxKind, custom: List<Category>, n: Int): List<String> {
        val counts = HashMap<String, Int>()
        for (t in txs) if (t.kind == kind && t.cat.isNotEmpty() && Cats.exists(t.cat, custom)) counts[t.cat] = (counts[t.cat] ?: 0) + 1
        val used = counts.entries.sortedWith(compareBy({ -it.value }, { it.key })).map { it.key }
        return (used + Cats.defaults(kind)).distinct().take(n)
    }

    /** Removes an account and every movement that touches it (a transfer also moved money in the other account). */
    fun deleteAccount(data: LedgerData, id: String): LedgerData =
        data.copy(
            accounts = data.accounts.filterNot { it.id == id },
            // Debts are not deleted with the account: they stay, no longer tied to any account.
            entries = data.entries.map { if (it.acc == id) it.copy(acc = "") else it },
            txs = data.txs.filterNot { it.acc == id || (it.kind == TxKind.TRANSFER && it.to == id) },
            goals = data.goals.map { g -> g.copy(contribs = g.contribs.filterNot { it.acc == id }) },
            recurring = data.recurring.filterNot { it.acc == id },
        )

    /** Deletes one movement. A goal movement takes its contribution with it, so the goal total follows the balance. */
    fun deleteTx(data: LedgerData, id: String): LedgerData =
        data.copy(
            txs = data.txs.filterNot { it.id == id },
            goals = data.goals.map { g -> g.copy(contribs = g.contribs.filterNot { it.id == id && it.lk }) },
        )

    fun touching(data: LedgerData, id: String): Int = data.txs.count { it.acc == id || (it.kind == TxKind.TRANSFER && it.to == id) }

    /** "اليوم", "أمس", or the date. */
    fun dayText(iso: String, today: LocalDate): String {
        if (!Ledger.validDate(iso)) return iso
        val d = LocalDate.parse(iso)
        return when {
            d == today -> "اليوم"
            d == today.minusDays(1) -> "أمس"
            else -> Plans.dmy(iso)
        }
    }

    fun monthName(date: LocalDate): String = "%02d/%04d".format(date.monthValue, date.year)

    /** Lira (whole) to US cents at [rate] lira per dollar, rounded half up. Only for the optional combined total. */
    fun usdCents(lbp: Long, rate: Long): Long =
        if (rate <= 0L) 0L else BigDecimal(lbp).multiply(BigDecimal(100)).divide(BigDecimal(rate), 0, RoundingMode.HALF_UP).toLong()

    /** Balance in one currency over one account, or over all accounts when [accId] is null. */
    fun balanceOf(data: LedgerData, accId: String?, c: Cur): Long =
        if (accId != null) balance(data, accId, c) else data.accounts.sumOf { balance(data, it.id, c) }

    /** One total in US cents: dollars plus lira converted at the single rate. Null when no rate is set or the total is switched off. */
    fun combined(data: LedgerData, accId: String?): Long? {
        if (data.rate <= 0L || !data.showTotal) return null
        return balanceOf(data, accId, Cur.USD) + usdCents(balanceOf(data, accId, Cur.LBP), data.rate)
    }

    /** Income and expense of a month in one number (US cents) with lira converted at the rate; null without a rate. */
    fun monthCombined(data: LedgerData, month: String, accId: String? = null): Pair<Long, Long>? {
        if (data.rate <= 0L || !data.showTotal) return null
        var inc = 0L
        var exp = 0L
        for (t in data.txs) {
            if (!t.d.startsWith(month) || t.kind == TxKind.TRANSFER || t.kind == TxKind.GOAL) continue
            if (accId != null && t.acc != accId) continue
            val v = if (t.c == Cur.USD) t.a else usdCents(t.a, data.rate)
            if (t.kind == TxKind.INCOME) inc += v else exp += v
        }
        return inc to exp
    }

    /** Expenses of a month by top-level category, biggest first, in US cents (lira converted when a rate is set, else dollars only). */
    fun expenseByCategory(data: LedgerData, month: String): List<Pair<String, Long>> {
        val sums = HashMap<String, Long>()
        for (t in data.txs) {
            if (t.kind != TxKind.EXPENSE || !t.d.startsWith(month)) continue
            val v = if (t.c == Cur.USD) t.a else if (data.rate > 0L && data.showTotal) usdCents(t.a, data.rate) else continue
            val k = Cats.top(t.cat, data.cats)
            sums[k] = (sums[k] ?: 0L) + v
        }
        return sums.entries.sortedWith(compareBy({ -it.value }, { it.key })).map { it.key to it.value }
    }
}
