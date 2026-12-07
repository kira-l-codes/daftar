package com.kiralcodes.daftar

import android.content.ActivityNotFoundException
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.widget.Toast
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.biometric.BiometricManager
import androidx.biometric.BiometricPrompt
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.core.content.ContextCompat
import androidx.fragment.app.FragmentActivity
import org.json.JSONObject
import java.time.LocalDate

class MainActivity : FragmentActivity() {
    private var restoreCandidate by mutableStateOf<LedgerData?>(null)
    private var current: LedgerData = LedgerData()
    private var locked by mutableStateOf(false)
    private var lockOn by mutableStateOf(false)
    private var bioOn by mutableStateOf(false)
    private var lastBackupMs by mutableStateOf(0L)
    private var stoppedAt = 0L
    private var pdfPerson: Person? = null

    private val saveBackup = registerForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
        if (uri != null && write(uri, Ledger.encode(current), "تم حفظ النسخة الاحتياطية")) {
            val now = System.currentTimeMillis()
            Store.setLastBackupMs(this, now)
            lastBackupMs = now
        }
    }
    private val saveCsv = registerForActivityResult(ActivityResultContracts.CreateDocument("text/csv")) { uri ->
        if (uri != null) write(uri, Ledger.csv(current), "تم تصدير القيود")
    }
    private val savePdf = registerForActivityResult(ActivityResultContracts.CreateDocument("application/pdf")) { uri ->
        val person = pdfPerson
        pdfPerson = null
        if (uri == null || person == null) return@registerForActivityResult
        try {
            contentResolver.openOutputStream(uri)?.use { PdfStatement.write(it, person, current, LocalDate.now()) } ?: throw IllegalStateException()
            Toast.makeText(this, "تم تصدير كشف الحساب", Toast.LENGTH_SHORT).show()
        } catch (e: Exception) {
            Toast.makeText(this, "ما قدرت أكتب الملف", Toast.LENGTH_LONG).show()
        }
    }
    private val openBackup = registerForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) readBackup(uri)
    }

    private fun write(uri: Uri, text: String, ok: String): Boolean {
        return try {
            contentResolver.openOutputStream(uri, "wt")?.use { it.write(text.toByteArray(Charsets.UTF_8)) } ?: throw IllegalStateException()
            Toast.makeText(this, ok, Toast.LENGTH_SHORT).show()
            true
        } catch (e: Exception) {
            Toast.makeText(this, "ما قدرت أكتب الملف", Toast.LENGTH_LONG).show()
            false
        }
    }

    private fun readBackup(uri: Uri) {
        val bad = { Toast.makeText(this, "هاد الملف مش نسخة احتياطية من دفتر", Toast.LENGTH_LONG).show() }
        try {
            val bytes = contentResolver.openInputStream(uri)?.use { it.readBytes() } ?: return bad()
            if (bytes.size > 20 * 1024 * 1024) return bad()
            val text = String(bytes, Charsets.UTF_8)
            if (!JSONObject(text).has("people")) return bad()
            restoreCandidate = Ledger.decode(text) ?: return bad()
        } catch (e: Exception) {
            bad()
        }
    }

    private fun share(text: String) {
        val send = Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, text)
        startActivity(Intent.createChooser(send, null))
    }

    /** The reminder goes to WhatsApp when it is installed, and to the normal share sheet otherwise. */
    private fun whatsapp(person: Person) {
        val text = Ledger.reminderText(person, current.entries)
        val send = Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, text)
        try {
            startActivity(Intent(send).setPackage("com.whatsapp"))
        } catch (e: ActivityNotFoundException) {
            startActivity(Intent.createChooser(send, null))
        }
    }

    private fun bioAvailable(): Boolean =
        BiometricManager.from(this).canAuthenticate(BiometricManager.Authenticators.BIOMETRIC_WEAK) == BiometricManager.BIOMETRIC_SUCCESS

    private fun showBiometric() {
        val prompt = BiometricPrompt(this, ContextCompat.getMainExecutor(this), object : BiometricPrompt.AuthenticationCallback() {
            override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) {
                locked = false
            }
        })
        val info = BiometricPrompt.PromptInfo.Builder()
            .setTitle("دفتر مقفول")
            .setNegativeButtonText("استخدام الرمز")
            .setAllowedAuthenticators(BiometricManager.Authenticators.BIOMETRIC_WEAK)
            .build()
        prompt.authenticate(info)
    }

    private var downX = 0f
    private var downY = 0f
    private var downAt = 0L

    /** A short, still tap anywhere gives the soft tick (when sounds are on). Scrolls and long presses stay silent. */
    override fun dispatchTouchEvent(ev: android.view.MotionEvent): Boolean {
        when (ev.actionMasked) {
            android.view.MotionEvent.ACTION_DOWN -> { downX = ev.x; downY = ev.y; downAt = ev.eventTime }
            android.view.MotionEvent.ACTION_UP -> {
                val d = resources.displayMetrics.density
                if (ev.eventTime - downAt < 300 && Math.abs(ev.x - downX) < 12 * d && Math.abs(ev.y - downY) < 12 * d) Sounds.tap(this)
            }
        }
        return super.dispatchTouchEvent(ev)
    }

    override fun onResume() {
        super.onResume()
        UpdateController.resumed(this)
    }

    override fun onStop() {
        super.onStop()
        stoppedAt = System.currentTimeMillis()
    }

    override fun onStart() {
        super.onStart()
        // Coming back within two minutes (file picker, WhatsApp, ...) does not relock.
        if (lockOn && !locked && stoppedAt > 0L && System.currentTimeMillis() - stoppedAt > 2 * 60 * 1000) {
            locked = true
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val appContext = applicationContext
        UpdateController.start(appContext)
        lockOn = Store.lockHash(appContext).isNotEmpty()
        bioOn = Store.bioOn(appContext)
        lastBackupMs = Store.lastBackupMs(appContext)
        locked = lockOn
        setContent {
            var data by remember { mutableStateOf(Store.load(appContext)) }
            var updateAuto by remember { mutableStateOf(UpdateStore.auto(appContext)) }
            var backupRemind by remember { mutableStateOf(Store.backupRemind(appContext)) }
            var soundsOn by remember { mutableStateOf(Store.soundsOn(appContext)) }
            var lastCur by remember { mutableStateOf(Store.lastCur(appContext)) }
            current = data
            fun apply(next: LedgerData) {
                SoundLogic.forChange(data, next)?.let { Sounds.event(appContext, it) }
                data = next
                current = next
                Store.save(appContext, next)
            }
            if (locked) {
                val canBio = bioOn && bioAvailable()
                androidx.compose.runtime.LaunchedEffect(canBio) { if (canBio) showBiometric() }
                LockScreen(
                    onUnlock = { pin ->
                        if (LockLogic.verify(pin, Store.lockSalt(appContext), Store.lockHash(appContext))) {
                            locked = false
                            true
                        } else {
                            false
                        }
                    },
                    onFingerprint = if (canBio) ({ showBiometric() }) else null,
                )
            } else {
                DaftarScreen(
                    data = data,
                    onChange = { apply(it) },
                    updates = UpdateController.state,
                    updateAuto = updateAuto,
                    onUpdateAuto = { on -> updateAuto = on; UpdateStore.saveAuto(appContext, on) },
                    onCheckUpdate = { UpdateController.check(appContext, manual = true) },
                    onInstallUpdate = { UpdateController.install(this@MainActivity) },
                    onCancelUpdate = { UpdateController.cancelDownload() },
                    opens = UpdateController.opens,
                    onBackup = { saveBackup.launch("daftar-backup-" + LocalDate.now() + ".json") },
                    onExport = { saveCsv.launch("daftar-entries-" + LocalDate.now() + ".csv") },
                    onRestore = { openBackup.launch(arrayOf("application/json", "text/plain", "application/octet-stream", "*/*")) },
                    onShare = { share(it) },
                    restorePreview = restoreCandidate,
                    onRestoreConfirm = { restoreCandidate?.let { apply(it) }; restoreCandidate = null },
                    onRestoreCancel = { restoreCandidate = null },
                    lastBackupMs = lastBackupMs,
                    backupRemind = backupRemind,
                    onBackupRemind = { on -> backupRemind = on; Store.setBackupRemind(appContext, on) },
                    soundsOn = soundsOn,
                    onSoundsOn = { on -> soundsOn = on; Store.setSoundsOn(appContext, on); if (on) Sounds.event(appContext, Sfx.SAVE) },
                    lastCur = lastCur,
                    onLastCur = { cur -> lastCur = cur; Store.setLastCur(appContext, cur) },
                    lockOn = lockOn,
                    bioOn = bioOn,
                    bioAvailable = bioAvailable(),
                    onSetLock = { pin ->
                        val salt = LockLogic.newSalt()
                        Store.setLock(appContext, salt, LockLogic.hash(pin, salt))
                        if (!Store.bioOn(appContext)) Store.setBioOn(appContext, true)
                        lockOn = true
                        bioOn = Store.bioOn(appContext)
                        Toast.makeText(appContext, "انفعّل قفل التطبيق", Toast.LENGTH_SHORT).show()
                    },
                    onClearLock = { pin ->
                        if (LockLogic.verify(pin, Store.lockSalt(appContext), Store.lockHash(appContext))) {
                            Store.clearLock(appContext)
                            lockOn = false
                            true
                        } else {
                            false
                        }
                    },
                    onBioOn = { on -> bioOn = on; Store.setBioOn(appContext, on) },
                    onStatementPdf = { pid ->
                        val person = current.people.firstOrNull { it.id == pid }
                        if (person != null) {
                            pdfPerson = person
                            savePdf.launch("daftar-kashf-" + person.name.replace(Regex("\\s+"), "-") + "-" + LocalDate.now() + ".pdf")
                        }
                    },
                    onWhatsApp = { pid ->
                        current.people.firstOrNull { it.id == pid }?.let { whatsapp(it) }
                    },
                )
            }
        }
    }
}
