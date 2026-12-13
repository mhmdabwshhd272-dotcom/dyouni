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
        try { Typeface.createFromAsset(context.assets, "fonts/NotoNaskhArabic-Regular.ttf") }
        catch (e: Exception) { Typeface.DEFAULT }
    }
    private val arabicBold: Typeface by lazy { Typeface.create(arabicRegular, Typeface.BOLD) }

    fun fileFor(type: ReportType): File {
        val dir = File(context.filesDir, "reports").apply { mkdirs() }
        val ts = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.ENGLISH).format(Date())
        return File(dir, "report_${type.name}_$ts.pdf")
    }

    fun generate(data: ReportData): File {
        val target = fileFor(ReportType.ALL_CUSTOMERS)
        val pageWidth = 595 // A4 width at 72 DPI
        val pageHeight = 842 // A4 height at 72 DPI
        val document = PdfDocument()
        try {
            val pageInfo = PdfDocument.PageInfo.Builder(pageWidth, pageHeight, 1).create()
            val page = document.startPage(pageInfo)
            render(page.canvas, data, pageWidth.toFloat(), pageHeight.toFloat())
            document.finishPage(page)
            target.outputStream().use { document.writeTo(it) }
        } finally {
            document.close()
        }
        return target
    }

    private fun render(canvas: Canvas, data: ReportData, width: Float, height: Float) {
        val margin = 40f
        val contentWidth = width - (margin * 2)
        var y = margin

        val titlePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            textSize = 20f
            color = Color.BLACK
            typeface = arabicBold
        }
        val subPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            textSize = 12f
            color = Color.DARKGRAY
            typeface = arabicRegular
        }
        val bodyPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            textSize = 11f
            color = Color.BLACK
            typeface = arabicRegular
        }
        val headerPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            textSize = 12f
            color = Color.WHITE
            typeface = arabicBold
        }

        y += drawText(canvas, ReceiptService.BUSINESS_NAME, titlePaint, contentWidth, margin, y, Layout.Alignment.ALIGN_CENTER) + 4f
        y += drawText(canvas, data.title, titlePaint, contentWidth, margin, y, Layout.Alignment.ALIGN_CENTER) + 4f
        y += drawText(canvas, data.subtitle, subPaint, contentWidth, margin, y, Layout.Alignment.ALIGN_CENTER) + 12f

        val linePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.BLACK; strokeWidth = 1f }
        canvas.drawLine(margin, y, width - margin, y, linePaint)
        y += 12f

        if (data.summaryLabels.isNotEmpty()) {
            val sumPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply { textSize = 12f; color = Color.BLACK; typeface = arabicBold }
            data.summaryLabels.forEach { (label, value) ->
                y += drawText(canvas, "$label: $value", sumPaint, contentWidth, margin, y, Layout.Alignment.ALIGN_NORMAL) + 4f
            }
            y += 8f
            canvas.drawLine(margin, y, width - margin, y, linePaint)
            y += 12f
        }

        val colWidth = contentWidth / 4f
        val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.DKGRAY }
        canvas.drawRect(margin, y, width - margin, y + 24f, bgPaint)

        val headerY = y + 5f
        for (i in data.headers.indices) {
            val colX = width - margin - ((i + 1) * colWidth)
            drawText(canvas, data.headers[i], headerPaint, colWidth - 8f, colX + 4f, headerY, Layout.Alignment.ALIGN_CENTER)
        }
        y += 28f

        val rowBgEven = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#F5F5F5") }
        for ((index, row) in data.rows.withIndex()) {
            if (y > height - 60f) break
            if (index % 2 == 0) {
                canvas.drawRect(margin, y - 2f, width - margin, y + 20f, rowBgEven)
            }
            val cols = listOf(row.col1, row.col2, row.col3, row.col4)
            for (i in cols.indices) {
                val colX = width - margin - ((i + 1) * colWidth)
                drawText(canvas, cols[i], bodyPaint, colWidth - 8f, colX + 4f, y, Layout.Alignment.ALIGN_CENTER)
            }
            y += 22f
            canvas.drawLine(margin, y - 2f, width - margin, y - 2f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.LIGHTGRAY; strokeWidth = 0.5f })
        }
    }

    private fun drawText(canvas: Canvas, text: String, paint: TextPaint, width: Float, x: Float, y: Float, align: Layout.Alignment): Float {
        val layout = StaticLayout.Builder.obtain(text, 0, text.length, paint, width.toInt())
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
