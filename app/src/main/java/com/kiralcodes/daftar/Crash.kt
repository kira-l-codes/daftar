package com.kiralcodes.daftar

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ProvideTextStyle
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/**
 * The offer shown by CrashActivity after a crash: share the saved report by hand, or close.
 * Stands alone (not inside DaftarScreen), so it sets up the theme and direction itself.
 */
@Composable
internal fun CrashDialogScreen(
    report: String?,
    themeMode: ThemeMode = DefaultTheme.mode,
    onShare: () -> Unit = {},
    onClose: () -> Unit = {},
) {
    val dark = resolveDark(themeMode)
    Theme.dark = dark
    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
        MaterialTheme(colorScheme = daftarColorScheme(dark)) {
            ProvideTextStyle(TextStyle(fontFamily = Display)) {
                Column(
                    Modifier.fillMaxSize().background(Palette.Bg).statusBarsPadding().navigationBarsPadding().padding(horizontal = 24.dp),
                    verticalArrangement = Arrangement.Center,
                ) {
                    Text("حدث عطل", color = Palette.Ink, fontFamily = Display, fontSize = 28.sp, fontWeight = FontWeight.Bold)
                    Spacer(Modifier.height(14.dp))
                    Text(
                        "حُفظ على هاتفك تقرير صغير عن الخطأ: نوع المشكلة وموقعها في الكود، وإصدار التطبيق، ونوع الهاتف. لا يحتوي أي مبلغ أو اسم، ولا يُرسل تلقائياً.",
                        color = Palette.Muted, fontSize = 16.sp,
                    )
                    Spacer(Modifier.height(28.dp))
                    if (report != null) {
                        InkButton("مشاركة التقرير", onShare, Modifier.fillMaxWidth().testTag("crash-share"))
                        Spacer(Modifier.height(10.dp))
                    }
                    InkButton("إغلاق", onClose, Modifier.fillMaxWidth(), filled = false)
                    if (report != null) {
                        Spacer(Modifier.height(20.dp))
                        Text("تجد التقرير أيضاً في الإعدادات تحت «تقرير الأعطال».", color = Palette.Muted, fontSize = 13.sp)
                    }
                }
            }
        }
    }
}

/** The settings page that keeps the saved crash report: read it, share it by hand, or delete it. */
@Composable
internal fun CrashReportScreen(report: String?, onShare: () -> Unit, onDelete: () -> Unit, onBack: () -> Unit) {
    Column(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding().padding(horizontal = 16.dp).padding(bottom = 32.dp)) {
        TopBar("تقرير الأعطال", onBack)
        Text(
            "إذا حدث عطل يُحفظ هنا تقرير صغير: نوع الخطأ وموقعه في الكود، وإصدار التطبيق، ونوع الهاتف وإصدار أندرويد. لا يحتوي أبداً على مبلغ أو اسم أو أي شيء من دفترك، ولا يُرسل إلى أي مكان إلا إذا شاركته بنفسك.",
            color = Palette.Muted, fontSize = 14.sp, modifier = Modifier.padding(start = 6.dp, end = 6.dp, bottom = 10.dp),
        )
        if (report == null) {
            Paper {
                Text("لا يوجد تقرير محفوظ.", color = Palette.Muted, fontSize = 15.sp, modifier = Modifier.padding(16.dp).testTag("crash-none"))
            }
        } else {
            Paper(modifier = Modifier.weight(1f, fill = false)) {
                // The report is English technical text: pin it left-to-right inside the RTL screen.
                CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                    SelectionContainer {
                        Text(
                            report,
                            color = Palette.Ink, fontSize = 12.sp, fontFamily = FontFamily.Monospace,
                            modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(16.dp).testTag("crash-report-text"),
                        )
                    }
                }
            }
            Spacer(Modifier.height(14.dp))
            InkButton("مشاركة التقرير", onShare, Modifier.fillMaxWidth())
            Spacer(Modifier.height(8.dp))
            InkButton("حذف التقرير", onDelete, Modifier.fillMaxWidth(), filled = false)
        }
    }
}
