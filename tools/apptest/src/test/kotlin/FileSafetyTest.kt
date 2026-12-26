import com.editordocs.app.*
import com.editordocs.app.core.DocxDocument
import com.editordocs.app.i18n.S
import org.junit.Assert.*
import org.junit.Test
import java.io.File
import java.io.FileNotFoundException
import java.io.RandomAccessFile

/** Suprascrierea și restaurarea: documentul vechi nu are voie să dispară. Numerele problemelor sunt cele din ROADMAP.md, „A14”. */
class FileSafetyTest : AppTest() {
    private fun copies() = Backups.list(context)
    private fun opens(data: ByteArray) = runCatching { DocxDocument.open(File(dir.root, "verificare.docx").apply { writeBytes(data) }) }.isSuccess

    @Test fun `martor - scriu, salvez, e in fisier, iar versiunea veche e in copii`() {
        val a = docx("A.docx", "Documentul A"); val before = a.data
        start(a, "Documentul A"); type("Documentul A", "MUNCA ")
        tapIcon(S.common.save); tap(S.editor.overwrite)
        waitFor("salvarea") { "MUNCA" in a.text }
        assertArrayEquals(before, copies().single().file.readBytes())
    }

    @Test fun `martor - scrierea cade la jumatate, versiunea veche e pusa la loc`() {
        val a = docx("A.docx", "Documentul A", weight = 200_000); val before = a.data
        a.failAfter = { n -> if (n == 1) 60_000 else null }
        start(a, "Documentul A"); type("Documentul A", "MUNCA ")
        tapIcon(S.common.save); tap(S.editor.overwrite)
        waitFor("punerea la loc") { a.writes == 2 && a.data.size == before.size }
        assertArrayEquals(before, a.data)
    }

    @Test fun `restaurez cea mai veche copie cand lista e plina`() {
        val a = docx("Lucrare.docx", "Versiunea 0")
        for (v in 1..Backups.PER_DOCUMENT) { // salvări obișnuite peste același document
            val previous = Backups.beforeOverwrite(context, a.uri, "Lucrare.docx", null) { it }
            val next = Sample.zip(File(dir.root, "nou.docx"), Sample.parts().also { it["word/document.xml"] = Sample.documentXml(Sample.p(Sample.run("Versiunea $v"))).toByteArray() })
            SafeSave.replace(context, next, a.uri, previous); Thread.sleep(5)
        }
        assertEquals(Backups.PER_DOCUMENT, copies().size)
        ListOrder.setBackupSort(context, BackupSort.OLDEST)
        start(); tap(S.home.backups); waitText("Lucrare.docx")
        tapIcon(S.home.options); tap(S.backups.restore); waitText(S.backups.restoreTitle); tap(S.backups.restore)
        waitFor("restaurarea") { "Versiunea 0" in a.text }
        assertTrue("și versiunea de dinainte trebuie păstrată", copies().any { "Versiunea 10" in documentXml(it.file.readBytes()) })
    }

    @Test fun `salveaza ca peste un document existent, scrierea cade la jumatate`() {
        val a = docx("A.docx", "Documentul A", weight = 200_000); val old = docx("Contract.docx", "Contractul vechi", weight = 200_000); val before = old.data
        old.failAfter = { 60_000 }
        start(a, "Documentul A"); tapIcon(S.editor.more); tap(S.editor.saveAs); choose(old)
        waitFor("încercarea de scriere") { old.writes > 0 }; settle(4000)
        assertTrue("documentul vechi nu mai e nicăieri", old.data.contentEquals(before) || copies().any { it.file.readBytes().contentEquals(before) })
    }

    @Test fun `PDF-ul salvat peste un PDF existent, scrierea cade la jumatate`() {
        val p = pdf("P.pdf"); val old = pdf("Factura.pdf", pages = 200); val before = old.data
        old.failAfter = { 400 }
        start(p, "Pagina 1"); tapIcon(S.pdf.pen); draw(.4f); tapIcon(S.common.save); choose(old)
        waitFor("încercarea de scriere") { old.writes > 0 }; settle(4000)
        assertTrue("PDF-ul vechi nu mai e nicăieri", old.data.contentEquals(before) || File(context.filesDir, "copii_de_siguranta").walk().any { it.isFile && it.readBytes().contentEquals(before) })
    }

