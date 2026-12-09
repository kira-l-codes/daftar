package com.kiralcodes.daftar

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** 1.22.0: the note suggests a category, and a movement saved with none is one tap from having one. */
class QuickAddTest {
    private fun tx(id: String, kind: TxKind, cat: String, note: String = "", date: String = "2026-12-01", tm: String = "") =
        Tx(id, kind, "a1", "", Cur.USD, 1000, cat, date, note, tm)

    // ---- the note suggests a category ----

    @Test fun theNoteSuggestsTheCategoryItHadBefore() {
        val txs = listOf(tx("1", TxKind.EXPENSE, "car.fuel", "بنزين السيارة"))
        assertEquals("car.fuel", Finance.suggestCat(txs, TxKind.EXPENSE, "بنزين", emptyList()))
    }

    @Test fun theNewestMatchingMovementWins() {
        val txs = listOf(
            tx("1", TxKind.EXPENSE, "car.fuel", "بنزين", "2026-11-01"),
            tx("2", TxKind.EXPENSE, "transport", "بنزين", "2026-11-20"),
        )
        assertEquals("transport", Finance.suggestCat(txs, TxKind.EXPENSE, "بنزين", emptyList()))
    }

    @Test fun aTypedNoteFindsTheWordInTheMiddle() {
        val txs = listOf(tx("1", TxKind.EXPENSE, "food.restaurant", "غدا مع الشباب"))
        assertEquals("food.restaurant", Finance.suggestCat(txs, TxKind.EXPENSE, "غدا", emptyList()))
    }

    @Test fun noHistoryMeansNoSuggestion() {
        assertNull(Finance.suggestCat(emptyList(), TxKind.EXPENSE, "بنزين", emptyList()))
        assertNull(Finance.suggestCat(listOf(tx("1", TxKind.EXPENSE, "car.fuel", "بنزين")), TxKind.EXPENSE, "قهوة", emptyList()))
    }

    @Test fun anEmptyOrShortNoteSuggestsNothing() {
        val txs = listOf(tx("1", TxKind.EXPENSE, "car.fuel", "بنزين"))
        assertNull(Finance.suggestCat(txs, TxKind.EXPENSE, "", emptyList()))
        assertNull(Finance.suggestCat(txs, TxKind.EXPENSE, "بن", emptyList()))
    }

    @Test fun theOtherKindIsNotUsed() {
        val txs = listOf(tx("1", TxKind.INCOME, "freelance.projects", "بنزين"))
        assertNull(Finance.suggestCat(txs, TxKind.EXPENSE, "بنزين", emptyList()))
    }

    @Test fun movementsWithNoNoteAreNotUsed() {
        val txs = listOf(tx("1", TxKind.EXPENSE, "car.fuel", ""))
        assertNull(Finance.suggestCat(txs, TxKind.EXPENSE, "بنزين", emptyList()))
    }

    @Test fun aDeletedCategoryIsNotSuggested() {
        val txs = listOf(tx("1", TxKind.EXPENSE, "gone.cat", "بنزين"))
        assertNull(Finance.suggestCat(txs, TxKind.EXPENSE, "بنزين", emptyList()))
    }

    @Test fun aCategoryTheUserMadeIsSuggestedToo() {
        val custom = listOf(Category("c.own", "قهوة الصبح"))
        val txs = listOf(tx("1", TxKind.EXPENSE, "c.own", "قهوة"))
        assertEquals("c.own", Finance.suggestCat(txs, TxKind.EXPENSE, "قهوة", custom))
    }

    // ---- a movement with no category ----

    @Test fun anExpenseOrIncomeWithNoCategoryWaitsToBeClassified() {
        assertTrue(Finance.isUnclassified(tx("1", TxKind.EXPENSE, "")))
        assertTrue(Finance.isUnclassified(tx("2", TxKind.INCOME, "")))
        assertFalse(Finance.isUnclassified(tx("3", TxKind.EXPENSE, "food")))
        assertFalse(Finance.isUnclassified(tx("4", TxKind.TRANSFER, "")))
        assertFalse(Finance.isUnclassified(tx("5", TxKind.GOAL, "")))
        // A linked debt is built from the entry and never carries a category.
        assertFalse(Finance.isUnclassified(tx(Finance.DEBT_PREFIX + "e1", TxKind.EXPENSE, "")))
    }

    @Test fun oneTapOnlyChangesTheCategory() {
        val data = LedgerData(
            accounts = listOf(Account("a1", "كاش", openUsd = 10_000)),
            txs = listOf(
                tx("t1", TxKind.EXPENSE, ""),
                tx("t2", TxKind.INCOME, "salary"),
            ),
        )
        val next = Finance.classify(data, "t1", "food.grocery")
        assertEquals("food.grocery", next.txs.first { it.id == "t1" }.cat)
        assertEquals(data.txs.first { it.id == "t1" }.a, next.txs.first { it.id == "t1" }.a)
        assertEquals("salary", next.txs.first { it.id == "t2" }.cat)
        // 10,000 - 1,000 (the expense) + 1,000 (the income stays where it is)
        assertEquals(10_000L, Finance.balance(next, "a1", Cur.USD))
        // The movement that was just given a category is no longer waiting for one.
        assertTrue(Finance.unclassified(next.txs).isEmpty())
    }
}
