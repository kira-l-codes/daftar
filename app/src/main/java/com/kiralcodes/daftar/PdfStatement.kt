package com.kiralcodes.daftar

import android.graphics.Paint
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import java.io.OutputStream
import java.time.LocalDate

/**
 * A one-person account statement as a PDF: for each currency, every entry oldest first
 * with the running balance after it, and the final balance. No libraries, just PdfDocument.
 */
object PdfStatement {
    private const val W = 595 // A4, 72 dpi
    private const val H = 842
    private const val M = 42f
    private const val ROW = 21f

    private fun paint(color: Long, size: Float, bold: Boolean = false, align: Paint.Align = Paint.Align.RIGHT): Paint =
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
            this.color = color.toInt()
            textSize = size
            textAlign = align
            if (bold) typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }

    fun write(out: OutputStream, person: Person, data: LedgerData, today: LocalDate) {
        val ink = paint(0xFF1F1C18, 11f)
        val muted = paint(0xFF7A7367, 10f)
        val green = paint(0xFF246345, 11f, bold = true, align = Paint.Align.LEFT)
        val red = paint(0xFF9E382B, 11f, bold = true, align = Paint.Align.LEFT)
        val runPaint = paint(0xFF7A7367, 11f, align = Paint.Align.LEFT)
        val title = paint(0xFF1F1C18, 20f, bold = true)
        val head = paint(0xFF1F1C18, 14f, bold = true)

        val doc = PdfDocument()
        var pageNum = 1
        var page = doc.startPage(PdfDocument.PageInfo.Builder(W, H, pageNum).create())
        var canvas = page.canvas
        var y = M + 16f

        fun finishPage() {
            doc.finishPage(page)
            pageNum++
            page = doc.startPage(PdfDocument.PageInfo.Builder(W, H, pageNum).create())
            canvas = page.canvas
            y = M
        }
        fun ensure(need: Float) {
            if (y + need > H - M) finishPage()
        }

        canvas.drawText("كشف حساب: " + person.name, W - M, y, title)
        y += 20f
        canvas.drawText(today.toString() + " · دفتر", W - M, y, muted)
        y += 26f

        for (cur in Cur.entries) {
            val rows = Ledger.statementRows(data.entries, person.id, cur)
            if (rows.isEmpty()) continue
            ensure(ROW * 2)
            canvas.drawText(if (cur == Cur.USD) "الدولار الأمريكي ($)" else "الليرة اللبنانية (ل.ل)", W - M, y, head)
            y += ROW + 2f
            for (r in rows) {
                ensure(ROW)
                val label = r.d + (if (r.n.isNotEmpty()) "  " + r.n else "") + (if (r.due.isNotEmpty()) "  (استحقاق " + r.due + (if (r.dueTm.isNotEmpty()) " " + r.dueTm else "") + ")" else "")
                canvas.drawText(label, W - M, y, ink)
                val signed = (if (r.s > 0) "+" else "-") + Ledger.money(r.a, cur)
                canvas.drawText(signed, M + 118f, y, if (r.s > 0) green else red)
                canvas.drawText(Ledger.money(Math.abs(r.run), cur) + if (r.run > 0) " لي" else if (r.run < 0) " له" else "", M, y, runPaint)
                y += ROW
            }
            val b = Ledger.balance(data.entries, person.id, cur)
            ensure(ROW * 1.5f)
            val balText = when {
                b == 0L -> "الرصيد: صفر (مسدّد)"
                b > 0 -> "الرصيد: لي عنده " + Ledger.money(b, cur)
                else -> "الرصيد: له عندي " + Ledger.money(-b, cur)
            }
            canvas.drawText(balText, W - M, y, head)
            y += ROW * 1.6f
        }

        doc.finishPage(page)
        doc.writeTo(out)
        doc.close()
    }
}
