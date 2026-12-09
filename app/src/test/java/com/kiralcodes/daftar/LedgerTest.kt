package com.kiralcodes.daftar

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class LedgerTest {
    private val a = Person("a", "أحمد")
    private val e1 = Entry("1", "a", Cur.USD, 12000, 1, "2026-05-01", "قرض")
    private val e2 = Entry("2", "a", Cur.USD, 2000, -1, "2026-05-09", "")
    private val e3 = Entry("3", "a", Cur.LBP, 1_500_000, -1, "2026-05-02", "")

    @Test fun encodeThenDecodeKeepsEverything() {
        val data = LedgerData(listOf(a, Person("b", "B")), listOf(e1, e2, e3))
        assertEquals(data, Ledger.decode(Ledger.encode(data)))
    }

    @Test fun decodeDropsBadRowsAndRejectsGarbage() {
        val raw = """{"v":1,"people":[{"id":"a","name":"سارة"},{"id":"a","name":"dup"},{"name":"x"}],
            "entries":[{"id":"e1","p":"a","c":"usd","a":500,"s":1,"d":"2026-03-04","n":"x"},
            {"id":"e2","p":"a","c":"eur","a":5,"s":1,"d":"2026-03-04"},{"id":"e3","p":"zz","c":"usd","a":5,"s":1,"d":"2026-03-04"},
            {"id":"e4","p":"a","c":"usd","a":5,"s":1,"d":"2026-02-30"},{"id":"e5","p":"a","c":"usd","a":0,"s":1,"d":"2026-03-04"},
            {"id":"e6","p":"a","c":"usd","a":5,"s":2,"d":"2026-03-04"}]}"""
        val d = Ledger.decode(raw)!!
        assertEquals(1, d.people.size)
        assertEquals(listOf("e1"), d.entries.map { it.id })
        assertNull(Ledger.decode("not json"))
        assertEquals(LedgerData(), Ledger.decode(""))
        assertEquals(LedgerData(), Ledger.decode(null))
    }

    @Test fun dueTimeSurvivesTheBackupAndOldFilesStillRead() {
        val withTime = Entry("1", "a", Cur.USD, 12000, 1, "2026-05-01", "قرض", due = "2026-06-01", dueTm = "18:30")
        val data = LedgerData(listOf(a), listOf(withTime))
        assertEquals(data, Ledger.decode(Ledger.encode(data)))
        // A file written before 1.20 has no dueTm: the debt reads as due on the day only.
        val old = """{"v":1,"people":[{"id":"a","name":"أحمد"}],"entries":[{"id":"1","p":"a","c":"usd","a":12000,"s":1,"d":"2026-05-01","due":"2026-06-01"}]}"""
        assertEquals("", Ledger.decode(old)!!.entries.single().dueTm)
        // A broken time, or a time with no date, is read as no time at all.
        val broken = """{"v":1,"people":[{"id":"a","name":"أحمد"}],"entries":[
            {"id":"1","p":"a","c":"usd","a":12000,"s":1,"d":"2026-05-01","due":"2026-06-01","dueTm":"25:99"},
            {"id":"2","p":"a","c":"usd","a":500,"s":1,"d":"2026-05-02","dueTm":"18:30"}]}"""
        assertEquals(listOf("", ""), Ledger.decode(broken)!!.entries.map { it.dueTm })
        assertEquals(java.time.LocalDateTime.of(2026, 6, 1, 18, 30), Ledger.dueMoment(withTime))
        assertNull(Ledger.dueMoment(Entry("2", "a", Cur.USD, 500, 1, "2026-06-01", "", due = "2026-06-01")))
    }

    @Test fun nextDueBreaksATieOnTheTime() {
        val early = Entry("1", "a", Cur.USD, 100, 1, "2026-05-01", "", due = "2026-06-01", dueTm = "09:00")
        val late = Entry("2", "a", Cur.USD, 100, 1, "2026-05-01", "", due = "2026-06-01", dueTm = "17:00")
        assertEquals("09:00", Ledger.nextDue(listOf(a), listOf(late, early))!!.tm)
    }

    @Test fun statementKeepsCurrenciesApart() {
        val text = Ledger.statement(a, listOf(e1, e2, e3), "2026-12-01")
        assertTrue(text.contains("الرصيد: لي عنده 100 $"))
        assertTrue(text.contains("الرصيد: له عندي 1,500,000 ل.ل"))
        assertTrue(text.startsWith("كشف حساب: أحمد"))
    }

    @Test fun csvEscapesAndUsesWesternDigits() {
        val data = LedgerData(listOf(Person("a", "A \"B\"")), listOf(Entry("e", "a", Cur.USD, 150, 1, "2026-12-01", "x,y")))
        assertTrue(Ledger.csv(data).contains("\"A \"\"B\"\"\",2026-12-01,usd,owed_to_me,1.50,\"x,y\""))
    }

    @Test fun closingToZeroLeavesNothingAndOtherCurrencyUntouched() {
        val zero = listOf(Entry("1", "a", Cur.USD, 500, 1, "2026-05-01"), Entry("2", "a", Cur.USD, 500, -1, "2026-05-02"), e3)
        val closed = Ledger.closeBalance(zero, "a", Cur.USD, "2026-12-01", "n")
        assertEquals(listOf(e3), closed)
    }

    @Test fun dateRules() {
        assertTrue(Ledger.validDate("2024-02-29"))
        assertFalse(Ledger.validDate("2026-02-29"))
        assertFalse(Ledger.validDate("26-1-1"))
        assertFalse(Ledger.validDate(""))
    }

    @Test fun dueDateRoundTripsAndBadOnesDropTheRow() {
        val withDue = Entry("9", "a", Cur.USD, 500, 1, "2026-03-04", "", "2026-04-01")
        assertEquals(withDue, Ledger.decode(Ledger.encode(LedgerData(listOf(a), listOf(withDue))))!!.entries[0])
        val raw = """{"v":1,"people":[{"id":"a","name":"سارة"}],"entries":[{"id":"e1","p":"a","c":"usd","a":500,"s":1,"d":"2026-03-04","due":"2026-04-01"},{"id":"e2","p":"a","c":"usd","a":500,"s":1,"d":"2026-03-04","due":"2026-13-40"}]}"""
        val d = Ledger.decode(raw)!!
        assertEquals(listOf("e1"), d.entries.map { it.id })
        assertEquals("2026-04-01", d.entries[0].due)
    }

    @Test fun statementRowsKeepARunningBalance() {
        val rows = Ledger.statementRows(listOf(e1, e2, e3), "a", Cur.USD)
        assertEquals(listOf(12000L, 10000L), rows.map { it.run })
        assertEquals(listOf("2026-05-01", "2026-05-09"), rows.map { it.d })
        assertTrue(Ledger.statementRows(listOf(e1, e2, e3), "zz", Cur.USD).isEmpty())
    }

    @Test fun reminderNamesThePersonAndBothBalances() {
        val t = Ledger.reminderText(a, listOf(e1, e2, e3))
        assertTrue(t.startsWith("مرحباً أحمد،"))
        assertTrue(t.contains("لي عندك: $100"))
        assertTrue(t.contains("لك عندي: 1,500,000 ل.ل"))
        assertTrue(Ledger.reminderText(Person("z", "فاضي"), listOf(e1)).contains("مسدّد بالكامل"))
    }

    @Test fun recentPeopleOrdersByLatestEntry() {
        val people = listOf(a, Person("b", "بدر"), Person("c", "سامر"))
        val entries = listOf(
            Entry("1", "b", Cur.USD, 100, 1, "2026-01-01"),
            Entry("2", "a", Cur.USD, 100, 1, "2026-03-01"),
            Entry("3", "c", Cur.USD, 100, 1, "2026-02-01"),
        )
        assertEquals(listOf("a", "c", "b"), Ledger.recentPeople(people, entries, 4))
        assertEquals(listOf("a"), Ledger.recentPeople(people, entries, 1))
    }

    @Test fun backupAgeWords() {
        assertEquals("اليوم", Ledger.backupAgeText(0))
        assertEquals("أمس", Ledger.backupAgeText(1))
        assertEquals("منذ يومين", Ledger.backupAgeText(2))
        assertEquals("منذ 5 أيام", Ledger.backupAgeText(5))
        assertEquals("منذ 12 يوم", Ledger.backupAgeText(12))
    }

    @Test fun moneyFormatsEachCurrency() {
        assertEquals("$123.45", Ledger.money(12345, Cur.USD))
        assertEquals("1,500,000 ل.ل", Ledger.money(1_500_000, Cur.LBP))
    }

    @Test fun parseExamples() {
        assertEquals(12050L, Ledger.parseAmount("120.5", Cur.USD))
        assertEquals(1_500_000L, Ledger.parseAmount("١٬٥٠٠٬٠٠٠", Cur.LBP))
        assertNull(Ledger.parseAmount("1.5", Cur.LBP))
        assertNull(Ledger.parseAmount("0", Cur.USD))
        assertNull(Ledger.parseAmount("", Cur.USD))
    }
}

