import com.editordocs.app.core.*
import org.junit.jupiter.api.Assertions.*
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import java.io.File

/** Simbolurile puse din Word cu „Inserare simbol” (w:sym): se văd și rămân în fișier exact cum erau. */
class SymbolsTest {
    @TempDir lateinit var dir: File

    private fun sym(font: String, code: String) = """<w:r><w:rPr><w:b/></w:rPr><w:sym w:font="$font" w:char="$code"/></w:r>"""
    private fun doc(body: String) = Sample.open(dir) { it["word/document.xml"] = Sample.documentXml(body).toByteArray() }
    private fun DocxDocument.savedSymbols() = Regex("""<w:sym w:font="([^"]*)" w:char="([^"]*)" ?/>""")
        .findAll(Sample.unzip(saveTo(dir)).getValue("word/document.xml").toString(Charsets.UTF_8)).map { it.groupValues[1] + ":" + it.groupValues[2] }.toList()

    @Test fun `simbolurile se vad ca semne obisnuite`() {
        val d = doc(Sample.p(sym("Wingdings", "F0FE") + sym("Wingdings", "F0A8") + sym("Wingdings", "00FC") + sym("Symbol", "F061") + sym("Symbol", "F0B3") + sym("Wingdings 2", "F052") + sym("Times New Roman", "0041")))
        assertEquals("☑◻✔α≥☑A", d.body.allParagraphs()[0].content.text)
    }

    /** Câte un cod din fiecare rând al tabelelor, ca un rând decalat să se vadă imediat. */
    @Test fun `codurile sunt la locul lor`() {
        val expected = mapOf(
            "Wingdings" to "21✏ 28☎ 2A✉ 46☞ 4A☺ 51✈ 5D☸ 69♓ 6C● 6E■ 71❑ 76❖ 81① 8A⑩ 8C❶ 95❿ 9F• A7▪ A8◻ AB★ B6✰ D8➢ DC➲ E0→ E8➔ F0⇨ FB✗ FC✔ FD☒ FE☑",
            "Wingdings 2" to "50✓ 52☑ A3□", "Webdings" to "61✔ 63□ 72✖",
            "Symbol" to "28( 355 41Α 5AΖ 61α 70π 7Aζ A5∞ AE→ B3≥ B7• BC… CE∈ D6√ DE⇒ E5∑ F2∫",
        )
        for ((font, codes) in expected) for (c in codes.split(' ')) assertEquals(c.last(), Symbols.char(font, "F0" + c.take(2)), "$font $c")
    }

    @Test fun `un simbol necunoscut nu dispare`() {
        assertEquals("a□b", doc(Sample.p(Sample.run("a") + sym("Wingdings 3", "F0FF") + Sample.run("b"))).body.allParagraphs()[0].content.text)
        assertEquals("□", doc(Sample.p(sym("Wingdings", "ceva"))).body.allParagraphs()[0].content.text)
    }

    @Test fun `ramane in fisier exact cum era cand scrii langa el`() {
        val d = doc(Sample.p(Sample.run("Da ") + sym("Wingdings", "F0FE") + Sample.run(" Nu ") + sym("Wingdings", "F0A8")))
        val p = d.body.allParagraphs()[0]
        d.append(p, " text nou")
        assertEquals("Da ☑ Nu ◻ text nou", p.content.text)
        assertEquals(listOf("Wingdings:F0FE", "Wingdings:F0A8"), d.savedSymbols())
    }

    @Test fun `se poate sterge si reveni`() {
        val d = doc(Sample.p(Sample.run("Da ") + sym("Wingdings", "F0FE") + Sample.run(" Nu")))
        val p = d.body.allParagraphs()[0]
        d.applyEdit(p, "Da  Nu", p.styles().filterIndexed { i, _ -> i != 3 })
        assertEquals(emptyList<String>(), d.savedSymbols())
        d.history.undo()
        assertEquals("Da ☑ Nu", d.body.allParagraphs()[0].content.text)
        assertEquals(listOf("Wingdings:F0FE"), d.savedSymbols())
    }

    // ---------- Semne stricate la trecerea din .doc ----------

    private val broken = "Capitol\u0085\u0085.. 9"

    @Test fun `punctele de suspensie stricate se vad, dar raman in fisier cum erau`() {
        val d = doc(Sample.p(Sample.run(broken)))
        val p = d.body.allParagraphs()[0]
        assertEquals("Capitol……..", Chars.shown(p.content.text).dropLast(2))
        // Editorul arată „…” și trimite înapoi ce arată: semnele neatinse rămân cele din fișier.
        d.applyEdit(p, "Un capitol…….. 9", List(16) { p.content.info[0].style })
        assertEquals("Un capitol\u0085\u0085.. 9", p.content.text)
        assertTrue("\u0085\u0085.. 9" in Sample.unzip(d.saveTo(dir)).getValue("word/document.xml").toString(Charsets.UTF_8))
    }

    @Test fun `punctele de suspensie scrise de mana raman obisnuite`() {
        val d = doc(Sample.p(Sample.run(broken)))
        val p = d.body.allParagraphs()[0]
        d.applyEdit(p, "Capitol……..… 9", List(14) { p.content.info[0].style })
        assertEquals("Capitol\u0085\u0085..… 9", p.content.text)
    }

    @Test fun `cautarea gaseste semnele stricate asa cum se vad`() {
        val d = doc(Sample.p(Sample.run("Capitol\u0085 \u0084citat\u0094")))
        fun found(q: String) = TextSearch.find(d, q, SearchOptions()).map { it.start to it.end }
        assertEquals(listOf(7 to 8), found("…"))
        assertEquals(listOf(9 to 16), found("„citat”"))
        assertEquals(listOf(9 to 16), found("\"citat\""))
    }

    @Test fun `celelalte semne vechi din Windows`() {
        assertEquals("„a” – ‘b’ € ™ š", Chars.shown("\u0084a\u0094 \u0096 \u0091b\u0092 \u0080 \u0099 \u009A"))
        assertEquals("text obișnuit, ăîșț", Chars.shown("text obișnuit, ăîșț"))
    }
}
