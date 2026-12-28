package com.m4isper.messagesapp.presentation.chat

import android.content.Context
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
import android.print.PrintManager
import android.text.StaticLayout
import android.text.TextPaint
import android.util.Log
import java.io.FileOutputStream
import java.io.IOException
import kotlin.math.roundToInt

private const val TITLE_TEXT_SIZE = 18f
private const val SUBTITLE_TEXT_SIZE = 9f
private const val DATE_TEXT_SIZE = 11f
private const val MESSAGE_TEXT_SIZE = 10f
private const val TITLE_SPACE = 0f
private const val SUBTITLE_SPACE = 2f
private const val DATE_SPACE = 12f
private const val MESSAGE_SPACE = 6f

/** Открывает системный диалог печати (включая «Сохранить как PDF») для расшифровки чата. */
internal fun printChat(
    context: Context,
    title: String,
    entries: List<TranscriptEntry>,
) {
    val manager = context.getSystemService(PrintManager::class.java) ?: return
    val attributes =
        PrintAttributes
            .Builder()
            .setMediaSize(PrintAttributes.MediaSize.ISO_A4)
            .build()
    manager.print(title, ChatPrintAdapter(entries), attributes)
}

/** Печатает строки чата постранично через PdfDocument; сеть и внешние сервисы не нужны. */
internal class ChatPrintAdapter(
    private val entries: List<TranscriptEntry>,
) : PrintDocumentAdapter() {
    private var plans: List<PagePlan>? = null
    private var pageWidth: Int = 0
    private var pageHeight: Int = 0

    override fun onLayout(
        oldAttributes: PrintAttributes?,
        newAttributes: PrintAttributes,
        cancellationSignal: CancellationSignal?,
        callback: LayoutResultCallback,
        extras: Bundle?,
    ) {
        if (cancellationSignal?.isCanceled == true) {
            callback.onLayoutCancelled()
            return
        }
        val width = (newAttributes.mediaSize?.widthMils ?: A4_WIDTH_MILS) / MILS_PER_INCH * POINTS_PER_INCH
        val height = (newAttributes.mediaSize?.heightMils ?: A4_HEIGHT_MILS) / MILS_PER_INCH * POINTS_PER_INCH
        pageWidth = width.roundToInt()
        pageHeight = height.roundToInt()
        val layout = layoutPages(entries, width, height)
        plans = layout
        val info =
            PrintDocumentInfo
                .Builder(JOB_NAME)
                .setContentType(PrintDocumentInfo.CONTENT_TYPE_DOCUMENT)
                .setPageCount(layout.size)
                .build()
        callback.onLayoutFinished(info, true)
    }

    override fun onWrite(
        pages: Array<out PageRange>,
        destination: ParcelFileDescriptor,
        cancellationSignal: CancellationSignal?,
        callback: WriteResultCallback,
    ) {
        val layout = plans
        if (layout == null || cancellationSignal?.isCanceled == true) {
            callback.onWriteFailed(null)
            return
        }
        try {
            writePdf(layout, pages, destination)
            callback.onWriteFinished(pages)
        } catch (e: IOException) {
            Log.e(TAG, "Chat PDF write failed", e)
            callback.onWriteFailed(e.message)
        }
    }

    private fun writePdf(
        layout: List<PagePlan>,
        pages: Array<out PageRange>,
        destination: ParcelFileDescriptor,
    ) {
        val document = PdfDocument()
        try {
            var pageNumber = 1
            pages.forEach { range ->
                pageNumber = writeRange(document, layout, range, pageNumber)
            }
            FileOutputStream(destination.fileDescriptor).use { stream -> document.writeTo(stream) }
        } finally {
            document.close()
        }
    }

    private fun writeRange(
        document: PdfDocument,
        layout: List<PagePlan>,
        range: PageRange,
        startPage: Int,
    ): Int {
        var pageNumber = startPage
        for (index in range.start until range.end) {
            val plan = layout.getOrNull(index) ?: continue
            val page =
                document.startPage(
                    PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageNumber++).create(),
                )
            drawPage(page.canvas, plan)
            document.finishPage(page)
        }
        return pageNumber
    }

    private fun drawPage(
        canvas: Canvas,
        page: PagePlan,
    ) {
        page.lines.forEach { line ->
            canvas.drawText(line.text, line.x, line.baseline, paintFor(line.style))
        }
    }

    private fun paintFor(style: PrintStyle): Paint =
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = style.color
            textSize = style.textSize
            typeface = if (style.bold) Typeface.DEFAULT_BOLD else Typeface.DEFAULT
        }

    private fun layoutPages(
        source: List<TranscriptEntry>,
        width: Float,
        height: Float,
    ): List<PagePlan> {
        val contentWidth = (width - MARGIN_POINTS * 2).coerceAtLeast(1f).roundToInt()
        val bottom = height - MARGIN_POINTS
        val pages = mutableListOf<PagePlan>()
        var lines = mutableListOf<PlannedLine>()
        var y = MARGIN_POINTS
        source.forEach { entry ->
            val style = entry.kind.style
            if (lines.isNotEmpty()) y += style.spaceBefore
            val layout = buildStaticLayout(entry.text, contentWidth, style)
            for (lineIndex in 0 until layout.lineCount) {
                val lineTop = layout.getLineTop(lineIndex)
                val lineBottom = layout.getLineBottom(lineIndex)
                val lineHeight = (lineBottom - lineTop).toFloat()
                if (y + lineHeight > bottom && lines.isNotEmpty()) {
                    pages += PagePlan(lines)
                    lines = mutableListOf()
                    y = MARGIN_POINTS
                }
                val text = entry.text.substring(layout.getLineStart(lineIndex), layout.getLineEnd(lineIndex))
                val baseline = y + (layout.getLineBaseline(lineIndex) - layout.getLineTop(0))
                lines += PlannedLine(text.trimEnd('\n'), MARGIN_POINTS, baseline, style)
                y += lineHeight
            }
        }
        if (lines.isNotEmpty() || pages.isEmpty()) pages += PagePlan(lines)
        return pages
    }

    private fun buildStaticLayout(
        text: String,
        width: Int,
        style: PrintStyle,
    ): StaticLayout {
        val paint =
            TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                textSize = style.textSize
                typeface = if (style.bold) Typeface.DEFAULT_BOLD else Typeface.DEFAULT
            }
        return StaticLayout.Builder
            .obtain(text, 0, text.length, paint, width)
            .setIncludePad(false)
            .build()
    }

    private data class PagePlan(
        val lines: List<PlannedLine>,
    )

    private data class PlannedLine(
        val text: String,
        val x: Float,
        val baseline: Float,
        val style: PrintStyle,
    )

    private enum class PrintStyle(
        val textSize: Float,
        val bold: Boolean,
        val color: Int,
        val spaceBefore: Float,
    ) {
        TITLE(TITLE_TEXT_SIZE, true, Color.BLACK, TITLE_SPACE),
        SUBTITLE(SUBTITLE_TEXT_SIZE, false, Color.DKGRAY, SUBTITLE_SPACE),
        DATE(DATE_TEXT_SIZE, true, Color.BLACK, DATE_SPACE),
        MESSAGE(MESSAGE_TEXT_SIZE, false, Color.BLACK, MESSAGE_SPACE),
    }

    private companion object {
        const val TAG = "ChatPrintAdapter"
        const val JOB_NAME = "chat"
        const val MILS_PER_INCH = 1000f
        const val POINTS_PER_INCH = 72f
        const val MARGIN_POINTS = 48f
        const val A4_WIDTH_MILS = 8_270
        const val A4_HEIGHT_MILS = 11_690

        val TranscriptKind.style: PrintStyle
            get() =
                when (this) {
                    TranscriptKind.TITLE -> PrintStyle.TITLE
                    TranscriptKind.SUBTITLE -> PrintStyle.SUBTITLE
                    TranscriptKind.DATE -> PrintStyle.DATE
                    TranscriptKind.MESSAGE -> PrintStyle.MESSAGE
                }
    }
}
