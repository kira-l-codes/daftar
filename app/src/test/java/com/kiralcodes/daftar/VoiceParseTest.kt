package com.kiralcodes.daftar

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

/** 1.26.0: the local reading of a spoken movement, and the rule that keeps the pill out of the way. */
class VoiceParseTest {
    private val day = LocalDate.of(2026, 12, 11)

    private fun parse(text: String, cats: List<Category> = emptyList(), txs: List<Tx> = emptyList()) =
        Voice.parse(text, cats = cats, txs = txs, today = day)

    // ---- the amount ----

    @Test fun twentyDollarsOnFuel() {
        val d = parse("صرفت عشرين دولار عالبنزين")
        assertEquals(2000L, d.amount)
        assertEquals(Cur.USD, d.cur)
        assertEquals(TxKind.EXPENSE, d.kind)
        assertEquals("car.fuel", d.cat)
        assertEquals(day, d.date)
        assertEquals("", d.note)
        assertTrue(d.ready)
    }

    @Test fun digitsAreReadAsTheyAre() {
        assertEquals(2000L, parse("صرفت 20 دولار عالبنزين").amount)
        assertEquals(1500L, parse("صرفت 15 دولار").amount)
        assertEquals(123400L, parse("دفعت 1,234 دولار").amount)
    }

    @Test fun arabicIndicDigitsToo() {
        assertEquals(2000L, parse("صرفت ٢٠ دولار").amount)
    }

    @Test fun aDecimalKeepsItsCents() {
        val d = parse("دفعت 12.5 دولار قهوة")
        assertEquals(1250L, d.amount)
        assertEquals("food.cafe", d.cat)
    }

    @Test fun liraAreWhole() {
        val d = parse("دفعت ألف ليرة عالمواصلات")
        assertEquals(1000L, d.amount)
        assertEquals(Cur.LBP, d.cur)
        assertEquals("transport", d.cat)
    }

    @Test fun twentyThousandLira() {
        val d = parse("صرفت عشرين ألف ليرة عالبنزين")
        assertEquals(20000L, d.amount)
        assertEquals(Cur.LBP, d.cur)
    }

    @Test fun aNumberWordWithAHundred() {
        assertEquals(15000L, parse("دفعت مية وخمسين دولار").amount)
    }

    // ---- the currency ----

    @Test fun theCurrencyComesFromWhatWasSaid() {
        assertEquals(Cur.LBP, parse("صرفت 50000 ل.ل عالبنزين").cur)
        assertEquals(Cur.USD, parse("صرفت 20 دولار").cur)
    }

    @Test fun aSentenceWithNoCurrencyKeepsTheLastOne() {
        val d = Voice.parse("صرفت عشرين عالبنزين", today = day, fallbackCur = Cur.LBP)
        assertEquals(Cur.LBP, d.cur)
        assertFalse(d.heardCurrency)
    }

    // ---- income or expense ----

    @Test fun gettingMoneyIsIncome() {
        val d = parse("قبضت خمسمية دولار راتب")
        assertEquals(TxKind.INCOME, d.kind)
        assertEquals(50000L, d.amount)
        assertEquals("salary", d.cat)
    }

    @Test fun spendingIsAnExpenseByDefault() {
        assertEquals(TxKind.EXPENSE, parse("20 دولار").kind)
    }

    // ---- the category ----

    @Test fun theCategoryComesFromTheSpokenWord() {
        assertEquals("shop.clothes", parse("اشتريت اواعي بـ 40 دولار").cat)
        assertEquals("food.grocery", parse("دفعت 30 دولار سوبرماركت").cat)
        assertEquals("home.electricity", parse("دفعت 40 دولار كهربا").cat)
    }

    @Test fun aCategoryOfTheUsersOwnIsFoundToo() {
        val mine = listOf(Category("c1", "مسبح", "", false, "water"))
        assertEquals("c1", parse("دفعت 20 دولار عالمسبح", cats = mine).cat)
    }

    @Test fun aWordTheyUsedBeforeFindsItsCategory() {
        val before = listOf(Tx("1", TxKind.EXPENSE, "a1", "", Cur.USD, 900, "car.fuel", "2026-11-30", "كازية الحارة"))
        assertEquals("car.fuel", parse("صرفت 10 دولار كازية", txs = before).cat)
    }

    @Test fun aSentenceWithNoCategoryStillHasAnAmount() {
        val d = parse("صرفت 30 دولار")
        assertEquals("", d.cat)
        assertEquals(3000L, d.amount)
        assertTrue(d.ready)
    }

    // ---- the day ----

    @Test fun yesterdayAndTheDayBefore() {
        assertEquals(day.minusDays(1), parse("مبارح صرفت 10 دولار عالقهوة").date)
        assertEquals(day.minusDays(2), parse("صرفت قبل مبارح 10 دولار").date)
        assertEquals(day, parse("اليوم صرفت 10 دولار").date)
    }

    // ---- nothing understood ----

    @Test fun aSentenceWithNoAmountIsNotReady() {
        val d = parse("مرحبا كيفك")
        assertEquals(0L, d.amount)
        assertFalse(d.ready)
        assertEquals("", d.cat)
    }

    @Test fun theWordsLeftOverBecomeTheNote() {
        val d = parse("صرفت عشرين دولار عالبنزين للسيارة")
        assertEquals("للسيارة", d.note)
    }

    // ---- the pill ----

    @Test fun thePillStaysAtTheTop() {
        assertTrue(MicRule.visible(scrollingDown = true, scrolled = 0))
    }

    @Test fun thePillStepsAsideWhileTheUserReadsDown() {
        assertFalse(MicRule.visible(scrollingDown = true, scrolled = 400))
    }

    @Test fun aSmallNudgeKeepsIt() {
        assertTrue(MicRule.visible(scrollingDown = true, scrolled = MicRule.HIDE_AFTER))
    }

    @Test fun itComesBackOnTheWayUpOrWhenTheListStops() {
        assertTrue(MicRule.visible(scrollingDown = false, scrolled = 900))
        assertTrue(MicRule.visible(scrollingDown = false, scrolled = 0))
    }
}
