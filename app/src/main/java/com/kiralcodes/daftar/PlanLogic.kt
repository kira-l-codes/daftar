package com.kiralcodes.daftar

import java.time.LocalDate

/** A monthly spending cap for one expense category (a group counts its sub-categories, a sub-category counts only itself), in one currency (minor units). */
data class Budget(val id: String, val cat: String, val c: Cur, val limit: Long)

/**
 * Money put towards a goal from an account. Since 1.6.1 it is [lk] (linked): a goal movement with the same id takes [a] out of the account.
 * A contribution saved by 1.6.0 is not linked, stays a record only and never changes a balance.
 * [a] is the amount in [c]. [v] is what it counts for in the goal's currency, and [r] the lira-per-dollar rate used
 * when [c] differs from the goal's currency (0 when it does not). Both are fixed when the contribution is saved.
 */
data class Contribution(val id: String, val acc: String, val c: Cur, val a: Long, val d: String, val v: Long = a, val r: Long = 0L, val lk: Boolean = false)

/** A savings target in one currency (minor units) with a target date (YYYY-MM-DD). */
data class Goal(val id: String, val name: String, val icon: String, val c: Cur, val target: Long, val date: String, val contribs: List<Contribution> = emptyList())

enum class BudgetState { OK, NEAR, OVER }

class BudgetRow(val budget: Budget, val spent: Long, val state: BudgetState) {
    val remaining: Long get() = (budget.limit - spent).coerceAtLeast(0L)
    val over: Long get() = (spent - budget.limit).coerceAtLeast(0L)
    /** 0..100 for the bar. */
    val percent: Int get() = Plans.percent(spent, budget.limit)
}

object Plans {
    /** The warning shows from this share of the cap. */
    const val NEAR_PERCENT = 80

    /** Whole percent of part/whole, rounded half up, never below 0. 0 when whole is not above zero. */
    fun percentRaw(part: Long, whole: Long): Int =
        if (whole <= 0L || part <= 0L) 0 else ((part.toBigInteger() * 100.toBigInteger() * 2.toBigInteger() + whole.toBigInteger()) / (whole.toBigInteger() * 2.toBigInteger())).toInt()

    /** Same as [percentRaw] but capped at 100, for bars. */
    fun percent(part: Long, whole: Long): Int = percentRaw(part, whole).coerceAtMost(100)

    fun state(spent: Long, limit: Long): BudgetState = when {
        spent > limit -> BudgetState.OVER
        limit > 0L && spent * 100 >= limit * NEAR_PERCENT -> BudgetState.NEAR
        else -> BudgetState.OK
    }

    /** What was spent in [month] (YYYY-MM) in the budget's currency on its category (sub-categories count). */
    fun spent(data: LedgerData, b: Budget, month: String): Long =
        data.txs.filter { it.kind == TxKind.EXPENSE && it.c == b.c && it.d.startsWith(month) && (it.cat == b.cat || (Cats.top(b.cat, data.cats) == b.cat && Cats.top(it.cat, data.cats) == b.cat)) }.sumOf { it.a }

    fun rows(data: LedgerData, month: String): List<BudgetRow> =
        data.budgets.map { b -> val s = spent(data, b, month); BudgetRow(b, s, state(s, b.limit)) }

    /** The month card: total spent and total cap in US cents. Lira budgets count only with a rate. Null when nothing counts. */
    fun monthTotal(data: LedgerData, month: String): Pair<Long, Long>? {
        var spent = 0L
        var limit = 0L
        var any = false
        for (r in rows(data, month)) {
            if (r.budget.c == Cur.USD) { spent += r.spent; limit += r.budget.limit; any = true }
            else if (data.rate > 0) { spent += Finance.usdCents(r.spent, data.rate); limit += Finance.usdCents(r.budget.limit, data.rate); any = true }
        }
        return if (any) spent to limit else null
    }

    /** Adds a contribution that really comes out of its account: the contribution and the goal movement share one id. */
    fun contribute(data: LedgerData, goalId: String, c: Contribution, tm: String = ""): LedgerData =
        data.copy(
            txs = data.txs + Tx(c.id, TxKind.GOAL, c.acc, goalId, c.c, c.a, "", c.d, "", tm),
            goals = data.goals.map { g -> if (g.id == goalId) g.copy(contribs = g.contribs + c.copy(lk = true)) else g },
        )

    /** Removes a contribution. A linked one gives the money back to its account. */
    fun removeContribution(data: LedgerData, goalId: String, cid: String): LedgerData {
        val c = data.goals.firstOrNull { it.id == goalId }?.contribs?.firstOrNull { it.id == cid } ?: return data
        return data.copy(
            txs = if (c.lk) data.txs.filterNot { it.id == cid && it.kind == TxKind.GOAL } else data.txs,
            goals = data.goals.map { g -> if (g.id == goalId) g.copy(contribs = g.contribs.filterNot { it.id == cid }) else g },
        )
    }

