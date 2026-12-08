package com.kiralcodes.daftar

/**
 * The money trail (1.18.0): where each income went.
 *
 * Nothing about the trail is stored except [LedgerData.pins], the few movements the user tied to a chosen income by hand.
 * Everything else is worked out from the saved movements each time, so deleting or editing a movement frees its money again
 * and old movements are linked by the same rule without any one-time conversion.
 *
 * The rule, one currency at a time (USD and LBP are never mixed):
 *  1. A movement can only draw on an income dated on or before it.
 *  2. Movements the user pinned to an income draw on it first (oldest movement first).
 *  3. Every other movement draws on the oldest income that still has money left, and moves on to the next one when that runs out.
 *  4. Whatever no income can cover stays unlinked.
 * Expenses count as "spent". Transfers between accounts and money put into a goal count as "moved".
 */
data class TrailPart(val tx: Tx, val amount: Long)

data class TrailIncome(val income: Tx, val spent: List<TrailPart>, val moved: List<TrailPart>) {
    val spentTotal: Long get() = spent.sumOf { it.amount }
    val movedTotal: Long get() = moved.sumOf { it.amount }
    val remaining: Long get() = income.a - spentTotal - movedTotal
    /** Share of the income still unspent, rounded down, 0 to 100. */
    val remainingPercent: Int get() = if (income.a <= 0L) 0 else (remaining * 100L / income.a).toInt().coerceIn(0, 100)
}

object Trail {
    private fun key(t: Tx): String = t.d + "|" + (t.tm.ifEmpty { "00:00" }) + "|" + t.id

    /** True when a movement dated [out] may draw on [income]: the income is not later than it. */
    private fun canDraw(income: Tx, out: Tx): Boolean = income.d <= out.d

    private fun isOut(t: Tx): Boolean = t.kind == TxKind.EXPENSE || t.kind == TxKind.TRANSFER || t.kind == TxKind.GOAL

    /**
     * The trail of every income, newest income first. [skip] leaves one movement out of the working (used while a movement is being
     * edited, so the sheet shows what is left without it).
     */
    fun compute(data: LedgerData, skip: String = ""): List<TrailIncome> {
        val incomes = data.txs.filter { it.kind == TxKind.INCOME }.sortedBy { key(it) }
        val outs = data.txs.filter { isOut(it) && it.id != skip }.sortedBy { key(it) }
        val left = HashMap<String, Long>()
        incomes.forEach { left[it.id] = it.a }
        val spent = HashMap<String, ArrayList<TrailPart>>()
        val moved = HashMap<String, ArrayList<TrailPart>>()
        incomes.forEach { spent[it.id] = ArrayList(); moved[it.id] = ArrayList() }
        val rest = HashMap<String, Long>()
        outs.forEach { rest[it.id] = it.a }

        fun take(inc: Tx, out: Tx) {
            val want = rest[out.id] ?: 0L
            val have = left[inc.id] ?: 0L
            val n = minOf(want, have)
            if (n <= 0L) return
            left[inc.id] = have - n
            rest[out.id] = want - n
            (if (out.kind == TxKind.EXPENSE) spent[inc.id]!! else moved[inc.id]!!).add(TrailPart(out, n))
        }

        // Pass 1: movements the user pinned.
        for (o in outs) {
            val pid = data.pins[o.id] ?: continue
            val inc = incomes.firstOrNull { it.id == pid } ?: continue
            if (inc.c == o.c && canDraw(inc, o)) take(inc, o)
        }
        // Pass 2: everything else, and whatever a pinned income could not cover, oldest income first.
        for (o in outs) {
            for (inc in incomes) {
                if ((rest[o.id] ?: 0L) <= 0L) break
                if (inc.c == o.c && canDraw(inc, o)) take(inc, o)
            }
        }
        return incomes.map { TrailIncome(it, spent[it.id]!!, moved[it.id]!!) }.sortedByDescending { key(it.income) }
    }

    /** Incomes in [cur] a movement dated [date] could draw on, with what each has left once [txId] is left out. Newest first. */
    fun choices(data: LedgerData, txId: String, cur: Cur, date: String): List<TrailIncome> =
        compute(data, skip = txId).filter { it.income.c == cur && it.income.d <= date && it.remaining > 0L }

    /** How much of a movement no income covers (0 when fully linked). */
    fun unlinked(data: LedgerData, txId: String): Long {
        val t = data.txs.firstOrNull { it.id == txId } ?: return 0L
        if (!isOut(t)) return 0L
        val linked = compute(data).sumOf { ti -> (ti.spent + ti.moved).filter { it.tx.id == txId }.sumOf { it.amount } }
        return (t.a - linked).coerceAtLeast(0L)
    }

    /** Pins that no longer point at a movement and an income that exist, in one currency, are dropped. */
    fun cleanPins(data: LedgerData): Map<String, String> =
        data.pins.filter { (txId, incId) ->
            val o = data.txs.firstOrNull { it.id == txId }
            val i = data.txs.firstOrNull { it.id == incId }
            o != null && i != null && isOut(o) && i.kind == TxKind.INCOME && o.c == i.c
        }

    /** Where a movement's money went, for the detail rows: a category name for an expense, the account or goal for a transfer. */
    fun label(t: Tx, data: LedgerData): String = when (t.kind) {
        TxKind.EXPENSE -> Cats.name(t.cat, data.cats)
        TxKind.TRANSFER -> "إلى " + (data.accounts.firstOrNull { it.id == t.to }?.name ?: "حساب")
        TxKind.GOAL -> "هدف: " + (data.goals.firstOrNull { it.id == t.to }?.name ?: "")
        TxKind.INCOME -> t.n
    }
}
