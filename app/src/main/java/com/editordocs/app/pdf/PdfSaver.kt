package com.editordocs.app.pdf

import android.content.Context
import com.editordocs.app.Storage
import com.editordocs.app.core.PdfProblem
import com.tom_roush.pdfbox.android.PDFBoxResourceLoader
import com.tom_roush.pdfbox.io.MemoryUsageSetting
import com.tom_roush.pdfbox.pdmodel.PDDocument
import com.tom_roush.pdfbox.pdmodel.PDPage
import com.tom_roush.pdfbox.pdmodel.PDPageContentStream
import com.tom_roush.pdfbox.pdmodel.font.PDFont
import com.tom_roush.pdfbox.pdmodel.font.PDType0Font
import com.tom_roush.pdfbox.pdmodel.font.PDType1Font
import com.tom_roush.pdfbox.pdmodel.graphics.state.PDExtendedGraphicsState
import com.tom_roush.pdfbox.util.Matrix
import java.io.File
import java.io.OutputStream

/**
 * Scrie modificările (desene, text, pagini șterse) într-un PDF nou.
 * Conținutul original al paginilor rămâne neatins; adnotările sunt desenate deasupra.
 */
object PdfSaver {

    private val fontCandidates = listOf(
        "/system/fonts/Roboto-Regular.ttf",
        "/system/fonts/NotoSans-Regular.ttf",
        "/system/fonts/DroidSans.ttf",
    )

    /** Aruncă [PdfProblem] dacă PDF-ul e prea stricat ca să fie rescris. */
    fun save(context: Context, source: File, pages: List<PageEdits>, out: OutputStream) = try {
        write(context, source, pages, out)
    } catch (e: Exception) {
        // Locul de pe telefon s-a terminat? Asta nu e vina PDF-ului.
        if (e is PdfProblem || Storage.isFull(e)) throw e
        throw PdfProblem(PdfProblem.Reason.CANNOT_REWRITE, cause = e)
    }

    private fun write(context: Context, source: File, pages: List<PageEdits>, out: OutputStream) {
        PDFBoxResourceLoader.init(context.applicationContext)
        // Pentru PDF-uri mari, pdfbox ține o parte din date în fișiere temporare, nu tot în memorie.
        val memory = MemoryUsageSetting.setupMixed(48L * 1024 * 1024).setTempDir(context.cacheDir)
        PDDocument.load(source, memory).use { doc ->
            if (doc.isEncrypted) doc.isAllSecurityToBeRemoved = true

            // Dacă fișierul zice că are mai multe pagini decât are, numerele lor nu mai sunt cele de pe ecran:
            // am desena pe altă pagină sau am șterge alta.
            if (doc.pages.count() != doc.numberOfPages) throw PdfProblem(PdfProblem.Reason.CANNOT_REWRITE)

            // Doar când chiar scriem text: fonturile obișnuite din pdfbox caută, prima dată, prin toate
            // fonturile telefonului, iar salvarea unui desen ar ține zeci de secunde.
            val font by lazy(LazyThreadSafetyMode.NONE) { loadFont(doc) }

            for (edits in pages) {
                if (edits.marks.isEmpty()) continue
                drawMarks(doc, doc.getPage(edits.index), edits) { font }
            }

            // Ștergem paginile pe care nu le mai vrei (de la coadă spre început).
            val keep = pages.map { it.index }.toSet()
            for (i in doc.numberOfPages - 1 downTo 0) {
                if (i !in keep) doc.removePage(i)
            }
            doc.save(KeepOpen(out))
        }
    }

    /**
     * pdfbox închide fișierul după ce scrie. Noi mai avem nevoie de el (îl forțăm pe disc și îl verificăm),
     * așa că îl închide cine l-a deschis.
     */
    private class KeepOpen(private val out: OutputStream) : OutputStream() {
        override fun write(b: Int) = out.write(b)
        override fun write(b: ByteArray, off: Int, len: Int) = out.write(b, off, len)
        override fun flush() = out.flush()
        override fun close() = out.flush()
    }

    private fun loadFont(doc: PDDocument): PDFont {
        for (path in fontCandidates) {
            val file = File(path)
            if (!file.exists()) continue
            try {
                return PDType0Font.load(doc, file)
            } catch (_: Exception) {
            }
        }
        return PDType1Font.HELVETICA
    }

    private fun drawMarks(doc: PDDocument, page: PDPage, edits: PageEdits, font: () -> PDFont) {
        val box = page.cropBox
        val rotation = ((page.rotation % 360) + 360) % 360
        val shownWidth = if (rotation == 90 || rotation == 270) box.height else box.width

        // Din coordonatele afișate pe ecran (0..1) în coordonatele PDF.
        fun map(nx: Float, ny: Float): Pair<Float, Float> {
            val (ux, uy) = when (rotation) {
                90 -> ny to 1f - nx
                180 -> 1f - nx to 1f - ny
                270 -> 1f - ny to nx
                else -> nx to ny
            }
            return (box.lowerLeftX + ux * box.width) to (box.upperRightY - uy * box.height)
        }

        PDPageContentStream(doc, page, PDPageContentStream.AppendMode.APPEND, true, true).use { cs ->
            for (mark in edits.marks) {
                val r = mark.color.red
                val g = mark.color.green
                val b = mark.color.blue
                when (mark) {
                    is Mark.Stroke -> {
                        if (mark.points.isEmpty()) continue
                        cs.saveGraphicsState()
                        if (mark.highlighter) {
                            val state = PDExtendedGraphicsState()
                            state.setStrokingAlphaConstant(0.35f)
                            cs.setGraphicsStateParameters(state)
                        }
                        cs.setStrokingColor(r, g, b)
                        cs.setLineWidth(mark.width * shownWidth)
                        cs.setLineCapStyle(1)
                        cs.setLineJoinStyle(1)
                        val (x0, y0) = map(mark.points[0].x, mark.points[0].y)
                        cs.moveTo(x0, y0)
                        if (mark.points.size == 1) {
                            cs.lineTo(x0, y0)
                        } else {
                            for (p in mark.points.drop(1)) {
                                val (x, y) = map(p.x, p.y)
                                cs.lineTo(x, y)
                            }
                        }
                        cs.stroke()
                        cs.restoreGraphicsState()
                    }
                    is Mark.Note -> {
                        val fontSize = mark.size * shownWidth
                        val step = lineStep(mark, edits.aspect)
                        mark.text.split('\n').forEachIndexed { i, line ->
                            if (line.isEmpty()) return@forEachIndexed
                            val (x, y) = map(mark.position.x, mark.position.y + i * step)
                            cs.beginText()
                            cs.setFont(font(), fontSize)
                            cs.setNonStrokingColor(r, g, b)
                            cs.setTextMatrix(Matrix.getRotateInstance(Math.toRadians(rotation.toDouble()), x, y))
                            try {
                                cs.showText(line)
                            } catch (_: Exception) {
                                // Fontul nu are unele litere: le înlocuim cu variante fără diacritice.
                                cs.showText(simplify(line))
                            }
                            cs.endText()
                        }
                    }
                }
            }
        }
    }

    private fun simplify(text: String): String {
        val map = mapOf(
            'ă' to 'a', 'â' to 'a', 'î' to 'i', 'ș' to 's', 'ş' to 's', 'ț' to 't', 'ţ' to 't',
            'Ă' to 'A', 'Â' to 'A', 'Î' to 'I', 'Ș' to 'S', 'Ş' to 'S', 'Ț' to 'T', 'Ţ' to 'T',
        )
        return text.map { c -> map[c] ?: if (c.code < 128) c else '?' }.joinToString("")
    }
}
