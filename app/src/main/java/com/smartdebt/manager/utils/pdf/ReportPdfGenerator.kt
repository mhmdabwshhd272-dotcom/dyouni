package com.smartdebt.manager.utils.pdf

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.text.Layout
import android.text.StaticLayout
import android.text.TextDirectionHeuristics
import android.text.TextPaint
import dagger.hilt.android.qualifiers.ApplicationContext
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import javax.inject.Inject
import javax.inject.Singleton

enum class ReportType(val title: String) {
    ALL_CUSTOMERS("تقرير جميع العملاء"),
    CUSTOMER_STATEMENT("كشف حساب عميل"),
    PAYMENTS("تقرير المدفوعات"),
    DEBTS("تقرير الديون الجديدة"),
    OVERDUE("تقرير الديون المتأخرة")
}

data class ReportRow(
    val col1: String,
    val col2: String,
    val col3: String,
    val col4: String
)

data class ReportData(
    val title: String,
    val subtitle: String,
    val headers: List<String>,
    val rows: List<ReportRow>,
    val summaryLabels: List<Pair<String, String>>
)

@Singleton
class ReportPdfGenerator @Inject constructor(
    @ApplicationContext private val context: Context
) {
    private val arabicRegular: Typeface by lazy {
        try {
            Typeface.createFromAsset(context.assets, "fonts/NotoNaskhArabic-Regular.ttf")
        } catch (e: Exception) {
            Typeface.DEFAULT
        }
    }
    private val arabicBold: Typeface by lazy { Typeface.create(arabicRegular, Typeface.BOLD) }

    private val pageWidth = 595
    private val pageHeight = 842
    private val margin = 40f
    private val rowHeight = 22f

    fun fileFor(type: ReportType): File {
        val dir = File(context.filesDir, "reports").apply { mkdirs() }
        val ts = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.ENGLISH).format(Date())
        return File(dir, "report_${type.name}_$ts.pdf")
    }

    fun generate(type: ReportType, data: ReportData): File {
        val target = fileFor(type)
        val document = PdfDocument()
        try {
            var pageNumber = 1
            var page = document.startPage(pageInfo(pageNumber))
            var canvas = page.canvas
            var y = drawPageHeader(canvas, data, showSummary = true)
            y = drawTableHeader(canvas, data, y)

            val limit = pageHeight - margin - 22f
            data.rows.forEachIndexed { index, row ->
                if (y + rowHeight > limit) {
                    drawFooter(canvas, pageNumber)
                    document.finishPage(page)
                    pageNumber++
                    page = document.startPage(pageInfo(pageNumber))
                    canvas = page.canvas
                    y = drawPageHeader(canvas, data, showSummary = false)
                    y = drawTableHeader(canvas, data, y)
                }
                drawRow(canvas, data, row, index % 2 == 0, y)
                y += rowHeight
            }
            drawFooter(canvas, pageNumber)
            document.finishPage(page)
            target.outputStream().use { document.writeTo(it) }
        } finally {
            document.close()
        }
        return target
    }

    private fun pageInfo(pageNumber: Int) =
        PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageNumber).create()

    private fun drawPageHeader(canvas: Canvas, data: ReportData, showSummary: Boolean): Float {
        val contentWidth = pageWidth - margin * 2
        var y = margin

        y += text(canvas, ReceiptService.BUSINESS_NAME, paint(15f, bold = true), contentWidth, margin, y, Layout.Alignment.ALIGN_CENTER) + 6f
        y += text(canvas, data.title, paint(20f, bold = true), contentWidth, margin, y, Layout.Alignment.ALIGN_CENTER) + 4f
        y += text(canvas, data.subtitle, paint(11f), contentWidth, margin, y, Layout.Alignment.ALIGN_CENTER) + 12f

        canvas.drawLine(margin, y, pageWidth - margin, y, linePaint())
        y += 12f

        if (showSummary && data.summaryLabels.isNotEmpty()) {
            val summaryPaint = paint(12f, bold = true)
            data.summaryLabels.forEach { (label, value) ->
                y += text(canvas, "$label: $value", summaryPaint, contentWidth, margin, y, Layout.Alignment.ALIGN_NORMAL) + 4f
            }
            y += 6f
            canvas.drawLine(margin, y, pageWidth - margin, y, linePaint())
            y += 12f
        }
        return y
    }

    private fun drawTableHeader(canvas: Canvas, data: ReportData, startY: Float): Float {
        val contentWidth = pageWidth - margin * 2
        canvas.drawRect(
            margin,
            startY,
            pageWidth - margin,
            startY + 24f,
            Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.rgb(0, 108, 76) }
        )
        val colWidth = contentWidth / 4f
        val headerPaint = paint(11f, bold = true, color = Color.WHITE)
        data.headers.take(4).forEachIndexed { i, header ->
            val colX = pageWidth - margin - ((i + 1) * colWidth)
            text(canvas, header, headerPaint, colWidth - 8f, colX + 4f, startY + 6f, Layout.Alignment.ALIGN_CENTER)
        }
        return startY + 28f
    }

    private fun drawRow(canvas: Canvas, data: ReportData, row: ReportRow, even: Boolean, y: Float) {
        val contentWidth = pageWidth - margin * 2
        val colWidth = contentWidth / 4f
        if (even) {
            canvas.drawRect(
                margin, y - 2f, pageWidth - margin, y + rowHeight - 2f,
                Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.rgb(245, 245, 245) }
            )
        }
        val bodyPaint = paint(10.5f)
        val cols = listOf(row.col1, row.col2, row.col3, row.col4)
        cols.forEachIndexed { i, value ->
            val colX = pageWidth - margin - ((i + 1) * colWidth)
            text(canvas, value, bodyPaint, colWidth - 8f, colX + 4f, y, Layout.Alignment.ALIGN_CENTER)
        }
        canvas.drawLine(
            margin, y + rowHeight - 2f, pageWidth - margin, y + rowHeight - 2f,
            Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.LTGRAY; strokeWidth = 0.5f }
        )
    }

    private fun drawFooter(canvas: Canvas, pageNumber: Int) {
        val y = pageHeight - margin
        canvas.drawLine(margin, y - 16f, pageWidth - margin, y - 16f, linePaint())
        val stamp = SimpleDateFormat("yyyy/MM/dd HH:mm", Locale.ENGLISH).format(Date())
        text(
            canvas,
            "صفحة $pageNumber  •  $stamp",
            paint(9f, color = Color.GRAY),
            pageWidth - margin * 2,
            margin,
            y - 10f,
            Layout.Alignment.ALIGN_CENTER
        )
    }

    private fun paint(size: Float, bold: Boolean = false, color: Int = Color.BLACK) =
        TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            textSize = size
            this.color = color
            typeface = if (bold) arabicBold else arabicRegular
        }

    private fun linePaint() = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.DKGRAY
        strokeWidth = 0.8f
    }

    private fun text(
        canvas: Canvas,
        value: String,
        paint: TextPaint,
        width: Float,
        x: Float,
        y: Float,
        align: Layout.Alignment
    ): Float {
        val layout = StaticLayout.Builder.obtain(value, 0, value.length, paint, width.toInt())
            .setAlignment(align)
            .setTextDirection(TextDirectionHeuristics.RTL)
            .setIncludePad(false)
            .build()
        canvas.save()
        canvas.translate(x, y)
        layout.draw(canvas)
        canvas.restore()
        return layout.height.toFloat()
    }
}
