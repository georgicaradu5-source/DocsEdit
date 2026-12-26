import com.editordocs.app.*
import com.editordocs.app.core.DocxDocument
import com.editordocs.app.i18n.S
import org.junit.Assert.*
import org.junit.Ignore
import org.junit.Test
import java.io.File
import java.io.FileNotFoundException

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

    @Ignore("problema 3")
    @Test fun `restaurez cea mai veche copie cand lista e plina`() {
        val a = docx("Lucrare.docx", "Versiunea 0")
        for (v in 1..Backups.PER_DOCUMENT) { // salvări obișnuite peste același document
            val previous = Backups.beforeOverwrite(context, a.uri, "Lucrare.docx", null)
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

    @Ignore("problema 4")
    @Test fun `salveaza ca peste un document existent, scrierea cade la jumatate`() {
        val a = docx("A.docx", "Documentul A", weight = 200_000); val old = docx("Contract.docx", "Contractul vechi", weight = 200_000); val before = old.data
        old.failAfter = { 60_000 }
        start(a, "Documentul A"); tapIcon(S.editor.more); tap(S.editor.saveAs); choose(old)
        waitFor("încercarea de scriere") { old.writes > 0 }; settle(4000)
        assertTrue("documentul vechi nu mai e nicăieri", old.data.contentEquals(before) || copies().any { it.file.readBytes().contentEquals(before) })
    }

    @Ignore("problema 4")
    @Test fun `PDF-ul salvat peste un PDF existent, scrierea cade la jumatate`() {
        val p = pdf("P.pdf"); val old = pdf("Factura.pdf", pages = 200); val before = old.data
        old.failAfter = { 400 }
        start(p, "Pagina 1"); tapIcon(S.pdf.pen); draw(.4f); tapIcon(S.common.save); choose(old)
        waitFor("încercarea de scriere") { old.writes > 0 }; settle(4000)
        assertTrue("PDF-ul vechi nu mai e nicăieri", old.data.contentEquals(before) || File(context.filesDir, "copii_de_siguranta").walk().any { it.isFile && it.readBytes().contentEquals(before) })
    }

    /** Problema 5, reparată în PR 7. */
    @Test fun `un PDF desenat se salveaza`() {
        val p = pdf("P.pdf"); val before = p.data; val out = remote("P - editat.pdf")
        start(p, "Pagina 1"); tapIcon(S.pdf.pen); draw(.4f); draw(.6f); tapIcon(S.common.save); choose(out)
        waitText("P - editat.pdf")
        assertEquals(2, out.lines)
        assertArrayEquals("originalul nu se atinge", before, p.data)
    }

    @Ignore("problema 10")
    @Test fun `prima scriere iese taiata, a doua nu se mai poate deschide`() {
        val a = docx("A.docx", "Documentul A", weight = 200_000); val before = a.data
        a.silentCut = { n -> if (n == 1) 50_000 else null }; a.openError = { n -> if (n == 2) FileNotFoundException("offline") else null }
        start(a, "Documentul A"); type("Documentul A", "MUNCA "); tapIcon(S.common.save); tap(S.editor.overwrite)
        waitFor("a doua încercare") { a.writes >= 2 }; settle(4000)
        assertTrue("fișierul a rămas tăiat", a.data.contentEquals(before) || opens(a.data))
    }

    @Ignore("problema 11")
    @Test fun `nu se poate face copie de siguranta - nu scriem peste document fara sa intrebam`() {
        val a = docx("A.docx", "Documentul A", weight = 200_000)
        start(a, "Documentul A"); type("Documentul A", "UNU "); tapIcon(S.common.save); tap(S.editor.overwrite)
        waitFor("prima salvare") { a.data.isNotEmpty() && "UNU" in a.text }; settle(4000)
        val before = a.data; a.canRead = false; a.failAfter = { 60_000 }
        type("Documentul A", "DOI "); tapIcon(S.common.save); tap(S.editor.overwrite); settle(6000)
        assertArrayEquals("s-a scris peste document fără nicio copie", before, a.data)
    }
}
