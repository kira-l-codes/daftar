package com.kiralcodes.daftar

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.time.LocalDate

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class CatsTest {
    private val empty = LedgerData()

    @Test fun builtInIdsStayValid() {
        for (id in listOf("food", "food.grocery", "food.restaurant", "shop", "home", "transport")) assertTrue(id, Cats.exists(id, emptyList()))
        assertTrue(Cats.tree(TxKind.EXPENSE, emptyList()).any { it.top.id == "invest" })
        assertTrue(Cats.tree(TxKind.EXPENSE, emptyList()).all { it.top.id == Cats.top(it.top.id, emptyList()) })
    }

    @Test fun overrideRenamesAndHides() {
        val d = Cats.put(empty, Category("food.grocery", "بقالة", "", false, "", 3, "n", true))
        assertEquals("بقالة", Cats.name("food.grocery", d.cats))
        assertTrue(Cats.info("food.grocery", d.cats)!!.hide)
        assertEquals("food", Cats.top("food.grocery", d.cats))
        assertEquals(1, d.cats.size)
    }

    @Test fun builtInCannotBeDeleted() {
        val d = Cats.put(empty, Category("food.grocery", "x", "", false, "", -1, "", true))
        assertEquals(d, Cats.delete(d, "food.grocery"))
    }

    @Test fun deleteCustomMovesMovementsToParent() {
        var d = Cats.put(empty, Category("c.pets", "حيوانات", "food", false, "paw"))
        d = d.copy(txs = listOf(Tx("t", TxKind.EXPENSE, "a", "", Cur.USD, 100, "c.pets", "2026-12-01")))
        val after = Cats.delete(d, "c.pets")
        assertEquals("food", after.txs.single().cat)
        assertFalse(Cats.exists("c.pets", after.cats))
    }

    @Test fun jsonRoundTripKeepsNewFields() {
        val d = Cats.put(empty, Category("c.x", "اختبار", "food", false, "mdi_test_icon_name", 4, "l", true))
        val back = Ledger.decode(Ledger.encode(d))!!
        assertEquals(d.cats, back.cats)
    }

    @Test fun oldBackupStillOpens() {
        val old = """{"v":1,"people":[],"entries":[],"cats":[{"id":"c.a","name":"قديمة","parent":"","inc":false,"ic":"star"}]}"""
        val d = Ledger.decode(old)!!
        val c = d.cats.single()
        assertEquals("قديمة", c.name)
        assertEquals(-1, c.col)
        assertEquals("", c.nat)
        assertFalse(c.hide)
    }

    @Test fun statsSplitInsideAMainCategory() {
        val d = LedgerData(txs = listOf(
            Tx("1", TxKind.EXPENSE, "a", "", Cur.USD, 500, "food.grocery", "2026-12-02"),
            Tx("2", TxKind.EXPENSE, "a", "", Cur.USD, 300, "food", "2026-12-02"),
            Tx("3", TxKind.EXPENSE, "a", "", Cur.USD, 900, "shop", "2026-12-02"),
        ))
        val rows = Stats.expenseBySub(d, Cur.USD, LocalDate.of(2026, 12, 1), LocalDate.of(2026, 12, 31), "food")
        assertEquals(listOf("food.grocery" to 500L, "food" to 300L), rows)
    }

    @Test fun incomeHasReadyMadeSubs() {
        val tree = Cats.tree(TxKind.INCOME, emptyList())
        val withSubs = tree.filter { it.subs.isNotEmpty() }.map { it.top.id }
        assertEquals(listOf("salary", "freelance", "gift", "in.rent", "in.invest", "in.refund"), withSubs)
        assertTrue(Cats.exists("salary.base", emptyList()))
        assertEquals("salary", Cats.top("salary.base", emptyList()))
        // The picker shows the main category itself as "عام" first inside its group.
        assertEquals("عام", Cats.groups(TxKind.INCOME, emptyList()).first { it.id == "salary" }.subs.first().second)
    }

    @Test fun iconGroupsAreSpread() {
        val all = IconLib.all
        for (g in IconLib.groups) assertTrue("group $g has " + all.count { it.group == g }, all.count { it.group == g } >= 5)
    }

    @Test fun iconLibraryIsBigAndValid() {
        val all = IconLib.all
        assertTrue("icons: " + all.size, all.size >= 150)
        assertEquals(all.size, all.map { it.key }.toSet().size)
        for (g in all.map { it.group }.toSet()) assertTrue(g, g in IconLib.groups)
        for (d in all) if (d.d != null) assertNotNull(d.key, IconLib.path(d.key))
        assertTrue(IconLib.search("", "").size == all.size)
    }
}
