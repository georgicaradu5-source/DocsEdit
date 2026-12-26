import com.editordocs.app.core.*
import java.io.File
import java.util.zip.ZipEntry
import java.util.zip.ZipFile
import java.util.zip.ZipOutputStream

/**
 * Un document de probă scris de mână, cu lucrurile care se strică ușor: note de subsol, tabel cu celule unite,
 * cuprins automat (câmpuri), imagine, text urmărit (inserat/șters), legătură, casetă de text, spații, entități,
 * și părți pe care aplicația nu le cunoaște.
 */
object Sample {
    const val W = "http://schemas.openxmlformats.org/wordprocessingml/2006/main"
    const val R = "http://schemas.openxmlformats.org/officeDocument/2006/relationships"
    private const val HEAD = """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>"""
    private const val REL = "http://schemas.openxmlformats.org/officeDocument/2006/relationships"

    fun run(text: String, rPr: String = "") =
        "<w:r>${if (rPr.isEmpty()) "" else "<w:rPr>$rPr</w:rPr>"}<w:t xml:space=\"preserve\">$text</w:t></w:r>"
    fun p(inner: String, pPr: String = "") = "<w:p>${if (pPr.isEmpty()) "" else "<w:pPr>$pPr</w:pPr>"}$inner</w:p>"
    fun note(id: Int) = """<w:r><w:rPr><w:rStyle w:val="FootnoteReference"/></w:rPr><w:footnoteReference w:id="$id"/></w:r>"""
    private fun toc(title: String, mark: String, page: Int) = p(
        run(title) + "<w:r><w:tab/></w:r>" +
            """<w:r><w:fldChar w:fldCharType="begin"/></w:r><w:r><w:instrText xml:space="preserve"> PAGEREF $mark \h </w:instrText></w:r><w:r><w:fldChar w:fldCharType="separate"/></w:r>""" +
            run("$page") + """<w:r><w:fldChar w:fldCharType="end"/></w:r>""",
        """<w:pStyle w:val="TOC1"/>""",
    )
    private fun heading(text: String, mark: String, id: Int) =
        p("""<w:bookmarkStart w:id="$id" w:name="$mark"/>${run(text)}<w:bookmarkEnd w:id="$id"/>""", """<w:pStyle w:val="Heading1"/>""")

    /** Paragrafele din corp, în ordine; [BODY_TEXTS] spune ce text trebuie să aibă câteva dintre ele. */
    val blocks = listOf(
        toc("Introducere", "_Toc1", 1),
        toc("Piața de leasing", "_Toc2", 2),
        toc("Concluzii", "_Toc3", 9),
        heading("Introducere", "_Toc1", 1),
        p(run("Contractul de ") + run("leasing", "<w:b/><w:color w:val=\"C00000\"/>") + run(" este des folosit") + note(1) + run(" în practică.")),
        p(run("Operațiunile &amp; „ghilimelele” &lt;exact&gt;  cu două spații.") + note(2), """<w:jc w:val="both"/><w:spacing w:line="360" w:lineRule="auto"/>"""),
        heading("Piața de leasing", "_Toc2", 2),
        p(run("Lea") + """<w:proofErr w:type="spellStart"/>""" + run("sing financiar și LEASING operațional.")),
        p("""<w:ins w:id="90" w:author="Ana" w:date="2025-01-01T00:00:00Z">${run("text adăugat ")}</w:ins><w:del w:id="91" w:author="Ana" w:date="2025-01-01T00:00:00Z"><w:r><w:delText>text șters</w:delText></w:r></w:del>${run("rămas")}"""),
        p("""<w:hyperlink r:id="rIdLink" w:history="1">${run("o legătură", "<w:rStyle w:val=\"Hyperlink\"/>")}</w:hyperlink>"""),
        p("""<w:r><w:drawing><wp:inline distT="0" distB="0" distL="0" distR="0"><wp:extent cx="360000" cy="720000"/><wp:docPr id="1" name="Poza"/><a:graphic><a:graphicData uri="http://schemas.openxmlformats.org/drawingml/2006/picture"><pic:pic><pic:blipFill><a:blip r:embed="rIdImg"/></pic:blipFill></pic:pic></a:graphicData></a:graphic></wp:inline></w:drawing></w:r>"""),
        """<w:tbl><w:tblPr><w:tblStyle w:val="TableGrid"/></w:tblPr><w:tblGrid><w:gridCol w:w="2000"/><w:gridCol w:w="3000"/></w:tblGrid>""" +
            """<w:tr><w:tc><w:tcPr><w:gridSpan w:val="2"/></w:tcPr>${p(run("Antet"))}</w:tc></w:tr>""" +
            """<w:tr><w:tc>${p(run("Celula A"))}</w:tc><w:tc>${p(run("Celula B"))}</w:tc></w:tr></w:tbl>""",
        p(run("Primul punct"), """<w:numPr><w:ilvl w:val="0"/><w:numId w:val="1"/></w:numPr>"""),
        p(run("Al doilea punct"), """<w:numPr><w:ilvl w:val="0"/><w:numId w:val="1"/></w:numPr>"""),
        p("""<w:r><mc:AlternateContent><mc:Choice Requires="wps"><w:drawing><wp:anchor behindDoc="0"/></w:drawing></mc:Choice><mc:Fallback><w:pict/></mc:Fallback></mc:AlternateContent></w:r>${run("lângă casetă")}"""),
        heading("Concluzii", "_Toc3", 3),
        p(run("Sfârșit.")),
    )

