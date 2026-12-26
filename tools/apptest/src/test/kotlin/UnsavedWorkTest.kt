import androidx.lifecycle.Lifecycle
import com.editordocs.app.i18n.S
import org.junit.Assert.*
import org.junit.Ignore
import org.junit.Test
import org.json.JSONObject
import java.io.File
import java.util.concurrent.CountDownLatch

private const val DONT_SAVE = "Nu salva"
private const val STAY = "Rămâi aici"

/** Ce ai scris sau ai desenat și n-ai salvat încă. Numerele problemelor sunt cele din ROADMAP.md, „A14”. */
class UnsavedWorkTest : AppTest() {
    /** Ciornele de pe disc, oricum s-ar numi: textul documentului din fiecare. */
    private fun drafts(): List<String> = File(context.filesDir, "ciorna").listFiles { f -> f.name.endsWith(".docx") }.orEmpty().mapNotNull { runCatching { documentXml(it.readBytes()) }.getOrNull() }
    private fun inDraft(text: String) = drafts().any { text in it }
    /** O ciornă rămasă de data trecută, exact cum o scria v0.1.40: aplicația a fost închisă cu [text] nesalvat în [of]. */
    private fun oldDraft(of: Remote, name: String, text: String) {
        val folder = File(context.filesDir, "ciorna").apply { mkdirs() }
        docx("ciorna veche.docx", text); File(dir.root, "ciorna veche.docx").copyTo(File(folder, "ciorna.docx"), overwrite = true)
        File(folder, "ciorna.json").writeText(JSONObject().put("uri", of.uri.toString()).put("name", name).put("time", System.currentTimeMillis() - 60_000).toString())
    }
    private fun waitQuestion() = waitFor("întrebarea") { shown(DONT_SAVE) }

    // ---------- Problema 1: alt fișier deschis peste unul nesalvat ----------

    @Test fun `alt fisier la cateva clipe dupa ce am scris`() {
        val a = docx("A.docx", "Documentul A"); val b = docx("B.docx", "Documentul B")
        start(a, "Documentul A"); type("Documentul A", "MUNCA ")
        openFromOutside(b); waitFor("întrebarea sau B") { shown(S.common.unsavedTitle) || shown("Documentul B") }
        assertTrue("n-a întrebat nimic", shown(S.common.unsavedTitle))
        assertTrue("documentul A trebuie să fie încă deschis", shown("MUNCA"))
    }

    @Test fun `alt fisier dupa ce am desenat pe un PDF`() {
        val p = pdf("P.pdf"); val b = docx("B.docx", "Documentul B")
        start(p, "Pagina 1"); tapIcon(S.pdf.pen); draw(.4f); assertTrue(enabled(S.pdf.undoLast))
        openFromOutside(b); waitFor("întrebarea sau B") { shown(S.common.unsavedTitle) || shown("Documentul B") }
        assertTrue("n-a întrebat nimic", shown(S.common.unsavedTitle))
    }

    @Test fun `ciorna unui document nu o inlocuieste pe a altuia`() {
        val a = docx("A.docx", "Documentul A"); val b = docx("B.docx", "Documentul B")
        oldDraft(a, "A.docx", "MUNCA din A")
        start(b, "Documentul B"); type("Documentul B", "ALTCEVA "); settle(5100)
        waitFor("ciorna lui B") { inDraft("ALTCEVA") }
        assertTrue("ciorna lui A s-a pierdut", inDraft("MUNCA din A"))
    }

    @Test fun `martor - ciorna altui document e oferita cand ajung pe ecranul principal`() {
        val a = docx("A.docx", "Documentul A"); val b = docx("B.docx", "Documentul B")
        oldDraft(a, "A.docx", "MUNCA din A")
        start(b, "Documentul B"); back(); settle(3000)
        waitText(S.main.recover); assertTrue(shown("A.docx"))
    }

