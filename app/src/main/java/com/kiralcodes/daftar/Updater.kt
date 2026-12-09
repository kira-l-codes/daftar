package com.kiralcodes.daftar

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.core.content.FileProvider
import androidx.core.content.pm.PackageInfoCompat
import org.json.JSONObject
import java.io.File
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.security.MessageDigest
import java.time.Instant
import java.time.LocalDateTime
import java.time.ZoneId
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.CancellationException
import kotlin.concurrent.thread

/** The newest release on GitHub that has the APK attached. */
data class ReleaseInfo(val version: String, val notes: String, val apkUrl: String, val size: Long, val sha256: String?)

enum class UpdatePhase { IDLE, CHECKING, UP_TO_DATE, AVAILABLE, DOWNLOADING, NEEDS_PERMISSION, ERROR }

data class UpdateUiState(
    val phase: UpdatePhase = UpdatePhase.IDLE,
    val info: ReleaseInfo? = null,
    val done: Long = 0L,
    val total: Long = 0L,
    val message: String = "",
    val lastCheckedMs: Long = 0L,
)

/** Pure rules, no Android: unit tested. */
object UpdateLogic {
    const val REPO = "kira-l-codes/daftar"
    const val LATEST_URL = "https://api.github.com/repos/$REPO/releases/latest"
    const val DOWNLOAD_PREFIX = "https://github.com/$REPO/releases/download/"
    const val APK_NAME = "app-release.apk"
    const val MAX_APK_BYTES = 60L * 1024 * 1024

    /** "v1.2.0" or "1.2" to numbers; null when it is not a plain dotted version. */
    fun parseVersion(text: String): List<Int>? {
        val t = text.trim().removePrefix("v").removePrefix("V")
        if (t.isEmpty()) return null
        val parts = t.split(".")
        if (parts.size > 4) return null
        val nums = ArrayList<Int>()
        for (p in parts) {
            val n = p.toIntOrNull() ?: return null
            if (n < 0) return null
            nums.add(n)
        }
        return nums
    }

    fun isNewer(latest: String, current: String): Boolean {
        val a = parseVersion(latest) ?: return false
        val b = parseVersion(current) ?: return false
        for (i in 0 until maxOf(a.size, b.size)) {
            val x = a.getOrElse(i) { 0 }
            val y = b.getOrElse(i) { 0 }
            if (x != y) return x > y
        }
        return false
    }

    fun parseRelease(json: String): ReleaseInfo? {
        return try {
            val root = JSONObject(json)
            if (root.optBoolean("draft", false) || root.optBoolean("prerelease", false)) return null
            val tag = if (root.isNull("tag_name")) "" else root.optString("tag_name", "")
            if (parseVersion(tag) == null) return null
            val assets = root.optJSONArray("assets") ?: return null
            val notes = if (root.isNull("body")) "" else root.optString("body", "")
            for (i in 0 until assets.length()) {
                val a = assets.optJSONObject(i) ?: continue
                if (a.optString("name", "") != APK_NAME) continue
                val url = if (a.isNull("browser_download_url")) "" else a.optString("browser_download_url", "")
                if (!url.startsWith(DOWNLOAD_PREFIX)) continue
                val digest = if (a.isNull("digest")) "" else a.optString("digest", "")
                val sha = if (digest.startsWith("sha256:")) digest.removePrefix("sha256:").lowercase() else null
                return ReleaseInfo(tag.trim().removePrefix("v").removePrefix("V"), notes, url, a.optLong("size", 0L), sha)
            }
            null
        } catch (e: Exception) {
            null
        }
    }

    /** Up to six short lines for the card: the bullet lines of the release notes. */
    fun notesLines(notes: String): List<String> {
        val lines = notes.lines().map { it.trim() }.filter { it.isNotEmpty() }
        val bullets = lines.filter { it.startsWith("- ") || it.startsWith("* ") }.map { it.drop(2).trim() }
        val picked = if (bullets.isNotEmpty()) bullets else lines.filter { !it.startsWith("#") }
        return picked.take(6).map { if (it.length > 140) it.take(137) + "..." else it }
    }

    fun mb(bytes: Long): String = "%.1f".format(java.util.Locale.US, bytes / 1_048_576.0)

    fun progressText(done: Long, total: Long): String =
        if (total > 0) "${mb(done)} / ${mb(total)} MB" else "${mb(done)} MB"

