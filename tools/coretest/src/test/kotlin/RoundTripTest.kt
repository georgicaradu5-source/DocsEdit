import com.editordocs.app.core.*
import org.junit.jupiter.api.Assertions.*
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import java.io.File

/** „Ce nu atingi rămâne exact cum era.” */
class RoundTripTest {
    @TempDir lateinit var dir: File

    /** „<w:b />” și „<w:b/>” sunt același lucru în XML; în rest comparăm literă cu literă. */
    private fun ByteArray.xml() = toString(Charsets.UTF_8).replace(" />", "/>")
    private fun documentXml(f: File) = Sample.unzip(f).getValue("word/document.xml").xml()

    private fun assertSameParts(want: Map<String, ByteArray>, got: Map<String, ByteArray>, except: Set<String> = emptySet()) {
        assertEquals(want.keys, got.keys, "lista părților")
        for ((name, bytes) in want) if (name !in except) assertArrayEquals(bytes, got[name], "partea $name s-a schimbat")
    }

    @Test fun `deschis si salvat fara modificari - aceleasi parti, octet cu octet`() {
        val doc = Sample.open(dir)
        assertFalse(doc.hasUnsavedChanges)
        assertSameParts(Sample.parts(), Sample.unzip(doc.saveTo(dir)))
    }

    @Test fun `document nou salvat si redeschis - aceleasi parti`() {
        val first = DocxDocument.createNew().saveTo(dir)
        assertSameParts(Sample.unzip(first), Sample.unzip(DocxDocument.open(first).saveTo(dir)))
    }

    @Test fun `un paragraf editat - doar el se schimba in XML`() {
        val doc = Sample.open(dir)
        doc.append(doc.para("Sfârșit."), " Gata")
        val got = Sample.unzip(doc.saveTo(dir))
        assertSameParts(Sample.parts(), got, except = setOf("word/document.xml"))
        val xml = got.getValue("word/document.xml").xml()
        for (b in Sample.blocks.dropLast(1)) assertTrue(b in xml, "bloc neatins, dar schimbat:\n$b\n\nîn:\n$xml")
        assertTrue("Sfârșit. Gata" in xml.replace(Regex("<[^>]+>"), ""))
        assertTrue(xml.startsWith("<?xml version=\"1.0\" encoding=\"UTF-8\" standalone=\"yes\"?>"))
    }

    @Test fun `fiecare paragraf editat pe rand - restul raman neatinse`() {
        val count = Sample.open(dir).body.blocks.size
        assertEquals(Sample.blocks.size, count)
        for (i in 0 until count) {
            val doc = Sample.open(dir)
            val p = doc.body.blocks[i] as? ParagraphBlock ?: continue
            doc.append(p, "X")
            val xml = documentXml(doc.saveTo(dir))
            Sample.blocks.forEachIndexed { k, b -> if (k != i) assertTrue(b in xml, "am editat blocul $i, dar s-a schimbat $k:\n$b") }
        }
    }

    @Test fun `o nota editata - corpul documentului ramane neatins`() {
        val doc = Sample.open(dir)
        doc.append(doc.para("A doua notă."), " Completată.")
        val got = Sample.unzip(doc.saveTo(dir))
        val xml = got.getValue("word/document.xml").xml()
        Sample.blocks.forEach { assertTrue(it in xml, "schimbat: $it") }
        val re = DocxDocument.open(doc.saveTo(dir))
        assertTrue(re.footnotes[1].allParagraphs().first().content.text.endsWith("A doua notă. Completată."))
        assertTrue(re.footnotes[0].allParagraphs().first().content.text.endsWith(" Legea leasingului."))
    }

    @Test fun `editat si anulat - textul e cel de la inceput`() {
        val doc = Sample.open(dir)
        val before = doc.allEditableParagraphs().map { it.content.text }
        doc.append(doc.para("Sfârșit."), " Gata")
        doc.history.undo()
        assertEquals(before, DocxDocument.open(doc.saveTo(dir)).allEditableParagraphs().map { it.content.text })
    }

    @Test fun `dupa editare raman nota, imaginea, legatura si textul urmarit din acelasi paragraf`() {
        for ((where, tags) in mapOf(
            "este des folosit" to listOf("<w:footnoteReference w:id=\"1\"/>"),
            "rămas" to listOf("w:author=\"Ana\"", "<w:delText>text șters</w:delText>"),
            "o legătură" to listOf("<w:hyperlink r:id=\"rIdLink\""),
            "lângă casetă" to listOf("<mc:AlternateContent>", "<w:pict/>"),
        )) {
            val doc = Sample.open(dir)
            doc.append(doc.para(where), " +")
            val xml = documentXml(doc.saveTo(dir))
            tags.forEach { assertTrue(it in xml, "„$where”: lipsește $it") }
        }
    }
}
