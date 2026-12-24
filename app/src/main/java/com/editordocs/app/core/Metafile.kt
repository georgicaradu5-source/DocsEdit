package com.editordocs.app.core

/**
 * Imaginile EMF și WMF sunt liste de comenzi de desen din Windows. Nu le desenăm; dar multe (sigle, capturi)
 * au înăuntru o singură imagine obișnuită, cât tot desenul. Pe aceea o scoatem, ca BMP, PNG sau JPEG.
 * Din EMF luăm și formele pline puse peste ea (ex. emblema unei sigle), vezi [EmfShapes].
 */
object Metafile {
    private const val EMF_SIGNATURE = 0x464D4520
    private const val EMF_PLUS = 0x2B464D45
    private const val WMF_PLACEABLE = 0x9AC6CDD7.toInt()
    /** Cât din desen (pe fiecare latură) trebuie să acopere imaginea ca să-i țină locul. */
    private const val MIN_COVER = 0.6

    /** O imagine găsită; [cover] e cât din desen acoperă, sau null dacă nu se știe. */
    private class Found(val bytes: ByteArray, val area: Long, val cover: Double?) {
        /** Peste imagine mai sunt lucruri pe care nu le desenăm (linii, text, alte imagini). */
        var drawnOver = false
        /** Unde e pusă imaginea în desen (stânga, sus, lățime, înălțime), dacă se știe. */
        var place: DoubleArray? = null
        val shapes = ArrayList<Shape>()
    }

    /**
     * O formă plină. [ops]: M = începe la un punct, L = linie, C = curbă (3 puncte), Z = închide;
     * [points] sunt perechi x, y, ca parte din lățimea și înălțimea imaginii (0–1).
     */
    class Shape(val color: Int, val evenOdd: Boolean, val ops: CharArray, val points: FloatArray)

    /** Imaginea dinăuntru, gata de citit cu orice program, sau null dacă nu e niciuna potrivită. */
    fun picture(b: ByteArray): ByteArray? = find(b)?.bytes

    /** Formele de desenat peste [picture], în ordine. */
    fun shapes(b: ByteArray): List<Shape> = if (isMetafile(b)) find(b)?.shapes.orEmpty() else emptyList()

    /** Imaginea dinăuntru e doar o parte: peste ea mai e ceva ce nu desenăm și nu se va vedea. */
    fun isPartial(b: ByteArray): Boolean = find(b)?.drawnOver == true

    private fun find(b: ByteArray): Found? {
        val found = try {
            when {
                isEmf(b) -> emf(b)
                isWmf(b) -> wmf(b)
                else -> return null
            }
        } catch (_: IndexOutOfBoundsException) {
            return null // fișier tăiat sau stricat
        }
        return found.filter { it.cover == null || it.cover >= MIN_COVER }.maxWithOrNull(compareBy({ it.area }, { !it.drawnOver }))
    }

    fun isMetafile(b: ByteArray) = isEmf(b) || isWmf(b)

    private fun isEmf(b: ByteArray) = b.size >= 88 && b.i32(0) == 1 && b.i32(40) == EMF_SIGNATURE
    private fun isWmf(b: ByteArray) = b.size >= 40 && (b.i32(0) == WMF_PLACEABLE || (b.u16(0) in 1..2 && b.u16(2) == 9 && b.u16(4) in setOf(0x100, 0x300)))

    /** Înregistrările care desenează linii, forme sau text (nu imagini). */
    private val EMF_DRAWING = (2..8).toSet() + (42..47) + setOf(54, 55, 62, 63, 64, 71, 74, 83, 84, 96, 97, 108, 118) + (85..92)
    private val WMF_DRAWING = setOf(0x0213, 0x0228, 0x0324, 0x0325, 0x0418, 0x041B, 0x0521, 0x0538, 0x061C, 0x0817, 0x081A, 0x0830, 0x0A32)

    // ---------- EMF ----------

    private fun emf(b: ByteArray): List<Found> {
        val out = ArrayList<Found>()
        val width = b.i32(16) - b.i32(8)
        val height = b.i32(20) - b.i32(12)
        val shapes = EmfShapes(b)
        var o = 0
        while (o + 8 <= b.size) {
            val size = b.i32(o + 4)
            if (size < 8 || size > b.size - o) break
            val type = b.i32(o)
            when (val drawn = shapes.read(type, o, size, type in EMF_DRAWING)) {
                EmfShapes.NOTHING -> {}
                is EmfShapes.Fill -> out.forEach { f ->
                    val shape = f.place?.let { drawn.over(it) }
                    if (shape != null) f.shapes.add(shape)
                    if (shape == null || drawn.outlined) f.drawnOver = true
                }
                else -> out.forEach { it.drawnOver = true }
            }
            fun picture(at: Int, sized: Int) = emfDib(b, o, size, at, width, height)?.let { found ->
                // O imagine mai mică peste cele dinainte: nu o punem, deci ele sunt incomplete.
                if (found.cover != null && found.cover < MIN_COVER) out.forEach { it.drawnOver = true }
                found.place = shapes.place(o + 24, o + sized)
                out.add(found)
            }
            when (type) {
                14 -> break
                80 -> picture(48, 40)          // SetDIBitsToDevice
                81 -> picture(48, 72)          // StretchDIBits
                76, 77, 114 -> picture(84, 32) // BitBlt, StretchBlt, AlphaBlend
                70 -> if (size >= 16 && b.i32(o + 12) == EMF_PLUS) emfPlus(b, o + 16, o + size, out)
            }
            o += size
        }
        return out
    }

