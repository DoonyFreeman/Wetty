package app.wetty

import android.graphics.Color
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import androidx.core.graphics.withTranslation
import java.io.OutputStream

private const val PAGE_WIDTH = 595
private const val PAGE_HEIGHT = 842
private const val MARGIN = 48
private const val CONTENT_WIDTH = PAGE_WIDTH - MARGIN * 2
private const val BOTTOM = PAGE_HEIGHT - MARGIN

internal fun CycleReport.writePdf(output: OutputStream) {
    val document = PdfDocument()
    try {
        val writer = ReportPageWriter(document, periodLabel)
        try {
            for ((section, rows) in blocks) {
                val content = rows.ifEmpty { listOf(CycleReport.EMPTY_SECTION) }
                writer.heading(section.title, content.first())
                for (row in content) writer.row(row)
            }
        } finally {
            writer.finish()
        }
        document.writeTo(output)
    } finally {
        document.close()
    }
}

private class ReportPageWriter(private val document: PdfDocument, private val periodLabel: String) {
    private val regular = paint(11f)
    private val heading = paint(14f, bold = true)
    private val title = paint(23f, bold = true)
    private var page: PdfDocument.Page? = null
    private var number = 0
    private var y = 0

    fun heading(text: String, firstRow: String) {
        val layout = text.layout(heading)
        val firstLineHeight = firstRow.layout(regular).getLineBottom(0)
        if (page == null || y + layout.height + 5 + firstLineHeight > BOTTOM) newPage()
        draw(layout, 0, layout.height)
        y += 5
    }

    fun row(text: String) {
        val layout = text.layout(regular)
        var line = 0
        while (line < layout.lineCount) {
            if (y + layout.getLineBottom(line) - layout.getLineTop(line) > BOTTOM) newPage()
            val top = layout.getLineTop(line)
            var end = line + 1
            while (end < layout.lineCount && y + layout.getLineBottom(end) - top <= BOTTOM) end++
            draw(layout, top, layout.getLineTop(end))
            line = end
        }
        y += 7
    }

    private fun draw(layout: StaticLayout, top: Int, bottom: Int) {
        val canvas = checkNotNull(page).canvas
        canvas.withTranslation(MARGIN.toFloat(), (y - top).toFloat()) {
            clipRect(0, top, CONTENT_WIDTH, bottom)
            layout.draw(this)
        }
        y += bottom - top
    }

    private fun newPage() {
        finish()
        val next = document.startPage(PdfDocument.PageInfo.Builder(PAGE_WIDTH, PAGE_HEIGHT, ++number).create())
        page = next
        y = MARGIN
        val titleLayout = CycleReport.TITLE.layout(title)
        draw(titleLayout, 0, titleLayout.height)
        y += 6
        val dateLayout = periodLabel.layout(regular)
        draw(dateLayout, 0, dateLayout.height)
        y += 22
        next.canvas.drawText(number.toString(), MARGIN.toFloat(), (PAGE_HEIGHT - 24).toFloat(), regular)
    }

    fun finish() {
        page?.let(document::finishPage)
        page = null
    }
}

private fun String.layout(paint: TextPaint): StaticLayout =
    StaticLayout.Builder.obtain(this, 0, length, paint, CONTENT_WIDTH)
        .setAlignment(Layout.Alignment.ALIGN_NORMAL)
        .setIncludePad(true)
        .build()

private fun paint(size: Float, bold: Boolean = false) = TextPaint(TextPaint.ANTI_ALIAS_FLAG).apply {
    color = Color.rgb(38, 28, 40)
    textSize = size
    typeface = if (bold) Typeface.DEFAULT_BOLD else Typeface.DEFAULT
}
