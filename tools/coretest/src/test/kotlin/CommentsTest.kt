import com.editordocs.app.core.*
import org.junit.jupiter.api.Assertions.*
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import java.io.File

/** Comentariile din Word, doar citite: ce scrie în ele și pe ce text stau. Fișierul nu se schimbă. */
class CommentsTest {
    @TempDir lateinit var dir: File

    private val w14 = "http://schemas.microsoft.com/office/word/2010/wordml"
    private val w15 = "http://schemas.microsoft.com/office/word/2012/wordml"

    private fun from(id: Int) = """<w:commentRangeStart w:id="$id"/>"""
    private fun to(id: Int) = """<w:commentRangeEnd w:id="$id"/>"""
    private fun ref(id: Int) = """<w:r><w:commentReference w:id="$id"/></w:r>"""
    private fun on(id: Int, text: String) = from(id) + Sample.run(text) + to(id) + ref(id)
    private fun comment(id: Int, text: String, attrs: String = """w:author="Ana Exemplu" w:date="2026-12-20T10:15:00Z" w:initials="AE"""") =
        """<w:comment w:id="$id" $attrs><w:p w14:paraId="0000000$id"><w:r><w:annotationRef/></w:r>${Sample.run(text)}</w:p></w:comment>"""

    private fun open(body: String, comments: String?, extended: String? = null): DocxDocument = Sample.open(dir) { parts ->
        parts["word/document.xml"] = Sample.documentXml(body).toByteArray()
        val rels = StringBuilder()
        if (comments != null) {
            parts["word/comments.xml"] = """<w:comments xmlns:w="${Sample.W}" xmlns:w14="$w14">$comments</w:comments>""".toByteArray()
            rels.append("""<Relationship Id="rIdC" Type="${Sample.R}/comments" Target="comments.xml"/>""")
        }
        if (extended != null) {
            parts["word/commentsExtended.xml"] = """<w15:commentsEx xmlns:w15="$w15">$extended</w15:commentsEx>""".toByteArray()
            rels.append("""<Relationship Id="rIdE" Type="http://schemas.microsoft.com/office/2011/relationships/commentsExtended" Target="commentsExtended.xml"/>""")
        }
        val path = "word/_rels/document.xml.rels"
        parts[path] = String(parts.getValue(path)).replace("</Relationships>", "$rels</Relationships>").toByteArray()
    }

    /** „text comentat”=id, pentru tot documentul. */
    private fun DocxDocument.shown(): List<String> {
        val spots = commentSpots()
        return allEditableParagraphs().flatMap { p -> spots[p].orEmpty().map { p.content.text.substring(it.start, it.end) + "=" + it.id } }
    }

    @Test fun `autorul, data si textul`() {
        val doc = open(Sample.p(Sample.run("Costul e ") + on(0, "mare") + Sample.run(".")), comment(0, "De unde e suma?"))
        val c = doc.comments.values.single()
        assertEquals(listOf("0", "Ana Exemplu", "De unde e suma?"), listOf(c.id, c.author, c.text))
        assertEquals(CommentDate(2026, 12, 20, 10, 15), c.date)
        assertEquals(listOf("mare=0"), doc.shown())
    }

    @Test fun `un comentariu cu mai multe paragrafe, tab si rand nou`() {
        val two = """<w:comment w:id="0" w:author="Ion"><w:p><w:r><w:annotationRef/></w:r><w:r><w:t>Unu</w:t><w:tab/><w:t>doi</w:t></w:r></w:p><w:p><w:r><w:t>Trei</w:t><w:br/><w:t>patru</w:t></w:r></w:p></w:comment>"""
        val c = open(Sample.p(on(0, "x")), two).comments.getValue("0")
        assertEquals("Unu\tdoi\nTrei\npatru", c.text)
        assertNull(c.date)
    }

    @Test fun `peste mai multe paragrafe si in tabel`() {
        val body = Sample.p(Sample.run("Unu ") + from(0) + Sample.run("doi")) + Sample.p(Sample.run("trei")) +
            Sample.p(Sample.run("patru") + to(0) + ref(0) + Sample.run(" cinci")) +
            "<w:tbl><w:tr><w:tc>${Sample.p(on(1, "celula"))}</w:tc></w:tr></w:tbl>" + Sample.p("")
        assertEquals(listOf("doi=0", "trei=0", "patru=0", "celula=1"), open(body, comment(0, "a") + comment(1, "b")).shown())
    }

    @Test fun `inceput si sfarsit intre paragrafe`() {
        val body = Sample.p(Sample.run("Unu")) + from(0) + Sample.p(Sample.run("doi")) + Sample.p(Sample.run("trei")) + to(0) + Sample.p(ref(0) + Sample.run("patru"))
        assertEquals(listOf("doi=0", "trei=0"), open(body, comment(0, "a")).shown())
    }

    @Test fun `suprapuse si unul in altul`() {
        val body = Sample.p(from(0) + Sample.run("ab") + from(1) + Sample.run("cd") + to(0) + ref(0) + Sample.run("ef") + to(1) + ref(1))
        assertEquals(setOf("abcd=0", "cdef=1"), open(body, comment(0, "a") + comment(1, "b")).shown().toSet())
    }

    @Test fun `fara text marcat se vede pe cuvantul de langa semn`() {
        val body = Sample.p(Sample.run("Suma finala") + ref(0) + Sample.run(" e aici.")) + Sample.p(ref(1) + Sample.run("Primul cuvant")) +
            Sample.p(Sample.run("Gol") + from(2) + to(2) + ref(2)) + Sample.p(ref(3))
        assertEquals(listOf("finala=0", "Primul=1", "Gol=2"), open(body, (0..3).joinToString("") { comment(it, "c$it") }).shown())
    }

    @Test fun `un inceput fara sfarsit nu evidentiaza tot documentul`() {
        val body = Sample.p(Sample.run("Unu ") + from(0) + Sample.run("doi")) + Sample.p(Sample.run("trei") + ref(0)) + from(1) + Sample.p(Sample.run("patru"))
        assertEquals(listOf("trei=0"), open(body, comment(0, "a") + comment(1, "b")).shown())
    }

    @Test fun `raspunsurile stau sub comentariul lor, iar cel rezolvat e marcat`() {
        val doc = open(
            Sample.p(from(0) + from(1) + Sample.run("text") + to(0) + ref(0) + to(1) + ref(1)) + Sample.p(on(2, "alt")),
            comment(0, "Intrebare") + comment(1, "Raspuns") + comment(2, "Altul"),
            """<w15:commentEx w15:paraId="00000000" w15:done="1"/><w15:commentEx w15:paraId="00000001" w15:paraIdParent="00000000" w15:done="1"/><w15:commentEx w15:paraId="00000002" w15:done="0"/>""",
        )
        assertEquals(listOf("0", "2"), doc.comments.values.map { it.id })
        val first = doc.comments.getValue("0")
        assertEquals(listOf("Raspuns"), first.replies.map { it.text })
        assertTrue(first.resolved)
        assertFalse(doc.comments.getValue("2").resolved)
        assertEquals(listOf("text=0", "alt=2"), doc.shown(), "răspunsul nu se mai arată separat")
    }

    @Test fun `raspunsuri in cerc nu blocheaza`() {
        val doc = open(
            Sample.p(on(0, "a") + on(1, "b")), comment(0, "x") + comment(1, "y"),
            """<w15:commentEx w15:paraId="00000000" w15:paraIdParent="00000001"/><w15:commentEx w15:paraId="00000001" w15:paraIdParent="00000000"/>""",
        )
        assertEquals(setOf("x", "y"), doc.comments.values.flatMap { c -> listOf(c.text) + c.replies.map { it.text } }.toSet())
    }

    @Test fun `comentarii lipsa sau stricate nu impiedica deschiderea`() {
        val body = Sample.p(on(0, "text"))
        for (bad in listOf(null, "", "<w:comment", "<w:comment/>", """<w:comment w:id="0" w:date="maine"/>""")) {
            val doc = open(body, bad)
            assertEquals(1, doc.commentCount(), "$bad")
            assertTrue(doc.shown().size <= 1)
        }
        assertEquals("", open(body, """<w:comment w:id="0" w:date="maine"/>""").comments.getValue("0").author)
    }

    @Test fun `dupa editare textul comentat ramane evidentiat si fisierul are aceleasi comentarii`() {
        val doc = open(Sample.p(Sample.run("Costul e ") + on(0, "foarte mare") + Sample.run(" acum.")) + Sample.p(Sample.run("Alt rând")), comment(0, "De ce?"))
        val p = doc.para("Costul")
        val text = "Azi costul e foarte, foarte mare acum."
        doc.applyEdit(p, text, List(text.length) { doc.baseStyle(p) })
        assertEquals("foarte mare=0", doc.shown().single().takeLast("foarte mare=0".length))
        val before = String(doc.pkg.bytes("word/comments.xml")!!)
        val saved = DocxDocument.open(doc.saveTo(dir))
        assertEquals(before, String(saved.pkg.bytes("word/comments.xml")!!))
        assertEquals(doc.shown(), saved.shown())
        assertEquals("De ce?", saved.comments.getValue("0").text)
    }

    @Test fun `un paragraf impartit in doua pastreaza comentariul pe amandoua`() {
        val doc = open(Sample.p(on(0, "unu doi")) + Sample.p(Sample.run("trei")), comment(0, "c"))
        val p = doc.para("unu")
        doc.applyEdit(p, "unu\ndoi", List(7) { doc.baseStyle(p) })
        assertEquals(listOf("unu=0", "doi=0"), doc.shown())
    }
}
