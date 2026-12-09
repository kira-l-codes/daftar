package com.kiralcodes.daftar

import java.time.LocalDate
import java.time.LocalDateTime
import java.time.YearMonth

/** The five kinds of notification (1.13.0). Everything is local to the phone: nothing is sent anywhere. */
enum class NType(val id: String, val title: String, val sub: String, val defaultOn: Boolean) {
    DEBT("debt", "تذكير الديون", "قبل يوم من الاستحقاق وفي يومه، وإذا تأخر الدين", true),
    RECURRING("rec", "الحركات المتكررة", "عند نزول حركة متكررة، حتى لو كان التطبيق مغلقاً", true),
    BUDGET("bud", "الميزانيات", "عند بلوغ 80% من الميزانية وعند تجاوزها", true),
    DAILY("daily", "تذكير يومي", "مساءً، لتسجيل مصاريفك", false),
    BACKUP("bak", "فشل النسخ على Drive", "إذا لم تُحفظ النسخة التلقائية", true),
    BACKUP_OK("bakok", "نجاح النسخ على Drive", "إشعار هادئ (بدون صوت) عند حفظ النسخة التلقائية", true),
    UPDATE("upd", "تحديث التطبيق", "عند نزول نسخة جديدة من دفتر، حتى لو كان التطبيق مغلقاً", true),
}

/** What the user chose on the notifications page. Stored on the phone, not in the backup file. */
data class NotifySettings(
    val on: Map<NType, Boolean> = NType.values().associateWith { it.defaultOn },
    /** Minutes after midnight for the daily reminder (default 21:00). */
    val dailyMinutes: Int = 21 * 60,
    /** Amounts on the lock screen are off unless the user turns them on. */
    val showAmounts: Boolean = false,
) {
    fun enabled(t: NType): Boolean = on[t] ?: t.defaultOn
}

/**
 * One notification to show. [key] is stable, so the same alert is never shown twice; [marks] are extra keys to treat as seen at the same time.
 * [text] is the full text (with the amount). [publicText] is what the lock screen shows when amounts are hidden.
 */
data class Alert(val type: NType, val key: String, val title: String, val text: String, val publicText: String, val marks: List<String> = emptyList())

object Notify {
    /** Alerts are shown only between these hours, so a reminder never wakes anyone up. */
    const val QUIET_FROM = 8
    const val QUIET_TO = 22

    /** A debt that is overdue by more than this many days is not announced (it was already known long ago). */
    const val LATE_DAYS = 3

    /**
     * 1.20.2: how far past its minute an armed due alarm may be before the app treats it as taken away by the system.
     * HiOS freezes a background app and removes its alarms, so an armed minute that never fired is the one sign we get.
     */
    const val DROP_GRACE_MS = 2 * 60 * 1000L

    /** True when a moment the app armed an alarm for is this far past and the alarm still has not arrived. */
    fun dueMissing(armedMs: Long, nowMs: Long): Boolean = armedMs > 0L && nowMs > armedMs + DROP_GRACE_MS

    fun awake(hour: Int): Boolean = hour in QUIET_FROM until QUIET_TO

    fun minutesText(m: Int): String = "%02d:%02d".format(m / 60, m % 60)

    private fun nameOf(data: LedgerData, pid: String): String = data.people.firstOrNull { it.id == pid }?.name ?: "؟"

