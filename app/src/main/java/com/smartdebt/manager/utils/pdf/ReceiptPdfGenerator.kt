package com.smartdebt.manager.utils.pdf

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.text.Layout
import android.text.StaticLayout
import android.text.TextDirectionHeuristics
import android.text.TextPaint
import com.google.zxing.BarcodeFormat
import com.google.zxing.EncodeHintType
import com.google.zxing.qrcode.QRCodeWriter
import com.smartdebt.manager.data.local.entities.PaymentMethod
import com.smartdebt.manager.data.local.entities.TransactionType
import dagger.hilt.android.qualifiers.ApplicationContext
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import javax.inject.Inject
import javax.inject.Singleton

enum class ReceiptFormat(val suffix: String, val pageWidth: Int, val fixedHeight: Int?) {
    A4("A4", 595, 842),
    THERMAL_80MM("80mm", 227, null)
}

data class ReceiptData(
    val businessName: String,
    val receiptNumber: String,
    val customerName: String,
    val customerPhone: String,
    val type: TransactionType,
    val amountIqd: Long,
    val previousBalance: Long,
    val newBalance: Long,
    val date: Long,
    val paymentMethod: PaymentMethod?,
    val description: String
)

@Singleton
class ReceiptPdfGenerator @Inject constructor(
    @ApplicationContext private val context: Context
) {

    private val arabicRegular: Typeface by lazy {
        loadFont("fonts/NotoNaskhArabic-Regular.ttf")
    }

    private val arabicBold: Typeface by lazy {
        Typeface.create(arabicRegular, Typeface.BOLD)
    }

    private fun loadFont(asset: String): Typeface = try {
        Typeface.createFromAsset(context.assets, asset)
    } catch (e: Exception) {
        Typeface.DEFAULT
    }

    fun fileFor(receiptNumber: String, format: ReceiptFormat): File {
        val dir = File(context.filesDir, "receipts").apply { mkdirs() }
        return File(dir, "${receiptNumber}_${format.suffix}.pdf")
    }

    fun generate(data: ReceiptData, format: ReceiptFormat): File {
        val target = fileFor(data.receiptNumber, format)
        val measured = render(
            Canvas(Bitmap.createBitmap(format.pageWidth, 1, Bitmap.Config.ARGB_8888)),
            data,
            format
        )
        val height = format.fixedHeight ?: measured.toInt()
        val document = PdfDocument()
        try {
            val page = document.startPage(
                PdfDocument.PageInfo.Builder(format.pageWidth, height, 1).create()
            )
            render(page.canvas, data, format)
            document.finishPage(page)
            target.outputStream().use { document.writeTo(it) }
        } finally {
            document.close()
        }
        return target
    }

    private fun render(canvas: Canvas, d: ReceiptData, f: ReceiptFormat): Float {
        val a4 = f == ReceiptFormat.A4
        val k = if (a4) 1f else 0.8f
        val margin = if (a4) 40f else 10f
        val width = f.pageWidth - margin * 2
        val x = margin
        var y = margin

        y += drawText(canvas, d.businessName, textPaint(22f * k, bold = true), width, x, y, Layout.Alignment.ALIGN_CENTER) + 4f
        y += drawText(canvas, typeLabel(d.type), textPaint(16f * k, bold = true), width, x, y, Layout.Alignment.ALIGN_CENTER) + 6f
        y += divider(canvas, x, y, width)

        val body = textPaint(12f * k)
        val lines = mutableListOf(
            "رقم الإيصال: ${d.receiptNumber}",
            "العميل: ${d.customerName}",
            "الهاتف: ${d.customerPhone}",
            "التاريخ: ${SimpleDateFormat("yyyy/MM/dd hh:mm a", Locale.ENGLISH).format(Date(d.date))}"
        )
        if (d.type == TransactionType.PAYMENT && d.paymentMethod != null) {
            lines += "طريقة الدفع: ${paymentLabel(d.paymentMethod)}"
        }
        if (d.description.isNotBlank()) lines += "الوصف: ${d.description}"
        lines.forEach { y += drawText(canvas, it, body, width, x, y, Layout.Alignment.ALIGN_NORMAL) + 3f }

        y += 6f
        y += divider(canvas, x, y, width)
        y += drawText(canvas, "المبلغ: ${money(d.amountIqd)}", textPaint(16f * k, bold = true), width, x, y, Layout.Alignment.ALIGN_NORMAL) + 6f
        y += drawText(canvas, "الرصيد السابق: ${money(d.previousBalance)}", body, width, x, y, Layout.Alignment.ALIGN_NORMAL) + 3f
        y += drawText(canvas, "الرصيد الجديد: ${money(d.newBalance)}", textPaint(13f * k, bold = true), width, x, y, Layout.Alignment.ALIGN_NORMAL) + 6f
        y += divider(canvas, x, y, width)

        if (a4) {
            y += 40f
            val sigX = x + width * 0.55f
            val sigWidth = width * 0.45f
            canvas.drawLine(sigX, y, sigX + sigWidth, y, linePaint())
            y += 4f
            y += drawText(canvas, "التوقيع", body, sigWidth, sigX, y, Layout.Alignment.ALIGN_CENTER) + 8f
        }

        y += 10f
        val qrSize = if (a4) 110 else 120
        val qr = qrBitmap("SDM|${d.receiptNumber}|${d.amountIqd}|${d.date}", qrSize)
        canvas.drawBitmap(qr, x + (width - qrSize) / 2f, y, null)
        y += qrSize + 6f
        y += drawText(canvas, "شكراً لتعاملكم معنا", body, width, x, y, Layout.Alignment.ALIGN_CENTER)
        return y + margin
    }

    private fun drawText(
        canvas: Canvas,
        text: String,
        paint: TextPaint,
        width: Float,
        x: Float,
        y: Float,
        align: Layout.Alignment
    ): Float {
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

    private fun divider(canvas: Canvas, x: Float, y: Float, width: Float): Float {
        canvas.drawLine(x, y, x + width, y, linePaint())
        return 8f
    }

    private fun linePaint() = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.DKGRAY
        strokeWidth = 0.8f
    }

    private fun textPaint(size: Float, bold: Boolean = false) = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
        textSize = size
        color = Color.BLACK
        typeface = if (bold) arabicBold else arabicRegular
    }

    private fun qrBitmap(payload: String, size: Int): Bitmap {
        val matrix = QRCodeWriter().encode(
            payload, BarcodeFormat.QR_CODE, size, size, mapOf(EncodeHintType.MARGIN to 0)
        )
        val pixels = IntArray(size * size) { i ->
            if (matrix.get(i % size, i / size)) Color.BLACK else Color.WHITE
        }
        return Bitmap.createBitmap(pixels, size, size, Bitmap.Config.ARGB_8888)
    }

    private fun money(amount: Long): String = String.format(Locale.US, "%,d د.ع", amount)

    private fun typeLabel(type: TransactionType): String = when (type) {
        TransactionType.DEBT -> "إيصال دين جديد"
        TransactionType.PAYMENT -> "إيصال دفعة"
        else -> "إيصال تسوية"
    }

    private fun paymentLabel(method: PaymentMethod): String = when (method) {
        PaymentMethod.CASH -> "نقد"
        PaymentMethod.BANK_TRANSFER -> "تحويل بنكي"
        PaymentMethod.CHECK -> "شيك"
        PaymentMethod.ONLINE -> "دفع إلكتروني"
        PaymentMethod.OTHER -> "أخرى"
    }
}
