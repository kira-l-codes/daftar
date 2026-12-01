package com.kiralcodes.daftar

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import org.json.JSONObject
import java.time.LocalDate

class MainActivity : ComponentActivity() {
    private var restoreCandidate by mutableStateOf<LedgerData?>(null)
    private var current: LedgerData = LedgerData()

    private val saveBackup = registerForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
        if (uri != null) write(uri, Ledger.encode(current), "تم حفظ النسخة الاحتياطية")
    }
    private val saveCsv = registerForActivityResult(ActivityResultContracts.CreateDocument("text/csv")) { uri ->
        if (uri != null) write(uri, Ledger.csv(current), "تم تصدير القيود")
    }
    private val openBackup = registerForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) readBackup(uri)
    }

    private fun write(uri: Uri, text: String, ok: String) {
        try {
            contentResolver.openOutputStream(uri, "wt")?.use { it.write(text.toByteArray(Charsets.UTF_8)) } ?: throw IllegalStateException()
            Toast.makeText(this, ok, Toast.LENGTH_SHORT).show()
        } catch (e: Exception) {
            Toast.makeText(this, "ما قدرت أكتب الملف", Toast.LENGTH_LONG).show()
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

    override fun onResume() {
        super.onResume()
        UpdateController.resumed(this)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val appContext = applicationContext
        UpdateController.start(appContext)
        setContent {
            var data by remember { mutableStateOf(Store.load(appContext)) }
            var updateAuto by remember { mutableStateOf(UpdateStore.auto(appContext)) }
            current = data
            fun apply(next: LedgerData) {
                data = next
                current = next
                Store.save(appContext, next)
            }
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
            )
        }
    }
}
