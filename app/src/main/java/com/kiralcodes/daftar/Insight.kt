package com.kiralcodes.daftar

import java.time.LocalDate

/**
 * 1.30.6: one line the assistant can say about his own month, computed on the phone.
 *
 * It is not a notification and not a screen: it is one assistant turn at the top of the conversation, built from the
 * movements already in the ledger, with no network and no model. The rule is the one a friend would use: a category that
 * moved a third higher than last month is worth mentioning, and otherwise the biggest category of the month is worth
 * naming. Anything thinner than that stays quiet rather than inventing small talk.
 */
internal object Insight {
    /** How much higher than last month makes a category worth a line. */
    const val JUMP = 1.3

    /** How many movements this month make the month worth a summary line at all. */
    const val ENOUGH = 3

    /** The line, or null when there is nothing true and worth saying. */
    fun line(data: LedgerData, today: LocalDate): String? {
        val monthStart = today.withDayOfMonth(1)
        val lastStart = monthStart.minusMonths(1)
        val lastEnd = monthStart.minusDays(1)
        val spent = data.txs.filter { it.kind == TxKind.EXPENSE && it.a > 0L }
        if (spent.isEmpty()) return null

        // One currency at a time: mixing dollars and lira in one sentence would need a rate and would not be his numbers.
        val cur = listOf(Cur.USD, Cur.LBP)
            .maxByOrNull { c -> spent.count { it.c == c && inWindow(it, monthStart, today) } } ?: Cur.USD
        val now = spent.filter { it.c == cur && inWindow(it, monthStart, today) }
        val before = spent.filter { it.c == cur && inWindow(it, lastStart, lastEnd) }
        if (now.size < ENOUGH) return null

        val nowByCat = now.groupBy { it.cat }.mapValues { (_, v) -> v.sumOf { it.a } }
        val beforeByCat = before.groupBy { it.cat }.mapValues { (_, v) -> v.sumOf { it.a } }

        val jumped = nowByCat.entries
            .filter { (cat, total) ->
                cat.isNotBlank() && total > 0L && (beforeByCat[cat] ?: 0L) > 0L &&
                    total >= ((beforeByCat[cat] ?: 0L) * JUMP).toLong()
            }
            .maxByOrNull { (cat, total) -> total - (beforeByCat[cat] ?: 0L) }
        if (jumped != null) {
            val was = beforeByCat[jumped.key] ?: 0L
            val pct = ((jumped.value - was) * 100.0 / was).toInt()
            return "صرفت على " + Cats.name(jumped.key, data.cats) + " هذا الشهر " + UiText.amount(jumped.value, cur) +
                "، أي " + pct + "٪ أكثر من الشهر الماضي (" + UiText.amount(was, cur) + ")."
        }

        val biggest = nowByCat.entries.filter { it.key.isNotBlank() }.maxByOrNull { it.value } ?: return null
        val count = now.count { it.cat == biggest.key }
        return "أكبر مصروف هذا الشهر على " + Cats.name(biggest.key, data.cats) + ": " +
            UiText.amount(biggest.value, cur) + " في " + count + " حركات."
    }

    private fun inWindow(t: Tx, from: LocalDate, to: LocalDate): Boolean {
        val d = runCatching { LocalDate.parse(t.d) }.getOrNull() ?: return false
        return !d.isBefore(from) && !d.isAfter(to)
    }
}
