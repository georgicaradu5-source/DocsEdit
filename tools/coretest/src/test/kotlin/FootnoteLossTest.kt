import com.editordocs.app.core.*
import org.junit.jupiter.api.Assertions.*
import org.junit.jupiter.api.Disabled as Ignore
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import java.io.File

/** Textul notelor de subsol nu are voie să se piardă. Numerele problemelor sunt cele din ROADMAP.md, „A14”. */
class FootnoteLossTest {
    @TempDir lateinit var dir: File

    /** Șterge din text numărul notei [id], ca și cum ai șterge cu tastatura. */
    private fun DocxDocument.deleteNote(id: String) {
        val p = allEditableParagraphs().first { p -> p.content.info.any { it.atom?.noteId == id && it.atom?.kind == AtomKind.FOOTNOTE_REF } }
        val keep = p.content.info.indices.filter { p.content.info[it].atom?.noteId != id }
        applyEdit(p, keep.map { p.content.text[it] }.joinToString(""), keep.map { p.styles()[it] })
    }
    private fun notes(d: DocxDocument) = d.footnotes.map { f -> f.allParagraphs().joinToString("/") { it.content.text } }
    private fun reopened(d: DocxDocument) = notes(DocxDocument.open(d.saveTo(dir)))
    private fun assertNote(text: String, notes: List<String>) = assertTrue(notes.any { text in it }, "nota „$text” s-a pierdut; au rămas: $notes")

    @Test fun `martor - sterg nota si Anuleaza, fara nicio salvare intre ele`() {
        val d = Sample.open(dir)
        d.deleteNote("1"); d.history.undo()
        assertNote("Legea leasingului", reopened(d))
    }

    @Ignore("problema 2")
    @Test fun `sterg nota, se scrie ciorna, Anuleaza`() {
        val d = Sample.open(dir)
        d.deleteNote("1"); d.prepareSave(); d.history.undo()
        assertNote("Legea leasingului", reopened(d))
    }

    @Ignore("problema 2")
    @Test fun `sterg text cu o nota, salvez, Anuleaza, salvez iar`() {
        val d = Sample.open(dir); val p = d.para("Contractul")
        d.applyEdit(p, "Contractul", p.styles().take(10), caret = 10)
        d.saveTo(dir); d.history.undo()
        assertNote("Legea leasingului", reopened(d))
    }

    @Ignore("problema 2")
    @Test fun `scriu in nota, sterg trimiterea, Anuleaza`() {
        val d = Sample.open(dir)
        d.append(d.para("Legea leasingului"), " COMPLETARE"); d.deleteNote("1"); d.history.undo()
        assertNote("COMPLETARE", notes(d)); assertNote("COMPLETARE", reopened(d))
    }

    @Ignore("problema 2")
    @Test fun `nota noua, Anuleaza, Refa`() {
        for (draft in listOf(false, true)) {
            val d = Sample.open(dir)
            d.append(d.insertFootnote(d.para("Contractul"), 0).allParagraphs().first(), "Textul notei noi")
            d.history.undo(); d.history.undo(); if (draft) d.prepareSave(); d.history.redo(); d.history.redo()
            assertNote("Textul notei noi", notes(d)); assertNote("Textul notei noi", reopened(d))
        }
    }

    @Ignore("problema 2")
    @Test fun `sterg ultima nota, ciorna, pun alta, Anuleaza tot`() {
        val d = Sample.open(dir)
        d.deleteNote("2"); d.prepareSave()
        d.append(d.insertFootnote(d.para("Sfârșit."), 0).allParagraphs().first(), "ALTA")
        repeat(3) { d.history.undo() }
        assertNote("A doua notă", reopened(d))
    }

    @Ignore("problema 9")
    @Test fun `modificarea dintr-un tabel aflat in nota ajunge in fisier`() {
        val table = """<w:tbl><w:tblPr/><w:tblGrid><w:gridCol w:w="2000"/></w:tblGrid><w:tr><w:tc>${Sample.p(Sample.run("În tabelul din notă"))}</w:tc></w:tr></w:tbl><w:p/></w:footnote>"""
        val d = Sample.open(dir) { m ->
            val x = String(m["word/footnotes.xml"]!!); val end = x.lastIndexOf("</w:footnote>")
            m["word/footnotes.xml"] = (x.substring(0, end) + table + x.substring(end + "</w:footnote>".length)).toByteArray()
        }
        d.append(d.para("În tabelul din notă"), " SCHIMBAT")
        assertTrue("SCHIMBAT" in String(Sample.unzip(d.saveTo(dir))["word/footnotes.xml"]!!), "scrie „Salvat”, dar modificarea nu e în fișier")
    }

    @Ignore("mărunt a")
    @Test fun `un rand nou in fisierul Word nu rupe paragraful la prima modificare`() {
        val d = Sample.open(dir) { m -> m["word/document.xml"] = String(m["word/document.xml"]!!).replace("Sfârșit.", "Sfâr\nșit.").toByteArray() }
        val before = d.body.allParagraphs().size
        d.append(d.allEditableParagraphs().last { it.container.kind == ContainerKind.BODY }, "!")
        assertEquals(before, d.body.allParagraphs().size)
    }
}