class SignedNetTest {
    @Test fun netKeepsItsSignAndIsPinnedLeftToRight() {
        assertEquals("\u200E-$50\u200E", UiText.signed(-5000, Cur.USD))
        assertEquals("\u200E+$50\u200E", UiText.signed(5000, Cur.USD))
        assertEquals("\u200E-1,000,000 ل.ل\u200E", UiText.signed(-1_000_000, Cur.LBP))
        assertEquals("\u200E$0\u200E", UiText.signed(0, Cur.USD))
    }
}

class TypingTest {
    @Test fun cleansWhatIsTyped() {
        assertEquals("100000", Ledger.cleanTyping("100,000", Cur.LBP))
        assertEquals("100000", Ledger.cleanTyping("١٠٠٬٠٠٠", Cur.LBP))
        assertEquals("15", Ledger.cleanTyping("1.5", Cur.LBP))
        assertEquals("1.5", Ledger.cleanTyping("1.5", Cur.USD))
        assertEquals("1.25", Ledger.cleanTyping("1.259", Cur.USD))
        assertEquals("1.23", Ledger.cleanTyping("1.2.3", Cur.USD))
        assertEquals("0.5", Ledger.cleanTyping(".5", Cur.USD))
        assertEquals("7", Ledger.cleanTyping("007", Cur.USD))
        assertEquals("0.07", Ledger.cleanTyping("0.07", Cur.USD))
        assertEquals("", Ledger.cleanTyping("abc", Cur.USD))
        assertEquals(12, Ledger.cleanTyping("1".repeat(30), Cur.LBP).length)
    }

