package com.editordocs.app.core

import kotlin.math.sqrt

/** De ce nu se poate deschide sau salva un PDF. */
class PdfProblem(val reason: Reason, val pages: Int = 0, cause: Throwable? = null) : Exception(reason.name, cause) {
    enum class Reason {
        PASSWORD,
        /** Nu e PDF sau e stricat. */
        DAMAGED,
        TOO_MANY_PAGES,
        /** Se vede, dar e prea stricat ca să fie rescris cu modificări. */
        CANNOT_REWRITE,
    }
}

/** Limite pentru PDF-uri: un fișier uriaș sau făcut anume nu are voie să umple memoria ori să blocheze ecranul. */
object PdfLimits {
    const val MAX_PAGES = 5000
    private const val MAX_WIDTH = 2000

    /** Câți pixeli poate avea imaginea unei pagini, când aplicația are [heap] octeți de memorie (4 octeți pe pixel). */
    fun maxPixels(heap: Long): Int = (heap / 24).coerceIn(1_000_000, 12_000_000).toInt()

    /** Mărimea la care desenăm o pagină, ca să aibă lățimea [widthPx], dar cel mult [maxPixels]. */
    fun size(pageWidth: Int, pageHeight: Int, widthPx: Int, maxPixels: Int): Pair<Int, Int> {
        val ratio = pageHeight.coerceAtLeast(1).toDouble() / pageWidth.coerceAtLeast(1)
        val width = minOf(widthPx.coerceIn(1, MAX_WIDTH).toDouble(), sqrt(maxPixels / ratio))
        val w = width.toInt().coerceAtLeast(1)
        return w to (w * ratio).toInt().coerceIn(1, maxPixels / w)
    }

    /** Raportul lățime/înălțime cu care punem pagina pe ecran. Peste 1:50 ecranul nu mai poate așeza pagina. */
    fun aspect(pageWidth: Int, pageHeight: Int): Float =
        if (pageWidth <= 0 || pageHeight <= 0) A4 else (pageWidth.toFloat() / pageHeight).coerceIn(1 / 50f, 50f)

    /** Pentru paginile care nu se pot citi. */
    const val A4 = 210f / 297f
}
