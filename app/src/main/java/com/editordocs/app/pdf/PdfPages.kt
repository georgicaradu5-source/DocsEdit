package com.editordocs.app.pdf

import android.graphics.Bitmap
import android.graphics.pdf.PdfRenderer
import android.os.ParcelFileDescriptor
import com.editordocs.app.core.PdfLimits
import com.editordocs.app.core.PdfProblem
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.Closeable
import java.io.File

/** Desenează paginile unui PDF ca imagini, ca să le putem afișa. */
class PdfPages private constructor(
    private val descriptor: ParcelFileDescriptor,
    private val renderer: PdfRenderer,
    /** Raportul lățime/înălțime al fiecărei pagini. */
    val aspects: List<Float>,
) : Closeable {
    private val mutex = Mutex()
    @Volatile
    private var closed = false

    /** Pagina ca imagine, sau null dacă nu se poate desena (pagină stricată, memorie puțină). */
    suspend fun render(index: Int, widthPx: Int): Bitmap? = withContext(Dispatchers.IO) {
        mutex.withLock {
            val budget = PdfLimits.maxPixels(Runtime.getRuntime().maxMemory())
            // Dacă nu e destulă memorie, mai încercăm o dată, mai mic.
            if (closed) null else draw(index, widthPx, budget) ?: draw(index, widthPx, budget / 6)
        }
    }

    private fun draw(index: Int, widthPx: Int, maxPixels: Int): Bitmap? = try {
        val page = renderer.openPage(index)
        try {
            val (width, height) = PdfLimits.size(page.width, page.height, widthPx, maxPixels)
            val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
            bitmap.eraseColor(android.graphics.Color.WHITE)
            page.render(bitmap, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
            bitmap
        } finally {
            page.close()
        }
    } catch (_: Exception) {
        null
    } catch (_: OutOfMemoryError) {
        null
    }

    override fun close() {
        // Așteptăm să se termine desenarea în curs, apoi închidem.
        Thread {
            kotlinx.coroutines.runBlocking {
                mutex.withLock {
                    closed = true
                    runCatching { renderer.close() }
                    runCatching { descriptor.close() }
                }
            }
        }.start()
    }

    companion object {
        /**
         * Deschide [file]; aruncă [PdfProblem] dacă nu se poate. O pagină stricată nu oprește restul.
         * [onProgress] (pagina, din câte) e pentru PDF-urile mari; între pagini ne putem opri dacă omul a ieșit.
         */
        suspend fun open(file: File, onProgress: (Int, Int) -> Unit = { _, _ -> }): PdfPages = withContext(Dispatchers.IO) {
            val descriptor = ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY)
            var renderer: PdfRenderer? = null
            try {
                val opened = try {
                    PdfRenderer(descriptor)
                } catch (e: SecurityException) {
                    throw PdfProblem(PdfProblem.Reason.PASSWORD, cause = e)
                } catch (e: Exception) {
                    throw PdfProblem(PdfProblem.Reason.DAMAGED, cause = e)
                }
                renderer = opened
                val count = opened.pageCount
                if (count <= 0) throw PdfProblem(PdfProblem.Reason.DAMAGED)
                if (count > PdfLimits.MAX_PAGES) throw PdfProblem(PdfProblem.Reason.TOO_MANY_PAGES, count)
                val aspects = ArrayList<Float>(count)
                for (i in 0 until count) {
                    currentCoroutineContext().ensureActive()
                    aspects.add(aspect(opened, i))
                    if (i % 20 == 0) onProgress(i, count)
                }
                PdfPages(descriptor, opened, aspects)
            } catch (e: Throwable) {
                renderer?.let { runCatching { it.close() } }
                runCatching { descriptor.close() }
                throw e
            }
        }

        private fun aspect(renderer: PdfRenderer, index: Int): Float = try {
            val page = renderer.openPage(index)
            try {
                PdfLimits.aspect(page.width, page.height)
            } finally {
                page.close()
            }
        } catch (_: Exception) {
            PdfLimits.A4
        }
    }
}
