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

    fun canShow(bytes: ByteArray): Boolean = try {
        readable(bytes)?.let { bounds(it) } != null
    } catch (_: Throwable) {
        false
    }

    /** Din EMF/WMF luăm imaginea dinăuntru; restul rămân cum sunt. */
    private fun readable(bytes: ByteArray) = if (Metafile.isMetafile(bytes)) Metafile.picture(bytes) else bytes

    private fun bounds(data: ByteArray): BitmapFactory.Options? =
        BitmapFactory.Options().apply { inJustDecodeBounds = true; BitmapFactory.decodeByteArray(data, 0, data.size, this) }
            .takeIf { it.outWidth > 0 && it.outHeight > 0 }
}
