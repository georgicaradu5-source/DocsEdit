import com.editordocs.app.core.*
import org.junit.jupiter.api.Assertions.*
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import java.io.File

class SearchStatsTocTest {
    @TempDir lateinit var dir: File

    private fun count(d: DocxDocument, q: String, o: SearchOptions = SearchOptions()) = TextSearch.find(d, q, o).size

    @Test fun `cautare`() {
        val d = Sample.open(dir)
        // cuprins, „Contractul de leasing”, titlu, „Lea|sing” (rupt în două), „LEASING”, nota 1
        assertEquals(6, count(d, "leasing"))
        assertEquals(1, count(d, "Leasing", SearchOptions(matchCase = true)))
        assertEquals(5, count(d, "leasing", SearchOptions(wholeWord = true)), "„leasingului” nu e cuvântul întreg")
        assertEquals(0, count(d, "operatiunile"))
        assertEquals(1, count(d, "operatiunile", SearchOptions(ignoreDiacritics = true)))
        assertEquals(1, count(d, "operaţiunile"), "ț cu sedilă = ț cu virgulă")
        assertEquals(1, count(d, "\"ghilimelele\""))
        assertEquals(0, count(d, ""))
        assertEquals(1, TextSearch.find(d, "leasing", SearchOptions()).count { it.p.container.kind == ContainerKind.FOOTNOTE })
    }

    @Test fun `inlocuire, salvare si anulare`() {
        val d = Sample.open(dir)
        val before = d.allEditableParagraphs().map { it.content.text }
        assertEquals(6, d.replaceMatches(TextSearch.find(d, "leasing", SearchOptions()), "închiriere"))
        val re = DocxDocument.open(d.saveTo(dir))
        assertEquals(listOf(0, 6, 2), listOf(count(re, "leasing"), count(re, "închiriere"), re.footnotes.size))
        d.history.undo()
        assertEquals(before, d.allEditableParagraphs().map { it.content.text })
    }

    @Test fun `statistici ca in Word`() {
        val d = DocxDocument.createNew()
        val p = d.body.allParagraphs().first()
        val text = "Unu doi  trei.\n\npatru-cinci șase"
        val ps = d.applyEdit(p, text, text.map { d.baseStyle(p) })
        fun st() = Statistics.of(d).body.let { listOf(it.words, it.chars, it.charsNoSpaces, it.paragraphs) }
        assertEquals(listOf(5, 30, 26, 2), st())
        d.insertFootnote(ps[0], 3)
        assertEquals(listOf(5, 31, 27, 2), st(), "numărul notei contează ca un caracter")
        val s = Statistics.of(Sample.open(dir))
        assertEquals(listOf(2, 1, 1), listOf(s.footnoteCount, s.tableCount, s.imageCount))
    }

    @Test fun `cuprins automat`() {
        val d = Sample.open(dir)
        val e = Toc.find(d)
        assertEquals(listOf("Introducere", "Piața de leasing", "Concluzii"), e.map { it.title })
        assertEquals(e.map { it.title }, e.map { it.target?.content?.text?.filter { c -> c != Chars.INVISIBLE } })
        assertEquals(2, d.setTocNumbers(listOf(e[0].p to "3", e[1].p to "2", e[2].p to "14")))
        val re = Toc.find(DocxDocument.open(d.saveTo(dir)))
        assertEquals(listOf("3", "2", "14"), re.map { x -> x.p.content.text.substringAfterLast('\t').filter { it.isDigit() } })
        assertTrue(re.all { it.target != null })
    }

    @Test fun `cuprins scris de mana`() {
        val d = DocxDocument.createNew()
        val p = d.body.allParagraphs().first()
        val text = "Cap. 1\t1\nCap. 2\t5\nLipsă\t7\nCap. 1\ntext\nCap. 2\ntext"
        d.applyEdit(p, text, text.map { d.baseStyle(p) })
        val e = Toc.find(d)
        assertEquals(listOf(3, 5, null), e.map { x -> x.target?.let { d.body.blocks.indexOf(it) } })
        assertTrue(Toc.find(DocxDocument.createNew()).isEmpty())
    }
}
