import com.editordocs.app.DraftKeeper
import com.editordocs.app.DraftPace
import com.editordocs.app.Drafts
import com.editordocs.app.core.DocxDocument
import org.junit.Assert.*
import org.junit.Test
import java.io.File

/** Scrierile ciornei se pot termina în altă ordine decât au început. */
class DraftKeeperTest : AppTest() {
    private fun job(text: String) = docx("ciorna.docx", text).let { DocxDocument.open(File(dir.root, "ciorna.docx")).prepareSave() }
    private fun text() = Drafts.list(context).singleOrNull()?.let { documentXml(Drafts.file(context, it.key).readBytes()) }
    private fun leftovers() = File(context.filesDir, "ciorna").list().orEmpty().filter { it.endsWith(".tmp") }

    @Test fun `o scriere mai veche terminata mai tarziu nu o inlocuieste pe cea noua`() {
        val d = DraftKeeper(context, "x"); val first = d.next(); val second = d.next()
        d.write(second, job("NOU"), null, "A.docx"); d.write(first, job("VECHI"), null, "A.docx")
        assertTrue("NOU" in text()!!); assertEquals(emptyList<String>(), leftovers())
    }
    @Test fun `o scriere inceputa inainte de salvare nu lasa nimic, cea de dupa da`() {
        val d = DraftKeeper(context, "x"); val before = d.next()
        d.drop(); d.write(before, job("VECHI"), null, "A.docx"); assertNull(text())
        d.write(d.next(), job("NOU"), null, "A.docx"); assertTrue("NOU" in text()!!)
        d.drop(); assertNull(text()); assertEquals(emptyList<String>(), leftovers())
    }

    @Test fun `ciorna se rareste doar la documentele mari`() {
        val mb = 1024L * 1024
        fun pause(vararg drafts: Pair<Long, Long>) = DraftPace().apply { drafts.forEach { (blocked, bytes) -> wrote(blocked, bytes) } }.pause
        assertEquals(5_000, DraftPace().pause)
        assertEquals("document mic", 5_000, pause(20L to 100_000L, 20L to 100_000L))
        assertEquals("ecranul a stat o singură dată", 5_000, pause(300L to 100_000L, 20L to 100_000L, 300L to 100_000L))
        assertEquals("text mult, fără poze", 20_000, pause(100L to mb, 100L to mb))
        assertEquals("poze de 6 MB", 30_000, pause(20L to 6 * mb))
        assertEquals("oricât de mare", 60_000, pause(900L to 200 * mb, 900L to 200 * mb))
    }
}
