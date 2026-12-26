import com.editordocs.app.Backups
import com.editordocs.app.i18n.S
import org.junit.Assert.*
import org.junit.Test
import java.util.concurrent.CountDownLatch

/**
 * Două treburi deodată (bănuiala b3 din ROADMAP.md, „A14”): pleci de la un document cât se salvează (locul lui răspunde greu),
 * deschizi altul și îl salvezi și pe acela. Fiecare trebuie să ajungă în fișierul lui.
 */
class TwoSavesTest : AppTest() {
    private fun saving(f: Remote) = waitFor("începutul salvării") { shown(S.common.savingState) && f.reading }

    @Test fun `doua documente Word salvate deodata`() {
        val a = docx("A.docx", "Documentul A"); val b = docx("B.docx", "Documentul B")
        val oldA = a.data; val oldB = b.data; val gateA = CountDownLatch(1); val gateB = CountDownLatch(1)
        start(a, "Documentul A"); type("Documentul A", "UNU ")
        a.slowRead = gateA; tapIcon(S.common.save); tap(S.editor.overwrite); saving(a)
        openFromOutside(b); tap(S.common.dontSave); waitText("Documentul B"); settle(3000); type("Documentul B", "DOI ")
        b.slowRead = gateB; tapIcon(S.common.save); tap(S.editor.overwrite); saving(b)
        gateA.countDown(); waitFor("A salvat") { a.writes > 0 && a.data.isNotEmpty() }; settle(500)
        assertTrue("în A.docx a ajuns: ${words(a)}", "UNU" in a.text && "Documentul A" in a.text)
        gateB.countDown(); waitFor("B salvat") { b.writes > 0 && b.data.isNotEmpty() }; settle(500)
        assertTrue("în B.docx a ajuns: ${words(b)}", "DOI" in b.text && "Documentul B" in b.text)
        val copies = Backups.list(context).associate { it.name to it.file.readBytes() }
        assertArrayEquals("copia lui A", oldA, copies["A.docx"]); assertArrayEquals("copia lui B", oldB, copies["B.docx"])
    }

    @Test fun `doua PDF-uri salvate deodata`() {
        val p = pdf("P.pdf", pages = 2); val q = pdf("Q.pdf", pages = 5); val outP = pdf("P nou.pdf", pages = 9); val outQ = pdf("Q nou.pdf", pages = 9)
        val gateP = CountDownLatch(1); val gateQ = CountDownLatch(1)
        start(p, "Pagina 1 din 2"); tapIcon(S.pdf.pen); draw(.4f); outP.slowRead = gateP; tapIcon(S.common.save); choose(outP); waitFor("salvarea lui P") { outP.reading }
        openFromOutside(q); tap(S.common.dontSave); waitText("Pagina 1 din 5"); settle(3000)
        tapIcon(S.pdf.pen); draw(.4f); outQ.slowRead = gateQ; tapIcon(S.common.save); choose(outQ); waitFor("salvarea lui Q") { outQ.reading }
        gateP.countDown(); waitFor("P salvat") { outP.writes > 0 && outP.data.isNotEmpty() }; settle(500)
        assertEquals("pagini în P nou.pdf", 2, outP.pages)
        gateQ.countDown(); waitFor("Q salvat") { outQ.writes > 0 && outQ.data.isNotEmpty() }; settle(500)
        assertEquals("pagini în Q nou.pdf", 5, outQ.pages)
    }

    @Test fun `acelasi document salvat a doua oara cat se mai scrie prima`() {
        val a = docx("A.docx", "Documentul A"); val b = docx("B.docx", "Documentul B"); val before = a.data; val gate = CountDownLatch(1)
        start(a, "Documentul A"); type("Documentul A", "UNU "); a.slowRead = gate; tapIcon(S.common.save); tap(S.editor.overwrite); saving(a)
        a.slowRead = null
        openFromOutside(b); tap(S.common.dontSave); waitText("Documentul B"); settle(3000)
        openFromOutside(a); waitText("Documentul A"); settle(3000); type("Documentul A", "DOI "); tapIcon(S.common.save); tap(S.editor.overwrite); settle(500)
        assertEquals("a doua n-are voie să treacă în față", 0, a.writes)
        gate.countDown(); waitFor("amândouă") { a.writes == 2 && a.data.isNotEmpty() && "DOI" in a.text }; settle(500)
        val copies = Backups.list(context).map { it.file.readBytes() }
        assertEquals(2, copies.size); assertArrayEquals(before, copies[1]); assertTrue("UNU" in documentXml(copies[0]))
    }

    @Test fun `nu raman fisiere temporare in urma`() {
        fun temps() = context.cacheDir.listFiles().orEmpty().map { it.name }.filter { it.startsWith("temp-") || it.startsWith("tip-") }
        val old = listOf("salvare.docx", "original.docx", "editare-1700000000000.pdf", "temp-altadata-1-salvare.pdf").map { java.io.File(context.cacheDir, it).apply { writeText("rămas") } }
        val a = docx("A.docx", "Documentul A"); val p = pdf("P.pdf"); val out = remote("P nou.pdf")
        start(a, "Documentul A"); assertTrue("au rămas: ${old.filter { it.exists() }}", old.none { it.exists() })
        type("Documentul A", "UNU "); tapIcon(S.common.save); tap(S.editor.overwrite); waitFor("salvarea") { a.data.isNotEmpty() && "UNU" in a.text }; settle(500)
        openFromOutside(p); waitText("Pagina 1"); settle(3000); tapIcon(S.pdf.pen); draw(.4f); tapIcon(S.common.save); choose(out); waitText("P nou.pdf")
        assertEquals("doar PDF-ul deschis", 1, temps().size)
        back(); waitText(S.home.newDocument); settle(500); assertEquals(emptyList<String>(), temps())
        assertEquals(emptyList<String>(), java.io.File(context.filesDir, "copii_de_siguranta").list()!!.filter { it.endsWith(".tmp") })
    }

    private fun words(f: Remote) = Regex("<w:t[^>]*>([^<]*)</w:t>").findAll(f.text).joinToString("") { it.groupValues[1] }
}