    @Test fun `alt fisier - Salveaza`() {
        val a = docx("A.docx", "Documentul A"); val b = docx("B.docx", "Documentul B")
        start(a, "Documentul A"); type("Documentul A", "MUNCA "); openFromOutside(b); waitQuestion()
        assertTrue(shown("A.docx") && shown("B.docx"))
        tap(S.common.save); tap(S.editor.overwrite); waitText("Documentul B"); settle(3000)
        assertTrue("MUNCA" in a.text); assertEquals("a rămas o ciornă după salvare", 0, drafts().size)
    }

    @Test fun `alt fisier - Salveaza, dar renunt la suprascriere`() {
        val a = docx("A.docx", "Documentul A"); val b = docx("B.docx", "Documentul B")
        start(a, "Documentul A"); type("Documentul A", "MUNCA "); openFromOutside(b); waitQuestion()
        tap(S.common.save); tap(S.common.cancel); settle(3000)
        assertTrue("trebuie să rămână în A", shown("MUNCA") && !shown("Documentul B"))
    }

    @Test fun `alt fisier - Nu salva`() {
        val a = docx("A.docx", "Documentul A"); val b = docx("B.docx", "Documentul B"); val before = a.data
        start(a, "Documentul A"); type("Documentul A", "MUNCA "); settle(5100); assertTrue(inDraft("MUNCA"))
        openFromOutside(b); waitQuestion(); tap(DONT_SAVE); waitText("Documentul B"); settle(3000)
        assertArrayEquals(before, a.data); assertEquals("am renunțat la modificări, deci și la ciornă", 0, drafts().size)
    }

    @Test fun `alt fisier - Ramai aici`() {
        val a = docx("A.docx", "Documentul A"); val b = docx("B.docx", "Documentul B")
        start(a, "Documentul A"); type("Documentul A", "MUNCA "); openFromOutside(b); waitQuestion(); tap(STAY); settle(5100)
        assertTrue(shown("MUNCA") && !shown("Documentul B") && !shown(DONT_SAVE)); assertTrue(inDraft("MUNCA"))
        openFromOutside(b); waitQuestion() // a doua oară întreabă iar
    }

    @Test fun `alt fisier cu ecranul de detalii deschis`() {
        val a = docx("A.docx", "Documentul A"); val b = docx("B.docx", "Documentul B")
        start(a, "Documentul A"); type("Documentul A", "MUNCA "); tapIcon(S.editor.more); tap(S.details.title); waitText(S.details.fileSection)
        openFromOutside(b); waitQuestion(); tap(S.common.save); tap(S.editor.overwrite); waitText("Documentul B"); assertTrue("MUNCA" in a.text)
    }

    @Test fun `alt fisier peste un PDF desenat - Salveaza si Nu salva`() {
        val p = pdf("P.pdf"); val b = docx("B.docx", "Documentul B"); val out = remote("P - editat.pdf")
        start(p, "Pagina 1"); tapIcon(S.pdf.pen); draw(.4f); openFromOutside(b); waitQuestion(); tap(STAY); settle(500); assertTrue(enabled(S.pdf.undoLast))
        openFromOutside(b); waitQuestion(); tap(S.common.save); choose(out); waitText("Documentul B"); assertEquals(1, out.lines)
        openFromOutside(p); waitText("Pagina 1"); settle(6000); tapIcon(S.pdf.pen); draw(.4f)
        openFromOutside(b); waitQuestion(); tap(DONT_SAVE); waitText("Documentul B")
    }

    @Test fun `martor - alt fisier peste unul fara modificari se deschide direct`() {
        start(docx("A.docx", "Documentul A"), "Documentul A"); openFromOutside(docx("B.docx", "Documentul B")); waitText("Documentul B")
        assertFalse(shown(DONT_SAVE))
    }

    @Test fun `deschid din nou chiar documentul la care lucrez - raman in el, fara intrebare`() {
        val a = docx("A.docx", "Documentul A"); start(a, "Documentul A"); type("Documentul A", "MUNCA ")
        openFromOutside(a); settle(3000)
        assertTrue(shown("MUNCA") && !shown(DONT_SAVE))
        val p = pdf("P.pdf"); openFromOutside(p); waitQuestion(); tap(DONT_SAVE); waitText("Pagina 1"); settle(6000); tapIcon(S.pdf.pen); draw(.4f)
        openFromOutside(p); settle(3000); assertTrue(enabled(S.pdf.undoLast) && !shown(DONT_SAVE))
    }

