package com.african.security.core

import kotlin.math.max
import kotlin.math.min

/** اتجاه النص داخل التقرير: START = اليمين في العربية. */
enum class Align2 { START, CENTER, END }

/** قياس النص: ينفّذه أندرويد بـ Paint، ويُنفّذ في الاختبارات بمقياس ثابت. */
interface TextMeasure {
    fun width(text: String, sizePx: Float, bold: Boolean): Float
    fun wrap(text: String, sizePx: Float, bold: Boolean, maxWidth: Float): List<String>
}

sealed interface DrawOp {
    data class Text(
        val x: Float,
        val y: Float,
        val boxWidth: Float,
        val text: String,
        val sizePx: Float,
        val bold: Boolean,
        val color: Int,
        val align: Align2
    ) : DrawOp

    data class Line(
        val x1: Float,
        val y1: Float,
        val x2: Float,
        val y2: Float,
        val strokeWidth: Float,
        val color: Int
    ) : DrawOp

    data class Rect(
        val x: Float,
        val y: Float,
        val w: Float,
        val h: Float,
        val fill: Int?,
        val stroke: Int? = null,
        val strokeWidth: Float = 0f
    ) : DrawOp

    /** موضع مربع شعار الشركة (يُرسم بنسبة أبعاده الأصلية داخل المربع). */
    data class Logo(val x: Float, val y: Float, val size: Float) : DrawOp
}

data class ReportPage(val index: Int, val ops: List<DrawOp>)

data class ReportColumn(
    val header: String,
    val weight: Float,
    val align: Align2 = Align2.START
)

data class ReportSpec(
    val companyName: String,
    val title: String,
    val subtitle: String?,
    val generatedAt: String,
    val totalRecords: Int,
    val columns: List<ReportColumn>,
    val rows: List<List<String>>,
    val ownerName: String,
    val footerNote: String = ""
)

/**
 * محرّك تخطيط التقارير: ينتج أوامر رسم بصفحات A4.
 * يُستخدم نفسه للطباعة وللـ PDF حتى يخرج المستند متطابقًا في الحالتين.
 */
object ReportLayout {

    const val PAGE_W = 595f
    const val PAGE_H = 842f
    const val MARGIN = 28f
    const val HEADER_H = 84f
    const val FOOTER_H = 40f
    const val HEAD_ROW_H = 26f
    const val ROW_H = 21f
    const val LOGO_SIZE = 56f
    const val CELL_PAD = 4f

    const val NAVY = 0xFF0B1F3A.toInt()
    const val GOLD = 0xFFC9A227.toInt()
    const val WHITE = 0xFFFFFFFF.toInt()
    const val TEXT = 0xFF1A1A1A.toInt()
    const val HEAD_FILL = 0xFFE9EDF3.toInt()
    const val ALT_FILL = 0xFFF7F8FA.toInt()
    const val GRID = 0xFFD3DAE3.toInt()
    const val MUTED = 0xFF5A6675.toInt()

    fun layout(
        spec: ReportSpec,
        measure: TextMeasure,
        pageWidth: Float = PAGE_W,
        pageHeight: Float = PAGE_H,
        pageOffset: Int = 0,
        totalPages: Int = -1
    ): List<ReportPage> {
        val contentW = pageWidth - MARGIN * 2
        val tableTop = MARGIN + HEADER_H + 10f
        val footerTop = pageHeight - MARGIN - FOOTER_H
        val usable = footerTop - tableTop - HEAD_ROW_H
        val rowsPerPage = max(1, (usable / ROW_H).toInt())
        val pagesTotal = max(1, (spec.rows.size + rowsPerPage - 1) / rowsPerPage)
        val widths = columnWidths(spec.columns, contentW)

        val pages = ArrayList<ReportPage>(pagesTotal)
        for (p in 0 until pagesTotal) {
            val ops = ArrayList<DrawOp>(64)
            addHeader(ops, spec, measure, pageWidth, pageHeight)
            addTableHeader(ops, spec, measure, widths, tableTop, pageWidth)
            val from = p * rowsPerPage
            val to = min(spec.rows.size, from + rowsPerPage)
            var y = tableTop + HEAD_ROW_H
            for (r in from until to) {
                addRow(ops, spec, measure, widths, y, r - from, pageWidth, spec.rows[r])
                y += ROW_H
            }
            val tableBottom = y
            ops.add(DrawOp.Line(MARGIN, tableBottom, pageWidth - MARGIN, tableBottom, 0.8f, GRID))
            val globalPage = pageOffset + p + 1
            val globalTotal = if (totalPages > 0) totalPages else pagesTotal
            addFooter(ops, spec, measure, pageWidth, pageHeight, globalPage, globalTotal)
            pages.add(ReportPage(globalPage, ops))
        }
        return pages
    }

