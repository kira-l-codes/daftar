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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import java.time.Duration
import java.time.LocalDate
import java.time.LocalDateTime
import java.util.concurrent.TimeUnit

/** True while the screen is open, so a background run never writes behind the open app's back. */
object AppState {
    @Volatile var foreground = false
}

/**
 * 1.20.2: what the notifications page says about the alarms themselves, kept here rather than in the page's parameters so
 * that an alarm which fires while the page is open shows up on it without reopening the page.
 */
object AlarmState {
    var lastAlarm by mutableStateOf(0L)
        private set
    var dueArmed by mutableStateOf(0L)
        private set
    var dueDropped by mutableStateOf(0L)
        private set
    var testAt by mutableStateOf(0L)
        private set
    var testFired by mutableStateOf(0L)
        private set

    /** Read once when the app comes to the front. */
    fun load(context: Context) {
        lastAlarm = Store.notifyLastAlarm(context)
        dueArmed = Store.notifyDueArmed(context)
        dueDropped = Store.notifyDueDropped(context)
        testAt = Store.notifyTestAt(context)
        testFired = Store.notifyTestFired(context)
    }

    fun setLastAlarm(context: Context, ms: Long) { lastAlarm = ms; Store.setNotifyLastAlarm(context, ms) }
    fun setDueArmed(context: Context, ms: Long) { dueArmed = ms; Store.setNotifyDueArmed(context, ms) }
    fun setDueDropped(context: Context, ms: Long) { dueDropped = ms; Store.setNotifyDueDropped(context, ms) }
    fun setTestAt(context: Context, ms: Long) { testAt = ms; Store.setNotifyTestAt(context, ms) }
    fun setTestFired(context: Context, ms: Long) { testFired = ms; Store.setNotifyTestFired(context, ms) }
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

    /**
     * 1.20.2: says what came due while the system had the app frozen, at the first moment the phone is back in his hand.
     * Same as a background check without the update call: an unlock must not cost a network request.
     */
    fun catchUp(app: Context, now: LocalDateTime = LocalDateTime.now()) {
        if (AppState.foreground) return
        if (!Notify.awake(now.hour)) return
        Store.setNotifyLastRun(app, System.currentTimeMillis())
        val today = now.toLocalDate()
        val before = Store.load(app)
        val after = Recurrence.run(before, today)
        if (after !== before) Store.save(app, after)
        Notifier.evaluate(app, after, today, listOfNotNull(Notify.recurringCreated(before, after)), now = now)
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
    private const val TEST = 74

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
        val ms = at.atZone(java.time.ZoneId.systemDefault()).toInstant().toEpochMilli()
        arm(context, code, kind, ms)
    }

    /** 1.20.2: one place that arms an alarm, so the minute test takes exactly the path a real reminder takes. */
    private fun arm(context: Context, code: Int, kind: String, ms: Long) {
        val am = context.getSystemService(android.app.AlarmManager::class.java) ?: return
        val pi = pending(context, code, kind)
        try {
            if (canExact(context)) am.setExactAndAllowWhileIdle(android.app.AlarmManager.RTC_WAKEUP, ms, pi)
            else am.setAndAllowWhileIdle(android.app.AlarmManager.RTC_WAKEUP, ms, pi)
        } catch (e: SecurityException) {
            am.setAndAllowWhileIdle(android.app.AlarmManager.RTC_WAKEUP, ms, pi)
        }
    }

    /**
     * 1.20.2: a minute from now, on the same path as a debt reminder. If this one does not arrive, the phone is taking the
     * alarms away and the page says so, instead of the app looking fine and staying silent.
     */
    fun testAlarm(context: Context): Long {
        val app = context.applicationContext
        val ms = System.currentTimeMillis() + 60_000L
        AlarmState.setTestFired(app, 0L)
        AlarmState.setTestAt(app, ms)
        arm(app, TEST, "test", ms)
        return ms
    }

    fun sync(context: Context) {
        val app = context.applicationContext
        val now = LocalDateTime.now()
        set(app, SCAN, "scan", Notify.nextScan(now))
        // 1.20: a debt saved with a time gets its own alarm at that minute; the scan above stays as the safety net.
        val dueAt = Notify.dueAlarm(Store.load(app), now)
        // 1.20.2: an armed minute that went past without the alarm firing was taken away by the system (HiOS does this to a
        // frozen app). Remember it, so the page can say it instead of staying quiet.
        val armed = Store.notifyDueArmed(app)
        if (Notify.dueMissing(armed, System.currentTimeMillis())) AlarmState.setDueDropped(app, armed)
        if (dueAt != null) {
            set(app, DUE, "due", dueAt)
            AlarmState.setDueArmed(app, dueAt.atZone(java.time.ZoneId.systemDefault()).toInstant().toEpochMilli())
        } else {
            app.getSystemService(android.app.AlarmManager::class.java)?.cancel(pending(app, DUE, "due"))
            AlarmState.setDueArmed(app, 0L)
        }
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
        AlarmState.setLastAlarm(app, System.currentTimeMillis())
        if (kind == "due") {
            // It fired, so the minute the app was waiting for is done, and the path is working again.
            AlarmState.setDueArmed(app, 0L)
            AlarmState.setDueDropped(app, 0L)
        }
        val result = goAsync()
        Thread {
            try {
                when (kind) {
                    "test" -> {
                        // 1.20.2: the minute test. Recorded only when the notification was really shown, so a phone that
                        // blocks notifications does not look like a phone that delivers them.
                        val shown = Notifier.test(app)
                        AlarmState.setTestAt(app, 0L)
                        if (shown) AlarmState.setTestFired(app, System.currentTimeMillis())
                    }
                    "daily" -> NotifyRun.daily(app)
                    else -> NotifyRun.scan(app, force = kind == "due")
                }
            } finally {
                try { AlarmScheduler.sync(app) } finally { result.finish() }
            }
        }.start()
    }
}

/**
 * After a restart, an app update, a clock change or a change to the phone's own alarm clock Android forgets alarms: set
 * them (and the jobs) again.
 *
 * 1.21.0: it now also catches up, the same as a widget refresh does. Every one of these moments means the app is running,
 * and a debt that came due while the phone had the app frozen would otherwise wait for the next alarm.
 */
class RescheduleReceiver : android.content.BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val app = context.applicationContext
        NotifyScheduler.sync(app)
        Widgets.run(app)
    }
}

/**
 * 1.20.2: the first sign of life. HiOS freezes a background app and takes its alarms away, and only something that wakes
 * the app can put them back. An unlock is the moment the phone is in his hand, so that is when the alarms are set again
 * and whatever came due while the app was frozen is announced. At most one run a minute.
 */
class WakeReceiver : android.content.BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != Intent.ACTION_USER_PRESENT) return
        val app = context.applicationContext
        val now = System.currentTimeMillis()
        if (now - Store.notifyLastWake(app) < 60_000L) return
        Store.setNotifyLastWake(app, now)
        val result = goAsync()
        Thread {
            try {
                AlarmScheduler.sync(app)
                NotifyRun.catchUp(app)
                // 1.21.0: the widget shows when the app last looked, so it is redrawn after a catch-up.
                Widgets.render(app)
            } catch (e: Exception) {
                // A catch-up that fails must never break the unlock.
            } finally {
                result.finish()
            }
        }.start()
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
