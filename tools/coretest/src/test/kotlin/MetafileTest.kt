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

    @Test fun `desenele si fisierele obisnuite nu au ce scoate`() {
        assertNull(Metafile.picture(Metafiles.emf(Metafiles.line)))
        assertNull(Metafile.picture(Metafiles.wmf(null)))
        assertNull(Metafile.picture(ByteArray(0)))
        assertNull(Metafile.picture("un text oarecare, destul de lung ca să treacă de verificări".toByteArray()))
    }

    @Test fun `fisierele taiate sau stricate nu opresc aplicatia`() {
        val random = java.util.Random(7)
        for (good in listOf(Metafiles.emf(Metafiles.stretchDib(7, 5)), Metafiles.wmf(7 to 5))) {
            for (n in good.indices) Metafile.picture(good.copyOf(n))
            repeat(5000) {
                val bad = good.clone()
                repeat(1 + random.nextInt(4)) { bad[random.nextInt(bad.size)] = random.nextInt().toByte() }
                Metafile.picture(bad)
            }
        }
    }
}
