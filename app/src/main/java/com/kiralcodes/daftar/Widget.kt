package com.kiralcodes.daftar

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.view.View
import android.widget.RemoteViews
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId
import java.util.Locale

/**
 * 1.21.0: what the home-screen widget shows, worked out from the saved ledger and nothing else.
 * Pure on purpose: the words, the side and the count are tested without a phone.
 */
data class WidgetContent(
    /** "09/12": the day the picture was made for. */
    val day: String = "",
    /** "أحمد · اليوم · 18:30", or "لا استحقاقات مسجّلة" when nothing has a date. */
    val line: String = "",
    /** "لي عنده $50" or "له عندي 30 ل.ل", empty when nothing is due. */
    val amount: String = "",
    /** True when he owes me: the amount is drawn green, and red when I owe him. */
    val owed: Boolean = true,
    /** "استحقاقات اليوم: 2", empty when nothing is due today. */
    val count: String = "",
    /** "آخر فحص 15:42", or "لم يجرِ فحص بعد". */
    val status: String = "",
    val hasDue: Boolean = false,
) {
    /** The quiet line under the amount: what is due today and when the app last looked, whichever of them exists. */
    val footer: String get() = listOf(count, status).filter { it.isNotEmpty() }.joinToString(" · ")
}

/**
 * The widget's rules. The nearest debt that still has money on it, how many are due today, and the time of the last
 * background check. Same wording as the home screen ("أقرب استحقاق", "اليوم", "متأخر 2 يوم").
 */
object WidgetLogic {
    fun content(
        data: LedgerData,
        today: LocalDate,
        now: LocalDateTime,
        lastCheckMs: Long,
        twelve: Boolean = false,
    ): WidgetContent {
        val day = "%02d/%02d".format(Locale.US, today.dayOfMonth, today.monthValue)
        val status = statusText(lastCheckMs, twelve)
        // A debt counts only while its person still has money on it in that currency: a settled debt is not due.
        val open = data.entries.filter {
            it.due.isNotEmpty() && Ledger.validDate(it.due) && Ledger.balance(data.entries, it.p, it.c) != 0L
        }
        val next = open.minWithOrNull(compareBy<Entry>({ it.due }, { it.dueTm }, { it.p }))
            ?: return WidgetContent(day = day, line = "لا استحقاقات مسجّلة", status = status)
        val days = (LocalDate.parse(next.due).toEpochDay() - today.toEpochDay()).toInt()
        val who = data.people.firstOrNull { it.id == next.p }?.name ?: ""
        val whenText = dueText(days) + (if (Finance.validTime(next.dueTm)) " · " + TimeFmt.show(next.dueTm, twelve) else "")
        val bal = Ledger.balance(data.entries, next.p, next.c)
        val owed = bal > 0
        val dueToday = open.filter { it.due == today.toString() }.map { it.p + "|" + it.c.id }.distinct().size
        return WidgetContent(
            day = day,
            line = if (who.isEmpty()) whenText else "$who · $whenText",
            amount = (if (owed) "لي عنده " else "له عندي ") + Ledger.money(Math.abs(bal), next.c),
            owed = owed,
            count = if (dueToday > 0) "استحقاقات اليوم: $dueToday" else "",
            status = status,
            hasDue = true,
        )
    }

    /** When the app last looked, on the widget's own clock setting (24 hours unless the app is set to 12). */
    private fun statusText(lastCheckMs: Long, twelve: Boolean): String {
        if (lastCheckMs <= 0L) return "لم يجرِ فحص بعد"
        val t = Instant.ofEpochMilli(lastCheckMs).atZone(ZoneId.systemDefault()).toLocalTime()
        return "آخر فحص " + TimeFmt.hm(t.hour, t.minute, twelve)
    }
}

/**
 * 1.21.0: draws the widget, and does the work each of its refreshes is there for.
 *
 * The widget is not decoration: HiOS (TECNO, Infinix, itel) freezes Daftar in the background and takes its alarms away,
 * and a home-screen widget refresh is one of the few moments Android still gives a frozen app a turn. So every refresh
 * sets the alarms again and says what came due while the app was frozen, exactly like the first unlock does.
 */
object Widgets {
    /** Redraws every widget (or [ids]) from what is saved. Cheap enough to call after any change to the ledger. */
    fun render(context: Context, ids: IntArray? = null) {
        val app = context.applicationContext
        val manager = AppWidgetManager.getInstance(app) ?: return
        val targets = ids ?: manager.getAppWidgetIds(ComponentName(app, DaftarWidget::class.java))
        if (targets.isEmpty()) return
        TimeFmt.load(app)
        val now = LocalDateTime.now()
        val content = WidgetLogic.content(Store.load(app), now.toLocalDate(), now, Store.notifyLastRun(app), TimeFmt.h12)
        for (id in targets) manager.updateAppWidget(id, views(app, content))
    }

    /**
     * One refresh: set the alarms again (synchronously, so it happens even if this process is stopped next), draw what is
     * saved, then catch up in the background. At most one catch-up a minute, so a launcher that asks often costs nothing.
     */
    fun run(context: Context, ids: IntArray? = null) {
        val app = context.applicationContext
        try {
            AlarmScheduler.sync(app)
        } catch (e: Exception) {
            // A failed alarm never leaves the widget blank.
        }
        render(app, ids)
        if (System.currentTimeMillis() - Store.notifyLastRun(app) < 60_000L) return
        Thread {
            try {
                NotifyRun.catchUp(app)
            } catch (e: Exception) {
                // A failed catch-up must never break the widget.
            } finally {
                render(app)
            }
        }.start()
    }

    /** The one place the widget's views are filled, so the picture the tests draw is the picture on the phone. */
    internal fun views(app: Context, c: WidgetContent): RemoteViews {
        val rv = RemoteViews(app.packageName, R.layout.widget_daftar)
        val open = PendingIntent.getActivity(
            app, 0,
            Intent(app, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        rv.setOnClickPendingIntent(R.id.widget_root, open)
        rv.setTextViewText(R.id.widget_day, c.day)
        rv.setTextViewText(R.id.widget_line, c.line)
        rv.setTextViewText(R.id.widget_amount, c.amount)
        rv.setTextColor(R.id.widget_amount, app.getColor(if (c.owed) R.color.widget_green else R.color.widget_red))
        rv.setTextViewText(R.id.widget_status, c.footer)
        // An empty amount would still take its height: hide it when there is nothing due.
        rv.setViewVisibility(R.id.widget_amount, if (c.amount.isEmpty()) View.GONE else View.VISIBLE)
        return rv
    }
}

/** The widget itself. All of its work is in [Widgets]; this only passes the system's moments on to it. */
class DaftarWidget : AppWidgetProvider() {
    override fun onUpdate(context: Context, appWidgetManager: AppWidgetManager, appWidgetIds: IntArray) {
        Widgets.run(context, appWidgetIds)
    }

    /** The first copy added: the app is running, so take the chance to put the alarms back too. */
    override fun onEnabled(context: Context) {
        Widgets.run(context)
    }

    /** Resized: nothing to work out again, the text is the same at any size. */
    override fun onAppWidgetOptionsChanged(context: Context, appWidgetManager: AppWidgetManager, appWidgetId: Int, newOptions: Bundle) {
        Widgets.render(context, intArrayOf(appWidgetId))
    }
}
