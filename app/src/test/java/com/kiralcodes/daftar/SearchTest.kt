package com.kiralcodes.daftar

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SearchTest {
    private val data = LedgerData(
        people = listOf(Person("p1", "أحمد"), Person("p2", "سامي")),
        entries = listOf(
            Entry("e1", "p1", Cur.USD, 5_000, 1, "2026-12-05", "غداء", "", "a1", "12:00", DebtKind.LEND),
            Entry("e2", "p2", Cur.USD, 9_000, -1, "2026-11-20", "", "", "", "", ""),
        ),
        accounts = listOf(Account("a1", "كاش", 100_000), Account("a2", "Whish", 50_000)),
        txs = listOf(
            Tx("t1", TxKind.EXPENSE, "a2", "", Cur.USD, 4_500, "food.grocery", "2026-12-07", "سوبرماركت"),
            Tx("t2", TxKind.INCOME, "a2", "", Cur.USD, 20_000, "freelance", "2026-12-05", "دفعة عمل حر"),
            Tx("t3", TxKind.EXPENSE, "a1", "", Cur.LBP, 450_000, "transport", "2026-12-02"),
            Tx("t4", TxKind.TRANSFER, "a1", "a2", Cur.USD, 10_000, "", "2026-12-01"),
            Tx("t5", TxKind.EXPENSE, "a1", "", Cur.USD, 1_200, "food.cafe", "2026-11-28", "قهوة"),
        ),
    )

    private fun ids(f: TxFilter) = Finance.search(data, f).map { it.id }

    @Test fun noFilterShowsEverythingNewestFirst() {
        val all = ids(TxFilter())
        assertEquals(6, all.size)
        assertEquals("t1", all.first())
        assertEquals("t5", all.last())
        assertFalse(TxFilter().active)
    }

    @Test fun typeFilterKeepsDebtsApartFromIncomeAndExpense() {
        assertEquals(listOf("debt:e1"), ids(TxFilter(type = "d")))
        assertEquals(listOf("t1", "t3", "t5"), ids(TxFilter(type = "e")))
        assertEquals(listOf("t2"), ids(TxFilter(type = "i")))
        assertEquals(listOf("t4"), ids(TxFilter(type = "t")))
    }

    @Test fun currencyAndAccountFilters() {
        assertEquals(listOf("t3"), ids(TxFilter(cur = Cur.LBP)))
        // a transfer shows under both of its accounts
        assertTrue("t4" in ids(TxFilter(accs = setOf("a2"))))
        assertTrue("t4" in ids(TxFilter(accs = setOf("a1"))))
        assertEquals(listOf("t1", "t2", "t4"), ids(TxFilter(accs = setOf("a2"))))
    }

    @Test fun aCategoryTakesItsSubCategories() {
        assertEquals(listOf("t1", "t5"), ids(TxFilter(cats = setOf("food"))))
        assertEquals(listOf("t2"), ids(TxFilter(cats = setOf("freelance"))))
        assertTrue(ids(TxFilter(cats = setOf("food"), type = "d")).isEmpty())
    }

    @Test fun dateRangeIncludesBothEnds() {
        assertEquals(setOf("t2", "debt:e1", "t3", "t4"), ids(TxFilter(from = "2026-12-01", to = "2026-12-05")).toSet())
        assertEquals(setOf("t1"), ids(TxFilter(from = "2026-12-06")).toSet())
        assertEquals(setOf("t5"), ids(TxFilter(to = "2026-11-30")).toSet())
    }

    @Test fun amountRangeOnlyCountsWithACurrency() {
        assertEquals(setOf("t2"), ids(TxFilter(cur = Cur.USD, min = 15_000)).toSet())
        assertEquals(setOf("t1", "t5", "debt:e1"), ids(TxFilter(cur = Cur.USD, max = 5_000, min = 1_000)).toSet())
        assertEquals(6, ids(TxFilter(min = 15_000)).size)
        assertEquals(0, TxFilter(min = 15_000).count)
        assertEquals(2, TxFilter(cur = Cur.USD, min = 15_000).count)
    }

    @Test fun textSearchFindsNotesPeopleCategoriesAccountsAndAmounts() {
        assertEquals(listOf("t1"), ids(TxFilter(q = "سوبر")))
        assertEquals(setOf("debt:e1"), ids(TxFilter(q = "احمد")).toSet())
        assertEquals(setOf("t1", "t5"), ids(TxFilter(q = "طعام")).toSet())
        assertEquals(setOf("t1", "t2"), ids(TxFilter(q = "whish")).toSet().minus("t4"))
        assertEquals(listOf("t3"), ids(TxFilter(q = "450,000")))
        assertEquals(listOf("t1"), ids(TxFilter(q = "07/12/2026")))
        assertEquals(setOf("t4"), ids(TxFilter(q = "تحويل")).toSet())
    }

    @Test fun everyWordHasToMatch() {
        assertEquals(listOf("t5"), ids(TxFilter(q = "قهوة كاش")))
        assertTrue(ids(TxFilter(q = "قهوة whish")).isEmpty())
    }

    @Test fun arabicSpellingsAndDigitsAreNormalised() {
        assertEquals("احمد", Finance.norm("أَحْمَد"))
        assertEquals("مدرسه", Finance.norm("مدرسة"))
        assertEquals("450000", Finance.norm("٤٥٠٠٠٠"))
        assertEquals(setOf("t3"), ids(TxFilter(q = "٤٥٠,٠٠٠")).toSet())
    }

    @Test fun totalsLeaveOutTransfersAndDebts() {
        val all = Finance.search(data, TxFilter())
        assertEquals(20_000L to 5_700L, Finance.resultTotals(all, Cur.USD))
        assertEquals(0L to 450_000L, Finance.resultTotals(all, Cur.LBP))
    }

    @Test fun filterCountIgnoresTheTextSearch() {
        assertEquals(0, TxFilter(q = "x").count)
        assertTrue(TxFilter(q = "x").active)
        assertEquals(3, TxFilter(type = "e", accs = setOf("a1"), from = "2026-12-01").count)
    }
}
