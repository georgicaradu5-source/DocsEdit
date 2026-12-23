import com.editordocs.app.core.*
import org.junit.jupiter.api.Assertions.*
import org.junit.jupiter.api.DynamicTest
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.TestFactory
import org.junit.jupiter.api.io.TempDir
import org.jsoup.nodes.Element
import java.io.File

/**
 * Semnele care nu se văd (comentarii, bookmark-uri, câmpuri) rămân la locul lor, orice ai edita.
 *
 * Documentul salvat îl scriem pe scurt, ca să se vadă unde e fiecare semn:
 * `[1` … `1]` textul comentat, `(1)` semnul comentariului, `<_Ref1` … `_Ref1>` bookmark,
 * `{instrucțiune|rezultat}` câmp, `¶` paragraf nou, `^` notă de subsol.
 */
class MarkersTest {
    @TempDir lateinit var dir: File

    // ---------- Scrierea pe scurt, în ambele sensuri ----------

    private val token = Regex("""\[(\d+)|(\d+)]|\((\d+)\)|<(_(?:Ref|Toc)\d)|(_(?:Ref|Toc)\d)>|\{([^|{}]*)\||}""")

    private fun toXml(s: String): String = s.split("¶").joinToString("") { line ->
        val sb = StringBuilder()
        var at = 0
        for (m in token.findAll(line)) {
            if (m.range.first > at) sb.append(Sample.run(line.substring(at, m.range.first)))
            at = m.range.last + 1
            val g = m.groupValues
            sb.append(
                when {
                    g[1] != "" -> """<w:commentRangeStart w:id="${g[1]}"/>"""
                    g[2] != "" -> """<w:commentRangeEnd w:id="${g[2]}"/>"""
                    g[3] != "" -> """<w:r><w:rPr><w:rStyle w:val="CommentReference"/></w:rPr><w:commentReference w:id="${g[3]}"/></w:r>"""
                    g[4] != "" -> """<w:bookmarkStart w:id="${g[4].hashCode()}" w:name="${g[4]}"/>"""
                    g[5] != "" -> """<w:bookmarkEnd w:id="${g[5].hashCode()}"/>"""
                    m.value == "}" -> """<w:r><w:fldChar w:fldCharType="end"/></w:r>"""
                    else -> """<w:r><w:fldChar w:fldCharType="begin"/></w:r><w:r><w:instrText xml:space="preserve">${g[6]}</w:instrText></w:r><w:r><w:fldChar w:fldCharType="separate"/></w:r>"""
                }
            )
        }
        if (at < line.length) sb.append(Sample.run(line.substring(at)))
        Sample.p(sb.toString())
    }

    private fun short(d: DocxDocument): String {
        val body = Xml.parse(Sample.unzip(d.saveTo(dir)).getValue("word/document.xml").toString(Charsets.UTF_8)).getElementsByTag("w:body").first()!!
        val names = HashMap<String, String>()
        fun of(e: Element): String = when (e.tagName()) {
            "w:pPr", "w:rPr", "w:sectPr" -> ""
            "w:p" -> e.children().joinToString("") { of(it) } + "¶"
            "w:t" -> e.wholeText()
            "w:instrText" -> e.wholeText()
            "w:commentRangeStart" -> "[" + e.attr("w:id")
            "w:commentRangeEnd" -> e.attr("w:id") + "]"
            "w:commentReference" -> "(" + e.attr("w:id") + ")"
            "w:bookmarkStart" -> "<" + e.attr("w:name").also { names[e.attr("w:id")] = it }
            "w:bookmarkEnd" -> names[e.attr("w:id")] + ">"
            "w:footnoteReference" -> "^"
            "w:tab" -> "\t"
            "w:fldChar" -> when (e.attr("w:fldCharType")) { "begin" -> "{"; "separate" -> "|"; else -> "}" }
            else -> e.children().joinToString("") { of(it) }
        }
        return body.children().joinToString("") { of(it) }.removeSuffix("¶")
    }

    private fun doc(s: String): DocxDocument =
        Sample.open(dir) { it["word/document.xml"] = Sample.documentXml(toXml(s)).toByteArray() }.also { assertEquals(s, short(it), "documentul de probă") }

    /** Textul care se vede (fără semne), ca în editor. */
    private fun ParagraphBlock.shown() = content.text.replace(Chars.INVISIBLE.toString(), "")