    /**
     * Debts with a due date whose person still owes (or is owed) in that currency: one alert the day before, one on the day, one after it passed.
     * Only the stage that matches today is returned, so a phone that was off for a week does not get a pile of old reminders.
     * A debt that carries a due time is left out until that minute is here, so its own alarm announces it (1.20.1).
     */
    fun debts(data: LedgerData, today: LocalDate, now: LocalDateTime = LocalDateTime.now()): List<Alert> {
        val out = ArrayList<Alert>()
        val seen = HashSet<String>()
        for (e in data.entries) {
            if (e.due.isEmpty() || !Ledger.validDate(e.due)) continue
            val due = LocalDate.parse(e.due)
            val days = (due.toEpochDay() - today.toEpochDay()).toInt()
            val stage = when {
                days == 1 -> "d1"
                days == 0 -> "d0"
                days < 0 && days >= -LATE_DAYS -> "late"
                else -> continue
            }
            // 1.20.1: a debt saved with a due time is announced at that minute by its own alarm. Until then it stays out of
            // the list, so saving the debt (or any earlier check that day) cannot use up its one alert for the day.
            if (stage == "d0") {
                val at = Ledger.dueMoment(e)
                if (at != null && at.isAfter(now)) continue
            }
            if (!seen.add(e.p + "|" + e.c.id + "|" + e.due)) continue
            val bal = Ledger.balance(data.entries, e.p, e.c)
            if (bal == 0L) continue
            val who = nameOf(data, e.p)
            val amount = Ledger.money(Math.abs(bal), e.c)
            val side = if (bal > 0) "لي عنده" else "له عندي"
            val (title, pub) = when (stage) {
                "d1" -> "دين يستحق غداً" to "عندك دين يستحق غداً"
                "d0" -> "دين يستحق اليوم" to "عندك دين يستحق اليوم"
                else -> "دين متأخر" to "عندك دين متأخر"
            }
            out.add(Alert(NType.DEBT, "debt:$stage:${e.p}:${e.c.id}:${e.due}", title, "$who: $side $amount", pub))
        }
        return out
    }

    /** Budgets at 80% or more, and over the cap, for the month of [today]. An over-cap alert also covers the 80% one. */
    fun budgets(data: LedgerData, today: LocalDate): List<Alert> {
        val month = YearMonth.from(today).toString()
        val out = ArrayList<Alert>()
        for (r in Plans.rows(data, month)) {
            val b = r.budget
            val name = Cats.name(b.cat, data.cats)
            val of = Ledger.money(r.spent, b.c) + " من " + Ledger.money(b.limit, b.c)
            val near = "bud:${b.id}:$month:near"
            when (r.state) {
                BudgetState.OVER -> out.add(Alert(NType.BUDGET, "bud:${b.id}:$month:over", "تجاوزت الميزانية", "$name: $of", "تجاوزت ميزانية هذا الشهر", listOf(near)))
                BudgetState.NEAR -> out.add(Alert(NType.BUDGET, near, "اقتربت من سقف الميزانية", "$name: وصلت " + Plans.percentRaw(r.spent, b.limit) + "% ($of)", "اقتربت من سقف ميزانية"))
                BudgetState.OK -> {}
            }
        }
        return out
    }

    /** The one alert for the movements a background run just created (null when none). */
    fun recurringCreated(before: LedgerData, after: LedgerData): Alert? {
        val old = before.txs.map { it.id }.toHashSet()
        val added = after.txs.filter { Recurrence.isAuto(it) && it.id !in old }
        if (added.isEmpty()) return null
        val key = "rec:" + added.maxOf { it.id } + ":" + added.size
        if (added.size > 1) return Alert(NType.RECURRING, key, "نزلت حركات متكررة", "نزلت ${added.size} حركات متكررة", "نزلت حركات متكررة")
        val t = added[0]
        val what = t.n.ifEmpty { Cats.name(t.cat, after.cats) }
        val acc = after.accounts.firstOrNull { it.id == t.acc }?.name ?: "؟"
        val sign = if (t.kind == TxKind.INCOME) "+" else "-"
        val verb = if (t.kind == TxKind.INCOME) "نزل دخل متكرر" else "نزل مصروف متكرر"
        return Alert(NType.RECURRING, key, verb, "$what: \u200E$sign" + Ledger.money(t.a, t.c) + "\u200E · $acc", verb)
    }

    /** The evening reminder. Skipped when something was already written today. */
    fun daily(data: LedgerData, today: LocalDate): Alert? {
        val d = today.toString()
        if (data.txs.any { it.d == d && !Recurrence.isAuto(it) } || data.entries.any { it.d == d }) return null
        return Alert(NType.DAILY, "daily:$d", "دفتر", "سجّلت مصاريف اليوم؟", "سجّلت مصاريف اليوم؟")
    }

    /** The quiet "the automatic copy was saved" notice, at most one a day. */
    fun backupDone(today: LocalDate): Alert =
        Alert(NType.BACKUP_OK, "bakok:$today", "حُفظت النسخة على Drive", "حُفظت النسخة التلقائية بنجاح", "حُفظت النسخة على Drive")

