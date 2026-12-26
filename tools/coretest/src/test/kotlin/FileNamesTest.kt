import com.editordocs.app.core.*
import org.junit.jupiter.api.Assertions.*
import org.junit.jupiter.api.Test
import java.util.Locale

/** Numele lungi din liste (tăiate la mijloc) și mărimea fișierelor. */
class FileNamesTest {
    private fun fit(name: String, max: Int) = FileNames.fit(name) { it.length <= max }

    @Test fun `un nume care incape ramane intreg`() {
        assertEquals("Raport.docx", fit("Raport.docx", 11))
        assertEquals("", fit("", 0))
    }

    @Test fun `un nume lung se taie la mijloc si pastreaza finalul`() {
        val name = "Cerere pentru aprobarea lucrarilor varianta finala corectata 3.docx"
        val s = fit(name, 41)
        assertTrue(s.length in 38..41, s)
        assertTrue(s.startsWith("Cerere pentru"), s)
        assertTrue(s.endsWith("corectata 3.docx"), s)
    }

    @Test fun `doua variante ale aceluiasi nume se pot deosebi`() {
        val a = fit("Contract de inchiriere apartament varianta 1.docx", 24)
        val b = fit("Contract de inchiriere apartament varianta 2.docx", 24)
        assertNotEquals(a, b)
    }

    @Test fun `nu rupe un emoji sau o litera cu semn alaturat`() {
        for (name in listOf("😀".repeat(30) + ".docx", "a\u0306".repeat(30) + ".pdf")) for (max in 1..name.length) {
            val s = fit(name, max)
            val tail = s.substringAfter('…', "x")
            assertFalse(tail.isNotEmpty() && (tail[0].isLowSurrogate() || tail[0] == '\u0306'), "$max: $s")
            assertFalse(s.substringBefore('…').lastOrNull()?.isHighSurrogate() ?: false, "$max: $s")
        }
    }

    @Test fun `cand nu incape nimic ramane un semn, nu o eroare`() = assertEquals("…", FileNames.fit("Raport.docx") { false })

    @Test fun `marimea fisierului`() {
        val ro = Locale.forLanguageTag("ro")
        fun size(b: Long) = FileSize.text(b, ro)
        assertEquals("0 KB", size(0))
        assertEquals("1 KB", size(1))
        assertEquals("12 KB", size(12 * 1024L))
        assertEquals("1,0 MB", size(1024 * 1024L - 1)) // nu „1024 KB”
        assertEquals("6,2 MB", size(6_500_000))
        assertEquals("120 MB", size(120L * 1024 * 1024))
        assertEquals("1,5 GB", size(1536L * 1024 * 1024))
        assertEquals("6.2 MB", FileSize.text(6_500_000, Locale.ENGLISH))
    }
}