    /** Deletes a goal. Its linked contributions give their money back; 1.6.0 records just go. */
    fun deleteGoal(data: LedgerData, goalId: String): LedgerData {
        val g = data.goals.firstOrNull { it.id == goalId } ?: return data
        val back = g.contribs.filter { it.lk }.map { it.id }.toSet()
        return data.copy(txs = data.txs.filterNot { it.kind == TxKind.GOAL && it.id in back }, goals = data.goals.filterNot { it.id == goalId })
    }

    /** "01012027" (eight digits, DD MM YYYY) to a real date, or null when it is not one. */
    fun parseDmy(digits: String): LocalDate? {
        if (digits.length != 8 || !digits.all { it in '0'..'9' }) return null
        val y = digits.substring(4).toInt()
        if (y < 2000 || y > 2100) return null
        return runCatching { LocalDate.of(y, digits.substring(2, 4).toInt(), digits.substring(0, 2).toInt()) }.getOrNull()
    }

    /** A stored date (YYYY-MM-DD) as DD/MM/YYYY. Anything else is returned as it is. */
    fun dmy(iso: String): String = if (Ledger.validDate(iso)) LocalDate.parse(iso).let { "%02d/%02d/%04d".format(it.dayOfMonth, it.monthValue, it.year) } else iso

    fun saved(g: Goal): Long = g.contribs.sumOf { it.v }
    fun remaining(g: Goal): Long = (g.target - saved(g)).coerceAtLeast(0L)
    fun goalPercent(g: Goal): Int = percent(saved(g), g.target)

    /** Whole months from [today] to the goal date, at least 1 while the goal is not done. 0 when done. */
    fun monthsLeft(g: Goal, today: LocalDate): Int {
        if (remaining(g) == 0L) return 0
        val end = runCatching { LocalDate.parse(g.date) }.getOrNull() ?: return 1
        val m = (end.year - today.year) * 12 + (end.monthValue - today.monthValue)
        return m.coerceAtLeast(1)
    }

    /** What to put aside each month to reach the target on the date (rounded up). */
    fun perMonth(g: Goal, today: LocalDate): Long {
        val m = monthsLeft(g, today)
        return if (m == 0) 0L else (remaining(g) + m - 1) / m
    }

    /** What [a] of [from] counts for in [to]: same currency as is, otherwise converted at [rate] (half up). Null without a rate. */
    fun convert(a: Long, from: Cur, to: Cur, rate: Long): Long? = when {
        from == to -> a
        rate <= 0L -> null
        from == Cur.LBP -> Finance.usdCents(a, rate)
        else -> java.math.BigDecimal(a).multiply(java.math.BigDecimal(rate)).divide(java.math.BigDecimal(100), 0, java.math.RoundingMode.HALF_UP).toLong()
    }

    /** The "≈" amount in the goal's currency for a contribution made in the other currency; null when same currency. */
    fun approxIn(c: Contribution, goalCur: Cur): Long? = if (c.c != goalCur) c.v else null

    /** Income and expense of the last [n] months ending at [month], oldest first, in US cents. Lira counts only with a rate. */
    fun monthlyFlow(data: LedgerData, month: LocalDate, n: Int): List<Triple<String, Long, Long>> =
        (n - 1 downTo 0).map { k ->
            val m = month.withDayOfMonth(1).minusMonths(k.toLong())
            val key = "%04d-%02d".format(m.year, m.monthValue)
            var inc = 0L
            var exp = 0L
            for (t in data.txs) {
                if (!t.d.startsWith(key) || t.kind == TxKind.TRANSFER || t.kind == TxKind.GOAL) continue
                val v = if (t.c == Cur.USD) t.a else if (data.rate > 0L) Finance.usdCents(t.a, data.rate) else continue
                if (t.kind == TxKind.INCOME) inc += v else exp += v
            }
            Triple(key, inc, exp)
        }

    /** Percent change from [prev] to [now]; null when there is nothing to compare to. */
    fun change(now: Long, prev: Long): Int? =
        if (prev <= 0L) null else Math.round((now - prev) * 100.0 / prev).toInt()

    /** Month keys (YYYY-MM) of the last [n] months ending at [month], oldest first. */
    fun monthKeys(month: LocalDate, n: Int): List<String> =
        (n - 1 downTo 0).map { k -> month.withDayOfMonth(1).minusMonths(k.toLong()).let { "%04d-%02d".format(it.year, it.monthValue) } }

    /** Expenses over several months by top-level category, biggest first, in US cents (lira counts only with a rate). */
    fun expenseByCategory(data: LedgerData, months: List<String>): List<Pair<String, Long>> {
        val sums = HashMap<String, Long>()
        for (m in months) for ((k, v) in Finance.expenseByCategory(data.copy(showTotal = true), m)) sums[k] = (sums[k] ?: 0L) + v
        return sums.entries.sortedWith(compareBy({ -it.value }, { it.key })).map { it.key to it.value }
    }
}