    /** Ca atunci când editorul trimite textul nou: ce se vedea înainte, cu [from] înlocuit de [to]. */
    private fun DocxDocument.type(index: Int, from: String, to: String): List<ParagraphBlock> {
        val p = body.allParagraphs()[index]
        // Editorul de dinainte avea semnele ca litere invizibile; o selecție le lua cu ea.
        val t = p.content.text
        val visible = t.indices.filter { t[it] != Chars.INVISIBLE }
        val k = p.shown().indexOf(from)
        assertTrue(k >= 0, "„$from” nu e în „${p.shown()}”")
        val a = if (k < visible.size) visible[k] else t.length
        val b = if (from.isEmpty()) a else visible[k + from.length - 1] + 1
        val new = t.substring(0, a) + to + t.substring(b)
        return applyEdit(p, new, List(new.length) { baseStyle(p) })
    }

    private fun DocxDocument.setAll(index: Int, text: String) =
        body.allParagraphs()[index].let { p -> applyEdit(p, text, List(text.length) { baseStyle(p) }) }

    /** Backspace ca pe telefon: șterge ultimul caracter din editor, oricare ar fi. */
    private fun DocxDocument.backspaceAtEnd(index: Int) =
        body.allParagraphs()[index].let { p -> p.content.length.let { n -> applyEdit(p, p.content.text.take(n - 1), p.styles().take(n - 1)) } }

    /** Rulează editarea, compară, apoi Anulează (ca la început) și Refă (ca după editare). */
    private fun check(name: String, before: String, after: String, edit: DocxDocument.() -> Unit) = DynamicTest.dynamicTest(name) {
        val d = doc(before)
        d.edit()
        assertEquals(after, short(d))
        while (d.history.canUndo) d.history.undo()
        assertEquals(before, short(d), "după Anulează")
        while (d.history.canRedo) d.history.redo()
        assertEquals(after, short(d), "după Refă")
        val again = DocxDocument.open(d.saveTo(dir))
        assertEquals(after, short(again), "după redeschidere")
    }

    private val word = "Un [1cuvânt1](1) comentat."
    private val end = "Text cu final [1comentat1](1)"
    private val two = "Primul [1are¶și al doilea1](1) are."
    private val ref = "Vezi <_Ref1Tabelul 1_Ref1>: date."

    @TestFactory fun `scris in alta parte a paragrafului`() = listOf(
        check("comentariu pe un cuvânt, scris la început", word, "Iată: Un [1cuvânt1](1) comentat.") { type(0, "Un", "Iată: Un") },
        check("comentariu pe un cuvânt, scris la sfârșit", word, "Un [1cuvânt1](1) comentat bine.") { type(0, "comentat.", "comentat bine.") },
        check("comentariu la final, scris la început", end, "Un text cu final [1comentat1](1)") { type(0, "Text", "Un text") },
        check("comentariu peste două paragrafe, primul", two, "Prim [1are¶și al doilea1](1) are.") { type(0, "Primul", "Prim") },
        check("comentariu peste două paragrafe, al doilea", two, "Primul [1are¶și al doilea1](1) avea.") { type(1, "are.", "avea.") },
        check("_Ref pe o parte din paragraf", ref, "Vezi și <_Ref1Tabelul 1_Ref1>: date.") { type(0, "Vezi", "Vezi și") },
        check("câmp în paragraf", "Pagina {PAGEREF _Toc1|12} din text", "La pagina {PAGEREF _Toc1|12} din text") { type(0, "Pagina", "La pagina") },
    )

    @TestFactory fun `scris in textul marcat`() = listOf(
        check("în mijlocul cuvântului comentat", word, "Un [1cu-vânt1](1) comentat.") { type(0, "cuvânt", "cu-vânt") },
        check("o parte ștearsă", word, "Un [1cu1](1) comentat.") { type(0, "vânt", "") },
        check("cuvântul comentat înlocuit", word, "Un [1termen1](1) comentat.") { type(0, "cuvânt", "termen") },
        check("textul cu _Ref înlocuit", ref, "Vezi <_Ref1Figura 2_Ref1>: date.") { type(0, "Tabelul 1", "Figura 2") },
    )

