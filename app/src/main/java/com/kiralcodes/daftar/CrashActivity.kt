package com.kiralcodes.daftar

import android.content.Intent
import android.os.Bundle
import android.widget.TextView
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent

/**
 * The screen offered after a crash. Runs in its own process (:crash) so it opens even when the app
 * itself cannot. Nothing is sent by itself: he shares the report by hand if he wants.
 */
class CrashActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val report = try {
            CrashStore.load(this)
        } catch (e: Exception) {
            null
        }
        val mode = try {
            Store.themeMode(this)
        } catch (e: Exception) {
            DefaultTheme.mode
        }
        try {
            setContent {
                CrashDialogScreen(
                    report = report,
                    themeMode = mode,
                    onShare = { shareReport(report) },
                    onClose = { finish() },
                )
            }
        } catch (e: Throwable) {
            // Even the crash screen must never crash: fall back to a plain text view.
            val text = TextView(this)
            text.text = "صار كراش بدفتر. التقرير محفوظ على التلفون: افتح دفتر، الإعدادات، تقرير الأعطال."
            text.setPadding(48, 96, 48, 48)
            setContentView(text)
        }
    }

    private fun shareReport(report: String?) {
        if (report == null) return
        try {
            val send = Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, report)
            startActivity(Intent.createChooser(send, null))
        } catch (e: Exception) {
            Toast.makeText(this, "ما قدرت أفتح المشاركة", Toast.LENGTH_LONG).show()
        }
    }
}
