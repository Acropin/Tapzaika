package com.acropin.owner.ui.screens

import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.os.Bundle
import android.os.CancellationSignal
import android.os.ParcelFileDescriptor
import android.print.PageRange
import android.print.PrintAttributes
import android.print.PrintDocumentAdapter
import android.print.PrintDocumentInfo
import com.acropin.owner.data.model.DiningTable
import com.acropin.owner.data.model.QrCodeGenerator
import java.io.OutputStream
import kotlinx.coroutines.*

/** A6 in PDF points. The QR and type stay sharp at printer resolution. */
internal class TableQrPdf(restaurant: String, private val table: DiningTable) {
    private val name = restaurant.ifBlank { "Menu" }
    val filename = "Menu-" + table.tableNumber.replace(Regex("[^\\p{L}\\p{N}_-]+"), "-").take(48) + ".pdf"

    fun write(out: OutputStream, paper: PrintAttributes? = null) {
        require(table.qrPayload.isNotBlank())
        val width = paper?.mediaSize?.widthMils?.let { it * 72 / 1000 } ?: 298
        val height = paper?.mediaSize?.heightMils?.let { it * 72 / 1000 } ?: 420
        val margin = paper?.minMargins
        val dx = maxOf(margin?.leftMils ?: 0, margin?.rightMils ?: 0) * .072f
        val dy = maxOf(margin?.topMils ?: 0, margin?.bottomMils ?: 0) * .072f
        val scale = minOf(1f, (width - 2 * dx) / 298, (height - 2 * dy) / 420)
        require(scale > 0)
        val pdf = PdfDocument()
        try {
            val page = pdf.startPage(PdfDocument.PageInfo.Builder(width, height, 1).create())
            try {
                with(page.canvas) {
                    translate((width - 298 * scale) / 2, (height - 420 * scale) / 2)
                    scale(scale, scale)
                    drawCard(this)
                }
            } finally {
                pdf.finishPage(page)
            }
            pdf.writeTo(out)
        } finally {
            pdf.close()
        }
    }

    fun drawCard(canvas: Canvas) = with(canvas) {
        val qr = QrCodeGenerator.encode(table.qrPayload)
        val ink = Color.rgb(25, 30, 53)
        val accent = Color.rgb(69, 54, 158)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply { textAlign = Paint.Align.CENTER }
        fun label(text: String, baseline: Float, size: Float, color: Int, bold: Boolean = true) {
            paint.color = color
            paint.typeface = if (bold) Typeface.DEFAULT_BOLD else Typeface.DEFAULT
            val line = text.replace(Regex("\\s+"), " ").trim()
            paint.textSize = size
            paint.textSize *= minOf(1f, 246f / paint.measureText(line).coerceAtLeast(1f))
            drawText(line, 149f, baseline, paint)
        }
        drawColor(Color.WHITE)
        paint.color = Color.rgb(245, 243, 254)
        drawRoundRect(8f, 8f, 290f, 412f, 18f, 18f, paint)
        label(name, 44f, 20f, ink)
        label(table.tableNumber, 71f, 16f, accent)
        paint.color = Color.WHITE
        drawRoundRect(35f, 86f, 263f, 314f, 14f, 14f, paint)
        // Four clear modules on each edge. Draw whole runs to avoid seams.
        val unit = 216f / (qr.size + 8)
        val black = Paint().apply { color = Color.BLACK }
        for (y in 0 until qr.size) {
            var x = 0
            while (x < qr.size) {
                if (!qr[x, y]) { x++; continue }
                val first = x
                while (x < qr.size && qr[x, y]) x++
                drawRect(41 + (first + 4) * unit, 92 + (y + 4) * unit,
                    41 + (x + 4) * unit, 92 + (y + 5) * unit, black)
            }
        }
        label("Scan for the menu", 350f, 22f, ink)
        label("Open your camera and point it at the code.", 373f, 11f, ink, false)
        label("ACROPIN", 397f, 9f, accent)
    }
}

internal class TablePrintAdapter(private val card: TableQrPdf) : PrintDocumentAdapter() {
    private var paper: PrintAttributes? = null
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    override fun onLayout(old: PrintAttributes?, new: PrintAttributes, signal: CancellationSignal,
                          callback: LayoutResultCallback, extras: Bundle?) {
        if (signal.isCanceled) return callback.onLayoutCancelled()
        paper = new
        callback.onLayoutFinished(PrintDocumentInfo.Builder(card.filename)
            .setPageCount(1).setContentType(PrintDocumentInfo.CONTENT_TYPE_DOCUMENT).build(), old != new)
    }

    override fun onWrite(pages: Array<out PageRange>, destination: ParcelFileDescriptor,
                         signal: CancellationSignal, callback: WriteResultCallback) {
        val layout = paper
        scope.launch {
            try {
                val requested = pages.any { 0 in it.start..it.end }
                withContext(Dispatchers.IO) {
                    ParcelFileDescriptor.AutoCloseOutputStream(destination).use {
                        if (requested && !signal.isCanceled) card.write(it, layout)
                    }
                }
                if (signal.isCanceled) callback.onWriteCancelled()
                else callback.onWriteFinished(if (requested) arrayOf(PageRange(0, 0)) else emptyArray())
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                if (signal.isCanceled) callback.onWriteCancelled()
                else callback.onWriteFailed("Could not print this table QR.")
            }
        }
    }

    override fun onFinish() { scope.cancel() }
}
