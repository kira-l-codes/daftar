package com.kiralcodes.daftar

import android.annotation.SuppressLint
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.work.Constraints
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequest
import androidx.work.PeriodicWorkRequest
import androidx.work.WorkManager
import androidx.work.Worker
import androidx.work.WorkerParameters
import java.time.Duration
import java.time.LocalDate
import java.time.LocalDateTime
import java.util.concurrent.TimeUnit

/** True while the screen is open, so a background run never writes behind the open app's back. */
object AppState {
    @Volatile var foreground = false
}

/** Shows the notifications. Texts and rules live in [Notify]; this is only the Android side. */
object Notifier {
    private val lock = Any()

    private fun channelId(t: NType) = "daftar_" + t.id

    private fun ensureChannels(context: Context) {
        val nm = context.getSystemService(NotificationManager::class.java) ?: return
        for (t in NType.values()) {
            val importance = if (t == NType.DAILY || t == NType.BACKUP_OK) NotificationManager.IMPORTANCE_LOW else NotificationManager.IMPORTANCE_DEFAULT
            nm.createNotificationChannel(NotificationChannel(channelId(t), t.title, importance))
        }
    }

    fun enabledBySystem(context: Context): Boolean = NotificationManagerCompat.from(context).areNotificationsEnabled()

    @SuppressLint("MissingPermission")
    fun post(context: Context, a: Alert, s: NotifySettings) {
        if (!enabledBySystem(context)) return
        ensureChannels(context)
        val open = PendingIntent.getActivity(
            context, 0, Intent(context, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        val publicVersion = NotificationCompat.Builder(context, channelId(a.type))
            .setSmallIcon(R.drawable.ic_notify).setContentTitle("دفتر").setContentText(a.publicText).build()
        val n = NotificationCompat.Builder(context, channelId(a.type))
            .setSmallIcon(R.drawable.ic_notify)
            .setContentTitle(a.title).setContentText(a.text)
            .setStyle(NotificationCompat.BigTextStyle().bigText(a.text))
            .setContentIntent(open).setAutoCancel(true)
            .setVisibility(if (s.showAmounts) NotificationCompat.VISIBILITY_PUBLIC else NotificationCompat.VISIBILITY_PRIVATE)
            .setPublicVersion(publicVersion)
            .build()
        try {
            NotificationManagerCompat.from(context).notify(a.key.hashCode(), n)
        } catch (e: SecurityException) {
            // The user turned notifications off in Android between the check and the call.
        }
    }

    /**
     * Looks at the debts and budgets (when [scan]) plus any [extra] alerts, shows what is new and remembers it.
     * The first scan on a phone only remembers, so enabling the feature does not announce old news.
     */
    fun evaluate(context: Context, data: LedgerData, today: LocalDate, extra: List<Alert> = emptyList(), scan: Boolean = true) {
        synchronized(lock) {
            val app = context.applicationContext
            val settings = Store.notifySettings(app)
            val seen = Notify.parseSeen(Store.notifySeen(app), today)
            val seeding = !Store.notifySeeded(app)
            val candidates = (if (scan) Notify.debts(data, today) + Notify.budgets(data, today) else emptyList()) + extra
            val (show, mark) = Notify.decide(candidates, seen, settings, seeding)
            for (a in show) post(app, a, settings)
            if (mark.isNotEmpty()) Store.setNotifySeen(app, Notify.packSeen(Store.notifySeen(app), mark, today))
            if (scan && seeding) Store.setNotifySeeded(app)
        }
    }

    /** Sends the test notice. Returns false (and posts nothing) when Android blocks notifications, so the screen can say so. */
    fun test(context: Context): Boolean {
        val app = context.applicationContext
        if (!enabledBySystem(app)) return false
        val a = Alert(NType.DEBT, "test", "دين بيستحق بكرة", "تجربة: أحمد، لي عنده \$50", "عندك دين بيستحق بكرة")
        post(app, a, Store.notifySettings(app))
        return true
    }

    /** True when Android lets the app run freely in the background (no battery restriction). */
    fun unrestricted(context: Context): Boolean =
        context.getSystemService(android.os.PowerManager::class.java)?.isIgnoringBatteryOptimizations(context.packageName) ?: true
}

/**
 * Runs every few hours in the background, even with the app closed: creates the repeating movements that came due,
 * then announces them and any debt or budget news. Does nothing while the app is open or at night.
 */
class NotifyWorker(context: Context, params: WorkerParameters) : Worker(context, params) {
    override fun doWork(): Result {
        Store.setNotifyLastRun(applicationContext, System.currentTimeMillis())
        if (AppState.foreground) return Result.success()
        if (!Notify.awake(LocalDateTime.now().hour)) return Result.success()
        val app = applicationContext
        val today = LocalDate.now()
        val before = Store.load(app)
        val after = Recurrence.run(before, today)
        if (after !== before) Store.save(app, after)
        Notifier.evaluate(app, after, today, listOfNotNull(Notify.recurringCreated(before, after)))
        return Result.success()
    }
}

/** The evening reminder: one run per day at the chosen time, which then schedules the next one. */
class DailyWorker(context: Context, params: WorkerParameters) : Worker(context, params) {
    override fun doWork(): Result {
        val app = applicationContext
        if (Store.notifySettings(app).enabled(NType.DAILY)) {
            val today = LocalDate.now()
            Notifier.evaluate(app, Store.load(app), today, listOfNotNull(Notify.daily(Store.load(app), today)), scan = false)
        }
        NotifyScheduler.sync(app)
        return Result.success()
    }
}

object NotifyScheduler {
    private const val PERIODIC = "daftar-notify"
    private const val DAILY = "daftar-daily"

    /** Call on every app start and whenever the settings change. */
    fun sync(context: Context) {
        val wm = WorkManager.getInstance(context.applicationContext)
        val periodic = PeriodicWorkRequest.Builder(NotifyWorker::class.java, 3, TimeUnit.HOURS).build()
        wm.enqueueUniquePeriodicWork(PERIODIC, ExistingPeriodicWorkPolicy.KEEP, periodic)
        val s = Store.notifySettings(context.applicationContext)
        if (s.enabled(NType.DAILY)) {
            val now = LocalDateTime.now()
            val delay = Duration.between(now, Notify.nextAt(now, s.dailyMinutes)).toMillis()
            val req = OneTimeWorkRequest.Builder(DailyWorker::class.java).setInitialDelay(delay, TimeUnit.MILLISECONDS).build()
            wm.enqueueUniqueWork(DAILY, ExistingWorkPolicy.REPLACE, req)
        } else {
            wm.cancelUniqueWork(DAILY)
        }
    }
}
