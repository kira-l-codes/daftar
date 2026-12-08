package com.kiralcodes.daftar

import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

/**
 * Crash reports that stay on the phone (1.16.0). A report names the error type and the app's own
 * stack frames, plus the app version, the phone model and the Android version. Never the error
 * message: a message can carry an amount or a name. Nothing is sent anywhere by itself.
 */
object CrashLogic {
    private const val APP_PACKAGE = "com.kiralcodes.daftar"
    private const val MAX_FRAMES = 40
    /** After this many crashes inside the window the crash screen stops opening, so it cannot loop. */
    private const val LOOP_WINDOW_MS = 2 * 60 * 1000L
    private const val LOOP_MAX = 3

    data class Meta(
        val versionName: String,
        val versionCode: Long,
        val device: String,
        val androidRelease: String,
        val androidSdk: Int,
        val timeMs: Long,
        val zone: ZoneId = ZoneId.systemDefault(),
    )

    fun report(error: Throwable, meta: Meta, threadName: String): String {
        val time = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss Z").format(Instant.ofEpochMilli(meta.timeMs).atZone(meta.zone))
        val out = StringBuilder()
        out.append("Daftar crash report\n")
        out.append("Time: ").append(time).append('\n')
        out.append("App: ").append(meta.versionName).append(" (").append(meta.versionCode).append(")\n")
        out.append("Device: ").append(meta.device).append('\n')
        out.append("Android: ").append(meta.androidRelease).append(" (API ").append(meta.androidSdk).append(")\n")
        out.append("Thread: ").append(threadName).append('\n')
        var cause: Throwable? = error
        var first = true
        while (cause != null) {
            out.append(if (first) "\n" else "\nCaused by: ")
            first = false
            // The class name only, never getMessage(): a message can embed user data.
            out.append(cause.javaClass.name).append('\n')
            // Only this app's frames, with file and line: library and Android frames say nothing
            // about the bug and their toString can embed values.
            cause.stackTrace.filter { it.className.startsWith(APP_PACKAGE) }.take(MAX_FRAMES).forEach { f ->
                out.append("    at ").append(f.className).append('.').append(f.methodName)
                if (f.fileName != null) out.append('(').append(f.fileName).append(':').append(f.lineNumber).append(')') else out.append("(unknown)")
                out.append('\n')
            }
            cause = cause.cause
        }
        return out.toString()
    }

    /** Whether the crash screen may open after this crash (the times include it): no once it looks like a loop. */
    fun shouldShowScreen(recentCrashMs: List<Long>, nowMs: Long): Boolean =
        recentCrashMs.count { nowMs - it in 0..LOOP_WINDOW_MS } <= LOOP_MAX

    /** Keeps only the crash times still inside the loop window, plus the new one. */
    fun recordCrash(recentCrashMs: List<Long>, nowMs: Long): List<Long> =
        recentCrashMs.filter { nowMs - it in 0..LOOP_WINDOW_MS } + nowMs
}
