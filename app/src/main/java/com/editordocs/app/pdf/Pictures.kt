package com.editordocs.app.pdf

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import com.editordocs.app.core.Metafile

/** Citirea imaginilor din document, la fel în editor și în PDF. */
object Pictures {
    /** Imaginea, micșorată dacă trece mult de [maxWidth] pixeli; null dacă nu poate fi afișată. */
    fun decode(bytes: ByteArray, maxWidth: Int): Bitmap? = try {
        val data = readable(bytes)
        val bounds = data?.let { bounds(it) }
        if (data == null || bounds == null) null
        else {
            var sample = 1
            while (bounds.outWidth / sample > maxWidth) sample *= 2
            BitmapFactory.decodeByteArray(data, 0, data.size, BitmapFactory.Options().apply { inSampleSize = sample })
        }
    } catch (_: Throwable) {
        null // și când nu ajunge memoria
    }

    enum class Shown { YES, PARTLY, NO }

    /** Cum se vede imaginea: întreagă, doar în parte (un desen EMF/WMF cu lucruri desenate peste imagine) sau deloc. */
    fun check(bytes: ByteArray): Shown = try {
        when {
            readable(bytes)?.let { bounds(it) } == null -> Shown.NO
            Metafile.isPartial(bytes) -> Shown.PARTLY
            else -> Shown.YES
        }
    } catch (_: Throwable) {
        Shown.NO
    }

    /** Din EMF/WMF luăm imaginea dinăuntru; restul rămân cum sunt. */
    private fun readable(bytes: ByteArray) = if (Metafile.isMetafile(bytes)) Metafile.picture(bytes) else bytes

    private fun bounds(data: ByteArray): BitmapFactory.Options? =
        BitmapFactory.Options().apply { inJustDecodeBounds = true; BitmapFactory.decodeByteArray(data, 0, data.size, this) }
            .takeIf { it.outWidth > 0 && it.outHeight > 0 }
}
