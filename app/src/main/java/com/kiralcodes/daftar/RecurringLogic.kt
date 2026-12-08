package com.kiralcodes.daftar

import java.time.LocalDate
import java.time.YearMonth

/**
 * A movement that repeats by itself (1.12.0): rent, salary, a subscription. [kind] is EXPENSE or INCOME, [a] is in minor units of [c].
 * Monthly rules fall on [day] (1..31, a short month uses its last day); weekly rules on weekday [day] (1 Monday .. 7 Sunday).
 * [next] is the date of the next movement still to be created. Paused rules ([on] false) create nothing.
 */
data class Recurring(
    val id: String, val kind: TxKind, val acc: String, val c: Cur, val a: Long, val cat: String, val n: String,
    val weekly: Boolean, val day: Int, val next: String, val on: Boolean = true,
)

object Recurrence {
    /** At most this many movements per rule in one run, so a phone left off for years cannot flood the list. */
    const val MAX_CATCHUP = 120

    fun validDay(weekly: Boolean, day: Int): Boolean = if (weekly) day in 1..7 else day in 1..31

    private fun inMonth(ym: YearMonth, day: Int): LocalDate = ym.atDay(day.coerceAtMost(ym.lengthOfMonth()))

    /** The first date of the rule that is [from] or later. */
    fun firstOnOrAfter(weekly: Boolean, day: Int, from: LocalDate): LocalDate {
        if (weekly) {
            val diff = ((day - from.dayOfWeek.value) + 7) % 7
            return from.plusDays(diff.toLong())
        }
        val c = inMonth(YearMonth.from(from), day)
        return if (c.isBefore(from)) inMonth(YearMonth.from(from).plusMonths(1), day) else c
    }

    /** The date after [d] on the same rule. */
    fun after(weekly: Boolean, day: Int, d: LocalDate): LocalDate =
        if (weekly) d.plusDays(7) else inMonth(YearMonth.from(d).plusMonths(1), day)

    fun txId(r: Recurring, date: String): String = "rc:" + r.id + ":" + date

    fun isAuto(t: Tx): Boolean = t.id.startsWith("rc:")

    /** Creates every movement that came due up to [today]. The id of a movement is fixed by rule and date, so running twice (or restoring a backup) never doubles it. */
    fun run(data: LedgerData, today: LocalDate): LedgerData {
        if (data.recurring.isEmpty()) return data
        val ids = data.txs.map { it.id }.toHashSet()
        val added = ArrayList<Tx>()
        val rules = data.recurring.map { r ->
            if (!r.on || data.accounts.none { it.id == r.acc } || !Ledger.validDate(r.next)) return@map r
            var next = LocalDate.parse(r.next)
            var n = 0
            while (!next.isAfter(today) && n < MAX_CATCHUP) {
                val id = txId(r, next.toString())
                if (ids.add(id)) added.add(Tx(id, r.kind, r.acc, "", r.c, r.a, r.cat, next.toString(), r.n))
                next = after(r.weekly, r.day, next)
                n++
            }
            // After a long gap, skip to the next date still ahead instead of creating years of old movements.
            if (!next.isAfter(today)) next = firstOnOrAfter(r.weekly, r.day, today.plusDays(1))
            if (next.toString() == r.next) r else r.copy(next = next.toString())
        }
        if (added.isEmpty() && rules == data.recurring) return data
        return data.copy(txs = data.txs + added, recurring = rules)
    }

    val WEEKDAYS = listOf("الإثنين", "الثلاثاء", "الأربعاء", "الخميس", "الجمعة", "السبت", "الأحد")

    fun when_(r: Recurring): String = if (r.weekly) "كل أسبوع، يوم " + WEEKDAYS[(r.day - 1).coerceIn(0, 6)] else "كل شهر، يوم " + r.day
}
