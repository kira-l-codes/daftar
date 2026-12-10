package com.kiralcodes.daftar

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * 1.24.0: tags (وسوم). The rules that matter: a tag is not a category, deleting a tag never deletes a movement,
 * and a file written by an older version reads as a file with no tags.
 */
class LabelsTest {
    private fun data(
        tags: List<Tag> = emptyList(),
        txs: List<Tx> = emptyList(),
    ) = LedgerData(
        accounts = listOf(Account("a", "كاش"), Account("b", "Whish")),
        txs = txs,
        labels = tags,
    )

    private fun tx(id: String, labels: List<String> = emptyList(), a: Long = 1000, d: String = "2026-12-05", cat: String = "food.grocery", c: Cur = Cur.USD) =
        Tx(id, TxKind.EXPENSE, "a", "", c, a, cat, d, "", "", labels)

    @Test fun cleanTrimsSpacesAndCapsTheLength() {
        assertEquals("عيد", Tags.clean("  عيد  "))
        assertEquals("سفر طويل", Tags.clean("سفر   طويل"))
        assertEquals(Tags.MAX_NAME, Tags.clean("ا".repeat(60)).length)
        assertEquals("", Tags.clean("   "))
    }

    @Test fun addRefusesAnEmptyNameOrOneAlreadyThere() {
        val (d1, t1) = Tags.add(data(), "عيد", 2) { "g1" }
        assertNotNull(t1)
        assertEquals(listOf("g1"), d1.labels.map { it.id })
        assertEquals(2, t1!!.col)

        // Same name in another case is the same tag.
        val (d2, t2) = Tags.add(d1, " عيد ", 4) { "g2" }
        assertNull(t2)
        assertEquals(d1, d2)

        val (d3, t3) = Tags.add(d1, "  ", 0) { "g3" }
        assertNull(t3)
        assertEquals(d1, d3)
    }

    @Test fun addKeepsTheColourInRange() {
        val (d, t) = Tags.add(data(), "سفر", 11) { "g1" }
        assertEquals(11 % TagColors.COUNT, t!!.col)
        val (d2, t2) = Tags.add(d, "بيت", -1) { "g2" }
        assertEquals(TagColors.COUNT - 1, t2!!.col)
    }

    @Test fun renameAndRecolorKeepTheIdAndTheMovements() {
        val d = data(listOf(Tag("g1", "عيد", 0)), listOf(tx("x", listOf("g1"))))
        val r = Tags.rename(d, "g1", "  عيد الفطر ")
        assertEquals("عيد الفطر", r.labels.single().name)
        assertEquals(listOf("g1"), r.txs.single().labels)
        // A name another tag already has is refused, and the file stays as it was.
        val two = data(listOf(Tag("g1", "عيد", 0), Tag("g2", "سفر", 1)))
        assertEquals(two, Tags.rename(two, "g1", "سفر"))
        assertEquals(3, Tags.recolor(two, "g1", 3).labels.first { it.id == "g1" }.col)
        assertEquals(9 % TagColors.COUNT, Tags.recolor(two, "g1", 9).labels.first { it.id == "g1" }.col)
    }

    @Test fun deletingATagTakesItOffMovementsAndDeletesNone() {
        val d = data(
            listOf(Tag("g1", "عيد", 0), Tag("g2", "سفر", 1)),
            listOf(tx("x", listOf("g1", "g2")), tx("y", listOf("g1")), tx("z")),
        )
        val after = Tags.delete(d, "g1")
        assertEquals(listOf("g2"), after.labels.map { it.id })
        assertEquals(3, after.txs.size)
        assertEquals(listOf("g2"), after.txs.first { it.id == "x" }.labels)
        assertTrue(after.txs.first { it.id == "y" }.labels.isEmpty())
        assertTrue(after.txs.first { it.id == "z" }.labels.isEmpty())
    }

    @Test fun usedCountsAndOrdersByUse() {
        val d = data(
            listOf(Tag("g1", "أ", 0), Tag("g2", "ب", 1), Tag("g3", "ج", 2)),
            listOf(tx("x", listOf("g2", "g1")), tx("y", listOf("g2"))),
        )
        assertEquals(1, Tags.used(d, "g1"))
        assertEquals(2, Tags.used(d, "g2"))
        assertEquals(0, Tags.used(d, "g3"))
        assertEquals(listOf("g2", "g1", "g3"), Tags.byUse(d).map { it.id })
    }

