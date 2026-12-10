package com.kiralcodes.daftar

import android.content.ActivityNotFoundException
import android.content.Intent
import androidx.activity.result.PickVisualMediaRequest
import androidx.core.content.FileProvider
import java.io.File
import android.net.Uri
import android.os.Bundle
import android.widget.Toast
import androidx.activity.compose.setContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.ui.Modifier
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.contract.ActivityResultContracts
import com.google.android.gms.auth.api.identity.Identity
import kotlin.concurrent.thread
import androidx.biometric.BiometricManager
import androidx.biometric.BiometricPrompt
import androidx.compose.runtime.getValue
import androidx.compose.ui.graphics.toArgb
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.core.content.ContextCompat
import androidx.fragment.app.FragmentActivity
import org.json.JSONObject
import java.time.LocalDate

class MainActivity : FragmentActivity() {
    private var restoreCandidate by mutableStateOf<LedgerData?>(null)
    /** 1.25.0: who gets the photo once the camera or the gallery comes back. */
    private var photoDone: ((String) -> Unit)? = null
    private var photoUri: Uri? = null
    /** 1.25.0: the photos inside the copy being restored, written only when the user confirms. */
    private var pendingPhotos: Map<String, ByteArray> = emptyMap()
    private var current: LedgerData = LedgerData()
    private var locked by mutableStateOf(false)
    private var lockOn by mutableStateOf(false)
    private var bioOn by mutableStateOf(false)
    private var lastBackupMs by mutableStateOf(0L)
    private var recurringTick by mutableStateOf(0)
    private var notifySettings by mutableStateOf(NotifySettings())
    private var notifyAllowed by mutableStateOf(true)
    private var notifyUnrestricted by mutableStateOf(true)
    private var notifyLastRun by mutableStateOf(0L)
    private var notifyExactOk by mutableStateOf(true)
    private var themeMode by mutableStateOf(ThemeMode.AUTO)
    private var crashTick by mutableStateOf(0)
    private var stoppedAt = 0L
    private var pdfPerson: Person? = null
    private var driveConnected by mutableStateOf(false)
    private var driveEmail by mutableStateOf("")
    private var driveLastMs by mutableStateOf(0L)
    private var driveBusy by mutableStateOf(false)
    private var driveReconnect by mutableStateOf(false)
    private var driveCopies by mutableStateOf<List<DriveCopy>?>(null)
    private var pendingDrive: ((String) -> Unit)? = null

    private val driveConsent = registerForActivityResult(ActivityResultContracts.StartIntentSenderForResult()) { res ->
        val action = pendingDrive
        pendingDrive = null
        if (action == null) return@registerForActivityResult
        try {
            val a = DriveAuth.toResult(Identity.getAuthorizationClient(this).getAuthorizationResultFromIntent(res.data))
            if (a is AuthResult.Token) thread { action(a.token) } else driveDone("لم يتم ربط Google Drive")
        } catch (e: Exception) {
            driveDone("لم يتم ربط Google Drive")
        }
    }

    private val askNotify = registerForActivityResult(ActivityResultContracts.RequestPermission()) { notifyAllowed = Notifier.enabledBySystem(this) }

