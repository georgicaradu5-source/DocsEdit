import android.net.Uri
import androidx.lifecycle.Lifecycle
import com.editordocs.app.Drafts
import com.editordocs.app.core.DocxDocument
import com.editordocs.app.i18n.S
import org.junit.Assert.*
import org.junit.Ignore
import org.junit.Test
import java.io.File
import java.util.concurrent.CountDownLatch

/** Ce ai scris sau ai desenat și n-ai salvat încă. Numerele problemelor sunt cele din ROADMAP.md, „A14”. */
class UnsavedWorkTest : AppTest() {
    /** Ciornele de pe disc, oricum s-ar numi: textul documentului din fiecare. */
    private fun drafts(): List<String> = File(context.filesDir, "ciorna").listFiles { f -> f.name.endsWith(".docx") }.orEmpty().mapNotNull { runCatching { documentXml(it.readBytes()) }.getOrNull() }
    private fun inDraft(text: String) = drafts().any { text in it }
    /** O ciornă rămasă de data trecută: aplicația a fost închisă cu [text] nesalvat în [of]. */
    private fun oldDraft(of: Remote, name: String, text: String) {
        docx("ciorna veche.docx", text)
        Drafts.write(context, DocxDocument.open(File(dir.root, "ciorna veche.docx")).prepareSave(), of.uri, name)
    }

    // ---------- Problema 1: alt fișier deschis peste unul nesalvat ----------

    @Ignore("problema 1")
    @Test fun `alt fisier la cateva clipe dupa ce am scris`() {
        val a = docx("A.docx", "Documentul A"); val b = docx("B.docx", "Documentul B")
        start(a, "Documentul A"); type("Documentul A", "MUNCA ")
        openFromOutside(b); waitFor("întrebarea sau B") { shown(S.common.unsavedTitle) || shown("Documentul B") }
        assertTrue("n-a întrebat nimic", shown(S.common.unsavedTitle))
        assertTrue("documentul A trebuie să fie încă deschis", shown("MUNCA"))
    }

    @Ignore("problema 1")
    @Test fun `alt fisier dupa ce am desenat pe un PDF`() {
        val p = pdf("P.pdf"); val b = docx("B.docx", "Documentul B")
        start(p, "Pagina 1"); tapIcon(S.pdf.pen); draw(.4f); assertTrue(enabled(S.pdf.undoLast))
        openFromOutside(b); waitFor("întrebarea sau B") { shown(S.common.unsavedTitle) || shown("Documentul B") }
        assertTrue("n-a întrebat nimic", shown(S.common.unsavedTitle))
    }

    @Ignore("problema 1")
    @Test fun `ciorna unui document nu o inlocuieste pe a altuia`() {
        val a = docx("A.docx", "Documentul A"); val b = docx("B.docx", "Documentul B")
        oldDraft(a, "A.docx", "MUNCA din A")
        start(b, "Documentul B"); type("Documentul B", "ALTCEVA "); settle(4000)
        waitFor("ciorna lui B") { inDraft("ALTCEVA") }
        assertTrue("ciorna lui A s-a pierdut", inDraft("MUNCA din A"))
    }

    @Test fun `martor - ciorna altui document e oferita cand ajung pe ecranul principal`() {
        val a = docx("A.docx", "Documentul A"); val b = docx("B.docx", "Documentul B")
        oldDraft(a, "A.docx", "MUNCA din A")
        start(b, "Documentul B"); back(); settle(3000)
        waitText(S.main.recover); assertTrue(shown("A.docx"))
    }

    // ---------- Problema 6: scris în timpul salvării ----------

    @Test fun `martor - Inapoi si Salveaza, fara salvare in curs`() {
        val a = docx("A.docx", "Documentul A"); start(a, "Documentul A")
        type("Documentul A", "UNU "); type("Documentul A", "DOI ")
        backToQuestion(); tap(S.common.save); tap(S.editor.overwrite)
        waitFor("salvarea") { a.writes == 1 && "UNU" in a.text }; assertTrue("DOI" in a.text)
    }

    @Ignore("problema 6")
    @Test fun `scriu cat se salveaza, apoi Inapoi si Salveaza`() {
        val a = docx("A.docx", "Documentul A"); start(a, "Documentul A"); type("Documentul A", "UNU ")
        val slow = CountDownLatch(1); a.slowWrite = slow
        tapIcon(S.common.save); tap(S.editor.overwrite); waitFor("scrierea") { a.writing }
        type("Documentul A", "DOI "); backToQuestion(); tap(S.common.save); if (shown(S.editor.overwrite)) tap(S.editor.overwrite)
        slow.countDown(); settle(5000); Thread.sleep(1500); settle(5000)
        assertTrue("„Salvează” n-a salvat ce am scris la urmă", "DOI" in a.text)
    }

    // ---------- Problema 7: desenat în timpul salvării ----------

    @Ignore("problema 7")
    @Test fun `desenez cat se salveaza PDF-ul, apoi Inapoi`() {
        val p = pdf("P.pdf"); val out = remote("P - editat.pdf"); val slow = CountDownLatch(1); out.slowWrite = slow
        start(p, "Pagina 1"); tapIcon(S.pdf.pen); draw(.4f); tapIcon(S.common.save); choose(out); waitFor("scrierea") { out.writing }
        draw(.6f); val accepted = enabled(S.pdf.undoLast)
        slow.countDown(); waitText("P - editat.pdf"); back(); settle(1000)
        assertTrue("desenul făcut între timp nu e în fișier și n-am fost întrebat", !accepted || out.lines == 2 || shown(S.common.unsavedTitle))
    }

    // ---------- Problema 8: ciorna ștearsă la recuperare ----------

    @Test fun `martor - Recupereaza si astept`() {
        oldDraft(docx("A.docx", "Documentul A"), "A.docx", "Munca recuperata")
        start(); tap(S.main.recover); waitText("Munca recuperata"); assertTrue(inDraft("Munca recuperata"))
    }

    @Ignore("problema 8")
    @Test fun `Recupereaza, apoi Inapoi inainte sa se incarce`() {
        val a = docx("A.docx", "Documentul A"); oldDraft(a, "A.docx", "Munca recuperata")
        val slow = CountDownLatch(1); a.slowRead = slow // originalul e pe Drive, rețeaua e lentă
        start(); tap(S.main.recover); back(); settle(500)
        val kept = inDraft("Munca recuperata"); slow.countDown()
        assertTrue("ciorna s-a șters fără să fi fost deschisă", kept)
    }

    // ---------- Problema 12: ciorna doar după o pauză ----------

    @Ignore("problema 12")
    @Test fun `aplicatia trece in fundal imediat dupa ce am scris`() {
        val a = docx("A.docx", "Documentul A"); start(a, "Documentul A"); type("Documentul A", "MUNCA ")
        app!!.moveToState(Lifecycle.State.CREATED)
        val end = System.currentTimeMillis() + 5000
        while (!inDraft("MUNCA") && System.currentTimeMillis() < end) Thread.sleep(50)
        assertTrue("dacă telefonul închide acum aplicația, textul se pierde", inDraft("MUNCA"))
    }

    @Ignore("problema 12")
    @Test fun `scriu fara nicio pauza mai lunga de doua secunde`() {
        val a = docx("A.docx", "Documentul A"); start(a, "Documentul A")
        repeat(20) { type("Documentul A", "x$it "); settle(2000) }
        assertTrue("40 de secunde de scris și nicio ciornă", inDraft("x9"))
    }
}