    @Test fun `exportul PDF peste un PDF existent, scrierea cade la jumatate`() {
        val a = docx("A.docx", "Documentul A"); val old = pdf("Factura.pdf", pages = 200); val before = old.data
        old.failAfter = { 400 }
        start(a, "Documentul A"); tapIcon(S.editor.more); tap(S.editor.exportPdf); waitFor("alegerea locului") { asksForPlace() }; choose(old)
        waitFor("încercarea de scriere") { old.writes > 0 }; settle(4000)
        assertArrayEquals(before, copies().single().file.readBytes())
    }

    @Test fun `Salveaza copia peste un fisier existent - si el ramane in copii`() {
        val a = docx("A.docx", "Documentul A"); val old = docx("Contract.docx", "Contractul vechi"); val before = old.data; val first = a.data
        Backups.beforeOverwrite(context, a.uri, "A.docx", null) { it }
        start(); tap(S.home.backups); waitText("A.docx"); tapIcon(S.home.options); tap(S.backups.saveAs); choose(old)
        waitText(S.backups.saved("Contract.docx"))
        assertArrayEquals(first, old.data)
        assertTrue("contractul vechi nu mai e nicăieri", copies().any { it.name == "Contract.docx" && it.file.readBytes().contentEquals(before) })
    }

    @Test fun `un fisier nou nu lasa nicio copie`() {
        val a = docx("A.docx", "Documentul A"); val new = remote("Nou.docx")
        start(a, "Documentul A"); tapIcon(S.editor.more); tap(S.editor.saveAs); choose(new)
        waitFor("salvarea") { new.data.isNotEmpty() && "Documentul A" in new.text }; settle(500)
        assertEquals(0, copies().size)
    }

    /** O copie veche de [mb] MB, din care pe disc nu se scrie aproape nimic. */
    private fun bigCopy(i: Int, ext: String, mb: Long) {
        val folder = File(context.filesDir, "copii_de_siguranta").apply { mkdirs() }
        RandomAccessFile(File(folder, "copie_veche_$i.$ext"), "rw").use { it.setLength(mb * 1024 * 1024) }
        File(folder, "copie_veche_$i.json").writeText("""{"name":"Vechi $i.$ext","uri":"content://alta.aplicatie/vechi$i","time":${1000 + i}}""")
    }

    @Test fun `un PDF mare nu scoate nicio copie Word`() {
        repeat(29) { bigCopy(it, "docx", 10) } // sertarul Word e aproape plin: 290 din 300 MB
        repeat(9) { bigCopy(100 + it, "pdf", 10) } // și cel de PDF: 90 din 100 MB
        val old = remote("Album.pdf", "%PDF-1.4\n".toByteArray() + ByteArray(60 * 1024 * 1024 - 9))
        val copy = Backups.beforeOverwrite(context, old.uri, "Album.pdf", null) { it }!!
        assertEquals("au dispărut copii Word", 29, copies().count { !it.isPdf })
        // Fac loc doar PDF-urile, cele mai vechi primele: 60 MB noi + 4 vechi de câte 10.
        assertEquals(listOf("Album.pdf") + (108 downTo 105).map { "Vechi $it.pdf" }, copies().filter { it.isPdf }.map { it.name })
        assertEquals(old.data.size.toLong(), copy.length())
    }

    @Test fun `un PDF cat tot sertarul ramane in copii, iar Word nu pateste nimic`() {
        repeat(29) { bigCopy(it, "docx", 10) }; repeat(3) { bigCopy(100 + it, "pdf", 10) }
        val old = remote("Urias.pdf", "%PDF-1.4\n".toByteArray() + ByteArray(110 * 1024 * 1024))
        Backups.beforeOverwrite(context, old.uri, "Urias.pdf", null) { it }
        assertEquals(29, copies().count { !it.isPdf }); assertEquals(listOf("Urias.pdf"), copies().filter { it.isPdf }.map { it.name })
        // Următorul PDF, oricât de mic, îi ia locul; tot fără să atingă Word.
        Thread.sleep(5); Backups.beforeOverwrite(context, pdf("Mic.pdf").uri, "Mic.pdf", null) { it }
        assertEquals(29, copies().count { !it.isPdf }); assertEquals(listOf("Mic.pdf"), copies().filter { it.isPdf }.map { it.name })
    }

