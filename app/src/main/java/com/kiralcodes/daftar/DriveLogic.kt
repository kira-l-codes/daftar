package com.kiralcodes.daftar

import org.json.JSONArray
import org.json.JSONObject
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

/** The three kinds of copy kept in the app's private Drive folder. */
enum class CopyKind(val id: String, val label: String) {
    AUTO("auto", "تلقائية"),
    MANUAL("manual", "يدوية"),
    SAFETY("safety", "نسخة أمان"),
}

data class DriveCopy(val id: String, val name: String, val kind: CopyKind, val atMs: Long, val size: Long)

/** Pure parts of the Google Drive backup (names, list reading, what to prune, the upload body), kept apart so they can be tested. */
object DriveLogic {
    /** The only Drive permission the app asks for: its own hidden folder, never the user's other files. */
    const val SCOPE = "https://www.googleapis.com/auth/drive.appdata"

    private val nameTime = DateTimeFormatter.ofPattern("yyyyMMdd-HHmmss").withZone(ZoneId.of("UTC"))
    private val shownTime = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm")
    // 1.25.0: a copy that carries receipt photos is a zip; a ledger with no photos stays the plain JSON every older app reads.
    private val nameRe = Regex("^daftar-(auto|manual|safety)-.*\\.(json|zip)$")

    fun fileName(kind: CopyKind, atMs: Long, zip: Boolean = false): String =
        "daftar-" + kind.id + "-" + nameTime.format(Instant.ofEpochMilli(atMs)) + if (zip) ".zip" else ".json"

    fun kindOf(name: String): CopyKind? {
        val m = nameRe.matchEntire(name) ?: return null
        return CopyKind.values().firstOrNull { it.id == m.groupValues[1] }
    }

    /** Reads the Drive "files" answer into copies, newest first. Files that are not ours are ignored. */
    fun parseList(json: String): List<DriveCopy> {
        val arr = JSONObject(json).optJSONArray("files") ?: return emptyList()
        val out = ArrayList<DriveCopy>()
        for (i in 0 until arr.length()) {
            val o = arr.getJSONObject(i)
            val name = o.optString("name")
            val kind = kindOf(name) ?: continue
            val at = try { Instant.parse(o.optString("createdTime")).toEpochMilli() } catch (e: Exception) { 0L }
            out.add(DriveCopy(o.optString("id"), name, kind, at, o.optString("size", "0").toLongOrNull() ?: 0L))
        }
        return out.sortedByDescending { it.atMs }
    }

    /** Newest daily and manual copies kept (together). Drive never holds more than this many of them. */
    const val KEEP_COPIES = 7

    /** Newest safety copies kept, apart from the 7, so a restore can still be undone a week later. */
    const val KEEP_SAFETY = 2

    /** Ids of the copies to delete: past the newest 7 daily/manual copies, and past the newest 2 safety copies. */
    fun toPrune(copies: List<DriveCopy>): List<String> {
        val regular = copies.filter { it.kind != CopyKind.SAFETY }.sortedByDescending { it.atMs }.drop(KEEP_COPIES)
        val safety = copies.filter { it.kind == CopyKind.SAFETY }.sortedByDescending { it.atMs }.drop(KEEP_SAFETY)
        return (regular + safety).map { it.id }
    }

    fun metadata(name: String): String = JSONObject().put("name", name).put("parents", JSONArray().put("appDataFolder")).toString()

    /** The two-part body for a Drive multipart upload: the file's details, then the file itself. */
    /** The same two-part body with the file as bytes, so a zip of photos goes up the same way the JSON does. */
    fun multipartBytes(metadata: String, body: ByteArray, mime: String, boundary: String): ByteArray {
        val head = ("--" + boundary + "\r\nContent-Type: application/json; charset=UTF-8\r\n\r\n" + metadata +
            "\r\n--" + boundary + "\r\nContent-Type: " + mime + "\r\n\r\n").toByteArray(Charsets.UTF_8)
        val tail = ("\r\n--" + boundary + "--").toByteArray(Charsets.UTF_8)
        val out = java.io.ByteArrayOutputStream(head.size + body.size + tail.size)
        out.write(head); out.write(body); out.write(tail)
        return out.toByteArray()
    }

    fun multipart(metadata: String, content: String, boundary: String): ByteArray {
        val text = "--" + boundary + "\r\nContent-Type: application/json; charset=UTF-8\r\n\r\n" + metadata +
            "\r\n--" + boundary + "\r\nContent-Type: application/json; charset=UTF-8\r\n\r\n" + content +
            "\r\n--" + boundary + "--"
        return text.toByteArray(Charsets.UTF_8)
    }

    fun copyTitle(c: DriveCopy, zone: ZoneId = ZoneId.systemDefault()): String =
        shownTime.format(Instant.ofEpochMilli(c.atMs).atZone(zone)) + " · " + c.kind.label
}