    @Test fun groupsForDisplay() {
        assertEquals("", Ledger.groupTyping(""))
        assertEquals("999", Ledger.groupTyping("999"))
        assertEquals("1,000", Ledger.groupTyping("1000"))
        assertEquals("100,000", Ledger.groupTyping("100000"))
        assertEquals("900,000", Ledger.groupTyping("900000"))
        assertEquals("1,234,567.89", Ledger.groupTyping("1234567.89"))
        assertEquals("1,000.", Ledger.groupTyping("1000."))
    }

    @Test fun whatIsShownParsesBackToTheSameAmount() {
        for (t in listOf("100000", "900000", "1234567")) assertEquals(t.toLong(), Ledger.parseAmount(Ledger.groupTyping(t), Cur.LBP))
        assertEquals(123456789L, Ledger.parseAmount(Ledger.groupTyping("1234567.89"), Cur.USD))
    }

    // ----- home dashboard: donut shares and balance chart -----

    private val a = Person("a", "أحمد")
    private val b = Person("b", "بسام")
    private val c = Person("c", "جميل")

    @Test fun debtSharesListOpenBalancesBiggestFirstAndKeepDirection() {
        val es = listOf(
            Entry("1", "a", Cur.USD, 12000, 1, "2026-05-01"), Entry("2", "b", Cur.USD, 30000, -1, "2026-05-01"),
            Entry("3", "c", Cur.USD, 5000, 1, "2026-05-01"), Entry("4", "c", Cur.USD, 5000, -1, "2026-05-02"),
            Entry("5", "a", Cur.LBP, 900_000, 1, "2026-05-01"),
        )
        val usd = Ledger.debtShares(listOf(a, b, c), es, Cur.USD)
        assertEquals(listOf("b", "a"), usd.map { it.pid })
        assertEquals(listOf(30000L, 12000L), usd.map { it.amount })
        assertEquals(listOf(false, true), usd.map { it.owed })
        assertEquals(listOf("a"), Ledger.debtShares(listOf(a, b, c), es, Cur.LBP).map { it.pid })
        assertTrue(Ledger.debtShares(listOf(a), emptyList(), Cur.USD).isEmpty())
    }

    @Test fun balanceSeriesIsTheRunningBalanceEndingToday() {
        val today = java.time.LocalDate.of(2026, 12, 1)
        val es = listOf(
            Entry("1", "a", Cur.USD, 10000, 1, "2026-10-20"), Entry("2", "a", Cur.USD, 4000, -1, "2026-11-25"),
            Entry("3", "b", Cur.USD, 7000, 1, "2026-12-01"), Entry("4", "a", Cur.LBP, 500, 1, "2026-11-01"),
        )
        val all = Ledger.balanceSeries(es, null, Cur.USD, today, ChartRange.MONTH)
        assertEquals(Ledger.CHART_POINTS, all.size)
        assertEquals(listOf(10000L, 10000L, 10000L, 10000L, 6000L, 13000L), all)
        assertEquals(listOf(10000L, 10000L, 10000L, 10000L, 6000L, 6000L), Ledger.balanceSeries(es, setOf("a"), Cur.USD, today, ChartRange.MONTH))
        assertEquals(List(6) { 0L }, Ledger.balanceSeries(emptyList(), null, Cur.LBP, today, ChartRange.YEAR))
        assertEquals(500L, Ledger.balanceSeries(es, null, Cur.LBP, today, ChartRange.THREE_MONTHS).last())
    }

    @Test fun agoTextReadsAWholeWeekAsOneWeek() {
        assertEquals("منذ يومين", Ledger.agoText(2))
        assertEquals("منذ أسبوع", Ledger.agoText(7))
        assertEquals("منذ 10 أيام", Ledger.agoText(10))
        assertEquals("منذ 12 يوم", Ledger.agoText(12))
    }
}