    @Test fun `copia unui PDF se vede in lista, se deschide si se restaureaza`() {
        val old = pdf("Factura.pdf", pages = 3); val before = old.data
        for (i in 0..4) { Backups.beforeOverwrite(context, old.uri, "Factura.pdf", null) { it }; old.data = pdf("alt$i.pdf", pages = 4 + i).data; Thread.sleep(5) }
        assertEquals("se păstrează ultimele 3", Backups.PER_PDF, copies().size)
        val last = copies().first().file.readBytes(); assertFalse(last.contentEquals(before))
        start(); tap(S.home.backups); waitText("Factura.pdf")
        tapIcon(S.home.options); tap(S.backups.restore); waitText(S.backups.restoreTitle); tap(S.backups.restore)
        waitText(S.backups.restored("Factura.pdf")); assertArrayEquals(last, old.data)
        settle(5000); tapIcon(S.home.options); tap(S.backups.open); waitText("Pagina 1 din")
    }

    /** Problema 5, reparată în PR 7. */
    @Test fun `un PDF desenat se salveaza`() {
        val p = pdf("P.pdf"); val before = p.data; val out = remote("P - editat.pdf")
        start(p, "Pagina 1"); tapIcon(S.pdf.pen); draw(.4f); draw(.6f); tapIcon(S.common.save); choose(out)
        waitText("P - editat.pdf")
        assertEquals(2, out.lines)
        assertArrayEquals("originalul nu se atinge", before, p.data)
    }

    @Test fun `prima scriere iese taiata, a doua nu se mai poate deschide`() {
        val a = docx("A.docx", "Documentul A", weight = 200_000); val before = a.data
        a.silentCut = { n -> if (n == 1) 50_000 else null }; a.openError = { n -> if (n == 2) FileNotFoundException("offline") else null }
        start(a, "Documentul A"); type("Documentul A", "MUNCA "); tapIcon(S.common.save); tap(S.editor.overwrite)
        waitFor("a doua încercare") { a.writes >= 2 }; settle(4000)
        assertTrue("fișierul a rămas tăiat", a.data.contentEquals(before) || opens(a.data))
    }

    @Test fun `dupa scriere nu se mai lasa citit - nu spune Salvat, versiunea veche ramane in copii`() {
        val a = docx("A.docx", "Documentul A", weight = 200_000); val before = a.data
        a.silentCut = { 50_000 }; a.onWrite = { a.canRead = false }
        start(a, "Documentul A"); type("Documentul A", "MUNCA "); tapIcon(S.common.save); tap(S.editor.overwrite)
        waitText(S.errors.saveCheck(SafeSave.Failure.NOT_RESTORED))
        assertTrue(shown(S.common.unsavedState) && shown("MUNCA"))
        assertTrue("versiunea veche nu mai e nicăieri", copies().any { it.file.readBytes().contentEquals(before) })
    }

    @Test fun `nu se poate face copie de siguranta - nu scriem peste document fara sa intrebam`() {
        val a = docx("A.docx", "Documentul A", weight = 200_000)
        start(a, "Documentul A"); type("Documentul A", "UNU "); tapIcon(S.common.save); tap(S.editor.overwrite)
        waitFor("prima salvare") { a.data.isNotEmpty() && "UNU" in a.text }; settle(4000)
        val before = a.data; a.canRead = false; a.failAfter = { 60_000 }
        type("Documentul A", "DOI "); tapIcon(S.common.save); tap(S.editor.overwrite); settle(6000)
        assertArrayEquals("s-a scris peste document fără nicio copie", before, a.data)
    }

    // ---------- Fără copie de siguranță: cele trei răspunsuri ----------

    private fun waitStopped(name: String) { waitText(S.backups.cannotKeepTitle); assertTrue(shown(S.backups.cannotKeepText(name, noSpace = false))) }
    /** Documentul A, salvat o dată, care nu se mai lasă citit; „DOI” e scris și încă nesalvat. */
    private fun unreadable(): Remote {
        val a = docx("A.docx", "Documentul A")
        start(a, "Documentul A"); type("Documentul A", "UNU "); tapIcon(S.common.save); tap(S.editor.overwrite)
        waitFor("prima salvare") { a.data.isNotEmpty() && "UNU" in a.text }; settle(4000)
        a.canRead = false
        type("Documentul A", "DOI "); return a
    }

    @Test fun `fara copie - Renunta`() {
        val a = unreadable(); val before = a.data; val writes = a.writes
        tapIcon(S.common.save); tap(S.editor.overwrite); waitStopped("A.docx"); tap(S.common.discard); settle(1000)
        assertArrayEquals(before, a.data); assertEquals(writes, a.writes)
        assertTrue(shown("DOI") && shown(S.common.unsavedState) && !shown(S.backups.cannotKeepTitle))
        a.canRead = true; tapIcon(S.common.save); tap(S.editor.overwrite) // s-a întors: salvarea merge, spre același fișier
        waitFor("salvarea") { a.data.isNotEmpty() && "DOI" in a.text }
        assertTrue(copies().any { it.file.readBytes().contentEquals(before) })
    }

