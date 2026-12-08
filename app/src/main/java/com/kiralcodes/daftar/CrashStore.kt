package com.kiralcodes.daftar

import android.content.Context
import java.io.File

/** Where the one saved crash report lives: private app storage, no permission needed. */
object CrashStore {
    private const val FILE = "crash-report.txt"
    private const val KEY_TIMES = "crash.times"

    private fun file(context: Context): File = File(context.filesDir, FILE)

    fun save(context: Context, text: String) {
        file(context).writeText(text)
    }

    fun load(context: Context): String? = try {
        file(context).takeIf { it.isFile }?.readText()?.takeIf { it.isNotBlank() }
    } catch (e: Exception) {
        null
    }

    fun clear(context: Context) {
        try {
            file(context).delete()
        } catch (e: Exception) {
        }
    }

    /** Remembers this crash and answers whether the crash screen may open (false once it looks like a loop). */
    fun recordCrash(context: Context, nowMs: Long): Boolean {
        val prefs = context.getSharedPreferences("daftar", Context.MODE_PRIVATE)
        val times = (prefs.getString(KEY_TIMES, "") ?: "").split(',').mapNotNull { it.toLongOrNull() }
        val next = CrashLogic.recordCrash(times, nowMs)
        // commit, not apply: the process is about to die and the write must land first.
        prefs.edit().putString(KEY_TIMES, next.joinToString(",")).commit()
        return CrashLogic.shouldShowScreen(next, nowMs)
    }
}
