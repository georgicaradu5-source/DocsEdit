package com.editordocs.app.pdf

import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.text.Layout
import android.text.SpannableString
import android.text.Spanned
import android.text.StaticLayout
import android.text.TextPaint
import android.text.style.AbsoluteSizeSpan
import android.text.style.AlignmentSpan
import android.text.style.BackgroundColorSpan
import android.text.style.ForegroundColorSpan
import android.text.style.StrikethroughSpan
import android.text.style.StyleSpan
import android.text.style.UnderlineSpan
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.isSpecified
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import java.io.OutputStream

/**
 * Transformă textul din editor într-un fișier PDF cu pagini A4.
 */
object PdfExporter {

    // A4 în puncte (1 punct = 1/72 inch)
    private const val PAGE_WIDTH = 595
    private const val PAGE_HEIGHT = 842
    private const val MARGIN = 56f

    /** Textul de 16 în editor devine 12 puncte în PDF (ca în Word). */
    private const val SP_TO_PT = 0.75f

    fun export(text: AnnotatedString, out: OutputStream) {
        val spannable = toSpannable(text)
        val paint = TextPaint(TextPaint.ANTI_ALIAS_FLAG).apply {
            textSize = 16f * SP_TO_PT
            color = android.graphics.Color.BLACK
            typeface = Typeface.SANS_SERIF
        }
        val contentWidth = (PAGE_WIDTH - 2 * MARGIN).toInt()
        val contentHeight = PAGE_HEIGHT - 2 * MARGIN

        val layout = StaticLayout.Builder
            .obtain(spannable, 0, spannable.length, paint, contentWidth)
            .setLineSpacing(0f, 1.15f)
            .build()

        val document = PdfDocument()
        try {
            var line = 0
            var pageNumber = 1
            do {
                val page = document.startPage(
                    PdfDocument.PageInfo.Builder(PAGE_WIDTH, PAGE_HEIGHT, pageNumber).create()
                )
                if (layout.lineCount > 0) {
                    val top = layout.getLineTop(line)
                    var last = line
                    while (last < layout.lineCount && layout.getLineBottom(last) - top <= contentHeight) last++
                    if (last == line) last = line + 1 // un rând mai înalt decât pagina
                    val bottom = layout.getLineBottom(last - 1)

                    val canvas = page.canvas
                    canvas.save()
                    canvas.translate(MARGIN, MARGIN - top)
                    canvas.clipRect(0f, top.toFloat(), contentWidth.toFloat(), bottom.toFloat())
                    layout.draw(canvas)
                    canvas.restore()
                    line = last
                }
                document.finishPage(page)
                pageNumber++
            } while (line < layout.lineCount)
            document.writeTo(out)
        } finally {
            document.close()
        }
    }

    private fun toSpannable(text: AnnotatedString): SpannableString {
        // În editor, paragrafele sunt despărțite printr-un spațiu, iar trecerea la rând nou
        // vine din stilul de paragraf. Pentru PDF punem un „Enter” real la sfârșitul fiecărui paragraf.
        val chars = text.text.toCharArray()
        for (range in text.paragraphStyles) {
            val last = range.end - 1
            if (range.end < chars.size && last >= 0 && chars[last] == ' ') chars[last] = '\n'
        }
        val s = SpannableString(String(chars))
        val flags = Spanned.SPAN_EXCLUSIVE_EXCLUSIVE
        val len = text.length
        for (range in text.spanStyles) {
            val start = range.start.coerceIn(0, len)
            val end = range.end.coerceIn(start, len)
            if (start == end) continue
            val style = range.item
            if (style.fontWeight != null && style.fontWeight!!.weight >= FontWeight.SemiBold.weight) {
                s.setSpan(StyleSpan(Typeface.BOLD), start, end, flags)
            }
            if (style.fontStyle == FontStyle.Italic) s.setSpan(StyleSpan(Typeface.ITALIC), start, end, flags)
            style.textDecoration?.let { d ->
                if (d.contains(TextDecoration.Underline)) s.setSpan(UnderlineSpan(), start, end, flags)
                if (d.contains(TextDecoration.LineThrough)) s.setSpan(StrikethroughSpan(), start, end, flags)
            }
            if (style.fontSize.isSp) {
                val size = (style.fontSize.value * SP_TO_PT).toInt().coerceAtLeast(1)
                s.setSpan(AbsoluteSizeSpan(size, false), start, end, flags)
            }
            if (style.color.isSpecified && style.color != Color.Transparent) {
                s.setSpan(ForegroundColorSpan(style.color.toArgb()), start, end, flags)
            }
            if (style.background.isSpecified && style.background.alpha > 0f) {
                s.setSpan(BackgroundColorSpan(style.background.toArgb()), start, end, flags)
            }
        }
        for (range in text.paragraphStyles) {
            val start = range.start.coerceIn(0, len)
            val end = range.end.coerceIn(start, len)
            if (start == end) continue
            val alignment = when (range.item.textAlign) {
                TextAlign.Center -> Layout.Alignment.ALIGN_CENTER
                TextAlign.Right, TextAlign.End -> Layout.Alignment.ALIGN_OPPOSITE
                else -> null
            }
            if (alignment != null) {
                s.setSpan(AlignmentSpan.Standard(alignment), start, end, flags)
            }
        }
        return s
    }
}