    @TestFactory fun `sters tot textul marcat`() = listOf(
        check("cuvântul comentat", word, "Un [11](1) comentat.") { type(0, "cuvânt", "") },
        check("selecție mai mare decât comentariul", word, "Un[11](1)tat.") { type(0, " cuvânt comen", "") },
        check("comentariul de la final", end, "Text cu final [11](1)") { type(0, "comentat", "") },
        check("textul cu _Ref", ref, "Vezi <_Ref1_Ref1>: date.") { type(0, "Tabelul 1", "") },
        check("prima jumătate, comentariu peste două paragrafe", two, "Primul [1¶și al doilea1](1) are.") { type(0, "are", "") },
        check("tot paragraful cu început de comentariu", two, "[1¶și al doilea1](1) are.") { setAll(0, "") },
        check("tot paragraful cu sfârșit de comentariu", two, "Primul [1are¶1](1)") { setAll(1, "") },
        check("tot paragraful", word, "[11](1)") { setAll(0, "") },
        check("tot paragraful cu _Ref", ref, "<_Ref1_Ref1>") { setAll(0, "") },
    )

    @TestFactory fun `Backspace la final`() = listOf(
        check("după un comentariu", end, "Text cu final [1comenta1](1)") { backspaceAtEnd(0) },
        check("de trei ori", end, "Text cu final [1comen1](1)") { repeat(3) { backspaceAtEnd(0) } },
        check("după un bookmark", "Vezi <_Ref1Tabelul_Ref1>", "Vezi <_Ref1Tabelu_Ref1>") { backspaceAtEnd(0) },
        check("după un câmp", "Pagina {PAGEREF _Toc1|12}", "Pagina {PAGEREF _Toc1|1}") { backspaceAtEnd(0) },
    )

    @TestFactory fun `rescriere completa`() = listOf(
        check("paragraf cu un cuvânt comentat", "ab [1cd1](1) ef", "[11](1)XYZ") { setAll(0, "XYZ") },
        check("paragraf comentat în întregime", "[1abcd1](1)", "[1XYZ1](1)") { setAll(0, "XYZ") },
        check("paragraf cu bookmark întreg", "<_Toc1Titlu_Toc1>", "<_Toc1XXX_Toc1>") { setAll(0, "XXX") },
    )

    @TestFactory fun `unire de paragrafe`() = listOf(
        check("comentariu în al doilea", "Unu.¶$word", "Unu.$word") { mergeWithPrevious(body.allParagraphs()[1]) },
        check("comentariu în primul", "$word¶Doi.", "${word}Doi.") { mergeWithPrevious(body.allParagraphs()[1]) },
        check("comentarii în ambele", "A [1b1](1) c¶D [2e2](2) f", "A [1b1](1) cD [2e2](2) f") { mergeWithPrevious(body.allParagraphs()[1]) },
        check("comentariu peste două paragrafe", two, "Primul [1areși al doilea1](1) are.") { mergeWithPrevious(body.allParagraphs()[1]) },
        check("_Toc și _Ref", "Text¶<_Toc1Titlu <_Ref1mare_Ref1>_Toc1>", "Text<_Toc1Titlu <_Ref1mare_Ref1>_Toc1>") { mergeWithPrevious(body.allParagraphs()[1]) },
        check("paragraf golit, apoi unit", "Unu.¶$word", "Unu.[11](1)") { setAll(1, ""); mergeWithPrevious(body.allParagraphs()[1]) },
    )

    @TestFactory fun `Enter`() = listOf(
        check("înaintea comentariului", word, "Un ¶[1cuvânt1](1) comentat.") { splitBefore(0, "cuvânt") },
        check("în comentariu", word, "Un [1cu¶vânt1](1) comentat.") { splitBefore(0, "vânt") },
        check("după comentariu", word, "Un [1cuvânt1](1)¶ comentat.") { splitBefore(0, " comentat") },
        check("în bookmark", ref, "Vezi <_Ref1Tabelul¶ 1_Ref1>: date.") { splitBefore(0, " 1") },
        check("la capătul paragrafului", end, "Text cu final [1comentat1](1)¶") { splitAtEnd(0) },
        check("Enter, apoi unire la loc", word, word) { splitBefore(0, "vânt"); mergeWithPrevious(body.allParagraphs()[1]) },
    )

    private fun DocxDocument.splitBefore(index: Int, next: String) {
        val p = body.allParagraphs()[index]
        val k = p.content.text.indexOf(next)
        val t = p.content.text.substring(0, k) + "\n" + p.content.text.substring(k)
        applyEdit(p, t, List(t.length) { baseStyle(p) })
    }

