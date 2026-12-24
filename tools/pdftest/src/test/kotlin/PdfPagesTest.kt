import android.graphics.Paint
import android.graphics.text.TextRunShaper
import com.editordocs.app.core.DocxDocument
import com.editordocs.app.pdf.PictureCheck
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** Paginile exportate arată ca în Word. Toate documentele sunt inventate aici. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], manifest = Config.NONE)
class PdfPagesTest {
    @get:Rule val tmp = TemporaryFolder()

    private val times12 = """<w:rFonts w:ascii="Times New Roman" w:hAnsi="Times New Roman"/><w:sz w:val="24"/>"""
    private val calibri14 = """<w:rFonts w:ascii="Calibri" w:hAnsi="Calibri"/><w:sz w:val="28"/>"""
    private fun spacing(line: Int, rule: String = "auto") = """<w:spacing w:before="0" w:after="0" w:line="$line" w:lineRule="$rule"/>"""
    private fun text(s: String, pPr: String = "") = Sample.p(Sample.run(s, times12), pPr)
    private val long = "Pădurea de la marginea satului are stejari bătrâni, fagi înalți și câteva poteci pe care oamenii merg duminica. "

    /** Un document cu [body], marginile cerute și, dacă vrem, numărul paginii în subsol. */
    private fun doc(body: String, bottom: Int = 1440, footerAt: Int = 708, footer: Boolean = false, more: (LinkedHashMap<String, ByteArray>) -> Unit = {}): DocxDocument =
        Sample.open(tmp.root) { parts ->
            var xml = Sample.documentXml(body)
                .replace("""w:bottom="1440"""", """w:bottom="$bottom"""").replace("""w:footer="708"""", """w:footer="$footerAt"""")
            if (footer) {
                xml = xml.replace("<w:sectPr>", """<w:sectPr><w:footerReference w:type="default" r:id="rIdFoot"/>""")
                parts["word/footer1.xml"] = """<w:ftr xmlns:w="${Sample.W}"><w:p><w:pPr><w:jc w:val="center"/></w:pPr><w:r><w:fldChar w:fldCharType="begin"/></w:r><w:r><w:instrText>PAGE</w:instrText></w:r><w:r><w:fldChar w:fldCharType="end"/></w:r></w:p></w:ftr>""".toByteArray()
                parts.edit("word/_rels/document.xml.rels", "</Relationships>", """<Relationship Id="rIdFoot" Type="${Sample.R}/footer" Target="footer1.xml"/></Relationships>""")
            }
            parts["word/document.xml"] = xml.toByteArray()
            more(parts)
        }

    private fun MutableMap<String, ByteArray>.edit(part: String, from: String, to: String) {
        this[part] = getValue(part).toString(Charsets.UTF_8).replace(from, to).toByteArray()
    }

    private fun MutableMap<String, ByteArray>.notes(texts: List<String>) {
        this["word/footnotes.xml"] = ("""<w:footnotes xmlns:w="${Sample.W}">""" + texts.mapIndexed { i, t ->
            """<w:footnote w:id="${i + 1}">${Sample.p("<w:r><w:footnoteRef/></w:r>" + Sample.run(" $t", times12.replace("24", "20")))}</w:footnote>"""
        }.joinToString("") + "</w:footnotes>").toByteArray()
    }

    // ---------- 1. Spațierea dintre rânduri ----------

    /** Times New Roman 12 are rândul de 13,8 puncte (la 1 rând), deci 20,7 la 1,5. */
    @Test fun `ultimul rand al paragrafului pastreaza spatierea`() {
        for ((spacing, step) in listOf(spacing(240) to 13.8f, spacing(360) to 20.7f, spacing(480) to 27.6f, spacing(500, "exact") to 25f, spacing(500, "atLeast") to 25f, spacing(100, "atLeast") to 13.8f)) {
            val r = Bench.render(doc(List(6) { text("Rândul $it.", spacing) }.joinToString("")))
            val y = (0..5).map { r.pages[0].row("Rândul $it.").first }
            y.zipWithNext { a, b -> assertEquals("$spacing: între paragrafe", step, b - a, 0.15f) }
        }
    }

    @Test fun `aceeasi distanta in paragraf si intre paragrafe`() {
        val r = Bench.render(doc(text(long.repeat(3), spacing(360)) + text("Paragraful următor.", spacing(360))))
        val y = r.pages[0].rows.map { it.first }
        assertTrue(y.size >= 4)
        y.zipWithNext { a, b -> assertEquals(20.7f, b - a, 0.15f) }
    }

    @Test fun `spatierea ramane si in tabele`() {
        val cell = List(3) { text("Celula $it.", spacing(480)) }.joinToString("")
        val r = Bench.render(doc("""<w:tbl><w:tblGrid><w:gridCol w:w="4000"/></w:tblGrid><w:tr><w:tc>$cell</w:tc></w:tr></w:tbl>""" + text("După tabel.", spacing(240))))
        val p = r.pages[0]
        assertEquals(27.6f, p.row("Celula 1.").first - p.row("Celula 0.").first, 0.15f)
        assertEquals("rândul de tabel e înalt cât trei rânduri", 3 * 27.6f + 2, p.lines.maxOf { it.bottom } - p.lines.minOf { it.top }, 0.5f)
    }

    // ---------- 2. Titluri rămase singure ----------

    private fun title(s: String) = text(s, "<w:keepNext/>" + spacing(240))

    /** Pune [end] la orice înălțime spre capătul paginii și întoarce paginile, pe rând. */
    private fun nearBottom(end: String, more: (LinkedHashMap<String, ByteArray>) -> Unit = {}, check: (Pages, String) -> Unit) {
        for (n in 40..51) check(Bench.render(doc(List(n) { text("Umplutură $it.", spacing(240)) }.joinToString("") + end, more = more)), "după $n rânduri")
    }

    @Test fun `titlul merge cu primele doua randuri de sub el`() =
        nearBottom(title("Titlul") + text(long.repeat(6), spacing(240))) { r, at ->
            val page = r.pages[r.pageOf("Titlul")]
            assertTrue("$at: sub titlu trebuie să fie cel puțin două rânduri", page.rows.size - page.rows.indexOfFirst { "Titlul" in it.second } > 2)
        }

    @Test fun `doua titluri la rand raman impreuna cu textul`() =
        nearBottom(title("Titlul mare") + title("Titlul mic") + text("Începutul textului. $long", spacing(240))) { r, at ->
            assertEquals(at, r.pageOf("Titlul mare"), r.pageOf("Titlul mic"))
            assertEquals(at, r.pageOf("Titlul mic"), r.pageOf("Începutul textului"))
        }

    @Test fun `titlul ramane langa tabelul de sub el`() =
        nearBottom(title("Tabelul unu") + """<w:tbl><w:tblGrid><w:gridCol w:w="4000"/></w:tblGrid>${List(3) { "<w:tr><w:tc>${text("Rând $it", spacing(360))}</w:tc></w:tr>" }.joinToString("")}</w:tbl>""") { r, at ->
            assertEquals(at, r.pageOf("Tabelul unu"), r.pageOf("Rând 0"))
        }

    @Test fun `titlul merge si cand randul de sub el are o nota lunga`() =
        nearBottom(
            title("Titlul") + Sample.p(Sample.run("Text cu notă", times12) + Sample.note(1), spacing(240)),
            { it.notes(listOf(long.repeat(4))) },
        ) { r, at -> assertEquals(at, r.pageOf("Titlul"), r.pageOf("Text cu notă")) }

    @Test(timeout = 30_000) fun `daca totul e titlu nu se blocheaza`() {
        val r = Bench.render(doc(List(150) { title("Titlu $it.") }.joinToString("")))
        assertEquals("nu lasă pagini goale", 0, r.pages.count { it.rows.isEmpty() })
        assertTrue(r.pages.size in 3..4)
    }

    @Test fun `niciun rand de paragraf nu ramane singur la capatul paginii`() {
        for (rows in 2..5) {
            // Cuvinte lungi, câte unul pe rând, ca să știm câte rânduri are paragraful.
            val p = (1..rows).joinToString(" ") { "$it" + "a".repeat(55) }
            nearBottom(text(p, spacing(240))) { r, at ->
                val perPage = r.pages.map { pg -> pg.rows.count { "aaa" in it.second } }.filter { it > 0 }
                assertEquals("$at", rows, perPage.sum())
                assertTrue("$at, $rows rânduri: $perPage", perPage.none { it == 1 })
            }
        }
    }

    @Test fun `paragraful impartit apare o singura data in textul copiat`() {
        val words = (1..900).joinToString(" ") { "cuv$it" }
        val r = Bench.render(doc(text(words, spacing(240) + """<w:jc w:val="both"/>""")))
        assertTrue(r.pages.size > 1)
        assertEquals(words, r.text.split(Regex("\\s+")).joinToString(" "))
    }

    // ---------- Spațiile dintre paragrafe ----------

    private fun gap(before: Int, after: Int) = """<w:spacing w:before="$before" w:after="$after" w:line="240" w:lineRule="auto"/>"""

    @Test fun `intre paragrafe conteaza spatiul cel mai mare, nu suma`() {
        val body = text("Unu.", gap(0, 200)) + text("Doi.", gap(300, 100)) + text("Trei.", gap(40, 0))
        fun gaps(settings: String?) = Bench.render(doc(body) { parts ->
            if (settings != null) {
                parts["word/settings.xml"] = """<w:settings xmlns:w="${Sample.W}"><w:compat>$settings</w:compat></w:settings>""".toByteArray()
                parts.edit("word/_rels/document.xml.rels", "</Relationships>", """<Relationship Id="rIdSet" Type="${Sample.R}/settings" Target="settings.xml"/></Relationships>""")
            }
        }).pages[0].rows.map { it.first }.zipWithNext { a, b -> b - a - 13.8f }
        for (s in listOf(null, "")) gaps(s).zip(listOf(15f, 5f)).forEach { (is_, want) -> assertEquals(want, is_, 0.15f) }
        gaps("<w:doNotUseHTMLParagraphAutoSpacing/>").zip(listOf(25f, 7f)).forEach { (is_, want) -> assertEquals(want, is_, 0.15f) }
    }

    @Test fun `sus pe pagina spatiul de dinainte ramane doar dupa o trecere ceruta`() {
        fun top(body: String) = Bench.render(doc(body)).pages[1].rows[0]
        val normal = top(List(60) { text("Rând $it.", spacing(240)) }.joinToString("")).first
        val title = "<w:keepNext/>" + gap(400, 0)
        nearBottom(text("Titlu.", title) + text(long.repeat(6), spacing(240))) { r, at ->
            if (r.pageOf("Titlu.") == 1 && "Titlu." in r.pages[1].rows[0].second) assertEquals(at, normal, r.pages[1].row("Titlu.").first, 0.15f)
        }
        assertEquals(normal + 20f, top(text("Prima.") + text("Titlu.", "<w:pageBreakBefore/>" + gap(400, 0))).first, 0.15f)
    }

    // ---------- 3. Numărul paginii ----------

    @Test fun `numarul paginii nu se suprapune peste note sau text`() {
        val body = List(60) { Sample.p(Sample.run("Paragraful $it are o notă", times12) + (if (it % 6 == 0) Sample.note(it / 6 + 1) else ""), spacing(240)) }.joinToString("")
        // Ca în Word: când subsolul nu încape în marginea de jos, textul și notele urcă.
        val r = Bench.render(doc(body, bottom = 851, footerAt = 720, footer = true) { it.notes(List(10) { i -> "Nota ${i + 1}. " + long.repeat(2) }) })
        assertTrue(r.pages.size >= 2)
        r.pages.forEachIndexed { i, p ->
            val number = p.rows.last()
            assertEquals("pagina ${i + 1}", "${i + 1}", number.second)
            val above = p.rows[p.rows.size - 2]
            assertTrue("pagina ${i + 1}: ${above.first} și ${number.first}", number.first - above.first >= 11f)
            // Marginea de jos a subsolului stă la distanța cerută de margine (36 de puncte).
            assertEquals(841.9f - 36f - 2.4f, number.first, 1f)
        }
    }

    @Test fun `cu margine mare textul coboara tot pana la margine`() {
        fun lastLine(footer: Boolean) = Bench.render(doc(List(80) { text("Rândul $it.", spacing(240)) }.joinToString(""), footer = footer))
            .pages[0].rows.last { "Rândul" in it.second }
        assertEquals(lastLine(false), lastLine(true))
    }

    @Test fun `spatierea de sub ultimul rand poate iesi din pagina`() {
        // Un rând la 1,5 are 20,69 puncte, din care 6,9 sunt doar spațiu sub text.
        fun rows(room: Float) = Bench.render(doc(List(30) { text("Rândul $it.", spacing(360)) }.joinToString(""), bottom = 16838 - 1440 - (room * 20).toInt()))
            .pages[0].rows.count { "Rândul" in it.second }
        assertEquals(10, rows(10 * 20.69f + 0.5f))
        assertEquals(10, rows(10 * 20.69f - 6f))
        assertEquals(9, rows(10 * 20.69f - 8f))
    }

    @Test fun `linia de deasupra notelor ocupa cat un rand obisnuit`() {
        val body = text("Început.", spacing(240)) + Sample.p(Sample.run("Un rând cu notă", times12) + Sample.note(1), spacing(240)) + List(60) { text("Rândul $it.", spacing(240)) }.joinToString("")
        val gaps = (1134..1410 step 12).map { bottom ->
            // Stilul obișnuit are 16 puncte: linia ocupă 18,4, oricât de mic e textul.
            val rows = Bench.render(doc(body, bottom = bottom) {
                it.notes(listOf("Nota."))
                it.edit("word/styles.xml", """<w:name w:val="Normal"/>""", """<w:name w:val="Normal"/><w:rPr><w:sz w:val="32"/></w:rPr>""")
            }).pages[0].rows
            rows.first { "Nota." in it.second }.first - rows.last { "Rândul" in it.second }.first
        }
        // Sub ultimul rând: coada literelor (3,1), linia și înălțimea literelor din notă (14,2).
        assertTrue("$gaps", gaps.min() > 3.1f + 18.4f + 14.2f)
    }

    // ---------- 4. Lățimea literelor ----------

    /** Lățimea adevărată, din font, fără rotunjiri. */
    private fun trueWidth(s: String, size: Float): Float {
        val p = Paint(Paint.LINEAR_TEXT_FLAG).apply { typeface = Bench.fonts.typeface(com.editordocs.app.core.FontKind.CALIBRI, false, false); textSize = 2048f; fontFeatureSettings = "'liga' 0" }
        return p.measureText(s) * size / 2048f
    }

    @Test fun `randul de cuprins scris de mana nu se rupe inaintea punctelor`() {
        val area = (11906 - 1134 - 1701) / 20f
        for (name in listOf("1.2 Copacii din parcul orașului", "2.1 Iarna, primăvara și vara în livezi", "Introducere")) {
            val dots = generateSequence(1) { it + 1 }.takeWhile { trueWidth(name + ".".repeat(it) + "13", 14f) < area - 0.5f }.last()
            val r = Bench.render(doc(Sample.p(Sample.run(name + ".".repeat(dots) + "13", calibri14), spacing(240))))
            assertEquals("„$name” cu $dots puncte", 1, r.pages[0].rows.size)
        }
    }

    @Test fun `literele sunt la distanta din font`() {
        for (s in listOf("Partea III. Seara pe deal", "Mierea albinelor", "plimbarea lor prin pădure")) {
            val ink = Bench.render(doc(Sample.p(Sample.run(s, calibri14), spacing(240)))).pages[0].ink.single { s in it.text }
            assertEquals(s, trueWidth(s, 14f), ink.width, 0.3f)
        }
    }

    @Test fun `tabulatorul lasa loc intre cuvinte`() {
        val r = Bench.render(doc(Sample.p(Sample.run("Unu", times12) + "<w:r><w:tab/></w:r>" + Sample.run("Doi", times12))))
        assertEquals(1701 / 20f + 36f, r.pages[0].ink.first { "Doi" in it.text }.x, 0.2f)
    }

    @Test fun `adresele web lungi se rup ca in Word, nu trec intregi pe randul urmator`() {
        val r = Bench.render(doc(text("Vezi cartea despre păduri și livezi, pagina 12, https://exemplu.ro/carti/paduri-si-livezi/capitolul-doi.html", spacing(240))))
        val rows = r.pages[0].rows.map { it.second }
        assertTrue("$rows", rows.size == 2 && "https://exemplu.ro/" in rows[0])
        assertTrue("adresa rămâne neschimbată", "https://exemplu.ro/carti/paduri-si-livezi/capitolul-doi.html" in rows.joinToString(""))
    }

    // ---------- 5. Simboluri ----------

    @Test fun `simbolurile din Word se vad`() {
        fun sym(font: String, code: String) = """<w:r><w:rPr>$times12</w:rPr><w:sym w:font="$font" w:char="$code"/></w:r>"""
        val r = Bench.render(doc(Sample.p(Sample.run("Da ", times12) + sym("Wingdings", "F0FE") + Sample.run(" Nu ", times12) + sym("Wingdings", "F0A8") + Sample.run(" unghi ", times12) + sym("Symbol", "F061"))))
        assertEquals("Da ☑ Nu ◻ unghi α", r.pages[0].rows[0].second)
    }

    // ---------- 6. Litere legate ----------

    @Test fun `literele nu se leaga, ca textul copiat sa fie intreg`() {
        val s = "activități fiscale"
        for (font in listOf("Calibri", "Times New Roman")) {
            val ink = Bench.render(doc(Sample.p(Sample.run(s, """<w:rFonts w:ascii="$font" w:hAnsi="$font"/><w:sz w:val="24"/>""")))).pages[0].ink.single { it.text == s }
            val glyphs = TextRunShaper.shapeTextRun(s, 0, s.length, 0, s.length, 0f, 0f, false, ink.paint).glyphCount()
            assertEquals("$font: un semn pentru fiecare literă", s.length, glyphs)
        }
    }

    // ---------- 7. Imagini EMF și WMF ----------

    private val noPicture = "Imagine care nu poate fi afișată"
    /** O imagine de 200×100 de puncte, cu octeții [bytes] (null = lipsește din fișier). */
    private fun picture(bytes: ByteArray?, name: String): Pages = Bench.render(
        doc("""<w:p><w:r><w:drawing><wp:inline><wp:extent cx="2540000" cy="1270000"/><a:graphic><a:graphicData><pic:pic><pic:blipFill><a:blip r:embed="rIdPic"/></pic:blipFill></pic:pic></a:graphicData></a:graphic></wp:inline></w:drawing></w:r></w:p>""" + text("După imagine.", spacing(240))) { parts ->
            parts.edit("word/_rels/document.xml.rels", "</Relationships>", """<Relationship Id="rIdPic" Type="${Sample.R}/image" Target="media/$name"/></Relationships>""")
            if (bytes != null) parts["word/media/$name"] = bytes
        }
    )

    @Test fun `imaginea obisnuita din EMF sau WMF se vede`() {
        for ((name, bytes) in listOf("sigla.emf" to Metafiles.emf(Metafiles.stretchDib(8, 4)), "sigla.wmf" to Metafiles.wmf(8 to 4))) {
            val p = picture(bytes, name).pages[0]
            assertEquals(name, 1, p.pictures.size)
            assertEquals(name, 200f, p.pictures[0].width(), 0.1f)
            assertEquals(name, 100f, p.pictures[0].height(), 0.1f)
            assertFalse(name, p.has(noPicture))
        }
    }

    @Test fun `imaginile care nu se vad sunt numarate pentru avertisment`() {
        fun check(vararg media: Pair<String, ByteArray?>) = com.editordocs.app.pdf.DocPages.checkPictures(com.editordocs.app.pdf.DocSnapshot.of(
            doc(media.indices.joinToString("") { """<w:p><w:r><w:pict><v:shape xmlns:v="urn:schemas-microsoft-com:vml" style="width:90pt;height:45pt"><v:imagedata r:id="rIdPic$it"/></v:shape></w:pict></w:r></w:p>""" }) { parts ->
                media.forEachIndexed { i, (name, bytes) ->
                    parts.edit("word/_rels/document.xml.rels", "</Relationships>", """<Relationship Id="rIdPic$i" Type="${Sample.R}/image" Target="media/$name"/></Relationships>""")
                    if (bytes != null) parts["word/media/$name"] = bytes
                }
            }
        ))
        assertEquals(PictureCheck(0, 0), check("a.emf" to Metafiles.emf(Metafiles.stretchDib(8, 4)), "b.wmf" to Metafiles.wmf(8 to 4)))
        assertEquals(PictureCheck(3, 1), check("e.emf" to Metafiles.emf(Metafiles.stretchDib(8, 4), Metafiles.line), "a.emf" to Metafiles.emf(Metafiles.line), "b.wmf" to Metafiles.wmf(8 to 4), "c.png" to null, "d.png" to ByteArray(9)))
    }

    @Test fun `un desen fara imagine devine chenar cu text`() {
        for ((name, bytes) in listOf("desen.emf" to Metafiles.emf(Metafiles.line), "desen.wmf" to Metafiles.wmf(null), "stricat.emf" to ByteArray(40) { 7 }, "lipsa.png" to null)) {
            val p = picture(bytes, name).pages[0]
            assertEquals(name, 0, p.pictures.size)
            assertTrue(name, p.has(noPicture))
            assertEquals("$name: textul rămâne la locul lui", 72f + 100f, p.row("După imagine.").first, 15f)
        }
    }
}
