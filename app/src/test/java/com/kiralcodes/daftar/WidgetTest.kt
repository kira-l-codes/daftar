package com.kiralcodes.daftar

import android.content.Context
import android.widget.FrameLayout
import android.widget.TextView
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId

/**
 * 1.21.0: the widget's rules. What it says, which side the amount belongs to, how many debts are due today, and the
 * line that shows when the app last looked. The made-up ledger keeps the result independent of the day the test runs.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class WidgetTest {
    private val today = LocalDate.of(2026, 12, 9)
    private val now = LocalDateTime.of(2026, 12, 9, 9, 0)
    private val people = listOf(Person("p1", "أحمد"), Person("p2", "سارة"))

    private fun entry(id: String, p: String, c: Cur, a: Long, s: Int, due: String = "", dueTm: String = "") =
        Entry(id, p, c, a, s, "2026-12-01", "", due, dueTm = dueTm)

    private fun content(data: LedgerData, twelve: Boolean = false, lastCheckMs: Long = 0L) =
        WidgetLogic.content(data, today, now, lastCheckMs, twelve)

    @Test fun theNearestDebtWithItsTime() {
        val d = LedgerData(
            people,
            listOf(
                entry("e1", "p1", Cur.USD, 5000, 1, "2026-12-09", "18:30"),
                entry("e2", "p2", Cur.USD, 1000, 1, "2026-12-20"),
            ),
        )
        val c = content(d)
        assertTrue(c.hasDue)
        assertEquals("09/12", c.day)
        assertEquals("أحمد · اليوم · 18:30", c.line)
        assertEquals("لي عنده " + Ledger.money(5000, Cur.USD), c.amount)
        assertTrue(c.owed)
        assertEquals("استحقاقات اليوم: 1", c.count)
    }

    @Test fun anOverdueDebtSaysHowLateAndIsRed() {
        val d = LedgerData(people, listOf(entry("e1", "p2", Cur.USD, 3000, -1, "2026-12-07")))
        val c = content(d)
        assertEquals("سارة · متأخر 2 يوم", c.line)
        assertEquals("له عندي " + Ledger.money(3000, Cur.USD), c.amount)
        assertFalse(c.owed)
        assertEquals("", c.count)
    }

    @Test fun aSettledDebtIsNotDue() {
        val d = LedgerData(
            people,
            listOf(entry("e1", "p1", Cur.USD, 5000, 1, "2026-12-09"), entry("e2", "p1", Cur.USD, 5000, -1)),
        )
        val c = content(d)
        assertFalse(c.hasDue)
        assertEquals("لا استحقاقات مسجّلة", c.line)
        assertEquals("", c.amount)
        assertEquals("", c.count)
    }

    @Test fun anEmptyLedgerSaysSo() {
        val c = content(LedgerData())
        assertFalse(c.hasDue)
        assertEquals("لا استحقاقات مسجّلة", c.line)
        assertEquals("لم يجرِ فحص بعد", c.status)
    }

    @Test fun todaysCountCountsAPersonOncePerCurrency() {
        val d = LedgerData(
            people,
            listOf(
                entry("e1", "p1", Cur.USD, 5000, 1, "2026-12-09"),
                entry("e2", "p1", Cur.USD, 2000, 1, "2026-12-09"),
                entry("e3", "p1", Cur.LBP, 900_000, 1, "2026-12-09"),
                entry("e4", "p2", Cur.USD, 1000, 1, "2026-12-10"),
            ),
        )
        assertEquals("استحقاقات اليوم: 2", content(d).count)
    }

    @Test fun theLastCheckTimeFollowsTheClockSetting() {
        val ms = LocalDateTime.of(2026, 12, 9, 15, 42).atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
        assertEquals("آخر فحص 15:42", content(LedgerData(), lastCheckMs = ms).status)
        assertEquals("آخر فحص 3:42 م", content(LedgerData(), twelve = true, lastCheckMs = ms).status)
    }

    @Test fun aDueTimeFollowsTheClockSetting() {
        val d = LedgerData(people, listOf(entry("e1", "p1", Cur.USD, 5000, 1, "2026-12-09", "18:30")))
        assertEquals("أحمد · اليوم · 18:30", content(d).line)
        assertEquals("أحمد · اليوم · 6:30 م", content(d, twelve = true).line)
    }

    /**
     * The views are filled in one place, so the picture the screen test draws is the picture on the phone. This reads the
     * text back out of a real RemoteViews, which is the path the launcher takes.
     */
    @Test fun theRemoteViewsCarryTheText() {
        val ctx = ApplicationProvider.getApplicationContext<Context>()
        val d = LedgerData(people, listOf(entry("e1", "p1", Cur.USD, 5000, 1, "2026-12-09", "18:30")))
        val view = Widgets.views(ctx, content(d, lastCheckMs = System.currentTimeMillis())).apply(ctx, FrameLayout(ctx))
        assertEquals("أحمد · اليوم · 18:30", view.findViewById<TextView>(R.id.widget_line).text.toString())
        assertEquals("لي عنده " + Ledger.money(5000, Cur.USD), view.findViewById<TextView>(R.id.widget_amount).text.toString())
        assertEquals("09/12", view.findViewById<TextView>(R.id.widget_day).text.toString())
        val footer = view.findViewById<TextView>(R.id.widget_status).text.toString()
        assertTrue(footer.startsWith("استحقاقات اليوم: 1 · آخر فحص "))
    }

    /** Nothing to say: the amount line is hidden, so the card keeps its shape, and the footer says only what it knows. */
    @Test fun emptyLinesAreHidden() {
        val ctx = ApplicationProvider.getApplicationContext<Context>()
        val view = Widgets.views(ctx, content(LedgerData())).apply(ctx, FrameLayout(ctx))
        assertEquals(android.view.View.GONE, view.findViewById<TextView>(R.id.widget_amount).visibility)
        assertEquals("لم يجرِ فحص بعد", view.findViewById<TextView>(R.id.widget_status).text.toString())
    }

    /** The footer joins what is due today and the last check, and drops whichever is missing. */
    @Test fun theFooterCarriesTheCountAndTheLastCheck() {
        val d = LedgerData(people, listOf(entry("e1", "p1", Cur.USD, 5000, 1, "2026-12-09")))
        assertEquals("استحقاقات اليوم: 1 · لم يجرِ فحص بعد", content(d).footer)
        assertEquals("لم يجرِ فحص بعد", content(LedgerData()).footer)
        val later = LedgerData(people, listOf(entry("e1", "p1", Cur.USD, 5000, 1, "2026-12-12")))
        val ms = LocalDateTime.of(2026, 12, 9, 15, 42).atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
        assertEquals("آخر فحص 15:42", content(later, lastCheckMs = ms).footer)
    }
}
