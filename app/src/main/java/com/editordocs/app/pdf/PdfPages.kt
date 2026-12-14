package com.editordocs.app.pdf

import android.graphics.Bitmap
import android.graphics.pdf.PdfRenderer
import android.os.ParcelFileDescriptor
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.Closeable
import java.io.File

/** Desenează paginile unui PDF ca imagini, ca să le putem afișa. */
class PdfPages(file: File) : Closeable {
    private val descriptor = ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY)
    private val renderer = PdfRenderer(descriptor)
    private val mutex = Mutex()
    @Volatile
    private var closed = false

    val pageCount: Int = renderer.pageCount

    /** Raportul lățime/înălțime al fiecărei pagini. */
    val aspects: List<Float> = (0 until pageCount).map { i ->
        val page = renderer.openPage(i)
        try {
            page.width.toFloat() / page.height.coerceAtLeast(1)
        } finally {
            page.close()
        }
    }

    suspend fun render(index: Int, widthPx: Int): Bitmap? = withContext(Dispatchers.IO) {
        mutex.withLock {
            if (closed) return@withLock null
            try {
                val page = renderer.openPage(index)
                try {
                    val width = widthPx.coerceIn(1, 2000)
                    val height = (width * page.height.toFloat() / page.width.coerceAtLeast(1)).toInt().coerceAtLeast(1)
                    val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
                    bitmap.eraseColor(android.graphics.Color.WHITE)
                    page.render(bitmap, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                    bitmap
                } finally {
                    page.close()
                }
            } catch (e: Exception) {
                null
            }
        }
    }

    override fun close() {
        // Așteptăm să se termine desenarea în curs, apoi închidem.
        Thread {
            kotlinx.coroutines.runBlocking {
                mutex.withLock {
                    closed = true
                    try {
                        renderer.close()
                        descriptor.close()
                    } catch (_: Exception) {
                    }
                }
            }
        }.start()
    }
}