    fun documentXml(body: String = blocks.joinToString("")) = HEAD + "\r\n" +
        """<w:document xmlns:w="$W" xmlns:r="$R" xmlns:mc="http://schemas.openxmlformats.org/markup-compatibility/2006" xmlns:wp="http://schemas.openxmlformats.org/drawingml/2006/wordprocessingDrawing" xmlns:a="http://schemas.openxmlformats.org/drawingml/2006/main" xmlns:pic="http://schemas.openxmlformats.org/drawingml/2006/picture" mc:Ignorable="w14 wp14"><w:body>$body<w:sectPr><w:pgSz w:w="11906" w:h="16838"/><w:pgMar w:top="1440" w:right="1134" w:bottom="1440" w:left="1701" w:header="708" w:footer="708" w:gutter="0"/></w:sectPr></w:body></w:document>"""

    fun parts(): LinkedHashMap<String, ByteArray> {
        val m = LinkedHashMap<String, ByteArray>()
        fun put(name: String, text: String) { m[name] = text.toByteArray() }
        put("[Content_Types].xml", """$HEAD<Types xmlns="http://schemas.openxmlformats.org/package/2006/content-types"><Default Extension="rels" ContentType="application/vnd.openxmlformats-package.relationships+xml"/><Default Extension="xml" ContentType="application/xml"/><Default Extension="png" ContentType="image/png"/><Override PartName="/word/document.xml" ContentType="application/vnd.openxmlformats-officedocument.wordprocessingml.document.main+xml"/></Types>""")
        put("_rels/.rels", """$HEAD<Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships"><Relationship Id="rId1" Type="$REL/officeDocument" Target="word/document.xml"/></Relationships>""")
        put("word/document.xml", documentXml())
        put("word/_rels/document.xml.rels", """$HEAD<Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships"><Relationship Id="rId1" Type="$REL/styles" Target="styles.xml"/><Relationship Id="rId2" Type="$REL/numbering" Target="numbering.xml"/><Relationship Id="rId3" Type="$REL/footnotes" Target="footnotes.xml"/><Relationship Id="rIdImg" Type="$REL/image" Target="media/image1.png"/><Relationship Id="rIdLink" Type="$REL/hyperlink" Target="https://example.com/?a=1&amp;b=2" TargetMode="External"/></Relationships>""")
        put("word/styles.xml", """$HEAD<w:styles xmlns:w="$W"><w:style w:type="paragraph" w:default="1" w:styleId="Normal"><w:name w:val="Normal"/></w:style><w:style w:type="paragraph" w:styleId="Heading1"><w:name w:val="heading 1"/><w:basedOn w:val="Normal"/><w:rPr><w:b/><w:sz w:val="32"/></w:rPr></w:style><w:style w:type="paragraph" w:styleId="TOC1"><w:name w:val="toc 1"/><w:basedOn w:val="Normal"/></w:style></w:styles>""")
        put("word/numbering.xml", """$HEAD<w:numbering xmlns:w="$W"><w:abstractNum w:abstractNumId="0"><w:lvl w:ilvl="0"><w:start w:val="1"/><w:numFmt w:val="decimal"/><w:lvlText w:val="%1)"/></w:lvl></w:abstractNum><w:num w:numId="1"><w:abstractNumId w:val="0"/></w:num></w:numbering>""")
        put("word/footnotes.xml", """$HEAD<w:footnotes xmlns:w="$W"><w:footnote w:type="separator" w:id="-1"><w:p><w:r><w:separator/></w:r></w:p></w:footnote><w:footnote w:id="1">${p("<w:r><w:footnoteRef/></w:r>" + run(" Legea leasingului."))}</w:footnote><w:footnote w:id="2">${p("<w:r><w:footnoteRef/></w:r>" + run(" A doua notă."))}</w:footnote></w:footnotes>""")
        m["word/media/image1.png"] = ByteArray(5000) { (it * 31).toByte() }
        put("customXml/item1.xml", "<necunoscut a='1'   b=\"2\"><!-- păstrează-mă --></necunoscut>")
        m["word/ceva_necunoscut.bin"] = byteArrayOf(0, 1, 2, -1, 13, 10)
        return m
    }

