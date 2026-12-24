package com.editordocs.app.pdf

import android.content.Context
import android.graphics.Canvas
import android.graphics.pdf.PdfDocument
import com.editordocs.app.i18n.S
import com.editordocs.app.ui.editor.AppFonts
import java.io.ByteArrayOutputStream

/** Creează un PDF din document. Așezarea în pagini e în [DocPages]. */
object DocPdfExporter {
    /** Creează PDF-ul. [snap] se face pe firul principal; restul poate rula în fundal. */
    fun export(context: Context, snap: DocSnapshot): ByteArray {
        val pdf = PdfDocument()
        try {
            DocPages.layout(fonts(context), snap, object : PageSink {
                private var page: PdfDocument.Page? = null

                override fun startPage(width: Int, height: Int, number: Int): Canvas =
                    pdf.startPage(PdfDocument.PageInfo.Builder(width, height, number).create()).also { page = it }.canvas

                override fun finishPage() {
                    pdf.finishPage(page!!)
                    page = null
                }
            }, S.editor.pictureNotShown)
            return ByteArrayOutputStream().also { pdf.writeTo(it) }.toByteArray()
        } finally {
            pdf.close()
        }
    }

    /** Doar împarte documentul în pagini (fără desen), pentru afișarea paginilor în editor. */
    fun paginate(context: Context, snap: DocSnapshot): PageMap = DocPages.layout(fonts(context), snap, null)

    private fun fonts(context: Context) = PageFonts { kind, bold, italic -> AppFonts.typeface(context, kind, bold, italic) }
}