    /** True when a background run should be called late: nothing ran for over [hours] hours. */
    fun stale(lastRunMs: Long, nowMs: Long, hours: Int = 8): Boolean = lastRunMs <= 0L || nowMs - lastRunMs > hours * 3_600_000L

    fun backupFailed(today: LocalDate, needsReconnect: Boolean): Alert =
        if (needsReconnect) Alert(NType.BACKUP, "bak:$today", "توقف النسخ على Drive", "يجب إعادة ربط Google Drive", "توقف النسخ على Drive")
        else Alert(NType.BACKUP, "bak:$today", "لم تُحفظ النسخة على Drive", "فشلت النسخة التلقائية. سنعيد المحاولة", "لم تُحفظ النسخة على Drive")

    /** 1.19.0: a new version of the app is out. One notice per version (the key carries the version). */
    fun updateAlert(version: String): Alert =
        Alert(NType.UPDATE, "upd:$version", "يوجد تحديث جديد لدفتر", "النسخة $version جاهزة. افتح دفتر لتنزيلها وتثبيتها.", "يوجد تحديث جديد لدفتر")

    /** Seen keys are kept as "key@epochDay" and forgotten after 90 days. */
    fun parseSeen(raw: Set<String>, today: LocalDate): Set<String> =
        raw.filter { it.substringAfterLast('@', "0").toLongOrNull()?.let { d -> today.toEpochDay() - d <= 90 } ?: false }.map { it.substringBeforeLast('@') }.toSet()

    fun packSeen(old: Set<String>, add: Collection<String>, today: LocalDate): Set<String> {
        val day = today.toEpochDay()
        val keep = old.filter { it.substringAfterLast('@', "0").toLongOrNull()?.let { d -> day - d <= 90 } ?: false }
        val have = keep.map { it.substringBeforeLast('@') }.toSet()
        return keep.toSet() + add.filter { it !in have }.map { "$it@$day" }
    }

    /**
     * The alerts to show now and every key to remember. Alerts of a switched-off type, and debts and budgets on the very first run
     * ([seeding]), are remembered without showing, so turning a type on later never fires a pile of old news.
     */
    fun decide(candidates: List<Alert>, seen: Set<String>, settings: NotifySettings, seeding: Boolean): Pair<List<Alert>, List<String>> {
        val show = ArrayList<Alert>()
        val mark = ArrayList<String>()
        for (a in candidates) {
            if (a.key in seen) continue
            mark.add(a.key); mark.addAll(a.marks)
            val silent = seeding && (a.type == NType.DEBT || a.type == NType.BUDGET)
            if (!silent && settings.enabled(a.type)) show.add(a)
        }
        return show to mark
    }

    /**
     * 1.20: the next moment a debt that carries both a date and a time comes due, so its reminder lands on that minute
     * instead of the next scan. Null when nothing is due with a time ahead of [now].
     */
    fun dueAlarm(data: LedgerData, now: LocalDateTime): LocalDateTime? =
        data.entries
            .mapNotNull { e -> Ledger.dueMoment(e)?.takeIf { it.isAfter(now) && Ledger.balance(data.entries, e.p, e.c) != 0L } }
            .minOrNull()

    /** Hours of the day when the alarm checks debts and budgets, so a due date is announced even if the background job was stopped. */
    val SCAN_HOURS = listOf(9, 13, 18)

    /** The next scan time after [now]. */
    fun nextScan(now: LocalDateTime): LocalDateTime {
        for (h in SCAN_HOURS) {
            val t = now.toLocalDate().atTime(h, 0)
            if (t.isAfter(now)) return t
        }
        return now.toLocalDate().plusDays(1).atTime(SCAN_HOURS.first(), 0)
    }

    /** The next moment the daily reminder is due: today at [minutes] if still ahead, otherwise tomorrow. */
    fun nextAt(now: LocalDateTime, minutes: Int): LocalDateTime {
        val t = now.toLocalDate().atTime(minutes / 60, minutes % 60)
        return if (t.isAfter(now)) t else t.plusDays(1)
    }
}
