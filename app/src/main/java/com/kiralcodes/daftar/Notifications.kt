package com.kiralcodes.daftar

import android.app.TimePickerDialog
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/** The notifications page (1.13.0): one switch per kind, the hour of the daily reminder, and the lock-screen amounts switch. */
@Composable
fun NotificationsScreen(
    settings: NotifySettings,
    systemAllowed: Boolean,
    onChange: (NotifySettings) -> Unit,
    onAllow: () -> Unit,
    onTest: () -> Unit,
    onBack: () -> Unit,
    unrestricted: Boolean = true,
    onBattery: () -> Unit = {},
    lastRunMs: Long = 0L,
    nowMs: Long = System.currentTimeMillis(),
    vendorHint: String? = null,
    onAutostart: () -> Unit = {},
    exactOk: Boolean = true,
    onExact: () -> Unit = {},
) {
    val context = LocalContext.current
    Column(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp).padding(bottom = 32.dp)) {
        TopBar("الإشعارات", onBack)
        if (!systemAllowed) {
            SectionHeader("أندرويد")
            Paper {
                Column(Modifier.fillMaxWidth().padding(16.dp).testTag("notif-blocked")) {
                    Text("الإشعارات مقفلة من إعدادات أندرويد، ولن تصلك.", color = Palette.Red, fontSize = 15.sp)
                    Spacer(Modifier.height(10.dp))
                    InkButton("تفعيل الإشعارات", onAllow, Modifier.fillMaxWidth())
                }
            }
        }
        SectionHeader("حالة الإشعارات")
        Paper {
            Column(Modifier.fillMaxWidth().padding(16.dp).testTag("notif-status")) {
                Text(if (systemAllowed) "إذن أندرويد: مفعّل" else "إذن أندرويد: مقفل", color = if (systemAllowed) Palette.Ink else Palette.Red, fontSize = 15.sp)
                Spacer(Modifier.height(6.dp))
                Text(
                    if (unrestricted) "البطارية: التطبيق غير مقيّد" else "البطارية: قد يؤخّر أندرويد الفحص في الخلفية أو يمنعه",
                    color = if (unrestricted) Palette.Ink else Palette.Red, fontSize = 15.sp,
                )
                Spacer(Modifier.height(6.dp))
                Text(
                    if (lastRunMs <= 0L) "آخر فحص في الخلفية: لم يحدث بعد" else "آخر فحص في الخلفية: " + java.text.SimpleDateFormat("dd/MM/yyyy", java.util.Locale.US).format(java.util.Date(lastRunMs)) + " " + java.util.Calendar.getInstance().apply { timeInMillis = lastRunMs }.let { TimeFmt.hm(it.get(java.util.Calendar.HOUR_OF_DAY), it.get(java.util.Calendar.MINUTE)) },
                    color = if (Notify.stale(lastRunMs, nowMs)) Palette.Red else Palette.Ink, fontSize = 15.sp,
                )
                if (!exactOk) {
                    Spacer(Modifier.height(6.dp))
                    Text("المنبّهات الدقيقة غير مسموحة: تذكير الدين بوقت محدد قد يتأخر دقائق، وباقي الإشعارات كذلك. ستصل كلها في النهاية.", color = Palette.Muted, fontSize = 15.sp)
                    Spacer(Modifier.height(10.dp))
                    InkButton("السماح بالمنبّهات الدقيقة", onExact, Modifier.fillMaxWidth(), filled = false)
                }
                if (vendorHint != null) {
                    Spacer(Modifier.height(6.dp))
                    Text(vendorHint, color = Palette.Red, fontSize = 15.sp)
                    Spacer(Modifier.height(10.dp))
                    InkButton("فتح إعدادات التشغيل بالخلفية", onAutostart, Modifier.fillMaxWidth(), filled = false)
                }
                if (!unrestricted) {
                    Spacer(Modifier.height(10.dp))
                    InkButton("فتح إعدادات البطارية", onBattery, Modifier.fillMaxWidth(), filled = false)
                }
            }
        }
        SectionHeader("ما الذي تريد أن يصلك")
        Paper {
            Column {
                NType.values().forEachIndexed { i, t ->
                    if (i > 0) Hairline()
                    ToggleRow(t.title, t.sub, settings.enabled(t)) { on -> onChange(settings.copy(on = settings.on + (t to on))) }
                }
            }
        }
        if (settings.enabled(NType.DAILY)) {
            SectionHeader("وقت التذكير اليومي")
            Paper {
                MenuRow("الساعة", TimeFmt.minutes(settings.dailyMinutes) + " (تُتخطّى إذا سجّلت شيئاً في ذلك اليوم)") {
                    TimePickerDialog(context, if (Theme.dark) android.R.style.Theme_Material_Dialog_Alert else 0, { _, h, m -> onChange(settings.copy(dailyMinutes = h * 60 + m)) }, settings.dailyMinutes / 60, settings.dailyMinutes % 60, !TimeFmt.h12).show()
                }
            }
        }
        SectionHeader("الخصوصية")
        Paper {
            ToggleRow("إظهار المبلغ على شاشة القفل", "مطفأ: شاشة القفل تقول فقط إن هناك تنبيهاً، وتظهر التفاصيل بعد فتح الهاتف", settings.showAmounts) { on -> onChange(settings.copy(showAmounts = on)) }
        }
        SectionHeader("تجربة")
        Paper {
            Column(Modifier.fillMaxWidth().padding(16.dp)) {
                InkButton("أرسل لي إشعاراً تجريبياً", onTest, Modifier.fillMaxWidth(), filled = false)
            }
        }
        Text(
            "تصل الإشعارات فقط عند حدوث ما يستحق: دين له تاريخ استحقاق، ميزانية بلغت 80%، حركة متكررة، أو نتيجة النسخ على Drive. إذا لم يحدث شيء من ذلك، لن يصلك شيء. جرّب الزر أعلاه للتأكد من أن الإشعارات مفعّلة. كل الإشعارات محلية على هاتفك، ولا يوجد سيرفر ولا يخرج أي شيء من بياناتك. لا تصل إشعارات بين الساعة 10 مساءً و8 صباحاً (عدا التذكير اليومي في وقتك).",
            color = Palette.Muted, fontSize = 13.sp, modifier = Modifier.padding(start = 6.dp, end = 6.dp, top = 12.dp),
        )
    }
}