    @Test fun `salvez ca alt fisier, apoi deschid iar originalul`() {
        val a = docx("A.docx", "Documentul A"); val c = remote("C.docx"); start(a, "Documentul A"); type("Documentul A", "MUNCA ")
        tapIcon(S.editor.more); tap(S.editor.saveAs); choose(c); waitText("C.docx"); settle(4000); assertTrue("MUNCA" in c.text)
        openFromOutside(a); waitFor("documentul A, așa cum era") { shown("A.docx") && !shown("MUNCA") }
    }

    @Test fun `deschid din nou documentul care are o ciorna - ma intreaba`() {
        val a = docx("A.docx", "Documentul A"); oldDraft(a, "A.docx", "MUNCA din A")
        app = androidx.test.core.app.ActivityScenario.launch(android.content.Intent(android.content.Intent.ACTION_VIEW, a.uri).setClass(context, com.editordocs.app.MainActivity::class.java)); settle(6000)
        waitText(S.main.recover); tap(S.main.recover); waitText("MUNCA din A")
    }

    @Test fun `doua ciorne - le ofera pe rand`() {
        val a = docx("A.docx", "Documentul A"); val b = docx("B.docx", "Documentul B"); oldDraft(a, "A.docx", "MUNCA din A")
        start(b, "Documentul B"); type("Documentul B", "ALTCEVA "); settle(5100); waitFor("ciorna lui B") { inDraft("ALTCEVA") }; app!!.close()
        start(); waitText(S.main.recover); assertTrue("întâi cea mai nouă", shown("B.docx"))
        tap(S.main.discardChanges); waitText("A.docx"); tap(S.main.recover); waitText("MUNCA din A")
        assertFalse(inDraft("ALTCEVA"))
    }

    // ---------- Problema 2: ciorna nu schimbă documentul la care lucrezi, nici ce face „Anulează” ----------

    /** Scrie fără nicio pauză de [n] ori câte jumătate de secundă, deci peste mai multe ciorne. */
    private fun typeOn(n: Int, word: String) = repeat(n) { type("Documentul A", "$word$it "); rule.mainClock.advanceTimeBy(500) }

    @Test fun `Anuleaza ia tot ce am scris fara pauza, si daca intre timp s-a scris ciorna`() {
        start(docx("A.docx", "Documentul A"), "Documentul A"); typeOn(26, "x"); waitFor("ciorna") { inDraft("x3") }; settle(1000)
        tapIcon(S.common.undo); assertFalse("a rămas ce era în ciornă: ${screen()}", shown("x3")); assertTrue(shown("Documentul A") && !enabled(S.common.undo))
        tapIcon(S.common.redo); assertTrue(shown("x3") && shown("x25"))
    }

    @Test fun `ce scriu dupa o pauza se anuleaza separat, si daca ciorna s-a scris chiar inainte de pauza`() {
        start(docx("A.docx", "Documentul A"), "Documentul A"); typeOn(26, "x")
        repeat(11) { type("Documentul A", "p$it "); settle(1000); type("Documentul A", "q$it "); settle(1100) }
        tapIcon(S.common.undo); assertTrue(shown("p10") && !shown("q10"))
        tapIcon(S.common.undo); assertTrue(shown("q9") && !shown("p10"))
    }

    // ---------- Problema 6: scris în timpul salvării ----------

    @Test fun `martor - Inapoi si Salveaza, fara salvare in curs`() {
        val a = docx("A.docx", "Documentul A"); start(a, "Documentul A")
        type("Documentul A", "UNU "); type("Documentul A", "DOI ")
        backToQuestion(); tap(S.common.save); tap(S.editor.overwrite)
        waitFor("salvarea") { a.writes == 1 && "UNU" in a.text }; assertTrue("DOI" in a.text)
    }

