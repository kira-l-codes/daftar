package com.kiralcodes.daftar

import android.content.Context

/** What the app keeps on the phone: one JSON text in private preferences. Same shape as the web app and the backup file. */
object Store {
    private const val PREFS = "daftar"
    private const val KEY = "state"

    fun load(context: Context): LedgerData {
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val raw = prefs.getString(KEY, null)
        val data = Ledger.decode(raw)
        if (data == null) {
            // Keep the unreadable text so nothing is lost silently, and start clean.
            prefs.edit().putString("$KEY.unreadable", raw).remove(KEY).apply()
            return LedgerData()
        }
        return data
    }

    @Synchronized
    fun save(context: Context, data: LedgerData) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putString(KEY, Ledger.encode(data)).apply()
    }

    // App settings, kept next to the data.

    fun lastBackupMs(context: Context): Long = prefs(context).getLong("backup.lastMs", 0L)
    fun setLastBackupMs(context: Context, ms: Long) = prefs(context).edit().putLong("backup.lastMs", ms).apply()

    fun backupRemind(context: Context): Boolean = prefs(context).getBoolean("backup.remind", true)
    fun setBackupRemind(context: Context, on: Boolean) = prefs(context).edit().putBoolean("backup.remind", on).apply()

    fun lastCur(context: Context): Cur? = Cur.of(prefs(context).getString("lastCur", null))
    fun setLastCur(context: Context, cur: Cur) = prefs(context).edit().putString("lastCur", cur.id).apply()

    /** Empty hash means the lock is off. Only a salted hash is stored, never the PIN. */
    fun lockHash(context: Context): String = prefs(context).getString("lock.hash", "") ?: ""
    fun lockSalt(context: Context): String = prefs(context).getString("lock.salt", "") ?: ""
    fun setLock(context: Context, salt: String, hash: String) = prefs(context).edit().putString("lock.salt", salt).putString("lock.hash", hash).apply()
    fun clearLock(context: Context) = prefs(context).edit().remove("lock.hash").remove("lock.salt").remove("lock.bio").remove("lock.fails").remove("lock.lastFail").apply()

    /** Wrong PINs in a row and when the last one was; a right PIN (or fingerprint) resets them. Kept on disk so the wait survives a restart. */
    fun lockFails(context: Context): Int = prefs(context).getInt("lock.fails", 0)
    fun lockLastFailMs(context: Context): Long = prefs(context).getLong("lock.lastFail", 0L)
    fun recordLockFail(context: Context, nowMs: Long) = prefs(context).edit().putInt("lock.fails", lockFails(context) + 1).putLong("lock.lastFail", nowMs).commit()
    fun resetLockFails(context: Context) = prefs(context).edit().remove("lock.fails").remove("lock.lastFail").apply()

    fun bioOn(context: Context): Boolean = prefs(context).getBoolean("lock.bio", true)
    fun setBioOn(context: Context, on: Boolean) = prefs(context).edit().putBoolean("lock.bio", on).apply()

    /** Interaction sounds (1.9.0): on by default, off with one switch in settings. Not part of the backup. */
    fun soundsOn(context: Context): Boolean = prefs(context).getBoolean("sounds.on", true)
    fun setSoundsOn(context: Context, on: Boolean) = prefs(context).edit().putBoolean("sounds.on", on).apply()

    /** Where the assistant pill was left (1.28.0): which edge, and how far down the screen. */
    fun bubbleRight(context: Context): Boolean = prefs(context).getBoolean("assistant.right", false)
    fun bubbleY(context: Context): Float = prefs(context).getFloat("assistant.y", 0.5f)

    /** 1.28.4: the bubble goes anywhere, so the side is remembered as a fraction of the width. */
    fun bubbleX(context: Context): Float =
        prefs(context).getFloat("assistant.x", if (bubbleRight(context)) 1f else 0f)

    fun setBubblePos(context: Context, x: Float, y: Float) =
        prefs(context).edit()
            .putFloat("assistant.x", x.coerceIn(0f, 1f))
            .putFloat("assistant.y", y.coerceIn(0f, 1f))
            .putBoolean("assistant.right", x > 0.5f)
            .apply()

    /**
     * The optional Gemini key (1.27.0). Kept on the phone only, never in the APK, never in a backup, and never sent
     * anywhere but to Google's own API. Empty means the cloud reading is off.
     */
    /** 1.30.0: the assistant conversation, kept on the phone as JSON and trimmed by ChatLogic. */
    /** 1.30.6: the day the one line about his month was last shown, so it is said once a day and not on every open. */
    fun insightDay(context: Context): String = prefs(context).getString("assistant.insight", "") ?: ""
    fun setInsightDay(context: Context, day: String) = prefs(context).edit().putString("assistant.insight", day).apply()

    fun chatLog(context: Context): String = prefs(context).getString("assistant.chat", "") ?: ""
    fun setChatLog(context: Context, json: String) = prefs(context).edit().putString("assistant.chat", json).apply()

    fun aiKey(context: Context): String = prefs(context).getString("ai.key", "") ?: ""
    fun setAiKey(context: Context, key: String) = prefs(context).edit().putString("ai.key", key).apply()

    /** Look (1.14.0): follow the phone, or always light, or always dark. Not part of the backup. */
    fun themeMode(context: Context): ThemeMode = ThemeMode.of(prefs(context).getString("theme.mode", null))
    fun setThemeMode(context: Context, m: ThemeMode) = prefs(context).edit().putString("theme.mode", m.id).apply()

    /** Google Drive backup (1.10.0). Settings on the phone, not part of the backup file. */
    fun driveConnected(context: Context): Boolean = prefs(context).getBoolean("drive.on", false)
    fun driveEmail(context: Context): String = prefs(context).getString("drive.email", "") ?: ""
    fun setDrive(context: Context, on: Boolean, email: String) = prefs(context).edit().putBoolean("drive.on", on).putString("drive.email", email).remove("drive.reconnect").apply()
    fun driveLastMs(context: Context): Long = prefs(context).getLong("drive.lastMs", 0L)
    fun setDriveLastMs(context: Context, ms: Long) = prefs(context).edit().putLong("drive.lastMs", ms).apply()
    fun driveReconnect(context: Context): Boolean = prefs(context).getBoolean("drive.reconnect", false)
    fun setDriveReconnect(context: Context, on: Boolean) = prefs(context).edit().putBoolean("drive.reconnect", on).apply()

    /** Notifications (1.13.0). Settings, what was already announced, and whether the first scan was done. Not part of the backup. */
    fun notifySettings(context: Context): NotifySettings {
        val p = prefs(context)
        return NotifySettings(
            on = NType.values().associateWith { p.getBoolean("notify.on." + it.id, it.defaultOn) },
            dailyMinutes = p.getInt("notify.dailyMin", 21 * 60).coerceIn(0, 24 * 60 - 1),
            showAmounts = p.getBoolean("notify.amounts", false),
        )
    }
    fun setNotifySettings(context: Context, s: NotifySettings) {
        val e = prefs(context).edit()
        NType.values().forEach { e.putBoolean("notify.on." + it.id, s.enabled(it)) }
        e.putInt("notify.dailyMin", s.dailyMinutes).putBoolean("notify.amounts", s.showAmounts).apply()
    }
    fun notifySeen(context: Context): Set<String> = prefs(context).getStringSet("notify.seen", emptySet())?.toSet() ?: emptySet()
    fun setNotifySeen(context: Context, v: Set<String>) = prefs(context).edit().putStringSet("notify.seen", v).apply()
    fun notifySeeded(context: Context): Boolean = prefs(context).getBoolean("notify.seeded", false)
    fun setNotifySeeded(context: Context) = prefs(context).edit().putBoolean("notify.seeded", true).apply()
    fun notifyLastRun(context: Context): Long = prefs(context).getLong("notify.lastRun", 0L)
    fun setNotifyLastRun(context: Context, ms: Long) = prefs(context).edit().putLong("notify.lastRun", ms).apply()

    /** 1.20.2: the last time an alarm of ours actually reached the app, so the page can show it instead of guessing. */
    fun notifyLastAlarm(context: Context): Long = prefs(context).getLong("notify.lastAlarm", 0L)
    fun setNotifyLastAlarm(context: Context, ms: Long) = prefs(context).edit().putLong("notify.lastAlarm", ms).apply()

    /** The due moment (epoch ms) the app armed for the next timed debt, 0 when none is armed. */
    fun notifyDueArmed(context: Context): Long = prefs(context).getLong("notify.dueArmed", 0L)
    fun setNotifyDueArmed(context: Context, ms: Long) = prefs(context).edit().putLong("notify.dueArmed", ms).apply()

    /** A due moment that went past its minute without the alarm firing: the system took the alarm away. */
    fun notifyDueDropped(context: Context): Long = prefs(context).getLong("notify.dueDropped", 0L)
    fun setNotifyDueDropped(context: Context, ms: Long) = prefs(context).edit().putLong("notify.dueDropped", ms).apply()

    /** The last unlock that made the app set its alarms again, so unlocks do not cost a run each. */
    fun notifyLastWake(context: Context): Long = prefs(context).getLong("notify.lastWake", 0L)
    fun setNotifyLastWake(context: Context, ms: Long) = prefs(context).edit().putLong("notify.lastWake", ms).apply()

    /** The minute test alarm: when it is due, and when it actually arrived (0 while it has not). */
    fun notifyTestAt(context: Context): Long = prefs(context).getLong("notify.testAt", 0L)
    fun setNotifyTestAt(context: Context, ms: Long) = prefs(context).edit().putLong("notify.testAt", ms).apply()
    fun notifyTestFired(context: Context): Long = prefs(context).getLong("notify.testFired", 0L)
    fun setNotifyTestFired(context: Context, ms: Long) = prefs(context).edit().putLong("notify.testFired", ms).apply()
    fun notifyAsked(context: Context): Boolean = prefs(context).getBoolean("notify.asked", false)
    fun setNotifyAsked(context: Context) = prefs(context).edit().putBoolean("notify.asked", true).apply()

    private fun prefs(context: Context) = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
}