    fun fraction(done: Long, total: Long): Float =
        if (total <= 0) 0f else (done.toFloat() / total.toFloat()).coerceIn(0f, 1f)

    fun lastCheckedText(ms: Long, now: LocalDateTime, zone: ZoneId = ZoneId.systemDefault()): String {
        if (ms <= 0L) return UpdateStrings.never
        val at = LocalDateTime.ofInstant(Instant.ofEpochMilli(ms), zone)
        val time = "%02d:%02d".format(java.util.Locale.US, at.hour, at.minute)
        return if (at.toLocalDate() == now.toLocalDate()) "اليوم، $time" else "${at.toLocalDate()}، $time"
    }
}

object UpdateStrings {
    const val title = "تحديث التطبيق"
    const val currentVersion = "النسخة الحالية"
    const val auto = "التحقق من التحديثات تلقائياً"
    const val checkNow = "تحقق الآن"
    const val checking = "جاري التحقق\u2026"
    const val never = "لم يتم بعد"
    const val upToDate = "عندك آخر نسخة."
    const val footer = "دفتر بيتصل بـ GitHub فقط ليشوف إذا في نسخة جديدة. ما بيخرج أي شي تاني من تلفونك."
    const val updateAvailable = "في تحديث"
    const val update = "تحديث"
    const val later = "لاحقاً"
    const val install = "تنزيل وتثبيت"
    const val cancel = "إلغاء"
    const val confirmNote = "أندرويد رح يطلب منك تأكيد التثبيت."
    const val allowNote = "اسمح لدفتر بتثبيت التحديثات من شاشة الإعدادات اللي فتحت، وارجع للتطبيق."
    const val checkFailed = "ما قدرت أتحقق من التحديثات. جرّب بعد شوي."
    const val downloadFailed = "فشل التنزيل. جرّب مرة تانية."
    const val notValid = "الملف المنزّل مش تحديث صالح لدفتر، فما انثبّت."
    const val wrongSignature = "الملف المنزّل مش موقّع بنفس مفتاح التطبيق، فما انثبّت."
    const val notNewer = "الملف المنزّل مش أحدث من هالنسخة."
    fun available(version: String) = "النسخة $version جاهزة"
    fun versionTitle(version: String) = "النسخة $version"
    fun downloading(done: Long, total: Long) = "جاري التنزيل " + UpdateLogic.progressText(done, total)
}

/** The two things the user can change, plus when we last looked. */
object UpdateStore {
    private const val PREFS = "daftar"

    fun auto(context: Context): Boolean = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getBoolean("upd.auto", true)
    fun saveAuto(context: Context, value: Boolean) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putBoolean("upd.auto", value).apply()
    }

    fun last(context: Context): Long = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getLong("upd.last", 0L)
    fun saveLast(context: Context, value: Long) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putLong("upd.last", value).apply()
    }
}

/** Talks to GitHub, downloads the APK, checks it, hands it to Android's installer. */
object UpdateClient {
    /**
     * The background check (1.19.3): same call, but sends the saved ETag so GitHub answers "not modified" (304) when nothing changed.
     * A 304 does not count against GitHub's limit for calls without a token, and costs almost no data or battery.
     */
    fun fetchLatestCached(context: Context): ReleaseInfo? {
        val prefs = context.getSharedPreferences("daftar", Context.MODE_PRIVATE)
        val etag = prefs.getString("upd.etag", null)
        val body = prefs.getString("upd.body", null)
        val c = URL(UpdateLogic.LATEST_URL).openConnection() as HttpURLConnection
        try {
            c.connectTimeout = 10_000
            c.readTimeout = 15_000
            c.setRequestProperty("Accept", "application/vnd.github+json")
            c.setRequestProperty("User-Agent", "Daftar/" + BuildConfig.VERSION_NAME)
            if (etag != null && body != null) c.setRequestProperty("If-None-Match", etag)
            val code = c.responseCode
            if (code == 304 && body != null) return UpdateLogic.parseRelease(body)
            if (code != 200) return null
            val text = c.inputStream.bufferedReader().use { it.readText() }
            val tag = c.getHeaderField("ETag")
            if (tag != null) prefs.edit().putString("upd.etag", tag).putString("upd.body", text).apply()
            return UpdateLogic.parseRelease(text)
        } finally {
            c.disconnect()
        }
    }