    @Test fun `scriu cat se salveaza, apoi Inapoi si Salveaza`() {
        val a = docx("A.docx", "Documentul A"); start(a, "Documentul A"); type("Documentul A", "UNU ")
        val slow = CountDownLatch(1); a.slowWrite = slow
        tapIcon(S.common.save); tap(S.editor.overwrite); waitFor("scrierea") { a.writing }
        type("Documentul A", "DOI "); backToQuestion(); tap(S.common.save)
        slow.countDown(); tapIfAsked(S.editor.overwrite, orElse = S.home.recents); waitFor("ieșirea") { shown(S.home.recents) }
        assertTrue("„Salvează” n-a salvat ce am scris la urmă", "DOI" in a.text)
    }

    @Test fun `scriu cat se salveaza la iesire - salveaza si restul inainte sa iasa`() {
        val a = docx("A.docx", "Documentul A"); start(a, "Documentul A"); type("Documentul A", "UNU ")
        val slow = CountDownLatch(1); a.slowWrite = slow
        backToQuestion(); tap(S.common.save); tap(S.editor.overwrite); waitFor("scrierea") { a.writing }
        type("Documentul A", "DOI "); slow.countDown(); tapIfAsked(S.editor.overwrite, orElse = S.home.recents)
        waitFor("ieșirea") { shown(S.home.recents) }; settle(3000)
        assertTrue("a ieșit fără ultimul text", "DOI" in a.text); assertEquals(0, drafts().size)
    }

    @Test fun `alt fisier vine cat se salveaza - Salveaza pastreaza tot`() {
        val a = docx("A.docx", "Documentul A"); val b = docx("B.docx", "Documentul B"); start(a, "Documentul A"); type("Documentul A", "UNU ")
        val slow = CountDownLatch(1); a.slowWrite = slow
        tapIcon(S.common.save); tap(S.editor.overwrite); waitFor("scrierea") { a.writing }
        type("Documentul A", "DOI "); openFromOutside(b); waitQuestion(); tap(S.common.save)
        slow.countDown(); tapIfAsked(S.editor.overwrite, orElse = "Documentul B"); waitText("Documentul B"); assertTrue("DOI" in a.text)
    }

    @Test fun `a doua suprascriere cere si ea voie, iar daca renunt raman in document`() {
        val a = docx("A.docx", "Documentul A"); start(a, "Documentul A"); type("Documentul A", "UNU ")
        val slow = CountDownLatch(1); a.slowWrite = slow
        tapIcon(S.common.save); tap(S.editor.overwrite); waitFor("scrierea") { a.writing }
        type("Documentul A", "DOI "); backToQuestion(); tap(S.common.save)
        slow.countDown(); settle(5000); waitText(S.editor.overwrite); assertEquals("a scris fără răspunsul meu", 1, a.writes)
        tap(S.common.cancel); settle(5000)
        assertTrue(shown("DOI") && shown(S.common.unsavedState)); assertEquals(1, a.writes)
    }

    @Test fun `Salveaza ca, cat se salveaza inca - se scrie si al doilea fisier`() {
        val a = docx("A.docx", "Documentul A"); val c = remote("C.docx"); start(a, "Documentul A"); type("Documentul A", "UNU ")
        val slow = CountDownLatch(1); a.slowWrite = slow
        tapIcon(S.common.save); tap(S.editor.overwrite); waitFor("scrierea") { a.writing }
        type("Documentul A", "DOI "); tapIcon(S.editor.more); tap(S.editor.saveAs); choose(c)
        slow.countDown(); waitFor("fișierul ales la „Salvează ca”") { c.writes > 0 && "DOI" in c.text }; waitText("C.docx")
        assertTrue("UNU" in a.text && "DOI" !in a.text)
    }

    // ---------- Problema 7: desenat în timpul salvării ----------

