package com.editordocs.app.pdf

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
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
                ?.let { b -> Metafile.shapes(bytes).let { if (it.isEmpty()) b else drawShapes(b, it, maxWidth) } }
        }
    } catch (_: Throwable) {
        null // și când nu ajunge memoria
    }

    /** Pune peste imagine formele pline din desen (ex. emblema unei sigle). O imagine mică e mărită, ca ele să fie clare. */
    private fun drawShapes(picture: Bitmap, shapes: List<Metafile.Shape>, maxWidth: Int): Bitmap {
        val w = maxOf(picture.width, minOf(maxWidth, 1000))
        val h = Math.round(picture.height * w.toFloat() / picture.width).coerceIn(1, 4 * w)
        val out = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val c = Canvas(out)
        c.drawBitmap(picture, null, RectF(0f, 0f, w.toFloat(), h.toFloat()), Paint(Paint.FILTER_BITMAP_FLAG))
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        for (s in shapes) {
            val path = Path()
            path.fillType = if (s.evenOdd) Path.FillType.EVEN_ODD else Path.FillType.WINDING
            val p = s.points
            var i = 0
            fun x(k: Int) = p[i + 2 * k] * w
            fun y(k: Int) = p[i + 2 * k + 1] * h
            for (op in s.ops) when (op) {
                'M' -> { path.moveTo(x(0), y(0)); i += 2 }
                'L' -> { path.lineTo(x(0), y(0)); i += 2 }
                'C' -> { path.cubicTo(x(0), y(0), x(1), y(1), x(2), y(2)); i += 6 }
                'Z' -> path.close()
            }
            paint.color = s.color
            c.drawPath(path, paint)
        }
        return out
    }

    enum class Shown { YES, PARTLY, NO }

    /** Cum se vede imaginea: întreagă, doar în parte (un desen EMF/WMF cu lucruri pe care nu le desenăm) sau deloc. */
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