    private fun DocxDocument.splitAtEnd(index: Int) {
        val p = body.allParagraphs()[index]
        applyEdit(p, p.content.text + "\n", List(p.content.length + 1) { baseStyle(p) })
    }

    @TestFactory fun `Cauta si inlocuieste`() = listOf(
        check("cuvântul comentat", word, "Un [1termen1](1) comentat.") { replaceMatches(TextSearch.find(this, "cuvânt", SearchOptions()), "termen") },
        check("înlocuit cu nimic", word, "Un [11](1) comentat.") { replaceMatches(TextSearch.find(this, "cuvânt", SearchOptions()), "") },
        check("potrivire care trece peste începutul comentariului", "ab[1cd1](1)ef", "aX[1d1](1)ef") { replaceMatches(TextSearch.find(this, "bc", SearchOptions()), "X") },
        check("potrivire care trece peste sfârșitul comentariului", "ab[1cd1](1)ef", "ab[1c1](1)Xf") { replaceMatches(TextSearch.find(this, "de", SearchOptions()), "X") },
        check("de mai multe ori în paragraf", "a [1a a1](1) a", "bb [1bb bb1](1) bb") { replaceMatches(TextSearch.find(this, "a", SearchOptions()), "bb") },
    )

    @TestFactory fun `campuri`() = listOf(
        check("ultima literă din rezultat, apoi restul: câmpul dispare întreg", "Pagina {PAGEREF _Toc1|12} din", "Pagina  din") { type(0, "2", ""); type(0, "1", "") },
        check("tot rezultatul șters: câmpul dispare întreg", "Pagina {PAGEREF _Toc1|12} din", "Pagina  din") { type(0, "12", "") },
        check("rezultatul înlocuit: textul tău rămâne text obișnuit", "Pagina {PAGEREF _Toc1|12} din", "Pagina XX din") { type(0, "12", "XX") },
        check("tot paragraful șters", "a {REF _Ref1|b} c", "") { setAll(0, "") },
        check("câmpul dispare, comentariul și bookmark-ul din el rămân", "a {REF x|[1<_Ref1b_Ref1>1](1)} c", "a [1<_Ref1_Ref1>1](1) c") { type(0, "b", "") },
        check("câmp fără text vizibil: rămâne", "a {XE x|} c", "{XE x|}") { setAll(0, "") },
        check("câmp fără text vizibil, scris lângă el", "a{XE x|}c", "a{XE x|}Xc") { type(0, "a", "aX") },
        check("cuprins pe mai multe paragrafe: rândul din mijloc", "{TOC|Unu¶Doi¶Trei}", "{TOC|Unu¶¶Trei}") { setAll(1, "") },
        check("cuprins: primul rând", "{TOC|Unu¶Doi¶Trei}", "{TOC|¶Doi¶Trei}") { setAll(0, "") },
        check("cuprins: ultimul rând", "{TOC|Unu¶Doi¶Trei}", "{TOC|Unu¶Doi¶}") { setAll(2, "") },
        check("cuprins: rând cu număr de pagină în alt câmp", "{TOC|Unu {PAGEREF _Toc1|3}¶Doi}", "{TOC|¶Doi}") { setAll(0, "") },
        check("cuprins: rând golit și unit cu cel dinainte", "{TOC|Unu¶Doi¶Trei}", "{TOC|Unu¶Trei}") { setAll(1, ""); mergeWithPrevious(body.allParagraphs()[1]) },
        check("cuprins actualizat: câmpul paginii rămâne", "a\t{PAGEREF _Toc1|3}¶b", "a\t{PAGEREF _Toc1|14}¶b") { setTocNumbers(listOf(body.allParagraphs()[0] to "14")) },
    )

    @Test fun `alinierea dupa editare nu misca semnele`() {
        val d = doc(word)
        d.type(0, "Un", "Doi")
        d.setAlignment(d.body.allParagraphs()[0], "center")
        assertEquals("Doi [1cuvânt1](1) comentat.", short(d))
    }

    @Test fun `nota de subsol noua langa un comentariu`() {
        val d = doc(word)
        d.insertFootnote(d.body.allParagraphs()[0], 0)
        assertEquals("^$word", short(d))
        d.history.undo()
        assertEquals(word, short(d))
    }

