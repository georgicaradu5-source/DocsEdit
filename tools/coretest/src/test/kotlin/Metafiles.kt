import java.io.ByteArrayOutputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder

/** Imagini EMF/WMF mici, făcute de mână pentru teste. */
object Metafiles {
    private fun le(size: Int, fill: ByteBuffer.() -> Unit): ByteArray = ByteBuffer.allocate(size).order(ByteOrder.LITTLE_ENDIAN).apply(fill).array()

    /** O imagine DIB de [w]×[h], pe 24 de biți, roșie: (antet, puncte). */
    private fun dib(w: Int, h: Int): Pair<ByteArray, ByteArray> {
        val stride = (w * 3 + 3) / 4 * 4
        val head = le(40) { putInt(40); putInt(w); putInt(h); putShort(1); putShort(24); putInt(0); putInt(stride * h) }
        return head to ByteArray(stride * h) { i -> if (i % stride < w * 3 && i % stride % 3 == 2) -1 else 0 }
    }

    fun record(type: Int, body: ByteArray) = le(8 + body.size) { putInt(type); putInt(8 + body.size); put(body) }

    /** EMF de 100×50 unități, cu înregistrările [records]. */
    fun emf(vararg records: ByteArray): ByteArray {
        val end = record(14, le(12) { putInt(0); putInt(16); putInt(20) })
        val size = 88 + records.sumOf { it.size } + end.size
        val head = record(1, le(80) {
            putInt(0); putInt(0); putInt(100); putInt(50)          // Bounds
            putInt(0); putInt(0); putInt(2646); putInt(1323)       // Frame
            putInt(0x464D4520); putInt(0x10000); putInt(size); putInt(records.size + 2)
        })
        return ByteArrayOutputStream().apply { write(head); records.forEach { write(it) }; write(end) }.toByteArray()
    }

    /** Înregistrarea 81 (StretchDIBits): imaginea [w]×[h] desenată în dreptunghiul dat. */
    fun stretchDib(w: Int, h: Int, left: Int = 0, top: Int = 0, right: Int = 100, bottom: Int = 50): ByteArray {
        val (head, bits) = dib(w, h)
        return record(81, le(72 + head.size + bits.size) {
            putInt(left); putInt(top); putInt(right); putInt(bottom)
            putInt(left); putInt(top); putInt(0); putInt(0); putInt(w); putInt(h)
            putInt(80); putInt(head.size); putInt(80 + head.size); putInt(bits.size)
            putInt(0); putInt(0xCC0020); putInt(right - left); putInt(bottom - top)
            put(head); put(bits)
        })
    }

    /** O linie: desen fără nicio imagine înăuntru. */
    val line = record(54, le(8) { putInt(100); putInt(50) })

    /** WMF cu antet de așezare în pagină; cu [image], are înăuntru o imagine de atâția pixeli. */
    fun wmf(image: Pair<Int, Int>?): ByteArray {
        val out = ByteArrayOutputStream()
        out.write(le(22) { putInt(0x9AC6CDD7.toInt()); putShort(0); putShort(0); putShort(0); putShort(100); putShort(50); putShort(96) })
        out.write(le(18) { putShort(1); putShort(9); putShort(0x300) })
        out.write(le(10) { putInt(5); putShort(0x020C); putShort(50); putShort(100) }) // SetWindowExt
        if (image != null) {
            val (head, bits) = dib(image.first, image.second)
            out.write(le(28 + head.size + bits.size) {
                putInt((28 + head.size + bits.size) / 2); putShort(0x0F43)
                putInt(0xCC0020); putShort(0)
                putShort(image.second.toShort()); putShort(image.first.toShort()); putShort(0); putShort(0)
                putShort(50); putShort(100); putShort(0); putShort(0)
                put(head); put(bits)
            })
        }
        out.write(le(6) { putInt(3); putShort(0) })
        return out.toByteArray()
    }
}
