import com.editordocs.app.core.*
import org.junit.jupiter.api.Assertions.*
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import java.io.File
import java.time.ZoneId

/** Detaliile fișierului (titlu, autor, date, companie…): se citesc toate, se pot schimba și rămân cum le-ai salvat. */
class DocPropsTest {
    @TempDir lateinit var dir: File

    private val head = """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>"""
    private val core = """$head
<cp:coreProperties xmlns:cp="http://schemas.openxmlformats.org/package/2006/metadata/core-properties" xmlns:dc="http://purl.org/dc/elements/1.1/" xmlns:dcterms="http://purl.org/dc/terms/" xmlns:dcmitype="http://purl.org/dc/dcmitype/" xmlns:xsi="http://www.w3.org/2001/XMLSchema-instance"><dc:title>Planul grădinii &amp; costuri</dc:title><dc:creator>Ana Exemplu</dc:creator><cp:lastModifiedBy>Ion Probă</cp:lastModifiedBy><cp:revision>7</cp:revision><dcterms:created xsi:type="dcterms:W3CDTF">2026-12-01T10:15:00Z</dcterms:created><dcterms:modified xsi:type="dcterms:W3CDTF">2026-12-20T08:00:00Z</dcterms:modified></cp:coreProperties>"""
    private val app = """$head
<Properties xmlns="http://schemas.openxmlformats.org/officeDocument/2006/extended-properties" xmlns:vt="http://schemas.openxmlformats.org/officeDocument/2006/docPropsVTypes"><Template>Normal.dotm</Template><TotalTime>95</TotalTime><Pages>3</Pages><Application>Microsoft Office Word</Application><Company>Grădina SRL</Company><TitlesOfParts><vt:vector size="1" baseType="lpstr"><vt:lpstr>Planul</vt:lpstr></vt:vector></TitlesOfParts></Properties>"""
    private val custom = """$head
<Properties xmlns="http://schemas.openxmlformats.org/officeDocument/2006/custom-properties" xmlns:vt="http://schemas.openxmlformats.org/officeDocument/2006/docPropsVTypes"><property fmtid="{D5CDD505-2E9C-101B-9397-08002B2CF9AE}" pid="2" name="Număr dosar"><vt:lpwstr>12/B</vt:lpwstr></property><property fmtid="{D5CDD505-2E9C-101B-9397-08002B2CF9AE}" pid="3" name="Verificat"><vt:bool>true</vt:bool></property><property fmtid="{D5CDD505-2E9C-101B-9397-08002B2CF9AE}" pid="4" name="Exemplare"><vt:i4>2</vt:i4></property><property fmtid="{D5CDD505-2E9C-101B-9397-08002B2CF9AE}" pid="5" name="Termen"><vt:filetime>2027-01-15T00:00:00Z</vt:filetime></property></Properties>"""

    private fun open(core: String? = this.core, app: String? = this.app, custom: String? = this.custom) = Sample.open(dir) { parts ->
        val rels = StringBuilder()
        fun add(name: String, text: String?, type: String) {
            if (text == null) return
            parts["docProps/$name"] = text.toByteArray()
            rels.append("""<Relationship Id="r$name" Type="$type" Target="docProps/$name"/>""")
        }
        add("core.xml", core, "http://schemas.openxmlformats.org/package/2006/relationships/metadata/core-properties")
        add("app.xml", app, "${Sample.R}/extended-properties")
        add("custom.xml", custom, "${Sample.R}/custom-properties")
        parts["_rels/.rels"] = String(parts.getValue("_rels/.rels")).replace("</Relationships>", "$rels</Relationships>").toByteArray()
    }

    private fun DocxDocument.value(key: String) = properties().first { it.key == key }.value
    private fun DocxDocument.part(name: String) = pkg.text(name)!!
    private fun DocxDocument.reopened() = DocxDocument.open(saveTo(dir))