    fun fetchLatest(): ReleaseInfo? {
        val c = URL(UpdateLogic.LATEST_URL).openConnection() as HttpURLConnection
        try {
            c.connectTimeout = 10_000
            c.readTimeout = 15_000
            c.setRequestProperty("Accept", "application/vnd.github+json")
            c.setRequestProperty("User-Agent", "Daftar/" + BuildConfig.VERSION_NAME)
            if (c.responseCode != 200) return null
            val text = c.inputStream.bufferedReader().use { it.readText() }
            return UpdateLogic.parseRelease(text)
        } finally {
            c.disconnect()
        }
    }

    private fun dir(context: Context): File = File(context.cacheDir, "updates")

    fun cleanup(context: Context) {
        dir(context).listFiles()?.forEach { it.delete() }
    }

    fun download(context: Context, info: ReleaseInfo, cancel: AtomicBoolean, onProgress: (Long, Long) -> Unit): File {
        if (!info.apkUrl.startsWith(UpdateLogic.DOWNLOAD_PREFIX)) throw IOException("unexpected download address")
        val folder = dir(context)
        cleanup(context)
        folder.mkdirs()
        val target = File(folder, "daftar-" + info.version + ".apk")
        val c = URL(info.apkUrl).openConnection() as HttpURLConnection
        try {
            c.connectTimeout = 10_000
            c.readTimeout = 20_000
            c.setRequestProperty("User-Agent", "Daftar/" + BuildConfig.VERSION_NAME)
            if (c.responseCode != 200) throw IOException("download answered " + c.responseCode)
            val total = if (c.contentLengthLong > 0) c.contentLengthLong else info.size
            if (total > UpdateLogic.MAX_APK_BYTES) throw IOException("file too large")
            val digest = MessageDigest.getInstance("SHA-256")
            var done = 0L
            var reported = 0L
            c.inputStream.use { input ->
                target.outputStream().use { out ->
                    val buffer = ByteArray(16 * 1024)
                    while (true) {
                        if (cancel.get()) throw CancellationException()
                        val n = input.read(buffer)
                        if (n < 0) break
                        out.write(buffer, 0, n)
                        digest.update(buffer, 0, n)
                        done += n
                        if (done > UpdateLogic.MAX_APK_BYTES) throw IOException("file too large")
                        if (done - reported >= 64 * 1024) {
                            reported = done
                            onProgress(done, total)
                        }
                    }
                }
            }
            onProgress(done, total)
            if (info.size > 0 && done != info.size) throw IOException("size does not match")
            if (info.sha256 != null) {
                val got = digest.digest().joinToString("") { "%02x".format(it) }
                if (got != info.sha256) throw IOException("checksum does not match")
            }
            return target
        } catch (e: Exception) {
            target.delete()
            throw e
        } finally {
            c.disconnect()
        }
    }

    @Suppress("DEPRECATION")
    private fun certs(info: android.content.pm.PackageInfo): Set<String> {
        val raw: List<ByteArray> = if (Build.VERSION.SDK_INT >= 28) {
            info.signingInfo?.apkContentsSigners?.map { it.toByteArray() } ?: emptyList()
        } else {
            info.signatures?.map { it.toByteArray() } ?: emptyList()
        }
        return raw.map { b -> MessageDigest.getInstance("SHA-256").digest(b).joinToString("") { "%02x".format(it) } }.toSet()
    }

    /** Null when the file looks right; otherwise the sentence to show. Android re-checks the signature when installing. */
    @Suppress("DEPRECATION")
    fun verify(context: Context, file: File): String? {
        val pm = context.packageManager
        val flags = if (Build.VERSION.SDK_INT >= 28) PackageManager.GET_SIGNING_CERTIFICATES else PackageManager.GET_SIGNATURES
        val archive = pm.getPackageArchiveInfo(file.path, flags) ?: return UpdateStrings.notValid
        if (archive.packageName != context.packageName) return UpdateStrings.notValid
        val own = pm.getPackageInfo(context.packageName, flags)
        if (PackageInfoCompat.getLongVersionCode(archive) <= PackageInfoCompat.getLongVersionCode(own)) return UpdateStrings.notNewer
        val theirs = certs(archive)
        if (theirs.isNotEmpty() && theirs != certs(own)) return UpdateStrings.wrongSignature
        return null
    }