    /** Asks Android for the notification permission (13+) once; after that, opens the app's notification settings instead. */
    private fun allowNotifications() {
        if (android.os.Build.VERSION.SDK_INT >= 33 && !Store.notifyAsked(this)) {
            Store.setNotifyAsked(this)
            askNotify.launch(android.Manifest.permission.POST_NOTIFICATIONS)
        } else {
            startActivity(Intent(android.provider.Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(android.provider.Settings.EXTRA_APP_PACKAGE, packageName))
        }
    }

    /** Opens Android's battery-optimisation list (no extra permission needed); falls back to the app's own settings page. */
    private fun openBatterySettings() {
        try {
            startActivity(Intent(android.provider.Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS))
        } catch (e: Exception) {
            startActivity(Intent(android.provider.Settings.ACTION_APPLICATION_DETAILS_SETTINGS).setData(android.net.Uri.parse("package:$packageName")))
        }
    }

    /** Phones whose system closes background apps on its own (Transsion HiOS: Tecno/Infinix/itel; Xiaomi/Redmi/POCO). Null for the rest. */
    private fun vendorHint(): String? {
        val m = android.os.Build.MANUFACTURER.lowercase()
        return when {
            m.contains("tecno") || m.contains("infinix") || m.contains("itel") || m.contains("transsion") ->
                "هاتفك HiOS (تكنو): نظامه يوقف التطبيقات في الخلفية. افعل ما يلي: 1) إدارة الهاتف (Phone Master) > إدارة التشغيل التلقائي > فعّل دفتر. 2) البطارية > دفتر > اسمح بالعمل في الخلفية دون قيود. 3) من شاشة التطبيقات الأخيرة اضغط على دفتر مطوّلاً واختر القفل."
            m.contains("xiaomi") || m.contains("redmi") || m.contains("poco") ->
                "هاتفك من شاومي (HyperOS/MIUI): يجب أن تسمح للتطبيق بـ«التشغيل التلقائي» وأن تجعل البطارية دون قيود، وإلا يتوقف الفحص في الخلفية."
            m.contains("samsung") ->
                "هاتفك سامسونغ: الإعدادات > البطارية > حدود الاستخدام في الخلفية > لا تضع دفتر في «التطبيقات النائمة» أو «العميقة»، واجعل البطارية للتطبيق «غير مقيّدة»."
            m.contains("oppo") || m.contains("realme") || m.contains("oneplus") || m.contains("vivo") || m.contains("iqoo") ->
                "نظام هاتفك يوقف التطبيقات في الخلفية: فعّل «التشغيل التلقائي» أو «السماح بالنشاط في الخلفية» لدفتر، واجعل البطارية «دون قيود»، واقفل التطبيق من التطبيقات الأخيرة."
            m.contains("huawei") || m.contains("honor") ->
                "هاتفك هواوي/هونر: الإعدادات > البطارية > تشغيل التطبيقات > دفتر > إدارة يدوية، وفعّل التشغيل التلقائي والتشغيل في الخلفية."
            else -> null
        }
    }

    /** Opens the vendor's autostart page when it exists; otherwise the app's own settings page (always there). */
    private fun openAutostart() {
        val tries = listOf(
            "com.transsion.phonemaster" to "com.cyin.himgr.autostart.AutoStartActivity",
            "com.transsion.phonemaster" to "com.cyin.himgr.MainActivity",
            "com.miui.securitycenter" to "com.miui.permcenter.autostart.AutoStartManagementActivity",
        )
        for ((pkg, cls) in tries) {
            try { startActivity(Intent().setClassName(pkg, cls)); return } catch (e: Exception) { /* not on this phone */ }
        }
        try {
            startActivity(Intent(android.provider.Settings.ACTION_APPLICATION_DETAILS_SETTINGS).setData(android.net.Uri.parse("package:$packageName")))
        } catch (e: Exception) { /* nothing more to open */ }
    }

    private fun driveDone(message: String?) {
        runOnUiThread {
            driveBusy = false
            if (message != null) Toast.makeText(this, message, Toast.LENGTH_LONG).show()
        }
    }

    /** Gets a Drive token (asking for the user's yes the first time), then runs the action off the main thread. */
    private fun withDriveToken(action: (String) -> Unit) {
        if (driveBusy) return
        driveBusy = true
        Identity.getAuthorizationClient(this).authorize(DriveAuth.request())
            .addOnSuccessListener { r ->
                when (val a = DriveAuth.toResult(r)) {
                    is AuthResult.Token -> thread { action(a.token) }
                    is AuthResult.Consent -> {
                        pendingDrive = action
                        try {
                            driveConsent.launch(IntentSenderRequest.Builder(a.pending).build())
                        } catch (e: Exception) {
                            pendingDrive = null
                            driveDone("تعذّر فتح شاشة Google")
                        }
                    }
                    is AuthResult.Failed -> driveDone(a.message)
                }
            }
            .addOnFailureListener { driveDone("تعذّر الاتصال بـ Google") }
    }

    private fun driveGuard(block: () -> Unit) {
        try {
            block()
        } catch (e: DriveApi.DriveException) {
            if (e.code == 401 || e.code == 403) {
                Store.setDriveReconnect(applicationContext, true)
                runOnUiThread { driveReconnect = true }
                driveDone("يجب إعادة ربط Google Drive")
            } else {
                driveDone("حدثت مشكلة في Google Drive، جرّب بعد قليل")
            }
        } catch (e: Exception) {
            driveDone("لا يوجد اتصال، جرّب مرة أخرى")
        }
    }

    private fun driveConnect() = withDriveToken { token ->
        driveGuard {
            val app = applicationContext
            val email = DriveApi.email(token)
            val now = System.currentTimeMillis()
            val pack = packForDrive(applicationContext, current)
            DriveApi.uploadAndPrune(token, CopyKind.AUTO, pack.first, pack.second, now)
            Store.setDrive(app, true, email)
            Store.setDriveLastMs(app, now)
            BackupScheduler.enable(app)
            runOnUiThread {
                driveConnected = true; driveEmail = email; driveLastMs = now; driveReconnect = false; driveBusy = false
                Toast.makeText(this, "تم ربط Google Drive وحُفظت أول نسخة", Toast.LENGTH_LONG).show()
            }
        }
    }

    private fun driveDisconnect() {
        val app = applicationContext
        Store.setDrive(app, false, "")
        BackupScheduler.disable(app)
        driveConnected = false; driveEmail = ""; driveReconnect = false
        Toast.makeText(this, "تم فصل الربط. النسخ القديمة تبقى على Drive الخاص بك", Toast.LENGTH_LONG).show()
    }

    private fun driveBackupNow() = withDriveToken { token ->
        driveGuard {
            val now = System.currentTimeMillis()
            val pack = packForDrive(applicationContext, current)
            DriveApi.uploadAndPrune(token, CopyKind.MANUAL, pack.first, pack.second, now)
            Store.setDriveLastMs(applicationContext, now)
            Store.setDriveReconnect(applicationContext, false)
            runOnUiThread {
                driveLastMs = now; driveReconnect = false; driveBusy = false
                Toast.makeText(this, "تم النسخ على Google Drive", Toast.LENGTH_SHORT).show()
            }
        }
    }

    private fun driveListCopies() = withDriveToken { token ->
        driveGuard {
            val copies = DriveApi.list(token)
            runOnUiThread {
                driveBusy = false
                if (copies.isEmpty()) Toast.makeText(this, "لا توجد نسخ على Drive بعد", Toast.LENGTH_LONG).show() else driveCopies = copies
            }
        }
    }

    private fun drivePick(copy: DriveCopy) {
        driveCopies = null
        withDriveToken { token ->
            driveGuard {
                val packed = unpackFromDrive(DriveApi.downloadBytes(token, copy.id))
                val data = packed?.let { Ledger.decode(it.first) }
                runOnUiThread {
                    driveBusy = false
                    if (data == null) Toast.makeText(this, "هذه النسخة غير قابلة للقراءة", Toast.LENGTH_LONG).show() else {
                        pendingPhotos = packed.second
                        restoreCandidate = data
                    }
                }
            }
        }
    }

    /** Before any restore, the data on the phone goes to Drive as a safety copy. If that fails, nothing is replaced. */
    private fun restoreWithSafety(candidate: LedgerData, apply: (LedgerData) -> Unit) {
        val pack = packForDrive(applicationContext, current)
        withDriveToken { token ->
            driveGuard {
                DriveApi.uploadAndPrune(token, CopyKind.SAFETY, pack.first, pack.second, System.currentTimeMillis())
                runOnUiThread {
                    driveBusy = false
                    apply(candidate)
                    Toast.makeText(this, "تم الاسترجاع. نسخة الأمان محفوظة على Drive", Toast.LENGTH_LONG).show()
                }
            }
        }
    }

    /** The camera writes straight into the cache the app already shares for updates, then the picture is copied and shrunk. */
    private val takePhoto = registerForActivityResult(ActivityResultContracts.TakePicture()) { ok ->
        val done = photoDone
        val uri = photoUri
        photoDone = null
        photoUri = null
        if (!ok || uri == null || done == null) return@registerForActivityResult
        val name = Receipts.import(this, uri, System.currentTimeMillis(), (1000..9999).random())
        try { File(uri.path ?: "").delete() } catch (e: Exception) { }
        if (name.isEmpty()) Toast.makeText(this, "تعذّر حفظ الصورة", Toast.LENGTH_LONG).show() else done(name)
    }

    private val pickPhoto = registerForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        val done = photoDone
        photoDone = null
        if (uri == null || done == null) return@registerForActivityResult
        val name = Receipts.import(this, uri, System.currentTimeMillis(), (1000..9999).random())
        if (name.isEmpty()) Toast.makeText(this, "تعذّر حفظ الصورة", Toast.LENGTH_LONG).show() else done(name)
    }

