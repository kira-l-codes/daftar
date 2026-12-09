package com.kiralcodes.daftar

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.view.View
import android.widget.FrameLayout
import androidx.test.core.app.ApplicationProvider
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File
import java.io.FileOutputStream
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId

/**
 * 1.21.0: the widget drawn on the JVM at the size a 4x2 widget gets on the home screen, so its look can be judged
 * without a phone. Same path as the launcher: a real [android.widget.RemoteViews] is applied and drawn.
 * The card sits on a wallpaper-coloured square so its rounded corners and ink edge can be seen.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [36], qualifiers = "w411dp-h891dp-xxhdpi")
class WidgetScreensTest {
    private val output: File
        get() = File(System.getProperty("screens.dir") ?: "build/outputs/screens").apply { mkdirs() }

    private val today = LocalDate.of(2026, 12, 9)
    private val now = LocalDateTime.of(2026, 12, 9, 9, 0)
    private val lastCheck = LocalDateTime.of(2026, 12, 9, 8, 47).atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()

    private val data = LedgerData(
        listOf(Person("p1", "أحمد"), Person("p2", "سارة"), Person("p3", "مكتبة الفلاح")),
        listOf(
            Entry("e1", "p1", Cur.USD, 5000, 1, "2026-12-01", "", "2026-12-09", dueTm = "18:30"),
            Entry("e2", "p3", Cur.USD, 12000, -1, "2026-11-28", "", "2026-12-15"),
            Entry("e3", "p2", Cur.LBP, 3_500_000, 1, "2026-11-20", "", "2026-12-20"),
        ),
    )

    private fun shoot(name: String, content: WidgetContent) {
        val ctx = ApplicationProvider.getApplicationContext<Context>()
        val d = ctx.resources.displayMetrics.density
        val w = (250 * d).toInt()
        val h = (110 * d).toInt()
        val bitmap = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        canvas.drawColor(android.graphics.Color.parseColor("#D9CFC0"))
        val parent = FrameLayout(ctx)
        val view = Widgets.views(ctx, content).apply(ctx, parent)
        view.measure(
            View.MeasureSpec.makeMeasureSpec(w, View.MeasureSpec.EXACTLY),
            View.MeasureSpec.makeMeasureSpec(h, View.MeasureSpec.EXACTLY),
        )
        view.layout(0, 0, w, h)
        view.draw(canvas)
        FileOutputStream(File(output, "$name.png")).use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }

    /**
     * The card has to fit a 4x2 cell, about 110dp tall on a phone's home screen, with the tallest wording it can hold
     * (a lira amount with a long number, and an overdue line). RemoteViews cannot shrink text to fit, so this is measured.
     */
    @Test fun theCardFitsAFourByTwoCell() {
        val ctx = ApplicationProvider.getApplicationContext<Context>()
        val d = ctx.resources.displayMetrics.density
        val w = (250 * d).toInt()
        val h = (110 * d).toInt()
        val tall = LedgerData(
            listOf(Person("p2", "مكتبة الفلاح")),
            listOf(Entry("e1", "p2", Cur.LBP, 47_000_000, -1, "2026-11-20", "", "2026-12-07")),
        )
        val parent = FrameLayout(ctx)
        val view = Widgets.views(ctx, WidgetLogic.content(tall, today, now, lastCheck)).apply(ctx, parent)
        view.measure(
            View.MeasureSpec.makeMeasureSpec(w, View.MeasureSpec.EXACTLY),
            View.MeasureSpec.makeMeasureSpec(h, View.MeasureSpec.EXACTLY),
        )
        view.layout(0, 0, w, h)
        val line = view.findViewById<android.widget.TextView>(R.id.widget_line)
        val amount = view.findViewById<android.widget.TextView>(R.id.widget_amount)
        val footer = view.findViewById<android.widget.TextView>(R.id.widget_status)
        val slack = (4 * d).toInt()
        org.junit.Assert.assertTrue("the footer keeps clear of the card edge: ${footer.bottom} <= ${h - slack}", footer.bottom <= h - slack)
        org.junit.Assert.assertTrue("the amount sits above the footer", amount.bottom <= footer.top)
        org.junit.Assert.assertTrue("the due line sits above the amount", line.bottom <= amount.top)
    }

    @Test fun widgetWithADebtDueToday() {
        shoot("160-widget", WidgetLogic.content(data, today, now, lastCheck))
    }

    @Test fun widgetWithNothingDue() {
        shoot("161-widget-empty", WidgetLogic.content(LedgerData(), today, now, 0L))
    }

    /** The same card in the phone's dark mode, which the widget follows (the app's own switch cannot reach it). */
    @Test fun widgetWithLiraAndOverdue() {
        val d = LedgerData(
            listOf(Person("p2", "سارة")),
            listOf(Entry("e1", "p2", Cur.LBP, 3_500_000, -1, "2026-11-20", "", "2026-12-07")),
        )
        shoot("162-widget-overdue-lira", WidgetLogic.content(d, today, now, lastCheck))
    }
}

/** The widget in dark mode. Its colours come from values-night, since a widget cannot read the app's own switch. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [36], qualifiers = "w411dp-h891dp-night-xxhdpi")
class WidgetScreensDarkTest {
    private val output: File
        get() = File(System.getProperty("screens.dir") ?: "build/outputs/screens").apply { mkdirs() }

    @Test fun widgetInDark() {
        val ctx = ApplicationProvider.getApplicationContext<Context>()
        val today = LocalDate.of(2026, 12, 9)
        val data = LedgerData(
            listOf(Person("p1", "أحمد")),
            listOf(Entry("e1", "p1", Cur.USD, 5000, 1, "2026-12-01", "", "2026-12-09", dueTm = "18:30")),
        )
        val content = WidgetLogic.content(
            data, today, LocalDateTime.of(2026, 12, 9, 9, 0),
            LocalDateTime.of(2026, 12, 9, 8, 47).atZone(ZoneId.systemDefault()).toInstant().toEpochMilli(),
        )
        val d = ctx.resources.displayMetrics.density
        val w = (250 * d).toInt()
        val h = (110 * d).toInt()
        val bitmap = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        canvas.drawColor(android.graphics.Color.parseColor("#2A2622"))
        val parent = FrameLayout(ctx)
        val view = Widgets.views(ctx, content).apply(ctx, parent)
        view.measure(
            View.MeasureSpec.makeMeasureSpec(w, View.MeasureSpec.EXACTLY),
            View.MeasureSpec.makeMeasureSpec(h, View.MeasureSpec.EXACTLY),
        )
        view.layout(0, 0, w, h)
        view.draw(canvas)
        FileOutputStream(File(output, "163-widget-dark.png")).use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }
}
