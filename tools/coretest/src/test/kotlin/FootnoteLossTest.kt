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

    @Test fun `sterg nota, se scrie ciorna, Anuleaza`() {
        val d = Sample.open(dir)
        d.deleteNote("1"); d.prepareSave(); d.history.undo()
        assertNote("Legea leasingului", reopened(d))
    }

    @Test fun `sterg text cu o nota, salvez, Anuleaza, salvez iar`() {
        val d = Sample.open(dir); val p = d.para("Contractul")
        d.applyEdit(p, "Contractul", p.styles().take(10), caret = 10)
        d.saveTo(dir); d.history.undo()
        assertNote("Legea leasingului", reopened(d))
    }

    @Test fun `scriu in nota, sterg trimiterea, Anuleaza`() {
        val d = Sample.open(dir)
        d.append(d.para("Legea leasingului"), " COMPLETARE"); d.deleteNote("1"); d.history.undo()
        assertNote("COMPLETARE", notes(d)); assertNote("COMPLETARE", reopened(d))
    }

    @Test fun `nota noua, Anuleaza, Refa`() {
        for (draft in listOf(false, true)) {
            val d = Sample.open(dir)
            d.append(d.insertFootnote(d.para("Contractul"), 0).allParagraphs().first(), "Textul notei noi")
            d.history.undo(); d.history.undo(); if (draft) d.prepareSave(); d.history.redo(); d.history.redo()
            assertNote("Textul notei noi", notes(d)); assertNote("Textul notei noi", reopened(d))
        }
    }

    @Test fun `sterg ultima nota, ciorna, pun alta, Anuleaza tot`() {
        val d = Sample.open(dir)
        d.deleteNote("2"); d.prepareSave()
        d.append(d.insertFootnote(d.para("Sfârșit."), 0).allParagraphs().first(), "ALTA")
        repeat(3) { d.history.undo() }
        assertNote("A doua notă", reopened(d))
    }

    @Test fun `ciorna intre stergere si Anuleaza - fisierul are notele exact ca la inceput`() {
        val d = Sample.open(dir)
        d.deleteNote("1"); d.deleteNote("2")
        val draft = Sample.unzip(d.saveTo(dir)).getValue("word/footnotes.xml").toString(Charsets.UTF_8)
        assertFalse("Legea leasingului" in draft || "A doua notă" in draft, "notă fără trimitere în fișier: $draft")
        d.history.undo(); d.history.undo()
        assertArrayEquals(Sample.parts()["word/footnotes.xml"], Sample.unzip(d.saveTo(dir))["word/footnotes.xml"])
    }

    @Test fun `document fara nicio nota - nota noua, ciorna, Anuleaza, Refa`() {
        val d = DocxDocument.open(DocxDocument.createNew().saveTo(dir).also { f ->
            val m = LinkedHashMap(Sample.unzip(f)); m.remove("word/footnotes.xml")
            m["word/_rels/document.xml.rels"] = String(m["word/_rels/document.xml.rels"]!!).replace(Regex("<Relationship [^>]*footnotes[^>]*/>"), "").toByteArray()
            m["[Content_Types].xml"] = String(m["[Content_Types].xml"]!!).replace(Regex("<Override [^>]*footnotes[^>]*/>"), "").toByteArray()
            Sample.zip(f, m)
        })
        d.append(d.insertFootnote(d.body.allParagraphs().first(), 0).allParagraphs().first(), "Singura notă")
        d.prepareSave(); d.history.undo(); d.history.undo()
        assertEquals(emptyList<String>(), reopened(d))
        d.history.redo(); d.history.redo()
        assertNote("Singura notă", reopened(d))
    }

    @Test fun `ce scriu intr-o nota cu trimiterea intr-o caseta de text ajunge in fisier`() {
        val box = Sample.p("<w:r><w:pict><w:txbxContent>${Sample.p(Sample.note(2))}</w:txbxContent></w:pict></w:r>")
        val d = Sample.open(dir) { m -> m["word/document.xml"] = Sample.documentXml(Sample.blocks.joinToString("") { it.replace(Sample.note(2), "") } + box).toByteArray() }
        d.append(d.para("A doua notă"), " COMPLETARE"); d.insertFootnote(d.para("Contractul"), 0)
        assertTrue("COMPLETARE" in String(Sample.unzip(d.saveTo(dir))["word/footnotes.xml"]!!))
    }

    @Test fun `o nota fara trimitere venita cu fisierul nu ajunge in cel salvat, celelalte raman la fel`() {
        val orphan = """<w:footnote w:id="7">${Sample.p(Sample.run("orfană"))}</w:footnote>"""
        val d = Sample.open(dir) { m -> m["word/footnotes.xml"] = String(m["word/footnotes.xml"]!!).replace("</w:footnotes>", "$orphan</w:footnotes>").toByteArray() }
        assertTrue("orfană" in String(Sample.unzip(d.saveTo(dir))["word/footnotes.xml"]!!), "fără modificări, fișierul rămâne cum era")
        d.append(d.para("Sfârșit."), " Gata")
        assertEquals(String(Sample.parts()["word/footnotes.xml"]!!), String(Sample.unzip(d.saveTo(dir))["word/footnotes.xml"]!!).replace(" />", "/>"))
    }

    private fun withTableInNote() = Sample.open(dir, Sample::tableInNote)
    private fun assertInNotes(text: String, d: DocxDocument) =
        assertTrue(text in String(Sample.unzip(d.saveTo(dir))["word/footnotes.xml"]!!), "scrie „Salvat”, dar modificarea nu e în fișier")

    @Test fun `modificarea dintr-un tabel aflat in nota ajunge in fisier`() {
        val d = withTableInNote()
        d.append(d.para("În tabelul din notă"), " SCHIMBAT")
        assertInNotes("SCHIMBAT", d)
    }

    @Test fun `alinierea si Enter intr-un tabel aflat in nota ajung in fisier`() {
        val d = withTableInNote(); d.setAlignment(d.para("În tabelul din notă"), "center")
        assertInNotes("""<w:jc w:val="center"""", d)
        val e = withTableInNote(); val p = e.para("În tabelul din notă")
        e.applyEdit(p, "În tabelul\ndin notă", p.styles())
        assertEquals(listOf("În tabelul", "din notă"), DocxDocument.open(e.saveTo(dir)).allEditableParagraphs().map { it.content.text }.filter { "tabelul" in it || "din notă" in it })
    }

    @Ignore("mărunt a")
    @Test fun `un rand nou in fisierul Word nu rupe paragraful la prima modificare`() {
        val d = Sample.open(dir) { m -> m["word/document.xml"] = String(m["word/document.xml"]!!).replace("Sfârșit.", "Sfâr\nșit.").toByteArray() }
        val before = d.body.allParagraphs().size
        d.append(d.allEditableParagraphs().last { it.container.kind == ContainerKind.BODY }, "!")
        assertEquals(before, d.body.allParagraphs().size)
    }
}