    @Test fun `fara copie - Salveaza oricum`() {
        val a = unreadable()
        tapIcon(S.common.save); tap(S.editor.overwrite); waitStopped("A.docx"); tap(S.backups.saveAnyway)
        waitFor("salvarea") { a.data.isNotEmpty() && "DOI" in a.text }; settle(500); assertFalse(shown(S.common.unsavedState))
    }

    @Test fun `fara copie - Salveaza ca, si apoi pleaca asa cum am cerut`() {
        val a = unreadable(); val before = a.data; val c = remote("C.docx")
        backToQuestion(); tap(S.common.save); tap(S.editor.overwrite); waitStopped("A.docx")
        tap(S.editor.saveAs); choose(c); waitText(S.home.newDocument)
        assertArrayEquals(before, a.data); assertTrue("DOI" in c.text)
    }

    @Test fun `Salveaza ca peste un fisier care nu se poate citi - intreaba`() {
        val a = docx("A.docx", "Documentul A"); val old = docx("Contract.docx", "Contractul vechi"); val before = old.data; old.canRead = false
        start(a, "Documentul A"); tapIcon(S.editor.more); tap(S.editor.saveAs); choose(old)
        waitStopped("Contract.docx"); assertArrayEquals(before, old.data)
        tap(S.backups.saveAnyway); waitFor("salvarea") { !old.data.contentEquals(before) && "Documentul A" in old.text }
    }

    @Test fun `PDF peste un fisier care nu se poate citi - intreaba, iar desenul nu se pierde`() {
        val p = pdf("P.pdf"); val old = pdf("Factura.pdf", pages = 5); val before = old.data; old.canRead = false; val out = remote("Alta.pdf")
        start(p, "Pagina 1"); tapIcon(S.pdf.pen); draw(.4f); tapIcon(S.common.save); choose(old)
        waitStopped("Factura.pdf"); tap(S.common.discard); assertArrayEquals(before, old.data); assertTrue(enabled(S.pdf.undoLast))
        tapIcon(S.common.save); choose(old); waitStopped("Factura.pdf"); tap(S.editor.saveAs); choose(out); waitText("Alta.pdf")
        assertArrayEquals(before, old.data); assertEquals(1, out.lines)
        tapIcon(S.common.save); choose(old); waitStopped("Factura.pdf"); tap(S.backups.saveAnyway); waitFor("salvarea") { !old.data.contentEquals(before) }
    }

    @Test fun `exportul PDF peste un fisier care nu se poate citi - intreaba`() {
        val a = docx("A.docx", "Documentul A"); val old = pdf("Factura.pdf", pages = 5); val before = old.data; old.canRead = false; val out = remote("Alta.pdf")
        fun export() { tapIcon(S.editor.more); tap(S.editor.exportPdf); waitFor("alegerea locului") { asksForPlace() }; choose(old); waitStopped("Factura.pdf") }
        start(a, "Documentul A"); export(); tap(S.editor.saveAs); choose(out); waitText("Alta.pdf")
        assertArrayEquals(before, old.data); assertEquals("%PDF", out.data.decodeToString(0, 4)); settle(5000)
        export(); tap(S.backups.saveAnyway); waitText("Factura.pdf"); assertFalse(old.data.contentEquals(before)); assertEquals("%PDF", old.data.decodeToString(0, 4))
    }

    @Test fun `restaurarea peste un document care nu se poate citi - intreaba`() {
        val a = docx("A.docx", "Documentul A"); val first = a.data; Backups.beforeOverwrite(context, a.uri, "A.docx", null) { it }
        a.data = docx("alta.docx", "Versiunea noua").data; val before = a.data; a.canRead = false; val c = remote("C.docx")
        fun restore() { tapIcon(S.home.options); tap(S.backups.restore); waitText(S.backups.restoreTitle); tap(S.backups.restore); waitStopped("A.docx") }
        start(); tap(S.home.backups); waitText("A.docx")
        restore(); tap(S.common.discard); assertArrayEquals(before, a.data)
        restore(); tap(S.editor.saveAs); choose(c); waitText(S.backups.saved("C.docx")); assertArrayEquals(first, c.data); assertArrayEquals(before, a.data); settle(5000)
        restore(); tap(S.backups.saveAnyway); waitText(S.backups.restored("A.docx")); assertArrayEquals(first, a.data)
    }
}
