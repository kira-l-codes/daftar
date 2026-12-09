package com.kiralcodes.daftar

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

/**
 * 1.19.3: how times are shown, 24 hours ("18:42", the default) or 12 hours with Arabic ص / م ("6:42 م").
 * Only the display changes. Saved times stay "HH:mm" on the phone, and the backup and the CSV keep 24 hours.
 */
object TimeFmt {
    private const val KEY = "time.h12"

    /** Read by every screen that shows a time, so flipping it redraws them. */
    var h12 by mutableStateOf(false)

    fun load(context: Context) {
        h12 = context.getSharedPreferences("daftar", Context.MODE_PRIVATE).getBoolean(KEY, false)
    }

    fun save(context: Context, on: Boolean) {
        h12 = on
        context.getSharedPreferences("daftar", Context.MODE_PRIVATE).edit().putBoolean(KEY, on).apply()
    }

    /** "18:42" as it should be shown; anything that is not HH:mm comes back unchanged. */
    fun show(tm: String, twelve: Boolean = h12): String {
        if (!twelve || !Finance.validTime(tm)) return tm
        return hm(tm.substring(0, 2).toInt(), tm.substring(3).toInt(), true)
    }

    fun hm(h: Int, m: Int, twelve: Boolean = h12): String {
        if (!twelve) return "%02d:%02d".format(java.util.Locale.US, h, m)
        val hh = if (h % 12 == 0) 12 else h % 12
        return "%d:%02d %s".format(java.util.Locale.US, hh, m, if (h < 12) "ص" else "م")
    }

    fun minutes(total: Int, twelve: Boolean = h12): String = hm(total / 60, total % 60, twelve)
}