    private fun columnWidths(columns: List<ReportColumn>, contentW: Float): FloatArray {
        val totalWeight = columns.sumOf { it.weight.toDouble() }.toFloat().let { if (it <= 0f) 1f else it }
        val widths = FloatArray(columns.size)
        for (i in columns.indices) {
            widths[i] = contentW * (columns[i].weight / totalWeight)
        }
        return widths
    }

    private fun addHeader(
        ops: MutableList<DrawOp>,
        spec: ReportSpec,
        measure: TextMeasure,
        pageWidth: Float,
        pageHeight: Float
    ) {
        ops.add(DrawOp.Rect(MARGIN, MARGIN, pageWidth - MARGIN * 2, HEADER_H, NAVY))
        ops.add(DrawOp.Rect(MARGIN, MARGIN + HEADER_H, pageWidth - MARGIN * 2, 3f, GOLD))

        // الشعار على اليمين (بداية السطر في العربية)، والنص إلى يساره
        val logoX = pageWidth - MARGIN - 10f - LOGO_SIZE
        val logoY = MARGIN + (HEADER_H - LOGO_SIZE) / 2f
        ops.add(DrawOp.Logo(logoX, logoY, LOGO_SIZE))

        val textRightEdge = logoX - 14f
        val textLeftEdge = MARGIN + 12f
        val textWidth = textRightEdge - textLeftEdge
        if (textWidth <= 10f) return

        ops.add(
            DrawOp.Text(
                x = textLeftEdge, y = MARGIN + 16f, boxWidth = textWidth,
                text = spec.companyName, sizePx = 15f, bold = true, color = WHITE, align = Align2.START
            )
        )
        ops.add(
            DrawOp.Text(
                x = textLeftEdge, y = MARGIN + 38f, boxWidth = textWidth,
                text = spec.title, sizePx = 13f, bold = true, color = GOLD, align = Align2.START
            )
        )
        val line3 = buildString {
            if (!spec.subtitle.isNullOrBlank()) append(spec.subtitle).append("   ")
            append(spec.generatedAt)
        }
        ops.add(
            DrawOp.Text(
                x = textLeftEdge, y = MARGIN + 58f, boxWidth = textWidth,
                text = line3, sizePx = 9f, bold = false, color = WHITE, align = Align2.START
            )
        )
        ops.add(
            DrawOp.Text(
                x = textLeftEdge, y = MARGIN + 70f, boxWidth = textWidth,
                text = "إجمالي السجلات: ${spec.totalRecords}", sizePx = 9f, bold = false,
                color = GOLD, align = Align2.START
            )
        )
    }

    private fun addTableHeader(
        ops: MutableList<DrawOp>,
        spec: ReportSpec,
        measure: TextMeasure,
        widths: FloatArray,
        top: Float,
        pageWidth: Float
    ) {
        ops.add(DrawOp.Rect(MARGIN, top, pageWidth - MARGIN * 2, HEAD_ROW_H, HEAD_FILL))
        var right = pageWidth - MARGIN
        for (i in spec.columns.indices) {
            val w = widths[i]
            val x = right - w
            val text = fitText(spec.columns[i].header, 9.5f, true, w - CELL_PAD * 2, measure)
            ops.add(
                DrawOp.Text(
                    x = x + CELL_PAD, y = top + 17f, boxWidth = w - CELL_PAD * 2,
                    text = text, sizePx = 9.5f, bold = true, color = NAVY, align = Align2.CENTER
                )
            )
            if (i > 0) ops.add(DrawOp.Line(x, top, x, top + HEAD_ROW_H, 0.6f, GRID))
            right = x
        }
        ops.add(DrawOp.Line(MARGIN, top + HEAD_ROW_H, pageWidth - MARGIN, top + HEAD_ROW_H, 0.8f, NAVY))
    }