    /** Imaginea unei înregistrări; la [at] stau pozițiile și mărimile antetului și ale punctelor. */
    private fun emfDib(b: ByteArray, o: Int, size: Int, at: Int, width: Int, height: Int): Found? {
        if (size < at + 16) return null
        val (head, headSize, bits) = Triple(b.i32(o + at), b.i32(o + at + 4), b.i32(o + at + 8))
        val bitsSize = b.i32(o + at + 12)
        if (headSize < 12 || bitsSize <= 0 || head < 0 || bits < 0 || head > size - headSize || bits > size - bitsSize) return null
        val w = b.i32(o + 16) - b.i32(o + 8)
        val h = b.i32(o + 20) - b.i32(o + 12)
        return found(b.copyOfRange(o + head, o + head + headSize), b.copyOfRange(o + bits, o + bits + bitsSize), cover(w, h, width, height))
    }

    /** Partea EMF+: imaginile sunt puse ca atare (PNG, JPEG). */
    private fun emfPlus(b: ByteArray, from: Int, to: Int, out: MutableList<Found>) {
        var o = from
        while (o + 12 <= to) {
            val size = b.i32(o + 4)
            if (size < 12 || size > to - o) break
            val flags = b.u16(o + 2)
            val data = o + 12
            // Obiect de tip imagine, întreg (nu în bucăți), bitmap comprimat.
            if (b.u16(o) == 0x4008 && flags shr 8 == 5 && size > 12 + 28 && b.i32(data + 4) == 1 && b.i32(data + 24) == 1) {
                val area = b.i32(data + 8).toLong() * b.i32(data + 12)
                out.add(Found(b.copyOfRange(data + 28, o + size), area, null))
            }
            o += size
        }
    }

    // ---------- WMF ----------

    private fun wmf(b: ByteArray): List<Found> {
        val out = ArrayList<Found>()
        var width = 0
        var height = 0
        var o = (if (b.i32(0) == WMF_PLACEABLE) 22 else 0) + 18
        while (o + 6 <= b.size) {
            val words = b.i32(o)
            if (words < 3 || words > (b.size - o) / 2) break
            val end = o + words * 2
            fun dib(at: Int, hAt: Int, wAt: Int) {
                if (o + at + 40 <= end) packedDib(b, o + at, end, cover(b.i16(o + wAt), b.i16(o + hAt), width, height))?.let { out.add(it) }
            }
            if (b.u16(o + 4) in WMF_DRAWING) out.forEach { it.drawnOver = true }
            when (b.u16(o + 4)) {
                0 -> break
                0x020C -> { height = b.i16(o + 6); width = b.i16(o + 8) } // SetWindowExt
                0x0F43 -> dib(28, 20, 22) // StretchDIBits
                0x0B41 -> dib(26, 18, 20) // DIBStretchBlt
                0x0940 -> dib(22, 14, 16) // DIBBitBlt
                0x0D33 -> dib(24, 16, 18) // SetDIBitsToDevice
            }
            o = end
        }
        return out
    }

    /** Antet, culori și puncte, puse una după alta. */
    private fun packedDib(b: ByteArray, at: Int, end: Int, cover: Double?): Found? {
        val size = b.i32(at)
        if (size !in 40..200) return null
        val bpp = b.u16(at + 14)
        val used = b.i32(at + 32)
        val colors = if (used in 1..256) used else if (bpp <= 8) 1 shl bpp else 0
        val head = size + colors * 4 + if (size == 40 && b.i32(at + 16) == 3) 12 else 0
        if (at + head >= end) return null
        return found(b.copyOfRange(at, at + head), b.copyOfRange(at + head, end), cover)
    }

    // ---------- Comun ----------

    private fun cover(w: Int, h: Int, width: Int, height: Int): Double? =
        if (w == 0 || h == 0 || w == -1 || h == -1 || width == 0 || height == 0) null
        else minOf(Math.abs(w.toDouble() / width), Math.abs(h.toDouble() / height))

    private fun found(head: ByteArray, bits: ByteArray, cover: Double?): Found? {
        val old = head.i32(0) == 12
        val w = if (old) head.u16(4) else head.i32(4)
        val h = Math.abs(if (old) head.u16(6) else head.i32(8))
        if (w !in 1..30_000 || h !in 1..30_000) return null
        val area = w.toLong() * h
        // 4 = JPEG, 5 = PNG: punctele sunt chiar fișierul.
        if (!old && head.i32(16) in 4..5) return Found(bits, area, cover)
        val offset = 14 + head.size
        val total = offset + bits.size
        val file = ByteArray(total)
        file[0] = 'B'.code.toByte()
        file[1] = 'M'.code.toByte()
        for (k in 0..3) {
            file[2 + k] = (total shr (8 * k)).toByte()
            file[10 + k] = (offset shr (8 * k)).toByte()
        }
        head.copyInto(file, 14)
        bits.copyInto(file, offset)
        return Found(file, area, cover)
    }

}

internal fun ByteArray.u16(o: Int) = (this[o].toInt() and 0xFF) or ((this[o + 1].toInt() and 0xFF) shl 8)
internal fun ByteArray.i16(o: Int) = u16(o).toShort().toInt()
internal fun ByteArray.i32(o: Int) = u16(o) or (u16(o + 2) shl 16)
