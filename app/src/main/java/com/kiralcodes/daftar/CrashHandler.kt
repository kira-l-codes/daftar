package com.kiralcodes.daftar

import android.app.Application
import android.content.Intent
import android.os.Build
import kotlin.system.exitProcess

/**
 * Writes a crash report and offers the crash screen. Everything runs in try/catch: the handler must
 * never be the reason the app keeps failing. The crashing process still dies the way Android expects
 * (the previous handler decides); the crash screen lives in its own process and survives.
 */
object CrashHandler {
    fun install(app: Application) {
        if (DaftarApp.isCrashProcess()) return
        val previous = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { thread, error ->
            try {
                val text = CrashLogic.report(error, meta(app), thread.name)
                CrashStore.save(app, text)
                if (CrashStore.recordCrash(app, System.currentTimeMillis())) {
                    app.startActivity(
                        Intent(app, CrashActivity::class.java)
                            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK),
                    )
                }
            } catch (ignored: Throwable) {
            }
            if (previous != null) {
                previous.uncaughtException(thread, error)
            } else {
                android.os.Process.killProcess(android.os.Process.myPid())
                exitProcess(10)
            }
        }
    }

    private fun meta(app: Application): CrashLogic.Meta {
        val info = app.packageManager.getPackageInfo(app.packageName, 0)
        val code = if (Build.VERSION.SDK_INT >= 28) info.longVersionCode else @Suppress("DEPRECATION") info.versionCode.toLong()
        return CrashLogic.Meta(
            versionName = info.versionName ?: "?",
            versionCode = code,
            device = Build.MANUFACTURER + " " + Build.MODEL,
            androidRelease = Build.VERSION.RELEASE ?: "?",
            androidSdk = Build.VERSION.SDK_INT,
            timeMs = System.currentTimeMillis(),
        )
    }
}