    @Test fun `se citesc toate`() {
        val p = open().properties().associateBy { it.key }
        assertEquals("Planul grădinii & costuri", p.getValue("CORE:title").value)
        assertEquals("Ana Exemplu", p.getValue("CORE:creator").value)
        assertEquals(PropKind.DATE, p.getValue("CORE:created").kind)
        assertEquals("95", p.getValue("APP:TotalTime").value)
        assertEquals(PropKind.INTEGER, p.getValue("APP:TotalTime").kind)
        assertEquals("Planul", p.getValue("APP:TitlesOfParts").value)
        assertEquals(PropKind.READ_ONLY, p.getValue("APP:TitlesOfParts").kind)
        assertEquals("12/B", p.getValue("CUSTOM:Număr dosar").value)
        assertEquals(listOf(PropKind.BOOL, PropKind.INTEGER, PropKind.DATE), listOf("Verificat", "Exemplare", "Termen").map { p.getValue("CUSTOM:$it").kind })
        assertEquals("", p.getValue("CORE:keywords").value, "cele obișnuite apar și când lipsesc, ca să le poți completa")
    }

    @Test fun `se schimba doar ce ai schimbat`() {
        val doc = open()
        assertTrue(doc.setProperties(mapOf("CORE:title" to "Alt <titlu> & mai lung", "APP:Company" to "Livada SRL", "CUSTOM:Exemplare" to "5")))
        assertTrue(doc.hasUnsavedChanges)
        val saved = doc.reopened()
        assertEquals(core.replace("Planul grădinii &amp; costuri", "Alt &lt;titlu&gt; &amp; mai lung"), saved.part("docProps/core.xml"))
        assertEquals(app.replace("Grădina SRL", "Livada SRL"), saved.part("docProps/app.xml"))
        assertEquals(custom.replace("<vt:i4>2<", "<vt:i4>5<"), saved.part("docProps/custom.xml"))
    }

    @Test fun `raman asa si dupa alte salvari`() {
        val doc = open()
        doc.setProperties(mapOf("CORE:creator" to "Eu", "CORE:modified" to "2020-01-02T03:04:05Z"))
        val first = doc.reopened()
        first.append(first.para("Sfârșit"), " Încă ceva.")
        val second = first.reopened()
        assertEquals("Eu", second.value("CORE:creator"))
        assertEquals("2020-01-02T03:04:05Z", second.value("CORE:modified"))
        assertEquals("7", second.value("CORE:revision"))
        assertEquals(first.part("docProps/core.xml"), second.part("docProps/core.xml"))
    }

    @Test fun `textul nu se rescrie cand schimbi doar detaliile`() {
        // Un document.xml scris altfel decât l-am scrie noi: doar o rescriere l-ar schimba.
        val doc = Sample.open(dir) { it["word/document.xml"] = String(it.getValue("word/document.xml")).replace("<w:body>", "<w:body >").toByteArray() }
        val text = doc.part("word/document.xml")
        assertTrue("<w:body >" in text)
        doc.setProperties(mapOf("CORE:title" to "Titlu"))
        val job = doc.prepareSave()
        doc.markSaved(job)
        assertFalse(doc.hasUnsavedChanges)
        assertEquals(text, doc.part("word/document.xml"))
        doc.history.undo()
        assertTrue(doc.hasUnsavedChanges)
        assertEquals(text, doc.reopened().part("word/document.xml"))
        doc.append(doc.para("Sfârșit"), " Nou.")
        doc.setProperties(mapOf("CORE:title" to "Alt titlu"))
        val saved = doc.reopened()
        assertTrue(" Nou." in saved.part("word/document.xml"))
        assertEquals("Alt titlu", saved.value("CORE:title"))
    }

    @Test fun `ce e la fel nu se rescrie`() {
        val doc = open()
        assertFalse(doc.setProperties(mapOf("CORE:title" to "Planul grădinii & costuri", "CORE:keywords" to "")))
        assertFalse(doc.hasUnsavedChanges)
        assertEquals(core, doc.part("docProps/core.xml"))
    }

    @Test fun `ce lipseste se adauga, ce golesti ramane gol`() {
        val doc = open()
        doc.setProperties(mapOf("CORE:keywords" to "pomi, flori", "CORE:creator" to "", "CORE:created" to "", "APP:Manager" to "Ana"))
        val saved = doc.reopened()
        assertEquals("pomi, flori", saved.value("CORE:keywords"))
        assertEquals("", saved.value("CORE:creator"))
        assertFalse("dcterms:created" in saved.part("docProps/core.xml"), "o dată goală nu e valabilă pentru Word")
        assertEquals("Ana", saved.value("APP:Manager"))
        assertTrue("<Manager>Ana</Manager>" in saved.part("docProps/app.xml"))
        assertTrue("<cp:keywords>pomi, flori</cp:keywords>" in saved.part("docProps/core.xml"))
    }