    private fun addRow(
        ops: MutableList<DrawOp>,
        spec: ReportSpec,
        measure: TextMeasure,
        widths: FloatArray,
        top: Float,
        rowIndex: Int,
        pageWidth: Float,
        row: List<String>
    ) {
        if (rowIndex % 2 == 1) {
            ops.add(DrawOp.Rect(MARGIN, top, pageWidth - MARGIN * 2, ROW_H, ALT_FILL))
        }
        var right = pageWidth - MARGIN
        for (i in spec.columns.indices) {
            val w = widths[i]
            val x = right - w
            val raw = row.getOrElse(i) { "" }
            val text = fitText(raw, 9f, false, w - CELL_PAD * 2, measure)
            ops.add(
                DrawOp.Text(
                    x = x + CELL_PAD, y = top + 15f, boxWidth = w - CELL_PAD * 2,
                    text = text, sizePx = 9f, bold = false, color = TEXT, align = spec.columns[i].align
                )
            )
            if (i > 0) ops.add(DrawOp.Line(x, top, x, top + ROW_H, 0.4f, GRID))
            right = x
        }
        ops.add(DrawOp.Line(MARGIN, top + ROW_H, pageWidth - MARGIN, top + ROW_H, 0.4f, GRID))
    }

    private fun addFooter(
        ops: MutableList<DrawOp>,
        spec: ReportSpec,
        measure: TextMeasure,
        pageWidth: Float,
        pageHeight: Float,
        pageNumber: Int,
        pagesTotal: Int
    ) {
        val y = pageHeight - MARGIN - FOOTER_H
        ops.add(DrawOp.Line(MARGIN, y, pageWidth - MARGIN, y, 0.8f, GOLD))
        val third = (pageWidth - MARGIN * 2) / 3f
        ops.add(
            DrawOp.Text(
                x = MARGIN, y = y + 16f, boxWidth = third,
                text = spec.companyName, sizePx = 8.5f, bold = false, color = MUTED, align = Align2.START
            )
        )
        ops.add(
            DrawOp.Text(
                x = MARGIN + third, y = y + 16f, boxWidth = third,
                text = "صفحة $pageNumber من $pagesTotal", sizePx = 8.5f, bold = true, color = NAVY, align = Align2.CENTER
            )
        )
        ops.add(
            DrawOp.Text(
                x = MARGIN + third * 2, y = y + 16f, boxWidth = third,
                text = spec.ownerName, sizePx = 8.5f, bold = false, color = MUTED, align = Align2.END
            )
        )
        if (spec.footerNote.isNotBlank()) {
            ops.add(
                DrawOp.Text(
                    x = MARGIN, y = y + 30f, boxWidth = pageWidth - MARGIN * 2,
                    text = spec.footerNote, sizePx = 8f, bold = false, color = MUTED, align = Align2.CENTER
                )
            )
        }
    }

    /** يقصّ النص ليدخل في عرض الخلية، مع "…" عند الحاجة. */
    fun fitText(text: String, sizePx: Float, bold: Boolean, maxWidth: Float, measure: TextMeasure): String {
        if (text.isEmpty() || maxWidth <= 0f) return text
        if (measure.width(text, sizePx, bold) <= maxWidth) return text
        val lines = measure.wrap(text, sizePx, bold, maxWidth)
        val first = lines.firstOrNull().orEmpty()
        var candidate = first
        while (candidate.isNotEmpty() && measure.width(candidate + "…", sizePx, bold) > maxWidth) {
            candidate = candidate.dropLast(1)
        }
        return if (candidate.isEmpty()) "" else candidate.trimEnd() + "…"
    }
}
