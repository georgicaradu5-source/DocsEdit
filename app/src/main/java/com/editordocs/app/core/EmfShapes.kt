package com.editordocs.app.core

/**
 * Formele pline dintr-un desen EMF: conturul (linii și curbe) și culoarea lui, atât. Nu e un motor de desenare:
 * la orice altceva (contururi trasate, text, modele, rotiri, decupaje) spune doar că acolo e ceva ce nu se vede.
 */
internal class EmfShapes(private val b: ByteArray) {
    /** O formă plină, cu punctele în pixelii desenului. */
    class Fill(
        private val color: Int,
        private val evenOdd: Boolean,
        private val ops: CharArray,
        private val points: DoubleArray,
        /** Are și un contur trasat, pe care nu îl desenăm. */
        val outlined: Boolean,
    ) {
        /** Forma, față de imaginea pusă la [place]; null dacă iese din ea (imaginea ține locul întregului desen). */
        fun over(place: DoubleArray): Metafile.Shape? {
            val p = FloatArray(points.size) { ((points[it] - place[it % 2]) / place[2 + it % 2]).toFloat() }
            return if (p.any { it.isNaN() || it < -SLACK || it > 1 + SLACK }) null else Metafile.Shape(color, evenOdd, ops, p)
        }
    }

    /** Scara: din unitățile desenului în pixeli. */
    private data class Mapping(
        val scaled: Boolean = false,
        val winX: Int = 0, val winY: Int = 0, val winW: Int = 1, val winH: Int = 1,
        val viewX: Int = 0, val viewY: Int = 0, val viewW: Int = 1, val viewH: Int = 1,
    ) {
        val kx get() = if (scaled) viewW.toDouble() / winW else 1.0
        val ky get() = if (scaled) viewH.toDouble() / winH else 1.0
        fun x(v: Int) = (v - winX) * kx + viewX
        fun y(v: Int) = (v - winY) * ky + viewY
    }

    /** Ce se păstrează și se întoarce cu SaveDC / RestoreDC. [brush]: culoarea, [EMPTY] sau null = una pe care nu o știm. */
    private data class State(
        val map: Mapping = Mapping(),
        val brush: Int? = WHITE,
        val penless: Boolean = false,
        val evenOdd: Boolean = true,
        /** Rotire, decupaj sau amestec de culori: ce urmează nu poate fi desenat corect. */
        val odd: Boolean = false,
        val clipped: Boolean = false,
    )

    private var s = State()
    private val saved = ArrayList<State>()
    private val brushes = HashMap<Int, Int?>()
    private val pens = HashMap<Int, Boolean>()

    private var inPath = false
    private var pathOk = true
    private val ops = ArrayList<Char>()
    private val points = ArrayList<Double>()
    private var open = false
    private var curX = 0
    private var curY = 0
    private var total = 0

    private fun put(op: Char, vararg xy: Int) {
        ops.add(op)
        for (i in xy.indices) points.add(if (i % 2 == 0) s.map.x(xy[i]) else s.map.y(xy[i]))
        if (++total > MAX_POINTS) pathOk = false
    }

    private fun start() {
        if (!open) put('M', curX, curY)
        open = true
    }

    private fun lineTo(x: Int, y: Int) {
        if (inPath && pathOk) { start(); put('L', x, y) }
        curX = x; curY = y
    }

    /** Linii sau curbe prin punctele înregistrării de la [o], cu numere pe 16 sau 32 de biți. */
    private fun polyTo(o: Int, size: Int, wide: Boolean, curves: Boolean) {
        val n = b.i32(o + 24)
        val step = if (wide) 8 else 4
        if (n < 0 || n > (size - 28) / step || (curves && n % 3 != 0)) { pathOk = false; return }
        val v = IntArray(n * 2) { if (wide) b.i32(o + 28 + it * 4) else b.i16(o + 28 + it * 2) }
        if (inPath && pathOk && n > 0) {
            start()
            if (curves) for (i in 0 until n / 3) put('C', *v.copyOfRange(i * 6, i * 6 + 6))
            else for (i in 0 until n) put('L', v[i * 2], v[i * 2 + 1])
        }
        if (n > 0) { curX = v[n * 2 - 2]; curY = v[n * 2 - 1] }
    }

