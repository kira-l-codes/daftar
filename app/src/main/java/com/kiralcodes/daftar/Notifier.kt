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
    fun evaluate(context: Context, data: LedgerData, today: LocalDate, extra: List<Alert> = emptyList(), scan: Boolean = true, now: LocalDateTime = LocalDateTime.now()) {
        synchronized(lock) {
            val app = context.applicationContext
            val settings = Store.notifySettings(app)
            val seen = Notify.parseSeen(Store.notifySeen(app), today)
            val seeding = !Store.notifySeeded(app)
            val candidates = (if (scan) Notify.debts(data, today, now) + Notify.budgets(data, today) else emptyList()) + extra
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
        val a = Alert(NType.DEBT, "test", "دين يستحق غداً", "تجربة: أحمد، لي عنده \$50", "عندك دين يستحق غداً")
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
        NotifyRun.scan(applicationContext)
        return Result.success()
    }
}

/** Looks for a new Daftar version about every hour. Needs a network, nothing else. */
class UpdateWorker(context: Context, params: WorkerParameters) : Worker(context, params) {
    override fun doWork(): Result {
        NotifyRun.updateOnly(applicationContext)
        return Result.success()
    }
}

/** The background check, shared by the 3-hour job and the alarms. */
object NotifyRun {
    /**
     * [force] is set by the alarm of a debt that came due at a set time: that reminder has to arrive even when the app
     * happens to be open at that minute (1.20.1). An ordinary background run still keeps out of the open screen's way.
     */
    fun scan(app: Context, force: Boolean = false, now: LocalDateTime = LocalDateTime.now()) {
        Store.setNotifyLastRun(app, System.currentTimeMillis())
        if (!Notify.awake(now.hour)) return
        val today = now.toLocalDate()
        if (AppState.foreground) {
            // The open screen owns the data: announce what is saved, but never write the ledger from here.
            if (force) Notifier.evaluate(app, Store.load(app), today, now = now)
            return
        }
        val before = Store.load(app)
        val after = Recurrence.run(before, today)
        if (after !== before) Store.save(app, after)
        Notifier.evaluate(app, after, today, listOfNotNull(Notify.recurringCreated(before, after)), now = now)
        checkUpdate(app)
    }

    /**
     * 1.19.0: asks GitHub for the latest release (the same call the app makes when it opens) and announces a newer version once.
     * Follows the "التحقق من التحديثات تلقائياً" switch. A failed check (no network, GitHub down) is silent and tried again at the next run.
     */
    fun checkUpdate(
        app: Context,
        fetch: () -> ReleaseInfo? = { UpdateClient.fetchLatestCached(app) },
        current: String = BuildConfig.VERSION_NAME,
    ) {
        if (!UpdateStore.auto(app)) return
        val info = try { fetch() } catch (e: Exception) { null } ?: return
        if (!UpdateLogic.isNewer(info.version, current)) return
        val today = LocalDate.now()
        Notifier.evaluate(app, Store.load(app), today, listOf(Notify.updateAlert(info.version)), scan = false)
    }

    /** 1.19.3: the hourly job that only looks for a new version (not while the app is open, not between 22:00 and 08:00). */
    fun updateOnly(app: Context) {
        if (AppState.foreground) return
        if (!Notify.awake(LocalDateTime.now().hour)) return
        checkUpdate(app)
    }

    fun daily(app: Context) {
        Store.setNotifyLastRun(app, System.currentTimeMillis())
        if (Store.notifySettings(app).enabled(NType.DAILY)) {
            val today = LocalDate.now()
            val data = Store.load(app)
            Notifier.evaluate(app, data, today, listOfNotNull(Notify.daily(data, today)), scan = false)
        }
    }
}

/**
 * Alarms (1.18.2), on top of the 3-hour job: one for the next scan (09:00, 13:00, 18:00) and one for the evening reminder.
 * Exact while Android allows it; otherwise "allow while idle" (Android may move it by a few minutes, but it still runs in Doze).
 * Each alarm sets the next one when it fires. They are set again on app start, boot, update and clock changes.
 */
object AlarmScheduler {
    private const val SCAN = 71
    private const val DAILY = 72
    private const val DUE = 73

    fun canExact(context: Context): Boolean {
        if (android.os.Build.VERSION.SDK_INT < 31) return true
        return context.getSystemService(android.app.AlarmManager::class.java)?.canScheduleExactAlarms() ?: false
    }

    private fun pending(context: Context, code: Int, kind: String): PendingIntent =
        PendingIntent.getBroadcast(
            context, code, Intent(context, AlarmReceiver::class.java).putExtra("kind", kind),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )

    private fun set(context: Context, code: Int, kind: String, at: LocalDateTime) {
        val am = context.getSystemService(android.app.AlarmManager::class.java) ?: return
        val ms = at.atZone(java.time.ZoneId.systemDefault()).toInstant().toEpochMilli()
        val pi = pending(context, code, kind)
        try {
            if (canExact(context)) am.setExactAndAllowWhileIdle(android.app.AlarmManager.RTC_WAKEUP, ms, pi)
            else am.setAndAllowWhileIdle(android.app.AlarmManager.RTC_WAKEUP, ms, pi)
        } catch (e: SecurityException) {
            am.setAndAllowWhileIdle(android.app.AlarmManager.RTC_WAKEUP, ms, pi)
        }
    }

    fun sync(context: Context) {
        val app = context.applicationContext
        val now = LocalDateTime.now()
        set(app, SCAN, "scan", Notify.nextScan(now))
        // 1.20: a debt saved with a time gets its own alarm at that minute; the scan above stays as the safety net.
        val dueAt = Notify.dueAlarm(Store.load(app), now)
        if (dueAt != null) set(app, DUE, "due", dueAt)
        else app.getSystemService(android.app.AlarmManager::class.java)?.cancel(pending(app, DUE, "due"))
        val s = Store.notifySettings(app)
        if (s.enabled(NType.DAILY)) {
            set(app, DAILY, "daily", Notify.nextAt(now, s.dailyMinutes))
        } else {
            app.getSystemService(android.app.AlarmManager::class.java)?.cancel(pending(app, DAILY, "daily"))
        }
    }
}

class AlarmReceiver : android.content.BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val app = context.applicationContext
        val kind = intent.getStringExtra("kind")
        val result = goAsync()
        Thread {
            try {
                if (kind == "daily") NotifyRun.daily(app) else NotifyRun.scan(app, force = kind == "due")
            } finally {
                try { AlarmScheduler.sync(app) } finally { result.finish() }
            }
        }.start()
    }
}

/** After a restart, an app update or a clock change Android forgets alarms: set them (and the jobs) again. */
class RescheduleReceiver : android.content.BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        NotifyScheduler.sync(context.applicationContext)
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
    private const val UPDATE = "daftar-update"

    /** Call on every app start and whenever the settings change. */
    fun sync(context: Context) {
        AlarmScheduler.sync(context)
        val wm = WorkManager.getInstance(context.applicationContext)
        val periodic = PeriodicWorkRequest.Builder(NotifyWorker::class.java, 3, TimeUnit.HOURS).build()
        wm.enqueueUniquePeriodicWork(PERIODIC, ExistingPeriodicWorkPolicy.KEEP, periodic)
        val hourly = PeriodicWorkRequest.Builder(UpdateWorker::class.java, 60, TimeUnit.MINUTES)
            .setConstraints(androidx.work.Constraints.Builder().setRequiredNetworkType(androidx.work.NetworkType.CONNECTED).build())
            .build()
        wm.enqueueUniquePeriodicWork(UPDATE, ExistingPeriodicWorkPolicy.KEEP, hourly)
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