    @Test fun `un fisier fara detalii le primeste`() {
        val doc = open(null, null, null)
        assertTrue(doc.properties().all { it.value.isEmpty() })
        doc.setProperties(mapOf("CORE:title" to "Titlu", "CORE:created" to "2026-12-26T00:00:00Z", "APP:Company" to "Firma"))
        val saved = doc.reopened()
        assertEquals("Titlu", saved.value("CORE:title"))
        assertEquals("Firma", saved.value("APP:Company"))
        assertTrue("""<dcterms:created xsi:type="dcterms:W3CDTF">2026-12-26T00:00:00Z</dcterms:created>""" in saved.part("docProps/core.xml"))
        assertTrue("""PartName="/docProps/core.xml"""" in saved.part("[Content_Types].xml"))
        assertTrue("""Target="docProps/core.xml"""" in saved.part("_rels/.rels"))
        assertTrue("""Target="word/document.xml"""" in saved.part("_rels/.rels"))
    }

    @Test fun `anuleaza si refa`() {
        val doc = open(null, app, null)
        doc.setProperties(mapOf("CORE:title" to "Titlu", "APP:Company" to "Alta"))
        doc.history.undo()
        assertEquals(app, doc.part("docProps/app.xml"))
        assertTrue(doc.reopened().properties().none { it.part == PropPart.CORE && it.value.isNotEmpty() })
        doc.history.redo()
        assertEquals("Titlu", doc.reopened().value("CORE:title"))
    }

    @Test fun `alte prefixe decat cele din Word`() {
        val other = """<coreProperties xmlns="http://schemas.openxmlformats.org/package/2006/metadata/core-properties" xmlns:a="http://purl.org/dc/elements/1.1/"><a:title>Unu</a:title></coreProperties>"""
        val doc = open(core = other)
        assertEquals("Unu", doc.value("CORE:title"))
        doc.setProperties(mapOf("CORE:title" to "Doi", "CORE:subject" to "S", "CORE:category" to "C", "CORE:modified" to "2026-01-01T00:00:00Z"))
        val xml = doc.reopened().part("docProps/core.xml")
        assertTrue("<a:title>Doi</a:title>" in xml && "<a:subject>S</a:subject>" in xml && "<category>C</category>" in xml, xml)
        assertTrue("xmlns:dcterms=" in xml && "xmlns:xsi=" in xml && """<dcterms:modified xsi:type="dcterms:W3CDTF">""" in xml, xml)
    }

    @Test fun `varianta stricta a formatului`() {
        val ns = "http://purl.oclc.org/ooxml/officeDocument/extendedProperties"
        val doc = open(app = app.replace("http://schemas.openxmlformats.org/officeDocument/2006/extended-properties", ns))
        assertEquals("Grădina SRL", doc.value("APP:Company"))
        doc.setProperties(mapOf("APP:Company" to "Livada SRL", "APP:Manager" to "Ana"))
        val xml = doc.reopened().part("docProps/app.xml")
        assertTrue("<Company>Livada SRL</Company>" in xml && "<Manager>Ana</Manager>" in xml && xml.split("<Company>").size == 2, xml)
    }

    @Test fun `detaliile nelegate in arhiva nu se pierd`() {
        val doc = Sample.open(dir) { it["docProps/core.xml"] = core.toByteArray() }
        assertEquals("Ana Exemplu", doc.value("CORE:creator"))
        doc.setProperties(mapOf("CORE:title" to "Nou"))
        val saved = doc.reopened()
        assertEquals(listOf("Nou", "Ana Exemplu"), listOf(saved.value("CORE:title"), saved.value("CORE:creator")))
        assertTrue("docProps/core.xml" in saved.part("_rels/.rels"))
        assertEquals(1, saved.part("[Content_Types].xml").split("/docProps/core.xml").size - 1)
    }

    @Test fun `o legatura spre o parte care lipseste nu se dubleaza`() {
        val doc = open(app = null, custom = null, core = core).also { it.reopened() }
        val broken = Sample.open(dir) { it["_rels/.rels"] = doc.part("_rels/.rels").toByteArray() }
        assertFalse("docProps/core.xml" in broken.pkg.names)
        broken.setProperties(mapOf("CORE:title" to "Nou"))
        val saved = broken.reopened()
        assertEquals("Nou", saved.value("CORE:title"))
        assertEquals(1, saved.part("_rels/.rels").split("core-properties").size - 1)
        assertTrue("/docProps/core.xml" in saved.part("[Content_Types].xml"))
    }

    @Test fun `detalii stricate nu impiedica deschiderea`() {
        for (bad in listOf("", "nu e xml", "<cp:coreProperties", "<a><b><c/></b></a>")) {
            val doc = open(bad, bad, bad)
            assertNotNull(doc.properties())
            doc.setProperties(mapOf("CORE:title" to "Nou"))
            assertEquals("Nou", doc.reopened().value("CORE:title"), "$bad")
        }
    }

    @Test fun `semne nepermise in xml nu strica fisierul`() {
        val doc = open()
        doc.setProperties(mapOf("CORE:title" to "a\u0000b\u000Bc\nd"))
        assertEquals("abc\nd", doc.reopened().value("CORE:title"))
    }

    @Test fun `datele se arata in ora telefonului si se scriu la loc in ora universala`() {
        val f = PropFormat(ZoneId.of("Europe/Bucharest"), "dd.MM.yyyy HH:mm")
        fun date(raw: String) = DocProp(PropPart.CORE, "created", PropKind.DATE, raw)
        assertEquals("01.12.2026 12:15", f.show(date("2026-12-01T10:15:00Z")))
        assertEquals("01.07.2026 13:15", f.show(date("2026-07-01T10:15:00Z")))
        assertEquals("01.12.2026 12:15", f.show(date("2026-12-01T12:15:00+02:00")))
        assertEquals("maine", f.show(date("maine")))
        val d = date("")
        assertEquals("2026-12-01T10:15:00Z", f.raw(d, "1.12.2026 12:15"))
        assertEquals("2026-11-30T22:00:00Z", f.raw(d, " 01.12.2026 "))
        assertEquals("", f.raw(d, " "))
        for (bad in listOf("31.02.2026 10:00", "1.12.2026 25:00", "ieri", "2026-12-01")) assertNull(f.raw(d, bad), bad)
        assertEquals("2026-12-01T10:15:00Z", PropFormat(ZoneId.of("Europe/Bucharest"), "yyyy-MM-dd HH:mm").raw(d, "2026-12-1 12:15"))
    }

    @Test fun `alta zi pastreaza ora`() {
        val f = PropFormat(ZoneId.of("Europe/Bucharest"), "dd.MM.yyyy HH:mm")
        assertEquals("05.01.2027 12:15", f.withDay("1.12.2026 12:15", java.time.LocalDate.of(2027, 1, 5)))
        assertEquals("05.01.2027 00:00", f.withDay("ceva", java.time.LocalDate.of(2027, 1, 5)))
        assertEquals(java.time.LocalDate.of(2026, 12, 1), f.day("1.12.2026 12:15"))
        assertNotNull(f.raw(DocProp(PropPart.CORE, "created", PropKind.DATE, ""), f.example()))
    }

    @Test fun `numerele se verifica`() {
        val f = PropFormat(ZoneId.of("UTC"), "dd.MM.yyyy HH:mm")
        val app = DocProp(PropPart.APP, "TotalTime", PropKind.INTEGER, "5")
        assertEquals("12", f.raw(app, " 12 "))
        assertEquals("", f.raw(app, ""))
        assertNull(f.raw(app, "1,5"))
        val own = DocProp(PropPart.CUSTOM, "Preț", PropKind.DECIMAL, "2.5")
        assertEquals("1.5", f.raw(own, "1,5"))
        assertNull(f.raw(own, ""), "o proprietate proprie cu număr nu poate rămâne goală")
        assertNull(f.raw(own, "abc"))
    }
}