    /** Citește înregistrarea de la [o]. Dă [Fill], [NOTHING] (nu desenează nimic) sau [UNKNOWN] (desenează ceva ce nu știm). */
    fun read(type: Int, o: Int, size: Int, draws: Boolean): Any {
        fun i(k: Int) = if (8 + k * 4 + 4 <= size) b.i32(o + 8 + k * 4) else throw IndexOutOfBoundsException()
        when (type) {
            9 -> s = s.copy(map = s.map.copy(winW = i(0).orOne(), winH = i(1).orOne()))
            10 -> s = s.copy(map = s.map.copy(winX = i(0), winY = i(1)))
            11 -> s = s.copy(map = s.map.copy(viewW = i(0), viewH = i(1)))
            12 -> s = s.copy(map = s.map.copy(viewX = i(0), viewY = i(1)))
            17 -> s = if (i(0) in 2..6) s.copy(odd = true) else s.copy(map = s.map.copy(scaled = i(0) >= 7)) // SetMapMode
            19 -> s = s.copy(evenOdd = i(0) != 2)                 // SetPolyFillMode
            20 -> if (i(0) != 13) s = s.copy(odd = true)          // SetROP2: altceva decât „desenează peste”
            31, 32, 35 -> s = s.copy(odd = true)                  // scări înmulțite, rotire
            36 -> if (size < 36 || b.i32(o + 32) != 1) s = s.copy(odd = true) // ModifyWorldTransform (1 = fără rotire)
            29, 30, 67 -> s = s.copy(clipped = true)              // decupaje
            75 -> s = s.copy(clipped = i(0) != 0 || i(1) != 5)    // ExtSelectClipRgn (gol, 5 = fără decupaj)
            33 -> if (saved.size < 1000) saved.add(s)
            34 -> {
                val keep = if (i(0) < 0) saved.size + i(0) else i(0) - 1
                if (keep in saved.indices) { s = saved[keep]; while (saved.size > keep) saved.removeAt(saved.size - 1) }
            }
            38, 95 -> pens[i(0)] = type == 38 && i(1) == NULL_STYLE_PEN
            39 -> brushes[i(0)] = when (i(1)) { 0 -> argb(i(2)); 1 -> EMPTY; else -> null }
            93, 94 -> brushes[i(0)] = null                        // pensule cu model
            40 -> { brushes.remove(i(0)); pens.remove(i(0)) }
            37 -> when (val h = i(0)) {
                in STOCK..STOCK + 5 -> s = s.copy(brush = STOCK_BRUSHES[h - STOCK])
                STOCK + 6, STOCK + 7 -> s = s.copy(penless = false)
                STOCK + 8 -> s = s.copy(penless = true)
                in brushes -> s = s.copy(brush = brushes[h])
                in pens -> s = s.copy(penless = pens[h] == true)
            }
            59 -> { inPath = true; pathOk = true; open = false; ops.clear(); points.clear() }
            60 -> inPath = false
            66 -> pathOk = false                                  // WidenPath: conturul trasat devine formă
            68 -> { inPath = false; ops.clear(); points.clear() }
            27 -> { curX = i(0); curY = i(1); open = false }
            54 -> { lineTo(i(0), i(1)); return if (inPath || s.penless) NOTHING else UNKNOWN }
            5, 6, 88, 89 -> {
                polyTo(o, size, wide = type < 80, curves = type == 5 || type == 88)
                return if (inPath || s.penless) NOTHING else UNKNOWN
            }
            61 -> if (inPath && open) { put('Z'); open = false }
            62, 63 -> {                                           // FillPath, StrokeAndFillPath
                val brush = s.brush
                val ok = pathOk && !s.odd && !s.clipped
                val outlined = type == 63 && !s.penless
                val fill = if (ok && brush != null && brush != EMPTY) Fill(brush, s.evenOdd, ops.toCharArray(), points.toDoubleArray(), outlined) else null
                val blank = ops.none { it == 'L' || it == 'C' } && pathOk
                ops.clear(); points.clear()
                return if (blank || (ok && brush == EMPTY && !outlined)) NOTHING else fill ?: UNKNOWN
            }
            64 -> { ops.clear(); points.clear(); return if (s.penless) NOTHING else UNKNOWN } // StrokePath
            else -> if (draws) {
                if (!inPath) return UNKNOWN
                pathOk = false // o formă din contur pe care nu o știm
            }
        }
        return NOTHING
    }

    /** Dreptunghiul cu colțul la [at] și mărimea la [sized], în pixelii desenului; null dacă nu se poate ști. */
    fun place(at: Int, sized: Int): DoubleArray? {
        if (s.odd) return null
        val w = b.i32(sized) * s.map.kx
        val h = b.i32(sized + 4) * s.map.ky
        return if (w <= 0 || h <= 0) null else doubleArrayOf(s.map.x(b.i32(at)), s.map.y(b.i32(at + 4)), w, h)
    }

    companion object {
        val NOTHING = Any()
        private val UNKNOWN = Any()
        /** Cât poate ieși o formă din imagine (rotunjiri la un pixel). */
        private const val SLACK = 0.02
        private const val MAX_POINTS = 200_000
        private const val STOCK = 0x80000000.toInt()
        private const val NULL_STYLE_PEN = 5
        private const val EMPTY = 0
        private const val WHITE = 0xFFFFFFFF.toInt()
        /** Pensulele gata făcute din Windows: alb, trei griuri, negru, nimic. */
        private val STOCK_BRUSHES = intArrayOf(WHITE, 0xFFC0C0C0.toInt(), 0xFF808080.toInt(), 0xFF404040.toInt(), 0xFF000000.toInt(), EMPTY)

        /** În Windows culorile sunt albastru-verde-roșu. */
        private fun argb(bgr: Int) = 0xFF000000.toInt() or (bgr and 0xFF shl 16) or (bgr and 0xFF00) or (bgr shr 16 and 0xFF)
        private fun Int.orOne() = if (this == 0) 1 else this
    }
}
