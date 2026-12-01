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

    fun save(context: Context, data: LedgerData) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putString(KEY, Ledger.encode(data)).apply()
    }
}
