package com.kiralcodes.daftar

import java.time.LocalDate
import java.util.Random

/**
 * About six months of made-up data for testing: both currencies, many accounts, categories, debts, recurring rules, goals, budgets and transfers.
 * Only test code builds it. It is never written to a phone and never touches the real ledger.
 */
object SampleData {
    val TODAY: LocalDate = LocalDate.of(2026, 12, 8)
    val START: LocalDate = TODAY.minusMonths(6)
    const val RATE = 89_500L

    val names = listOf("عبد الرحمن المنصور", "خالد بن سلطان", "مكتبة الفلاح", "م. فهد العمري", "طارق السبيعي", "متجر البادية", "أحمد حسن", "سارة خليل", "حسين نصر", "ليلى عيسى", "جورج صعب", "ريما ناصيف", "Michel Haddad", "مجد")

    fun build(seed: Long = 7L, today: LocalDate = TODAY, density: Int = 1): LedgerData {
        val r = Random(seed)
        val start = today.minusMonths(6)
        val accounts = listOf(
            Account("a1", "كاش", 300_000, 60_000_000, "cash"),
            Account("a2", "Whish", 700_000, 0),
            Account("a3", "حساب البنك", 900_000, 140_000_000),
            Account("a4", "محفظة الدولار", 300_000, 0),
            Account("a5", "الصندوق", 0, 130_000_000),
            Account("a6", "توفير", 1_500_000, 0),
        )
        val cats = listOf(
            Category("c.pets", "حيوانات أليفة", "", false, "other"),
            Category("c.pets.vet", "بيطري", "c.pets", false),
            Category("c.gym", "نادي رياضي", "fun", false),
            Category("c.side", "عمل جانبي", "", true),
        )
        val txs = ArrayList<Tx>()
        var n = 0
        fun id() = "s" + (++n)
        fun usd(lo: Int, hi: Int): Long = (lo + r.nextInt(hi - lo + 1)).toLong() * 100 + (if (r.nextInt(3) == 0) r.nextInt(100) else 0)
        fun lbp(lo: Int, hi: Int): Long = (lo + r.nextInt(hi - lo + 1)).toLong() * 1000
        fun time(): String = "%02d:%02d".format(7 + r.nextInt(15), r.nextInt(60))
        var d = start
        while (!d.isAfter(today)) {
            val ds = d.toString()
            val k = (1 + r.nextInt(3)) * density
            repeat(k) {
                when (r.nextInt(9)) {
                    0 -> txs.add(Tx(id(), TxKind.EXPENSE, "a1", "", Cur.USD, usd(8, 60), "food.grocery", ds, "", time()))
                    1 -> txs.add(Tx(id(), TxKind.EXPENSE, "a1", "", Cur.LBP, lbp(150, 900), "food.restaurant", ds, "غدا", time()))
                    2 -> txs.add(Tx(id(), TxKind.EXPENSE, "a5", "", Cur.LBP, lbp(60, 400), "food.cafe", ds, "", time()))
                    3 -> txs.add(Tx(id(), TxKind.EXPENSE, "a5", "", Cur.LBP, lbp(200, 1500), "transport", ds, "بنزين", time()))
                    4 -> txs.add(Tx(id(), TxKind.EXPENSE, "a2", "", Cur.USD, usd(5, 120), listOf("shop", "fun", "health", "edu", "c.pets.vet", "c.gym")[r.nextInt(6)], ds))
                    5 -> txs.add(Tx(id(), TxKind.EXPENSE, "a3", "", Cur.USD, usd(20, 200), listOf("bills", "car", "other", "shop")[r.nextInt(4)], ds, "", time()))
                    6 -> txs.add(Tx(id(), TxKind.EXPENSE, "a1", "", Cur.LBP, lbp(30, 120), "", ds, "بدون فئة"))
                    7 -> if (r.nextInt(3) == 0) txs.add(Tx(id(), TxKind.INCOME, "a3", "", Cur.USD, usd(100, 900), "freelance", ds, "مشروع", time()))
                    else -> if (r.nextInt(5) == 0) txs.add(Tx(id(), TxKind.INCOME, "a5", "", Cur.LBP, lbp(500, 4000), "c.side", ds))
                }
            }
            // A transfer every few days, always inside one currency.
            if (r.nextInt(5) == 0) {
                if (r.nextBoolean()) txs.add(Tx(id(), TxKind.TRANSFER, "a3", "a4", Cur.USD, usd(50, 300), "", ds, "", time()))
                else txs.add(Tx(id(), TxKind.TRANSFER, "a5", "a1", Cur.LBP, lbp(500, 3000), "", ds))
            }
            if (d.dayOfMonth == 14 && r.nextBoolean()) txs.add(Tx(id(), TxKind.TRANSFER, "a4", "a6", Cur.USD, usd(100, 400), "", ds))
            d = d.plusDays(1)
        }
        // People and debts.
        val people = names.mapIndexed { i, nm -> Person("p${i + 1}", nm) }
        val entries = ArrayList<Entry>()
        var en = 0
        for ((i, p) in people.withIndex()) {
            val cnt = 1 + r.nextInt(5)
            for (j in 0 until cnt) {
                val day = start.plusDays(r.nextInt(ChronoDays(start, today)).toLong()).toString()
                val cur = if (r.nextInt(3) == 0) Cur.LBP else Cur.USD
                val amt = if (cur == Cur.USD) usd(10, 500) else lbp(100, 5000)
                val kind = listOf(DebtKind.LEND, DebtKind.BORROW, DebtKind.GOT, DebtKind.PAID)[r.nextInt(4)]
                val linked = r.nextInt(3) != 0
                val acc = if (!linked) "" else if (cur == Cur.USD) listOf("a1", "a2", "a3", "a4")[r.nextInt(4)] else listOf("a1", "a5")[r.nextInt(2)]
                val due = if (r.nextInt(3) == 0) LocalDate.parse(day).plusDays(20L + r.nextInt(60)).toString() else ""
                entries.add(Entry("en${++en}", p.id, cur, amt, DebtKind.dir(kind), day, "", due, acc, if (linked) time() else "", if (linked) kind else ""))
            }
            // Some people end fully settled.
            if (i % 5 == 0) {
                for (cur in Cur.entries) {
                    val b = Ledger.balance(entries, p.id, cur)
                    if (b != 0L) entries.add(Entry("en${++en}", p.id, cur, Math.abs(b), if (b > 0) -1 else 1, today.minusDays(3).toString(), "تسوية"))
                }
            }
        }
        var data = LedgerData(people, entries, accounts, txs, cats, RATE, true,
            listOf(
                Budget("b1", "food.grocery", Cur.USD, 40_000), Budget("b2", "food", Cur.LBP, 20_000_000), Budget("b3", "shop", Cur.USD, 30_000),
                Budget("b4", "transport", Cur.LBP, 15_000_000), Budget("b5", "fun", Cur.USD, 20_000), Budget("b6", "bills", Cur.USD, 60_000),
                Budget("b7", "food.restaurant", Cur.LBP, 8_000_000),
            ),
            listOf(
                Goal("g1", "سيارة", "car", Cur.USD, 1_000_000, "2027-10-01"),
                Goal("g2", "سفر", "plane", Cur.USD, 300_000, "2027-08-01"),
                Goal("g3", "طوارئ بالليرة", "heart", Cur.LBP, 200_000_000, "2027-03-01"),
            ),
            emptyList())
        // Goal contributions: same currency and cross-currency.
        var gi = 0
        for (month in 0..5) {
            val dd = start.plusMonths(month.toLong()).plusDays(9).toString()
            data = Plans.contribute(data, "g1", Contribution("gc${++gi}", "a6", Cur.USD, usd(100, 300), dd))
            data = Plans.contribute(data, "g2", Contribution("gc${++gi}", "a4", Cur.USD, usd(50, 150), dd))
            val l = lbp(2000, 6000)
            data = Plans.contribute(data, "g3", Contribution("gc${++gi}", "a5", Cur.LBP, l, dd))
            if (month % 2 == 0) { val lb = lbp(3000, 9000); data = Plans.contribute(data, "g2", Contribution("gc${++gi}", "a1", Cur.LBP, lb, dd, Plans.convert(lb, Cur.LBP, Cur.USD, RATE)!!, RATE)) }
        }
        // Recurring rules started six months ago: nothing is created until the catch-up runs.
        val s = start.toString()
        data = data.copy(recurring = listOf(
            Recurring("r1", TxKind.EXPENSE, "a3", Cur.USD, 45_000, "home", "إيجار", false, 31, Recurrence.firstOnOrAfter(false, 31, start).toString()),
            Recurring("r2", TxKind.INCOME, "a3", Cur.USD, 180_000, "salary", "راتب", false, 1, Recurrence.firstOnOrAfter(false, 1, start).toString()),
            Recurring("r3", TxKind.EXPENSE, "a5", Cur.LBP, 1_500_000, "net", "الإنترنت", true, 5, Recurrence.firstOnOrAfter(true, 5, start).toString()),
            Recurring("r4", TxKind.EXPENSE, "a2", Cur.USD, 1_299, "fun", "اشتراك", false, 17, Recurrence.firstOnOrAfter(false, 17, start).toString()),
            Recurring("r5", TxKind.EXPENSE, "a5", Cur.LBP, 4_500_000, "bills", "مولد", false, 30, Recurrence.firstOnOrAfter(false, 30, start).toString()),
            Recurring("r6", TxKind.EXPENSE, "a1", Cur.USD, 3_000, "c.gym", "نادي", false, 2, Recurrence.firstOnOrAfter(false, 2, start).toString(), false),
            Recurring("r7", TxKind.INCOME, "a1", Cur.USD, 5_000, "gift", "مصروف", true, 1, Recurrence.firstOnOrAfter(true, 1, start).toString()),
        ))
        return data
    }

    private fun ChronoDays(a: LocalDate, b: LocalDate): Int = java.time.temporal.ChronoUnit.DAYS.between(a, b).toInt() + 1

    /** The sample with the recurring rules already caught up to [today], like a phone that has been opened. */
    fun live(seed: Long = 7L, today: LocalDate = TODAY, density: Int = 1): LedgerData = Recurrence.run(build(seed, today, density), today)
}

/** Timings are written next to the screenshots so they come back with the CI artifact. */
object Perf {
    fun log(line: String) {
        println(line)
        val dir = java.io.File(System.getProperty("screens.dir") ?: "build/outputs/screens").apply { mkdirs() }
        java.io.File(dir, "perf.txt").appendText(line + "\n")
    }
}
