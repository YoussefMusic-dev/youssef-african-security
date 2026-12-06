package com.african.security.export

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.print.PrintAttributes
import android.print.PrintManager
import com.african.security.core.Align2
import com.african.security.core.DrawOp
import com.african.security.core.ReportLayout
import com.african.security.core.ReportPage
import com.african.security.core.ReportSpec
import com.african.security.core.TextMeasure
import java.io.File
import java.io.FileOutputStream

/** قياس النص على أندرويد بنفس خطوط النظام (تشكيل عربي صحيح). */
class PaintMeasure : TextMeasure {

    private val paints = HashMap<String, Paint>()

    private fun paint(sizePx: Float, bold: Boolean): Paint {
        val key = sizePx.toString() + if (bold) "b" else "n"
        return paints.getOrPut(key) {
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                textSize = sizePx
                typeface = if (bold) Typeface.DEFAULT_BOLD else Typeface.DEFAULT
            }
        }
    }

    override fun width(text: String, sizePx: Float, bold: Boolean): Float =
        paint(sizePx, bold).measureText(text)

    override fun wrap(text: String, sizePx: Float, bold: Boolean, maxWidth: Float): List<String> {
        if (maxWidth <= 0f) return listOf(text)
        val p = paint(sizePx, bold)
        if (p.measureText(text) <= maxWidth) return listOf(text)
        val out = ArrayList<String>()
        var remaining = text
        val measured = FloatArray(1)
        var guard = 0
        while (remaining.isNotEmpty() && guard < 200) {
            val count = p.breakText(remaining, true, maxWidth, measured)
            if (count <= 0) break
            out.add(remaining.substring(0, count))
            remaining = remaining.substring(count).trimStart()
            guard++
        }
        return if (out.isEmpty()) listOf(text) else out
    }
}

/** يحوّل عدة أقسام تقارير إلى صفحات مرقّمة ترقيمًا متصلًا. */
object ReportPages {

    fun build(
        specs: List<ReportSpec>,
        measure: TextMeasure,
        pageWidth: Float = ReportLayout.PAGE_W,
        pageHeight: Float = ReportLayout.PAGE_H
    ): List<ReportPage> {
        if (specs.isEmpty()) return emptyList()
        val counts = specs.map { ReportLayout.layout(it, measure, pageWidth, pageHeight).size }
        val total = counts.sum()
        val out = ArrayList<ReportPage>()
        var offset = 0
        specs.forEachIndexed { index, spec ->
            out.addAll(ReportLayout.layout(spec, measure, pageWidth, pageHeight, offset, total))
            offset += counts[index]
        }
        return out
    }
}

/** يرسم صفحات التقرير على Canvas (PDF أو معاينة الطباعة). */
class PageRenderer(private val logo: Bitmap?) {

    private val fill = Paint(Paint.ANTI_ALIAS_FLAG)
    private val line = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE }
    private val textPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val imagePaint = Paint(Paint.FILTER_BITMAP_FLAG or Paint.ANTI_ALIAS_FLAG)

    fun draw(canvas: Canvas, page: ReportPage) {
        canvas.drawColor(Color.WHITE)
        for (op in page.ops) {
            when (op) {
                is DrawOp.Rect -> {
                    op.fill?.let { color ->
                        fill.color = color
                        canvas.drawRect(op.x, op.y, op.x + op.w, op.y + op.h, fill)
                    }
                    op.stroke?.let { color ->
                        line.color = color
                        line.strokeWidth = op.strokeWidth
                        canvas.drawRect(op.x, op.y, op.x + op.w, op.y + op.h, line)
                    }
                }

                is DrawOp.Line -> {
                    line.color = op.color
                    line.strokeWidth = op.strokeWidth
                    canvas.drawLine(op.x1, op.y1, op.x2, op.y2, line)
                }

                is DrawOp.Text -> {
                    if (op.text.isEmpty()) continue
                    textPaint.color = op.color
                    textPaint.textSize = op.sizePx
                    textPaint.typeface = if (op.bold) Typeface.DEFAULT_BOLD else Typeface.DEFAULT
                    val width = textPaint.measureText(op.text)
                    val x = when (op.align) {
                        Align2.START -> op.x + op.boxWidth - width
                        Align2.CENTER -> op.x + (op.boxWidth - width) / 2f
                        Align2.END -> op.x
                    }
                    canvas.drawText(op.text, x, op.y, textPaint)
                }

                is DrawOp.Logo -> drawLogo(canvas, op)
            }
        }
    }

    private fun drawLogo(canvas: Canvas, op: DrawOp.Logo) {
        val bitmap = logo ?: return
        if (bitmap.width <= 0 || bitmap.height <= 0) return
        val side = op.size
        val ratio = bitmap.width.toFloat() / bitmap.height.toFloat()
        val w = if (ratio >= 1f) side else side * ratio
        val h = if (ratio >= 1f) side / ratio else side
        val left = op.x + (side - w) / 2f
        val top = op.y + (side - h) / 2f
        canvas.drawBitmap(bitmap, null, RectF(left, top, left + w, top + h), imagePaint)
    }
}

/** توليد PDF محليًا على الجهاز. */
object PdfExport {

    fun write(pages: List<ReportPage>, logo: Bitmap?, file: File): File {
        val document = PdfDocument()
        val renderer = PageRenderer(logo)
        pages.forEachIndexed { index, page ->
            val info = PdfDocument.PageInfo.Builder(
                ReportLayout.PAGE_W.toInt(),
                ReportLayout.PAGE_H.toInt(),
                index + 1
            ).create()
            val pdfPage = document.startPage(info)
            renderer.draw(pdfPage.canvas, page)
            document.finishPage(pdfPage)
        }
        FileOutputStream(file).use { out -> document.writeTo(out) }
        document.close()
        return file
    }

    /** طباعة عبر نظام أندرويد، مع معاينة كاملة قبل الطباعة. */
    fun print(context: Context, pages: List<ReportPage>, logo: Bitmap?, jobName: String) {
        val manager = context.getSystemService(Context.PRINT_SERVICE) as PrintManager
        val attributes = PrintAttributes.Builder()
            .setMediaSize(PrintAttributes.MediaSize.ISO_A4)
            .setMinMargins(PrintAttributes.Margins.NO_MARGINS)
            .setColorMode(PrintAttributes.COLOR_MODE_COLOR)
            .build()
        manager.print(jobName, ReportPrintAdapter(pages, logo, jobName), attributes)
    }
}
