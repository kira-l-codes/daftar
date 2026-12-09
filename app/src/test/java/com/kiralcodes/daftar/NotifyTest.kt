package com.kiralcodes.daftar

import android.app.Notification
import android.app.NotificationManager
import android.content.Context
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import java.time.LocalDate
import java.time.LocalDateTime

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class NotifyTest {
    private val today = LocalDate.of(2026, 12, 8)
    private val people = listOf(Person("p1", "أحمد"), Person("p2", "سارة"))
    private val acc = Account("a1", "الصندوق", openUsd = 100_000)

    private fun entry(id: String, p: String, s: Int, a: Long, due: String, c: Cur = Cur.USD) = Entry(id, p, c, a, s, "2026-11-01", "", due)
    private fun data(vararg e: Entry, budgets: List<Budget> = emptyList(), txs: List<Tx> = emptyList(), rec: List<Recurring> = emptyList()) =
        LedgerData(people = people, entries = e.toList(), accounts = listOf(acc), txs = txs, budgets = budgets, recurring = rec)

    private fun exp(id: String, a: Long, d: String = "2026-12-03", cat: String = "food") = Tx(id, TxKind.EXPENSE, "a1", "", Cur.USD, a, cat, d)

    // ---- debts

    @Test fun debtStagesMatchToday() {
        val d = data(
            entry("e1", "p1", 1, 5000, "2026-12-09"),   // tomorrow
            entry("e2", "p2", -1, 3000, "2026-12-08"),  // today
            entry("e3", "p1", 1, 700, "2026-12-07", Cur.LBP), // yesterday, lira
            entry("e4", "p2", 1, 100, "2026-12-20", Cur.LBP),   // far away
            entry("e5", "p2", 1, 100, "2026-11-20", Cur.LBP),   // long overdue: not announced
        )
        val a = Notify.debts(d, today).associateBy { it.key }
        assertEquals(setOf("debt:d1:p1:usd:2026-12-09", "debt:d0:p2:usd:2026-12-08", "debt:late:p1:lbp:2026-12-07"), a.keys)
        assertEquals("دين يستحق غداً", a["debt:d1:p1:usd:2026-12-09"]!!.title)
        assertEquals("أحمد: لي عنده " + Ledger.money(5000, Cur.USD), a["debt:d1:p1:usd:2026-12-09"]!!.text)
        assertEquals("سارة: له عندي " + Ledger.money(3000, Cur.USD), a["debt:d0:p2:usd:2026-12-08"]!!.text)
        assertEquals("دين متأخر", a["debt:late:p1:lbp:2026-12-07"]!!.title)
        a.values.forEach { assertFalse("lock-screen text has no amount", it.publicText.any { ch -> ch.isDigit() } || it.publicText.contains("$")) }
    }

    @Test fun settledDebtIsNotAnnounced() {
        val d = data(entry("e1", "p1", 1, 5000, "2026-12-09"), entry("e2", "p1", -1, 5000, ""))
        assertTrue(Notify.debts(d, today).isEmpty())
    }

    @Test fun twoEntriesSameDueGiveOneAlert() {
        val d = data(entry("e1", "p1", 1, 5000, "2026-12-09"), entry("e2", "p1", 1, 1000, "2026-12-09"))
        val a = Notify.debts(d, today)
        assertEquals(1, a.size)
        assertTrue(a[0].text.endsWith(Ledger.money(6000, Cur.USD)))
    }

    // ---- budgets

    @Test fun budgetNearAndOver() {
        val b = listOf(Budget("b1", "food", Cur.USD, 20_000))
        val near = Notify.budgets(data(budgets = b, txs = listOf(exp("t1", 16_000))), today)
        assertEquals(listOf("bud:b1:2026-12:near"), near.map { it.key })
        assertTrue(near[0].text.contains("80%"))
        val under = Notify.budgets(data(budgets = b, txs = listOf(exp("t1", 15_900))), today)
        assertTrue(under.isEmpty())
        val over = Notify.budgets(data(budgets = b, txs = listOf(exp("t1", 16_000), exp("t2", 5_000))), today)
        assertEquals(listOf("bud:b1:2026-12:over"), over.map { it.key })
        assertEquals(listOf("bud:b1:2026-12:near"), over[0].marks)
        // last month's spending does not count
        assertTrue(Notify.budgets(data(budgets = b, txs = listOf(exp("t1", 30_000, "2026-11-30"))), today).isEmpty())
    }

    @Test fun exactlyAtTheCapIsNearNotOver() {
        val b = listOf(Budget("b1", "food", Cur.USD, 20_000))
        assertEquals("bud:b1:2026-12:near", Notify.budgets(data(budgets = b, txs = listOf(exp("t1", 20_000))), today)[0].key)
    }

    // ---- deciding what to show

    @Test fun seenAlertsAreNotShownAgain() {
        val c = Notify.debts(data(entry("e1", "p1", 1, 5000, "2026-12-09")), today)
        val s = NotifySettings()
        val (show, mark) = Notify.decide(c, emptySet(), s, seeding = false)
        assertEquals(1, show.size)
        val (again, _) = Notify.decide(c, mark.toSet(), s, seeding = false)
        assertTrue(again.isEmpty())
    }

    @Test fun firstScanOnlyRemembersDebtsAndBudgets() {
        val d = data(entry("e1", "p1", 1, 5000, "2026-12-09"), budgets = listOf(Budget("b1", "food", Cur.USD, 100)), txs = listOf(exp("t1", 500)))
        val c = Notify.debts(d, today) + Notify.budgets(d, today)
        val (show, mark) = Notify.decide(c, emptySet(), NotifySettings(), seeding = true)
        assertTrue(show.isEmpty())
        assertEquals(3, mark.size)
        // a background recurring alert on that same first run is still shown
        val r = Alert(NType.RECURRING, "rec:x", "t", "t", "t")
        assertEquals(1, Notify.decide(listOf(r), emptySet(), NotifySettings(), seeding = true).first.size)
    }

    @Test fun switchedOffTypeIsRememberedSilently() {
        val c = Notify.debts(data(entry("e1", "p1", 1, 5000, "2026-12-09")), today)
        val off = NotifySettings(on = NotifySettings().on + (NType.DEBT to false))
        val (show, mark) = Notify.decide(c, emptySet(), off, seeding = false)
        assertTrue(show.isEmpty())
        assertEquals(1, mark.size)
    }

    @Test fun seenKeysExpireAfterNinetyDays() {
        val old = setOf("a@" + (today.toEpochDay() - 91), "b@" + (today.toEpochDay() - 10))
        assertEquals(setOf("b"), Notify.parseSeen(old, today))
        val packed = Notify.packSeen(old, listOf("c", "b"), today)
        assertEquals(setOf("b", "c"), Notify.parseSeen(packed, today))
        assertEquals(2, packed.size)
    }

    // ---- recurring, daily, backup

    private val rent = Recurring("r1", TxKind.EXPENSE, "a1", Cur.USD, 30_000, "home", "إيجار البيت", false, 5, "2026-12-05")
    private val pay = Recurring("r2", TxKind.INCOME, "a1", Cur.USD, 100_000, "salary", "", false, 6, "2026-12-06")

    @Test fun oneCreatedMovementIsNamed() {
        val before = data(rec = listOf(rent))
        val after = Recurrence.run(before, today)
        val a = Notify.recurringCreated(before, after)!!
        assertEquals("نزل مصروف متكرر", a.title)
        assertTrue(a.text.startsWith("إيجار البيت: "))
        assertTrue(a.text.contains("-" + Ledger.money(30_000, Cur.USD)))
        assertTrue(a.text.endsWith("الصندوق"))
        assertEquals("نزل مصروف متكرر", a.publicText)
    }

    @Test fun severalCreatedMovementsAreCounted() {
        val before = data(rec = listOf(rent, pay))
        val after = Recurrence.run(before, today)
        val a = Notify.recurringCreated(before, after)!!
        assertEquals("نزلت 2 حركات متكررة", a.text)
    }

    @Test fun nothingCreatedMeansNoAlert() {
        val before = data(rec = listOf(rent.copy(next = "2026-12-20")))
        assertNull(Notify.recurringCreated(before, Recurrence.run(before, today)))
        // already created earlier: running again creates nothing new
        val once = Recurrence.run(data(rec = listOf(rent)), today)
        assertNull(Notify.recurringCreated(once, Recurrence.run(once, today)))
    }

    @Test fun dailyReminderSkipsADayWithEntries() {
        assertEquals("daily:2026-12-08", Notify.daily(data(), today)!!.key)
        assertNull(Notify.daily(data(txs = listOf(exp("t1", 100, "2026-12-08"))), today))
        assertNull(Notify.daily(data(entry("e1", "p1", 1, 100, "").copy(d = "2026-12-08")), today))
        // an automatic recurring movement is not the user writing something down
        assertEquals("daily:2026-12-08", Notify.daily(data(txs = listOf(exp("rc:r1:2026-12-08", 100, "2026-12-08"))), today)!!.key)
    }

    @Test fun dailyTimeRollsToTomorrowWhenPassed() {
        val now = LocalDateTime.of(2026, 12, 8, 20, 30)
        assertEquals(LocalDateTime.of(2026, 12, 8, 21, 0), Notify.nextAt(now, 21 * 60))
        assertEquals(LocalDateTime.of(2026, 12, 9, 21, 0), Notify.nextAt(LocalDateTime.of(2026, 12, 8, 21, 0), 21 * 60))
        assertEquals(LocalDateTime.of(2026, 12, 9, 7, 5), Notify.nextAt(now, 7 * 60 + 5))
    }

    @Test fun quietHours() {
        assertFalse(Notify.awake(7)); assertTrue(Notify.awake(8)); assertTrue(Notify.awake(21)); assertFalse(Notify.awake(22)); assertFalse(Notify.awake(3))
    }

    @Test fun settingsRoundTripAndDefaults() {
        val ctx = ApplicationProvider.getApplicationContext<Context>()
        val d = Store.notifySettings(ctx)
        assertTrue(d.enabled(NType.DEBT) && d.enabled(NType.RECURRING) && d.enabled(NType.BUDGET) && d.enabled(NType.BACKUP))
        assertFalse(d.enabled(NType.DAILY)); assertFalse(d.showAmounts); assertEquals(21 * 60, d.dailyMinutes)
        val n = d.copy(on = d.on + (NType.DAILY to true) + (NType.BUDGET to false), dailyMinutes = 7 * 60 + 30, showAmounts = true)
        Store.setNotifySettings(ctx, n)
        assertEquals(n, Store.notifySettings(ctx))
    }

    // ---- what the phone really shows

    private fun shown(ctx: Context): List<Notification> =
        shadowOf(ctx.getSystemService(NotificationManager::class.java)).allNotifications

    @Test fun postedNotificationHidesAmountOnLockScreenByDefault() {
        val ctx = ApplicationProvider.getApplicationContext<Context>()
        val d = data(entry("e1", "p1", 1, 5000, "2026-12-09"))
        // first scan only remembers
        Notifier.evaluate(ctx, d, today)
        assertTrue(shown(ctx).isEmpty())
        // a new debt due tomorrow appears later
        val later = data(entry("e1", "p1", 1, 5000, "2026-12-09"), entry("e9", "p2", -1, 2500, "2026-12-09"))
        Notifier.evaluate(ctx, later, today)
        val n = shown(ctx).single()
        assertEquals(Notification.VISIBILITY_PRIVATE, n.visibility)
        val full = n.extras.getCharSequence(Notification.EXTRA_TEXT).toString()
        assertTrue(full.contains(Ledger.money(2500, Cur.USD)))
        val pub = n.publicVersion.extras.getCharSequence(Notification.EXTRA_TEXT).toString()
        assertFalse(pub.contains(Ledger.money(2500, Cur.USD)) || pub.contains("سارة"))
        // the same alert is not posted twice
        Notifier.evaluate(ctx, later, today)
        assertEquals(1, shown(ctx).size)
    }

    @Test fun amountsOnLockScreenOnlyWhenAsked() {
        val ctx = ApplicationProvider.getApplicationContext<Context>()
        Store.setNotifySettings(ctx, NotifySettings(showAmounts = true))
        Notifier.evaluate(ctx, data(), today)
        Notifier.evaluate(ctx, data(entry("e9", "p2", -1, 2500, "2026-12-09")), today)
        assertEquals(Notification.VISIBILITY_PUBLIC, shown(ctx).single().visibility)
    }

    @Test fun switchedOffTypePostsNothing() {
        val ctx = ApplicationProvider.getApplicationContext<Context>()
        val s = NotifySettings()
        Store.setNotifySettings(ctx, s.copy(on = s.on + (NType.DEBT to false)))
        Notifier.evaluate(ctx, data(), today)
        Notifier.evaluate(ctx, data(entry("e9", "p2", -1, 2500, "2026-12-09")), today)
        assertTrue(shown(ctx).isEmpty())
    }

    @Test fun blockedByAndroidPostsNothing() {
        val ctx = ApplicationProvider.getApplicationContext<Context>()
        shadowOf(ctx.getSystemService(NotificationManager::class.java)).setNotificationsEnabled(false)
        Notifier.post(ctx, Notify.backupFailed(today, true), NotifySettings())
        assertTrue(shown(ctx).isEmpty())
    }

    @Test fun backupFailureIsToldOncePerDay() {
        val ctx = ApplicationProvider.getApplicationContext<Context>()
        Notifier.evaluate(ctx, data(), today, listOf(Notify.backupFailed(today, true)), scan = false)
        Notifier.evaluate(ctx, data(), today, listOf(Notify.backupFailed(today, true)), scan = false)
        assertEquals(1, shown(ctx).size)
        Notifier.evaluate(ctx, data(), today.plusDays(1), listOf(Notify.backupFailed(today.plusDays(1), false)), scan = false)
        assertEquals(2, shown(ctx).size)
    }

    @Test fun backupSuccessIsQuietAndOncePerDay() {
        val ctx = ApplicationProvider.getApplicationContext<Context>()
        Notifier.evaluate(ctx, data(), today, listOf(Notify.backupDone(today)), scan = false)
        Notifier.evaluate(ctx, data(), today, listOf(Notify.backupDone(today)), scan = false)
        assertEquals(1, shown(ctx).size)
        val ch = ctx.getSystemService(NotificationManager::class.java).getNotificationChannel("daftar_bakok")
        assertEquals(NotificationManager.IMPORTANCE_LOW, ch.importance)
        Notifier.evaluate(ctx, data(), today.plusDays(1), listOf(Notify.backupDone(today.plusDays(1))), scan = false)
        assertEquals(2, shown(ctx).size)
    }

    @Test fun backupSuccessSwitchOffPostsNothing() {
        val ctx = ApplicationProvider.getApplicationContext<Context>()
        val s = NotifySettings()
        Store.setNotifySettings(ctx, s.copy(on = s.on + (NType.BACKUP_OK to false)))
        Notifier.evaluate(ctx, data(), today, listOf(Notify.backupDone(today)), scan = false)
        assertTrue(shown(ctx).isEmpty())
    }

    @Test fun testNoticeSaysWhenAndroidBlocks() {
        val ctx = ApplicationProvider.getApplicationContext<Context>()
        assertTrue(Notifier.test(ctx))
        assertEquals(1, shown(ctx).size)
        shadowOf(ctx.getSystemService(NotificationManager::class.java)).setNotificationsEnabled(false)
        assertFalse(Notifier.test(ctx))
    }

    @Test fun staleBackgroundRun() {
        val now = 100L * 3_600_000L
        assertTrue(Notify.stale(0L, now))
        assertTrue(Notify.stale(now - 9 * 3_600_000L, now))
        assertFalse(Notify.stale(now - 4 * 3_600_000L, now))
    }

    @Test fun nextScanHours() {
        val d = java.time.LocalDate.of(2026, 12, 8)
        assertEquals(d.atTime(9, 0), Notify.nextScan(d.atTime(2, 0)))
        assertEquals(d.atTime(13, 0), Notify.nextScan(d.atTime(9, 0)))
        assertEquals(d.atTime(18, 0), Notify.nextScan(d.atTime(14, 30)))
        assertEquals(d.plusDays(1).atTime(9, 0), Notify.nextScan(d.atTime(18, 0)))
    }

    @Test fun alarmsAreSetAndTheDailyOneFollowsTheSwitch() {
        val ctx = ApplicationProvider.getApplicationContext<Context>()
        val am = shadowOf(ctx.getSystemService(android.app.AlarmManager::class.java))
        AlarmScheduler.sync(ctx)
        assertEquals(1, am.scheduledAlarms.size)
        val s = NotifySettings()
        Store.setNotifySettings(ctx, s.copy(on = s.on + (NType.DAILY to true)))
        AlarmScheduler.sync(ctx)
        assertEquals(2, am.scheduledAlarms.size)
        Store.setNotifySettings(ctx, s)
        AlarmScheduler.sync(ctx)
        assertEquals(1, am.scheduledAlarms.size)
    }

    private fun release(v: String) = ReleaseInfo(v, "", "https://github.com/kira-l-codes/daftar/releases/download/v$v/app-release.apk", 1000L, null)

    @Test fun newVersionIsAnnouncedOnceAndQuietlyWhenSame() {
        val ctx = ApplicationProvider.getApplicationContext<Context>()
        NotifyRun.checkUpdate(ctx, { release("1.19.0") }, "1.19.0")
        assertTrue(shown(ctx).isEmpty())
        NotifyRun.checkUpdate(ctx, { release("1.20.0") }, "1.19.0")
        assertEquals(1, shown(ctx).size)
        NotifyRun.checkUpdate(ctx, { release("1.20.0") }, "1.19.0")
        assertEquals(1, shown(ctx).size)
        NotifyRun.checkUpdate(ctx, { release("1.20.1") }, "1.19.0")
        assertEquals(2, shown(ctx).size)
    }

    @Test fun updateNoticeFailsQuietlyAndFollowsTheSwitches() {
        val ctx = ApplicationProvider.getApplicationContext<Context>()
        NotifyRun.checkUpdate(ctx, { throw java.io.IOException("offline") }, "1.19.0")
        NotifyRun.checkUpdate(ctx, { null }, "1.19.0")
        assertTrue(shown(ctx).isEmpty())
        UpdateStore.saveAuto(ctx, false)
        NotifyRun.checkUpdate(ctx, { release("9.0.0") }, "1.19.0")
        assertTrue(shown(ctx).isEmpty())
        UpdateStore.saveAuto(ctx, true)
        val s = NotifySettings()
        Store.setNotifySettings(ctx, s.copy(on = s.on + (NType.UPDATE to false)))
        NotifyRun.checkUpdate(ctx, { release("9.0.0") }, "1.19.0")
        assertTrue(shown(ctx).isEmpty())
    }

    @Test fun aDebtWithATimeSetsTheAlarmForThatMinute() {
        val now = LocalDateTime.of(2026, 6, 1, 8, 0)
        val data = LedgerData(
            listOf(Person("a", "أحمد")),
            listOf(
                Entry("1", "a", Cur.USD, 500, 1, "2026-06-01", "", due = "2026-06-01", dueTm = "18:30"),
                Entry("2", "a", Cur.USD, 500, 1, "2026-06-01", "", due = "2026-06-02", dueTm = "09:00"),
            ),
        )
        assertEquals(LocalDateTime.of(2026, 6, 1, 18, 30), Notify.dueAlarm(data, now))
        // Past today's time, the next one ahead is tomorrow's.
        assertEquals(LocalDateTime.of(2026, 6, 2, 9, 0), Notify.dueAlarm(data, LocalDateTime.of(2026, 6, 1, 19, 0)))
        // A date with no time stays on the ordinary scan and never sets this alarm.
        val dayOnly = LedgerData(data.people, listOf(Entry("3", "a", Cur.USD, 500, 1, "2026-06-01", "", due = "2026-06-01")))
        assertNull(Notify.dueAlarm(dayOnly, now))
        // A person whose balance is settled wakes nothing.
        val settled = LedgerData(data.people, data.entries + Entry("4", "a", Cur.USD, 1000, -1, "2026-06-01"))
        assertNull(Notify.dueAlarm(settled, now))
    }

    // 1.20.1: the save (and any check before the minute) must not use up the alert of a debt that carries a time.

    @Test fun aDebtWithATimeWaitsForThatMinute() {
        val d = data(Entry("e1", "p2", Cur.USD, 3000, -1, "2026-12-08", "", due = "2026-12-08", dueTm = "14:10"))
        // Saved at 14:05: nothing yet.
        assertTrue(Notify.debts(d, today, LocalDateTime.of(2026, 12, 8, 14, 5)).isEmpty())
        // At that minute the alert is there, once.
        val at = Notify.debts(d, today, LocalDateTime.of(2026, 12, 8, 14, 10))
        assertEquals(listOf("debt:d0:p2:usd:2026-12-08"), at.map { it.key })
        // A phone that was asleep at 14:10 still hears about it at the next check that day.
        assertEquals(1, Notify.debts(d, today, LocalDateTime.of(2026, 12, 8, 18, 0)).size)
        // The next day it is the ordinary overdue reminder.
        assertEquals(listOf("debt:late:p2:usd:2026-12-08"), Notify.debts(d, today.plusDays(1), LocalDateTime.of(2026, 12, 9, 9, 0)).map { it.key })
    }

    @Test fun aDateWithoutATimeIsAnnouncedByTheFirstCheckOfTheDay() {
        val d = data(entry("e1", "p2", -1, 3000, "2026-12-08"))
        assertEquals(1, Notify.debts(d, today, LocalDateTime.of(2026, 12, 8, 0, 30)).size)
    }

    @Test fun savingADebtWithATimeDoesNotUseUpItsAlert() {
        val ctx = ApplicationProvider.getApplicationContext<Context>()
        UpdateStore.saveAuto(ctx, false)
        val d = data(Entry("e1", "p2", Cur.USD, 3000, -1, "2026-12-08", "", due = "2026-12-08", dueTm = "14:10"))
        Notifier.evaluate(ctx, d, today, now = LocalDateTime.of(2026, 12, 8, 14, 5))
        assertTrue(shown(ctx).isEmpty())
        Notifier.evaluate(ctx, d, today, now = LocalDateTime.of(2026, 12, 8, 14, 10))
        assertEquals(1, shown(ctx).size)
    }

    @Test fun aDueReminderArrivesWhileTheAppIsOpen() {
        val ctx = ApplicationProvider.getApplicationContext<Context>()
        UpdateStore.saveAuto(ctx, false)
        val d = data(Entry("e1", "p2", Cur.USD, 3000, -1, "2026-12-08", "", due = "2026-12-08", dueTm = "13:55"))
        Store.save(ctx, d)
        Store.setNotifySeeded(ctx)
        val now = LocalDateTime.of(2026, 12, 8, 14, 0)
        AppState.foreground = true
        try {
            NotifyRun.scan(ctx, now = now)
            assertTrue(shown(ctx).isEmpty())
            NotifyRun.scan(ctx, force = true, now = now)
            assertEquals(1, shown(ctx).size)
        } finally {
            AppState.foreground = false
        }
    }

    @Test fun aMissedDueMinuteIsAnnouncedByTheNextBackgroundCheck() {
        val ctx = ApplicationProvider.getApplicationContext<Context>()
        UpdateStore.saveAuto(ctx, false)
        val d = data(Entry("e1", "p2", Cur.USD, 3000, -1, "2026-12-08", "", due = "2026-12-08", dueTm = "14:10"))
        Store.save(ctx, d)
        Store.setNotifySeeded(ctx)
        NotifyRun.scan(ctx, now = LocalDateTime.of(2026, 12, 8, 15, 0))
        assertEquals(1, shown(ctx).size)
    }

    // ---- 1.20.2: the alarm itself

    @Test fun aMinuteTheAlarmNeverReachedIsReported() {
        val t = 1_000_000L
        assertFalse(Notify.dueMissing(0L, t))                                   // nothing armed
        assertFalse(Notify.dueMissing(t, t))                                    // its minute is here
        assertFalse(Notify.dueMissing(t, t + 60_000L))                          // a minute late: still on its way
        assertTrue(Notify.dueMissing(t, t + Notify.DROP_GRACE_MS + 1L))         // past the grace: the system took it
        assertFalse(Notify.dueMissing(t + 600_000L, t))                         // armed for later, not yet due
    }

    @Test fun theFirstUnlockAnnouncesAMinuteThatPassedWhileFrozen() {
        val ctx = ApplicationProvider.getApplicationContext<Context>()
        UpdateStore.saveAuto(ctx, false)
        val d = data(Entry("e1", "p2", Cur.USD, 3000, -1, "2026-12-08", "", due = "2026-12-08", dueTm = "14:33"))
        Store.save(ctx, d)
        Store.setNotifySeeded(ctx)
        // 14:36, the app was frozen at 14:33 and nothing has said it yet: the unlock says it.
        NotifyRun.catchUp(ctx, now = LocalDateTime.of(2026, 12, 8, 14, 36))
        assertEquals(1, shown(ctx).size)
    }

    @Test fun theUnlockStaysQuietWhileTheAppIsOpen() {
        val ctx = ApplicationProvider.getApplicationContext<Context>()
        val d = data(Entry("e1", "p2", Cur.USD, 3000, -1, "2026-12-08", "", due = "2026-12-08", dueTm = "14:33"))
        Store.save(ctx, d)
        Store.setNotifySeeded(ctx)
        AppState.foreground = true
        try {
            NotifyRun.catchUp(ctx, now = LocalDateTime.of(2026, 12, 8, 14, 36))
            assertTrue(shown(ctx).isEmpty())
        } finally {
            AppState.foreground = false
        }
    }

    @Test fun hourlyUpdateJobIsQuietWhileTheAppIsOpen() {
        val ctx = ApplicationProvider.getApplicationContext<Context>()
        AppState.foreground = true
        try {
            NotifyRun.updateOnly(ctx)
            assertTrue(shown(ctx).isEmpty())
        } finally {
            AppState.foreground = false
        }
    }
}