    fun launchInstaller(context: Context, file: File) {
        val uri = FileProvider.getUriForFile(context, context.packageName + ".updates", file)
        val intent = Intent(Intent.ACTION_VIEW)
            .setDataAndType(uri, "application/vnd.android.package-archive")
            .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
        context.startActivity(intent)
    }
}

/** One place that holds the update state, so a screen turn or leaving the screen does not lose a download. */
object UpdateController {
    var state by mutableStateOf(UpdateUiState())
        private set

    /** Counts app opens and returns: "Later" hides the card only until the next one. */
    var opens by mutableStateOf(0)
        private set
    private val cancel = AtomicBoolean(false)
    @Volatile private var busy = false

    /** Called when the app opens: clear old downloads, remember the last check, look if allowed. */
    fun start(context: Context) {
        val app = context.applicationContext
        if (state.phase != UpdatePhase.DOWNLOADING) UpdateClient.cleanup(app)
        state = state.copy(lastCheckedMs = UpdateStore.last(app))
        maybeCheck(app)
    }

    /** The quiet check on every open (and on coming back to the app): no waiting time between checks, and a failure shows nothing. */
    private fun maybeCheck(app: Context) {
        val p = state.phase
        if (p == UpdatePhase.DOWNLOADING || p == UpdatePhase.NEEDS_PERMISSION || p == UpdatePhase.CHECKING) return
        if (UpdateStore.auto(app)) check(app, manual = false)
    }

    fun check(context: Context, manual: Boolean) {
        val app = context.applicationContext
        if (busy || state.phase == UpdatePhase.DOWNLOADING) return
        busy = true
        if (manual) state = state.copy(phase = UpdatePhase.CHECKING, message = "")
        thread {
            try {
                val info = UpdateClient.fetchLatest()
                val now = System.currentTimeMillis()
                // A check that failed is not a check: the "last checked" time only moves when GitHub answered.
                if (info != null) UpdateStore.saveLast(app, now)
                state = when {
                    info == null -> if (manual) state.copy(phase = UpdatePhase.ERROR, message = UpdateStrings.checkFailed) else state
                    UpdateLogic.isNewer(info.version, BuildConfig.VERSION_NAME) -> state.copy(phase = UpdatePhase.AVAILABLE, info = info, message = "", lastCheckedMs = now)
                    else -> state.copy(phase = UpdatePhase.UP_TO_DATE, info = null, message = "", lastCheckedMs = now)
                }
            } catch (e: Exception) {
                if (manual) state = state.copy(phase = UpdatePhase.ERROR, message = UpdateStrings.checkFailed)
            } finally {
                busy = false
            }
        }
    }

    fun install(context: Context) {
        val app = context.applicationContext
        val info = state.info ?: return
        if (state.phase == UpdatePhase.DOWNLOADING) return
        if (Build.VERSION.SDK_INT >= 26 && !app.packageManager.canRequestPackageInstalls()) {
            state = state.copy(phase = UpdatePhase.NEEDS_PERMISSION)
            val intent = Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, Uri.parse("package:" + app.packageName))
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            try { app.startActivity(intent) } catch (e: Exception) { }
            return
        }
        cancel.set(false)
        state = state.copy(phase = UpdatePhase.DOWNLOADING, done = 0L, total = info.size, message = "")
        thread {
            try {
                val file = UpdateClient.download(app, info, cancel) { d, t -> state = state.copy(done = d, total = t) }
                val problem = UpdateClient.verify(app, file)
                if (problem != null) {
                    file.delete()
                    state = state.copy(phase = UpdatePhase.ERROR, message = problem)
                } else {
                    state = state.copy(phase = UpdatePhase.AVAILABLE)
                    UpdateClient.launchInstaller(app, file)
                }
            } catch (e: CancellationException) {
                state = state.copy(phase = UpdatePhase.AVAILABLE)
            } catch (e: Exception) {
                state = state.copy(phase = UpdatePhase.ERROR, message = UpdateStrings.downloadFailed)
            }
        }
    }

    fun cancelDownload() {
        cancel.set(true)
    }

    /** Back from the "install unknown apps" settings screen: go on if the user allowed it. */
    fun resumed(context: Context) {
        opens += 1
        if (state.phase == UpdatePhase.NEEDS_PERMISSION && Build.VERSION.SDK_INT >= 26 && context.packageManager.canRequestPackageInstalls()) {
            state = state.copy(phase = UpdatePhase.AVAILABLE)
            install(context)
        } else {
            maybeCheck(context.applicationContext)
        }
    }
}