    /** Asks for a photo and hands its file name back. The sheet in the form has already asked which way. */
    private fun askPhoto(source: PhotoSource, done: (String) -> Unit) {
        photoDone = done
        try {
            if (source == PhotoSource.CAMERA) {
                val dir = File(cacheDir, "updates").apply { mkdirs() }
                val f = File(dir, "shot-" + System.currentTimeMillis() + ".jpg")
                val uri = FileProvider.getUriForFile(this, packageName + ".updates", f)
                photoUri = uri
                takePhoto.launch(uri)
            } else {
                pickPhoto.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
            }
        } catch (e: Exception) {
            photoDone = null
            Toast.makeText(this, "لا يوجد تطبيق لالتقاط الصور", Toast.LENGTH_LONG).show()
        }
    }

    /** Hands one receipt photo to another app: WhatsApp, the mail, anywhere. */
    private fun sharePhoto(name: String) {
        try {
            val f = Receipts.file(this, name)
            if (!f.exists()) return
            val uri = FileProvider.getUriForFile(this, packageName + ".updates", f)
            val send = Intent(Intent.ACTION_SEND).setType("image/jpeg").putExtra(Intent.EXTRA_STREAM, uri).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            startActivity(Intent.createChooser(send, null))
        } catch (e: Exception) {
            Toast.makeText(this, "تعذّر إرسال الصورة", Toast.LENGTH_LONG).show()
        }
    }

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
            Toast.makeText(this, "تعذّر كتابة الملف", Toast.LENGTH_LONG).show()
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
            Toast.makeText(this, "تعذّر كتابة الملف", Toast.LENGTH_LONG).show()
            false
        }
    }

    private fun readBackup(uri: Uri) {
        val bad = { Toast.makeText(this, "هذا الملف ليس نسخة احتياطية من دفتر", Toast.LENGTH_LONG).show() }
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
                Store.resetLockFails(applicationContext)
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
        // A background run may have created repeating movements while the app was closed: read what is saved, bring it up to date.
        AppState.foreground = true
        val stored = Store.load(applicationContext)
        val next = Recurrence.run(stored, LocalDate.now())
        if (next !== stored) Store.save(applicationContext, next)
        if (next != current) {
            current = next
            recurringTick++
        }
        notifyAllowed = Notifier.enabledBySystem(applicationContext)
        notifyUnrestricted = Notifier.unrestricted(applicationContext)
        notifyExactOk = AlarmScheduler.canExact(applicationContext)
        notifyLastRun = Store.notifyLastRun(applicationContext)
        // 1.20.2: what the alarms did while the app was closed, read before the sync below may mark one as taken away.
        AlarmState.load(applicationContext)
        // 1.20.1: set the alarms again every time the app comes back. A phone that froze the app (HiOS) or a permission
        // granted in the meantime then still has its next check set.
        AlarmScheduler.sync(applicationContext)
        // 1.21.0: the widget follows the ledger, so it is redrawn whenever the app comes back.
        Widgets.render(applicationContext)
        val snapshot = current
        thread { Notifier.evaluate(applicationContext, snapshot, LocalDate.now()) }
        // The daily worker may have saved a copy while the app was closed.
        driveLastMs = Store.driveLastMs(applicationContext)
        driveReconnect = Store.driveReconnect(applicationContext)
        // A crash may have been reported while the app was closed.
        crashTick++
    }

    override fun onStop() {
        super.onStop()
        AppState.foreground = false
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
        TimeFmt.load(appContext)
        UpdateController.start(appContext)
        lockOn = Store.lockHash(appContext).isNotEmpty()
        bioOn = Store.bioOn(appContext)
        lastBackupMs = Store.lastBackupMs(appContext)
        driveConnected = Store.driveConnected(appContext)
        driveEmail = Store.driveEmail(appContext)
        driveLastMs = Store.driveLastMs(appContext)
        driveReconnect = Store.driveReconnect(appContext)
        if (driveConnected) BackupScheduler.enable(appContext)
        notifySettings = Store.notifySettings(appContext)
        themeMode = Store.themeMode(appContext)
        NotifyScheduler.sync(appContext)
        if (android.os.Build.VERSION.SDK_INT >= 33 && !Store.notifyAsked(appContext) && !Notifier.enabledBySystem(appContext)) {
            Store.setNotifyAsked(appContext)
            askNotify.launch(android.Manifest.permission.POST_NOTIFICATIONS)
        }
        locked = lockOn
        ScreenSecurity.apply(window, lockOn)
        setContent {
            val darkNow = resolveDark(themeMode)
            androidx.compose.runtime.SideEffect {
                window.setBackgroundDrawable(android.graphics.drawable.ColorDrawable((if (darkNow) androidx.compose.ui.graphics.Color(0xFF161310) else androidx.compose.ui.graphics.Color(0xFFFBF8F2)).toArgb()))
                val bars = androidx.core.view.WindowCompat.getInsetsController(window, window.decorView)
                bars.isAppearanceLightStatusBars = !darkNow
                bars.isAppearanceLightNavigationBars = !darkNow
            }
            var data by remember { mutableStateOf(Store.load(appContext).let { d -> Recurrence.run(d, LocalDate.now()).also { if (it !== d) Store.save(appContext, it) } }) }
            val reload = recurringTick
            androidx.compose.runtime.LaunchedEffect(reload) { if (reload > 0) data = Store.load(appContext) }
            var updateAuto by remember { mutableStateOf(UpdateStore.auto(appContext)) }
            var backupRemind by remember { mutableStateOf(Store.backupRemind(appContext)) }
            var soundsOn by remember { mutableStateOf(Store.soundsOn(appContext)) }
            var lastCur by remember { mutableStateOf(Store.lastCur(appContext)) }
            val crashReport = remember(crashTick) { CrashStore.load(appContext) }
            // 1.23.0: the opening screen plays once per app start, then fades out over the app.
            var splashDone by remember { mutableStateOf(false) }
            current = data
            fun apply(next: LedgerData) {
                SoundLogic.forChange(data, next)?.let { Sounds.event(appContext, it) }
                data = next
                current = next
                Store.save(appContext, next)
                // A debt saved with a due time must set its alarm now, not at the next app start.
                AlarmScheduler.sync(appContext)
                // 1.21.0: the widget shows the nearest due debt, so a save or a delete changes it now.
                Widgets.render(appContext)
                thread { Notifier.evaluate(appContext, next, LocalDate.now()) }
                // 1.25.0: a movement deleted or replaced leaves its photo behind; this clears it after a day, so an undo still works.
                thread { Receipts.sweep(appContext, next) }
            }
            Box(Modifier.fillMaxSize()) {
            if (locked) {
                val canBio = bioOn && bioAvailable()
                androidx.compose.runtime.LaunchedEffect(canBio) { if (canBio) showBiometric() }
                LockScreen(
                    themeMode = themeMode,
                    onUnlock = { pin ->
                        val now = System.currentTimeMillis()
                        if (LockLogic.remainingMs(Store.lockFails(appContext), Store.lockLastFailMs(appContext), now) > 0) {
                            false
                        } else if (LockLogic.verify(pin, Store.lockSalt(appContext), Store.lockHash(appContext))) {
                            Store.resetLockFails(appContext)
                            locked = false
                            true
                        } else {
                            Store.recordLockFail(appContext, now)
                            false
                        }
                    },
                    onFingerprint = if (canBio) ({ showBiometric() }) else null,
                    remainingMs = { LockLogic.remainingMs(Store.lockFails(appContext), Store.lockLastFailMs(appContext), System.currentTimeMillis()) },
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
                    onPhoto = { source, done -> askPhoto(source, done) },
                    onSharePhoto = { name -> sharePhoto(name) },
                    onBackup = { saveBackup.launch("daftar-backup-" + LocalDate.now() + ".json") },
                    onExport = { saveCsv.launch("daftar-entries-" + LocalDate.now() + ".csv") },
                    onRestore = { openBackup.launch(arrayOf("application/json", "text/plain", "application/octet-stream", "*/*")) },
                    onShare = { share(it) },
                    restorePreview = restoreCandidate,
                    onRestoreConfirm = {
                        val candidate = restoreCandidate
                        restoreCandidate = null
                        val photos = pendingPhotos
                        pendingPhotos = emptyMap()
                        if (photos.isNotEmpty()) Receipts.writePhotos(appContext, photos)
                        if (candidate != null) {
                            if (driveConnected) restoreWithSafety(candidate) { apply(it) } else apply(candidate)
                        }
                    },
                    onRestoreCancel = { restoreCandidate = null; pendingPhotos = emptyMap() },
                    lastBackupMs = maxOf(lastBackupMs, driveLastMs),
                    restoreSafety = driveConnected,
                    driveConnected = driveConnected,
                    driveEmail = driveEmail,
                    driveLastMs = driveLastMs,
                    driveBusy = driveBusy,
                    driveReconnect = driveReconnect,
                    onDriveConnect = { driveConnect() },
                    onDriveDisconnect = { driveDisconnect() },
                    onDriveBackup = { driveBackupNow() },
                    onDriveRestore = { driveListCopies() },
                    driveCopies = driveCopies,
                    onDriveCopyPick = { drivePick(it) },
                    onDriveCopiesDismiss = { driveCopies = null },
                    backupRemind = backupRemind,
                    onBackupRemind = { on -> backupRemind = on; Store.setBackupRemind(appContext, on) },
                    notifySettings = notifySettings,
                    notifyAllowed = notifyAllowed,
                    onNotifySettings = { n -> notifySettings = n; Store.setNotifySettings(appContext, n); NotifyScheduler.sync(appContext) },
                    onNotifyAllow = { allowNotifications() },
                    onNotifyTest = {
                        if (Notifier.test(appContext)) {
                            Toast.makeText(this@MainActivity, "تم إرسال إشعار تجريبي. إذا لم يظهر، تحقق من إعدادات الإشعارات والبطارية", Toast.LENGTH_LONG).show()
                        } else {
                            Toast.makeText(this@MainActivity, "الإشعارات مقفلة من أندرويد. فعّلها وجرّب مرة أخرى", Toast.LENGTH_LONG).show()
                            allowNotifications()
                        }
                    },
                    notifyUnrestricted = notifyUnrestricted,
                    onNotifyTestAlarm = {
                        val ms = AlarmScheduler.testAlarm(appContext)
                        Toast.makeText(
                            this@MainActivity,
                            if (ms > 0L) "التنبيه بعد دقيقة. أغلق دفتر واقفل الشاشة، ثم عد إلى هذه الصفحة لترى إن وصل." else "تعذّر ضبط المنبّه",
                            Toast.LENGTH_LONG,
                        ).show()
                    },
                    onNotifyBattery = { openBatterySettings() },
                    notifyLastRunMs = notifyLastRun,
                    notifyVendorHint = vendorHint(),
                    onNotifyAutostart = { openAutostart() },
                    notifyExactOk = notifyExactOk,
                    onNotifyExact = {
                        try {
                            startActivity(Intent(android.provider.Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM).setData(android.net.Uri.parse("package:$packageName")))
                        } catch (e: Exception) { openAutostart() }
                    },
                    themeMode = themeMode,
                    onThemeMode = { m -> themeMode = m; Store.setThemeMode(appContext, m) },
                    soundsOn = soundsOn,
                    onSoundsOn = { on -> soundsOn = on; Store.setSoundsOn(appContext, on); if (on) Sounds.event(appContext, Sfx.SAVE) },
                    lastCur = lastCur,
                    onLastCur = { cur -> lastCur = cur; Store.setLastCur(appContext, cur) },
                    lockOn = lockOn,
                    bioOn = bioOn,
                    bioAvailable = bioAvailable(),
                    crashReport = crashReport,
                    onCrashShare = { crashReport?.let { share(it) } },
                    onCrashDelete = { CrashStore.clear(appContext); crashTick++ },
                    onSetLock = { pin ->
                        val salt = LockLogic.newSalt()
                        Store.setLock(appContext, salt, LockLogic.hash(pin, salt))
                        if (!Store.bioOn(appContext)) Store.setBioOn(appContext, true)
                        lockOn = true
                        ScreenSecurity.apply(window, true)
                        bioOn = Store.bioOn(appContext)
                        Toast.makeText(appContext, "تم تفعيل قفل التطبيق", Toast.LENGTH_SHORT).show()
                    },
                    onClearLock = { pin ->
                        if (LockLogic.verify(pin, Store.lockSalt(appContext), Store.lockHash(appContext))) {
                            Store.clearLock(appContext)
                            lockOn = false
                            ScreenSecurity.apply(window, false)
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
            androidx.compose.animation.AnimatedVisibility(
                visible = !splashDone,
                exit = fadeOut(tween(200)),
            ) {
                SplashScreen(dark = darkNow, onDone = { splashDone = true })
            }
            }
        }
    }
}
