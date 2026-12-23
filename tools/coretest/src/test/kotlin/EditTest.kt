import com.editordocs.app.core.*
import org.junit.jupiter.api.Assertions.*
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import java.io.File

/** Editarea: fiecare operație trebuie să supraviețuiască salvării și redeschiderii, și să poată fi anulată. */
class EditTest {
    @TempDir lateinit var dir: File

    private fun reopen(d: DocxDocument) = DocxDocument.open(d.saveTo(dir))
    private fun texts(d: DocxDocument) = d.allEditableParagraphs().map { it.content.text }

    private fun checkUndo(action: (DocxDocument) -> Unit) {
        val doc = Sample.open(dir)
        val before = texts(doc)
        action(doc)
        val after = texts(doc)
        while (doc.history.canUndo) doc.history.undo()
        assertEquals(before, texts(doc), "după Anulează")
        while (doc.history.canRedo) doc.history.redo()
        assertEquals(after, texts(doc), "după Refă")
    }

    @Test fun `deschidere - texte, tabel, note, liste`() {
        val d = Sample.open(dir)
        assertEquals(2, d.footnotes.size)
        assertEquals(mapOf("1" to 1, "2" to 2), d.footnoteNumbers)
        assertEquals("1)", d.listLabel(d.para("Primul punct"))?.trim())
        assertEquals("2)", d.listLabel(d.para("Al doilea punct"))?.trim())
        val t = d.body.blocks.filterIsInstance<TableBlock>().single()
        assertEquals(listOf(1, 2), t.rows.map { it.cells.size })
        assertEquals(2, t.rows[0].cells[0].gridSpan)
        assertTrue("„ghilimelele” <exact>  cu două spații." in d.para("Operațiunile &").content.text)
        assertEquals(true, d.para("Contractul").let { p -> p.styles()[p.content.text.indexOf("leasing")].bold })
        assertArrayEquals(Sample.parts()["word/media/image1.png"], d.imageBytes("rIdImg"))
    }

    @Test fun `caractere speciale si formatare`() {
        val d = Sample.open(dir)
        val p = d.para("Sfârșit.")
        val text = "a < b & c > d \"x\" 😀 șțăîâ"
        d.applyEdit(p, text, List(text.length) { d.baseStyle(p).copy(bold = it < 5, italic = it >= 5) })
        val re = reopen(d).para("a < b")
        assertEquals(text, re.content.text)
        assertEquals(List(text.length) { it < 5 }, re.styles().map { it.bold })
        assertEquals(List(text.length) { it >= 5 }, re.styles().map { it.italic })
    }

    @Test fun `impartire si unire de paragrafe`() {
        val d = Sample.open(dir)
        val n = d.body.allParagraphs().size
        val p = d.para("Sfârșit.")
        val parts = d.applyEdit(p, "Sfâr\nșit.", p.styles().let { it.take(4) + it[4] + it.drop(4) })
        assertEquals(listOf("Sfâr", "șit."), parts.map { it.content.text })
        assertEquals(n + 1, reopen(d).body.allParagraphs().size)
        assertEquals(4, d.mergeWithPrevious(parts[1])!!.second)
        assertEquals(n, reopen(d).body.allParagraphs().size)
        assertEquals("Sfârșit.", reopen(d).body.allParagraphs().last().content.text)
        checkUndo { x -> x.para("Sfârșit.").let { q -> x.applyEdit(q, "Sfâr\nșit.", q.styles().let { it.take(4) + it[4] + it.drop(4) }) } }
    }

    @Test fun `aliniere, stil si lista`() {
        val d = Sample.open(dir)
        d.setAlignment(d.para("Contractul"), "center")
        d.setParagraphStyle(d.para("Sfârșit."), d.styles.findByName("heading 1", "paragraph")!!.id)
        d.toggleList(d.para("rămas"), bullet = false)
        val re = reopen(d)
        assertEquals("center", re.paraFormat(re.para("Contractul")).align)
        assertEquals("Heading1", re.paraFormat(re.para("Sfârșit.")).styleId)
        assertFalse(re.listLabel(re.para("rămas")).isNullOrBlank())
    }

    @Test fun `nota noua si nota stearsa`() {
        val d = Sample.open(dir)
        val p = d.para("Contractul")
        val note = d.insertFootnote(p, 0)
        assertEquals(1, d.footnoteNumbers[note.noteId])
        d.append(note.allParagraphs().first(), "Notă nouă")
        val re = reopen(d)
        assertEquals(3, re.footnotes.size)
        assertTrue("Notă nouă" in re.footnotes[0].allParagraphs().first().content.text)
        assertTrue("Legea leasingului" in re.footnotes[1].allParagraphs().first().content.text)

        val q = re.para("Contractul")
        val keep = q.content.info.indices.filter { q.content.info[it].atom?.noteId != "1" }
        re.applyEdit(q, keep.map { q.content.text[it] }.joinToString(""), keep.map { q.styles()[it] })
        assertEquals(2, reopen(re).footnotes.size)
    }

    @Test fun `text in tabel`() {
        val d = Sample.open(dir)
        d.append(d.para("Celula B"), " nou")
        val t = reopen(d).body.blocks.filterIsInstance<TableBlock>().single()
        assertEquals("Celula B nou", t.rows[1].cells[1].content.allParagraphs().single().content.text)
        checkUndo { it.append(it.para("Celula B"), " nou") }
    }

    @Test fun `document nou`() {
        val d = DocxDocument.createNew()
        val p = d.body.allParagraphs().first()
        val text = "Titlu\nPrimul paragraf.\nAl doilea"
        val ps = d.applyEdit(p, text, text.map { d.baseStyle(p) })
        d.setParagraphStyle(ps[0], d.styles.findByName("heading 1", "paragraph")!!.id)
        d.toggleList(ps[2], bullet = false)
        d.insertFootnote(ps[1], 6)
        val re = reopen(d)
        assertEquals(listOf(3, 1), listOf(re.body.allParagraphs().size, re.footnotes.size))
        assertEquals("Titlu", re.body.allParagraphs()[0].content.text)
        assertFalse(re.listLabel(re.body.allParagraphs()[2]).isNullOrBlank())
    }

    @Test fun `modificari nesalvate`() {
        val d = Sample.open(dir)
        d.append(d.para("Sfârșit."), "!")
        assertTrue(d.hasUnsavedChanges)
        val job = d.prepareSave()
        d.append(d.para("Sfârșit."), "!")
        d.markSaved(job)
        assertTrue(d.hasUnsavedChanges, "ce ai scris în timpul salvării e încă nesalvat")
        d.markSaved(d.prepareSave())
        assertFalse(d.hasUnsavedChanges)
    }
}