    @Test fun monthSpendCountsExpensesInThatMonthOnly() {
        val d = data(
            listOf(Tag("g1", "عيد", 0)),
            listOf(
                tx("x", listOf("g1"), a = 2000, d = "2026-12-05"),
                tx("y", listOf("g1"), a = 3000, d = "2026-12-20", c = Cur.LBP),
                tx("z", listOf("g1"), a = 9000, d = "2026-11-30"),
            ),
        )
        val spend = Tags.monthSpend(d, "g1", "2026-12")
        assertEquals(2000L, spend[Cur.USD])
        assertEquals(3000L, spend[Cur.LBP])
        // The count is every movement that carries the tag; the amount is this month only.
        assertEquals("3 حركات · هذا الشهر -$20 و-3,000 ل.ل", Tags.subtitle(d, "g1", "2026-12"))
        assertEquals("لا حركات", Tags.subtitle(d, "nope", "2026-12"))
    }

    @Test fun theFilterKeepsOnlyTheMovementsWithThatTag() {
        val d = data(
            listOf(Tag("g1", "عيد", 0)),
            listOf(tx("x", listOf("g1")), tx("y")),
        )
        assertEquals(listOf("x"), Finance.search(d, TxFilter(label = "g1")).map { it.id }.sorted())
        assertEquals(listOf("x", "y"), Finance.search(d, TxFilter()).map { it.id }.sorted())
        // The tag counts as one filter, so the sheet shows a number when one is on.
        assertEquals(0, TxFilter().count)
        assertEquals(1, TxFilter(label = "g1").count)
        assertTrue(TxFilter(label = "g1").active)
    }

    @Test fun aTagSurvivesTheBackup() {
        val d = data(
            listOf(Tag("g1", "عيد", 3), Tag("g2", "سفر", 0)),
            listOf(tx("x", listOf("g1", "g2")), tx("y")),
        )
        val back = Ledger.decode(Ledger.encode(d))!!
        assertEquals(listOf("g1", "g2"), back.labels.map { it.id })
        assertEquals(listOf("عيد", "سفر"), back.labels.map { it.name })
        assertEquals(listOf(3, 0), back.labels.map { it.col })
        assertEquals(listOf("g1", "g2"), back.txs.first { it.id == "x" }.labels)
        assertTrue(back.txs.first { it.id == "y" }.labels.isEmpty())
    }

    @Test fun aFileFromBeforeTagsReadsWithNone() {
        val old = """{"v":1,"accounts":[{"id":"a","name":"كاش"}],"txs":[{"id":"x","k":"e","acc":"a","to":"","c":"usd","a":500,"cat":"","d":"2026-12-01","n":""}]}"""
        val d = Ledger.decode(old)!!
        assertTrue(d.labels.isEmpty())
        assertTrue(d.txs.single().labels.isEmpty())
        assertFalse(d.txs.single().labels.isNotEmpty())
    }

    @Test fun decodeDropsUnknownTagIdsAndBadTags() {
        val raw = """{"v":1,"accounts":[{"id":"a","name":"كاش"}],
            "labels":[{"id":"g1","name":"عيد","col":1},{"id":"g1","name":"مكرر"},{"id":"","name":"بلا معرّف"},{"id":"g2","name":"  "},{"id":"g3","name":"سفر","col":9}],
            "txs":[{"id":"x","k":"e","acc":"a","to":"","c":"usd","a":500,"cat":"","d":"2026-12-01","n":"","lbl":["g1","gone","g1","g3"]}]}"""
        val d = Ledger.decode(raw)!!
        assertEquals(listOf("g1", "g3"), d.labels.map { it.id })
        // A colour out of range reads as the first one rather than being rejected.
        assertEquals(0, d.labels.first { it.id == "g3" }.col)
        assertEquals(listOf("g1", "g3"), d.txs.single().labels)
    }

    @Test fun cleanTxsStripsIdsOfTagsThatAreGone() {
        val d = data(listOf(Tag("g1", "عيد", 0)), listOf(tx("x", listOf("g1", "gone")), tx("y", listOf("gone"))))
        val clean = Tags.cleanTxs(d)
        assertEquals(listOf("g1"), clean.first { it.id == "x" }.labels)
        assertTrue(clean.first { it.id == "y" }.labels.isEmpty())
    }
}