    /** Pune un tabel în ultima notă de subsol. */
    fun tableInNote(m: MutableMap<String, ByteArray>) {
        val table = """<w:tbl><w:tblPr/><w:tblGrid><w:gridCol w:w="2000"/></w:tblGrid><w:tr><w:tc>${p(run("În tabelul din notă"))}</w:tc></w:tr></w:tbl><w:p/>"""
        val x = String(m["word/footnotes.xml"]!!); val end = x.lastIndexOf("</w:footnote>")
        m["word/footnotes.xml"] = (x.substring(0, end) + table + x.substring(end)).toByteArray()
    }

    fun zip(file: File, parts: Map<String, ByteArray>): File {
        ZipOutputStream(file.outputStream()).use { z ->
            parts.forEach { (n, b) -> z.putNextEntry(ZipEntry(n)); z.write(b); z.closeEntry() }
        }
        return file
    }

    fun unzip(file: File): Map<String, ByteArray> = ZipFile(file).use { z ->
        z.entries().asSequence().associate { it.name to z.getInputStream(it).readBytes() }
    }

    fun open(dir: File, change: (LinkedHashMap<String, ByteArray>) -> Unit = {}): DocxDocument =
        DocxDocument.open(zip(File.createTempFile("proba", ".docx", dir), parts().also(change)))
}

/** Salvează ca în aplicație (scriere + verificare) și întoarce fișierul. */
fun DocxDocument.saveTo(dir: File): File {
    val f = File.createTempFile("salvat", ".docx", dir)
    val job = prepareSave()
    f.outputStream().use { job.writeTo(it) }
    job.verify(f)
    return f
}

fun DocxDocument.para(part: String): ParagraphBlock = allEditableParagraphs().first { part in it.content.text }
fun ParagraphBlock.styles() = content.info.map { it.style }
fun DocxDocument.append(p: ParagraphBlock, text: String) =
    applyEdit(p, p.content.text + text, p.styles() + List(text.length) { p.styles().lastOrNull() ?: baseStyle(p) })