    @Test fun `desenez cat se salveaza PDF-ul, apoi Inapoi`() {
        val p = pdf("P.pdf"); val out = remote("P - editat.pdf"); val slow = CountDownLatch(1); out.slowWrite = slow
        start(p, "Pagina 1"); tapIcon(S.pdf.pen); draw(.4f); tapIcon(S.common.save); choose(out); waitFor("scrierea") { out.writing }
        draw(.6f); val accepted = enabled(S.pdf.undoLast)
        slow.countDown(); waitText("P - editat.pdf"); back(); settle(1000)
        assertTrue("desenul făcut între timp nu e în fișier și n-am fost întrebat", !accepted || out.lines == 2 || shown(S.common.unsavedTitle))
    }

    @Test fun `cat se salveaza PDF-ul nu pot desena, anula sau sterge, iar dupa aceea pot`() {
        val p = pdf("P.pdf", pages = 2); val out = remote("P - editat.pdf"); val slow = CountDownLatch(1); out.slowWrite = slow
        start(p, "Pagina 1"); tapIcon(S.pdf.pen); draw(.4f); tapIcon(S.common.save); choose(out); waitFor("scrierea") { out.writing }
        draw(.6f); assertFalse(enabled(S.pdf.undoLast)); tapIcon(S.pdf.deletePage); assertFalse(shown(S.pdf.deletePageTitle))
        slow.countDown(); waitText("P - editat.pdf"); settle(500)
        tapIcon(S.pdf.undoLast); assertFalse("desenul din timpul salvării n-ar fi trebuit primit", enabled(S.pdf.undoLast))
        draw(.6f); assertTrue(enabled(S.pdf.undoLast)); back(); waitText(S.common.unsavedTitle)
    }

    @Test fun `ies cu Salveaza cat se salveaza deja PDF-ul - asteapta, nu cere inca un loc`() {
        val p = pdf("P.pdf"); val out = remote("P - editat.pdf"); val slow = CountDownLatch(1); out.slowWrite = slow
        start(p, "Pagina 1"); tapIcon(S.pdf.pen); draw(.4f); tapIcon(S.common.save); choose(out); waitFor("scrierea") { out.writing }
        back(); waitText(S.common.unsavedTitle); tap(S.common.save); assertFalse("a cerut încă un loc pentru fișier", asksForPlace())
        slow.countDown(); waitFor("ieșirea") { shown(S.home.recents) }; assertEquals(1, out.lines)
    }

    @Test fun `a doua salvare a PDF-ului, imediat dupa prima - desenul ramane blocat`() {
        val p = pdf("P.pdf"); val one = remote("P - editat.pdf"); val two = remote("P2.pdf"); val slow = CountDownLatch(1); two.slowWrite = slow
        start(p, "Pagina 1"); tapIcon(S.pdf.pen); draw(.4f); tapIcon(S.common.save); choose(one); waitText("P - editat.pdf")
        draw(.5f); tapIcon(S.common.save); choose(two); waitFor("a doua scriere") { two.writing }
        settle(12000) // dispare mesajul primei salvări
        draw(.6f); assertFalse("se poate desena cât se salvează", enabled(S.pdf.undoLast))
        slow.countDown(); waitText("P2.pdf")
    }

    @Test fun `desenez imediat dupa salvare, apoi ies cu Salveaza - iese`() {
        val p = pdf("P.pdf"); val one = remote("P - editat.pdf"); val two = remote("P2.pdf")
        start(p, "Pagina 1"); tapIcon(S.pdf.pen); draw(.4f); tapIcon(S.common.save); choose(one); waitText("P - editat.pdf")
        draw(.5f); back(); tap(S.common.save); settle(12000); choose(two)
        waitFor("ieșirea") { shown(S.home.recents) }; assertEquals(2, two.lines)
    }

    // ---------- Problema 8: ciorna ștearsă la recuperare ----------

    @Test fun `martor - Recupereaza si astept`() {
        oldDraft(docx("A.docx", "Documentul A"), "A.docx", "Munca recuperata")
        start(); tap(S.main.recover); waitText("Munca recuperata"); assertTrue(inDraft("Munca recuperata"))
    }

    @Test fun `Recupereaza, apoi Inapoi inainte sa se incarce`() {
        val a = docx("A.docx", "Documentul A"); oldDraft(a, "A.docx", "Munca recuperata")
        val slow = CountDownLatch(1); a.slowRead = slow // originalul e pe Drive, rețeaua e lentă
        start(); tap(S.main.recover); back(); settle(500)
        val kept = inDraft("Munca recuperata"); slow.countDown()
        assertTrue("ciorna s-a șters fără să fi fost deschisă", kept)
    }

