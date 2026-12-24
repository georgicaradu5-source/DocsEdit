import com.editordocs.app.core.Metafile
import org.junit.jupiter.api.Assertions.*
import org.junit.jupiter.api.Test
import java.awt.Color
import javax.imageio.ImageIO

/** Scoaterea imaginii obișnuite din EMF/WMF. */
class MetafileTest {
    private fun size(b: ByteArray?): Pair<Int, Int>? = b?.let { ImageIO.read(it.inputStream()) }?.let {
        assertEquals(Color.RED.rgb, it.getRGB(0, 0)); it.width to it.height
    }

    @Test fun `imaginea din EMF`() = assertEquals(7 to 5, size(Metafile.picture(Metafiles.emf(Metafiles.line, Metafiles.stretchDib(7, 5)))))
    @Test fun `imaginea din WMF`() = assertEquals(7 to 5, size(Metafile.picture(Metafiles.wmf(7 to 5))))
    @Test fun `o alege pe cea mai mare`() =
        assertEquals(20 to 10, size(Metafile.picture(Metafiles.emf(Metafiles.stretchDib(4, 2), Metafiles.stretchDib(20, 10), Metafiles.stretchDib(6, 3)))))

    @Test fun `o iconita dintr-un desen nu tine loc de tot desenul`() =
        assertNull(Metafile.picture(Metafiles.emf(Metafiles.line, Metafiles.stretchDib(8, 8, right = 10, bottom = 10))))

    @Test fun `stie daca peste imagine mai e ceva ce nu poate desena`() {
        val dib = Metafiles.stretchDib(8, 4)
        val path = Metafiles.begin + Metafiles.box(10, 10, 20, 20) + Metafiles.end
        fun partial(vararg r: ByteArray) = Metafile.isPartial(Metafiles.emf(*r))
        assertFalse(partial(dib))
        assertFalse(partial(Metafiles.line, dib), "desenat dedesubt: imaginea îl acoperă")
        assertFalse(partial(dib, path), "o cale nedesenată nu se vede")
        assertFalse(partial(dib, Metafiles.brush(1, 0xFF0000), path, Metafiles.fill), "forma plină o desenăm")
        assertFalse(partial(dib, Metafiles.brush(1, 0xFF0000, style = 1), path, Metafiles.fill), "pensula goală nu desenează nimic")
        assertTrue(partial(dib, Metafiles.line), "linie")
        assertTrue(partial(dib, Metafiles.brush(1, 0xFF0000, style = 2), path, Metafiles.fill), "pensulă cu model")
        assertTrue(partial(dib, path, Metafiles.record(64, ByteArray(16))), "contur")
        assertTrue(partial(dib, Metafiles.record(35, ByteArray(24)), path, Metafiles.fill), "desen rotit sau înclinat")
        assertTrue(partial(dib, Metafiles.record(30, ByteArray(16)), path, Metafiles.fill), "desen decupat")
        assertTrue(partial(dib, Metafiles.stretchDib(2, 2, 10, 10, 20, 20)), "altă imagine peste ea")
        assertTrue(partial(dib, Metafiles.begin + Metafiles.box(90, 10, 140, 20) + Metafiles.end, Metafiles.fill), "iese din imagine")
        assertFalse(Metafile.isPartial(Metafiles.wmf(8 to 4)))
        assertFalse(Metafile.isPartial(ByteArray(100)))
    }

    @Test fun `desenele si fisierele obisnuite nu au ce scoate`() {
        assertNull(Metafile.picture(Metafiles.emf(Metafiles.line)))
        assertNull(Metafile.picture(Metafiles.wmf(null)))
        assertNull(Metafile.picture(ByteArray(0)))
        assertNull(Metafile.picture("un text oarecare, destul de lung ca să treacă de verificări".toByteArray()))
    }

    @Test fun `fisierele taiate sau stricate nu opresc aplicatia`() {
        val random = java.util.Random(7)
        val logo = Metafiles.emf(
            Metafiles.stretchDib(7, 5), Metafiles.brush(1, 0xFF0000), Metafiles.saveDc, Metafiles.mapping(8, 0 to 0, 10 to 10, 0 to 0, 10 to 10),
            Metafiles.begin, Metafiles.moveTo(80, 25), Metafiles.curveTo(80, 36, 71, 45, 60, 45), Metafiles.lineTo(9, 9), Metafiles.close, Metafiles.end, Metafiles.fill, Metafiles.restoreDc,
        )
        assertEquals("MCLZ", String(Metafile.shapes(logo).single().ops))
        for (good in listOf(Metafiles.emf(Metafiles.stretchDib(7, 5)), Metafiles.wmf(7 to 5), logo)) {
            for (n in good.indices) Metafile.shapes(good.copyOf(n))
            repeat(5000) {
                val bad = good.clone()
                repeat(1 + random.nextInt(4)) { bad[random.nextInt(bad.size)] = random.nextInt().toByte() }
                Metafile.picture(bad)
                for (s in Metafile.shapes(bad)) assertEquals(s.points.size, s.ops.sumOf { op -> when (op) { 'M', 'L' -> 2; 'C' -> 6; else -> 0 } as Int })
            }
        }
    }
}