    @Test fun `renumerotarea notelor nu misca semnele`() {
        val many = (1..9).joinToString("") { "a" }
        val d = doc("$many¶x y [1z1](1) t")
        val second = d.body.allParagraphs()[1]
        d.insertFootnote(second, 1)
        for (i in 0 until 9) d.insertFootnote(d.body.allParagraphs()[0], i * 2)
        assertEquals("x^ y [1z1](1) t", short(d).substringAfter("¶").removeSuffix("¶"))
        d.append(second, "!")
        assertEquals("x^ y [1z1](1) t!", short(d).substringAfter("¶"))
    }

    @Test fun `legatura fara text si text sters urmarit raman`() {
        val body = Sample.p("""<w:hyperlink r:id="rIdLink"><w:bookmarkStart w:id="5" w:name="_Gol"/><w:bookmarkEnd w:id="5"/></w:hyperlink>""" + Sample.run("ab") +
            """<w:del w:id="7" w:author="Ana"><w:r><w:delText>vechi</w:delText></w:r></w:del>""" + Sample.run("cd"))
        val d = Sample.open(dir) { it["word/document.xml"] = Sample.documentXml(body).toByteArray() }
        d.setAll(0, "")
        val xml = Sample.unzip(d.saveTo(dir)).getValue("word/document.xml").toString(Charsets.UTF_8)
        for (s in listOf("w:name=\"_Gol\"", "<w:delText>vechi</w:delText>")) assertTrue(s in xml, s)
    }

    // ---------- Mesajul de după ștergere ----------

    private fun DocxDocument.said() = takeNotice()?.let { it.commentsWithoutText to it.fieldsRemoved }

    @Test fun `mesajul apare o singura data pe operatie`() {
        val d = doc(word)
        d.type(0, "ânt", ""); assertNull(d.said(), "comentariul mai are text")
        d.type(0, "cuv", ""); assertEquals(1 to 0, d.said())
        assertNull(d.said(), "a fost deja spus")
        // Salvările automate care urmează: același text, apoi text nou în altă parte.
        val p = d.body.allParagraphs()[0]
        d.applyEdit(p, p.content.text, p.styles()); assertNull(d.said())
        d.append(p, " Încă ceva."); assertNull(d.said())
    }

    @Test fun `mesajul spune cate comentarii si campuri`() {
        val d = doc("[1a1](1) [2b2](2) {REF x|c}")
        d.setAll(0, ""); assertEquals(2 to 1, d.said())
        d.history.undo(); assertNull(d.said())
        assertEquals("[1a1](1) [2b2](2) {REF x|c}", short(d))
    }

    @Test fun `mesajul la un comentariu peste doua paragrafe apare doar cand nu mai are text deloc`() {
        val d = doc("[1ab¶cd1](1) e")
        d.type(0, "ab", ""); assertNull(d.said())
        d.type(1, "cd", ""); assertEquals(1 to 0, d.said())
    }

    @Test fun `mesajul apare si la Cauta si inlocuieste, dar nu la unire sau Enter`() {
        val d = doc("x¶$word")
        d.mergeWithPrevious(d.body.allParagraphs()[1]); assertNull(d.said())
        d.splitBefore(0, "vânt"); assertNull(d.said())
        val e = doc(word)
        e.replaceMatches(TextSearch.find(e, "cuvânt", SearchOptions()), ""); assertEquals(1 to 0, e.said())
        e.takeNotice(); e.history.undo(); assertEquals(word, short(e))
    }

    @Test fun `text repetat - cursorul spune care bucata a fost stearsa`() {
        // „foarte |[foarte] bun”: ștergi primul „foarte ”, cel necomentat.
        val d = doc("e foarte [1foarte1](1) bun")
        val p = d.body.allParagraphs()[0]
        val t = "e foarte bun"
        d.applyEdit(p, t, List(t.length) { d.baseStyle(p) }, caret = 2)
        assertEquals("e [1foarte1](1) bun", short(d))
        assertNull(d.said())
    }

    // ---------- Avertismentul la deschidere ----------

    @Test fun `la deschidere stie daca sunt comentarii sau modificari urmarite`() {
        val a = doc("ab [1c1](1) [2d2](2)")
        assertEquals(2, a.commentCount()); assertFalse(a.hasTrackedChanges())
        val b = Sample.open(dir) {
            it["word/document.xml"] = Sample.documentXml(Sample.p("""<w:ins w:id="1" w:author="Ana">${Sample.run("nou")}</w:ins>""")).toByteArray()
        }
        assertEquals(0, b.commentCount()); assertTrue(b.hasTrackedChanges())
    }
}
