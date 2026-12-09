package com.kiralcodes.daftar

import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/** Runs every row of docs/vectors.json, the same rows the web app's tests run. */
class VectorsTest {
    // Gradle runs unit tests from the module directory, so the shared file sits one level up.
    private val vectors = JSONObject(File("../docs/vectors.json").readText())

    private fun cur(id: String): Cur = Cur.of(id)!!

    private fun people(a: JSONArray) = (0 until a.length()).map { a.getJSONObject(it).let { o -> Person(o.getString("id"), o.getString("name")) } }
    private fun entries(a: JSONArray) = (0 until a.length()).map {
        val o = a.getJSONObject(it)
        // 1.20: the vectors now carry due dates and due times, so the rows are built with them.
        Entry(
            o.getString("id"), o.getString("p"), cur(o.getString("c")), o.getLong("a"), o.getInt("s"), o.getString("d"), o.getString("n"),
            o.optString("due", ""), "", "", "", o.optString("dueTm", ""),
        )
    }

    @Test fun carryNoteMatches() = assertEquals(vectors.getString("carry"), Ledger.CARRY)

    @Test fun formatting() {
        val rows = vectors.getJSONArray("format")
        assertTrue(rows.length() > 10)
        for (i in 0 until rows.length()) {
            val r = rows.getJSONObject(i)
            assertEquals("format ${r.getLong("minor")} ${r.getString("cur")}", r.getString("out"), Ledger.formatAmount(r.getLong("minor"), cur(r.getString("cur"))))
        }
    }

    @Test fun parsing() {
        val rows = vectors.getJSONArray("parse")
        assertTrue(rows.length() > 40)
        for (i in 0 until rows.length()) {
            val r = rows.getJSONObject(i)
            val want: Long? = if (r.isNull("out")) null else r.getLong("out")
            assertEquals("parse '${r.getString("text")}' ${r.getString("cur")}", want, Ledger.parseAmount(r.getString("text"), cur(r.getString("cur"))))
        }
    }

    @Test fun scenarios() {
        val list = vectors.getJSONArray("scenarios")
        assertTrue(list.length() >= 40)
        for (i in 0 until list.length()) {
            val s = list.getJSONObject(i)
            val ps = people(s.getJSONArray("people"))
            val es = entries(s.getJSONArray("entries"))
            val balances = s.getJSONObject("balances")
            for (p in ps) for (c in Cur.entries) {
                assertEquals("scenario $i balance ${p.id} ${c.id}", balances.getJSONObject(p.id).getLong(c.id), Ledger.balance(es, p.id, c))
            }
            val totals = s.getJSONObject("totals")
            for (c in Cur.entries) {
                val t = totals.getJSONObject(c.id)
                assertEquals("scenario $i totals ${c.id}", Totals(t.getLong("owed"), t.getLong("owe"), t.getLong("net")), Ledger.totals(es, c))
            }
            val orders = s.getJSONObject("orders")
            for (key in orders.keys()) {
                val parts = key.split("|")
                val want = orders.getJSONArray(key).let { a -> (0 until a.length()).map { a.getString(it) } }
                val curFilter = if (parts[1] == "all") null else cur(parts[1])
                val sort = SortBy.valueOf(parts[2].uppercase())
                assertEquals("scenario $i order $key", want, Ledger.order(ps, es, parts[0], curFilter, sort))
            }
            val closes = s.getJSONArray("closes")
            for (k in 0 until closes.length()) {
                val c = closes.getJSONObject(k)
                assertEquals(
                    "scenario $i close ${c.getString("pid")} ${c.getString("cur")}",
                    entries(c.getJSONArray("result")),
                    Ledger.closeBalance(es, c.getString("pid"), cur(c.getString("cur")), c.getString("date"), c.getString("newId")),
                )
            }
            // The new v1.1.0 helpers, checked against the same independent vectors.
            val pid = if (ps.isEmpty()) "zz" else ps[0].id
            val st = s.getJSONObject("statement")
            for (c in Cur.entries) {
                val want = st.getJSONArray(c.id).let { a ->
                    (0 until a.length()).map {
                        val o = a.getJSONObject(it)
                        Ledger.StatementRow(o.getString("d"), o.getString("n"), o.getLong("a"), o.getInt("s"), o.getLong("run"), o.optString("due", ""), o.optString("dueTm", ""))
                    }
                }
                assertEquals("scenario $i statement ${c.id}", want, Ledger.statementRows(es, pid, c))
            }
            val person = if (ps.isEmpty()) Person("zz", "فاضي") else ps[0]
            assertEquals("scenario $i reminder", s.getString("reminder"), Ledger.reminderText(person, es))
            val recent = s.getJSONArray("recent").let { a -> (0 until a.length()).map { a.getString(it) } }
            assertEquals("scenario $i recent", recent, Ledger.recentPeople(ps, es, 4))
        }
    }

    @Test fun backupAge() {
        val rows = vectors.getJSONArray("age")
        for (i in 0 until rows.length()) {
            val r = rows.getJSONObject(i)
            assertEquals("age ${r.getInt("days")}", r.getString("out"), Ledger.backupAgeText(r.getInt("days")))
        }
    }
}