    @Test fun `o ciorna care nu se deschide ramane pana renunt eu la ea`() {
        val a = docx("A.docx", "Documentul A"); oldDraft(a, "A.docx", "Munca recuperata")
        val file = File(context.filesDir, "ciorna/ciorna.docx"); file.writeBytes(file.readBytes().copyOf(1000)) // stricată
        start(); tap(S.main.recover); settle(1000); back(); settle(500)
        assertTrue("ciorna s-a șters fără să fi fost deschisă", file.exists())
        tap(S.main.discardChanges); settle(500); assertFalse(file.exists())
    }

    @Test fun `ies fara salvare dintr-o ciorna recuperata - am renuntat la ea`() {
        val a = docx("A.docx", "Documentul A"); val before = a.data; oldDraft(a, "A.docx", "Munca recuperata")
        start(); tap(S.main.recover); waitText("Munca recuperata"); settle(500); back(); tap(S.common.exitWithoutSaving); settle(1000)
        assertEquals(0, drafts().size); assertArrayEquals(before, a.data); assertFalse(shown(S.main.recover))
    }

    // ---------- Bănuiala b1: ciorna veche oferită după ce am terminat cu documentul ----------

    @Test fun `ies cat se scrie ciorna - nu ramane nimic de oferit`() {
        val a = docx("A.docx", "Documentul A", weight = 40_000_000); start(a, "Documentul A"); type("Documentul A", "MUNCA ") // mare: ciorna se scrie câteva clipe
        rule.mainClock.advanceTimeBy(5100) // începe scrierea ciornei
        backToQuestion(); tap(S.common.exitWithoutSaving); waitFor("ieșirea") { shown(S.home.recents) }
        repeat(40) { Thread.sleep(100); rule.waitForIdle() }
        assertEquals("am renunțat la modificări, dar ciorna a rămas", 0, drafts().size)
    }

    // ---------- Problema 12: ciorna doar după o pauză ----------

    @Test fun `aplicatia trece in fundal imediat dupa ce am scris`() {
        val a = docx("A.docx", "Documentul A"); start(a, "Documentul A"); type("Documentul A", "MUNCA ")
        app!!.moveToState(Lifecycle.State.CREATED)
        val end = System.currentTimeMillis() + 5000
        while (!inDraft("MUNCA") && System.currentTimeMillis() < end) Thread.sleep(50)
        assertTrue("dacă telefonul închide acum aplicația, textul se pierde", inDraft("MUNCA"))
    }

    @Test fun `scriu fara nicio pauza mai lunga de doua secunde`() {
        val a = docx("A.docx", "Documentul A"); start(a, "Documentul A")
        repeat(20) { type("Documentul A", "x$it "); settle(2000) }
        assertTrue("40 de secunde de scris și nicio ciornă", inDraft("x9"))
    }

    @Test fun `document mare - ciorna se scrie mai rar, dar tot imediat ce plec din aplicatie`() {
        val a = docx("A.docx", "Documentul A", weight = 15_000_000); start(a, "Documentul A")
        type("Documentul A", "UNU "); settle(5100); waitFor("prima ciornă") { inDraft("UNU") }
        type("Documentul A", "DOI "); repeat(5) { settle(5000) }; Thread.sleep(2000)
        assertFalse("scrie 15 MB la fiecare 5 secunde", inDraft("DOI"))
        repeat(8) { settle(5000) }; waitFor("a doua ciornă") { inDraft("DOI") }
        type("Documentul A", "TREI "); app!!.moveToState(Lifecycle.State.CREATED)
        val end = System.currentTimeMillis() + 10_000
        while (!inDraft("TREI") && System.currentTimeMillis() < end) Thread.sleep(50)
        assertTrue("dacă telefonul închide acum aplicația, textul se pierde", inDraft("TREI"))
    }
}
