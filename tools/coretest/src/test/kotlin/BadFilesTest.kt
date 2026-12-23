import com.editordocs.app.core.*
import com.editordocs.app.core.FileLimitException.Reason
import org.junit.jupiter.api.Assertions.*
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertThrows
import org.junit.jupiter.api.io.TempDir
import java.io.File
import java.io.IOException
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

/** Fișiere stricate sau „otrăvite”: ori se deschid cât se poate, ori dau o eroare clară. Niciodată blocaj. */
class BadFilesTest {
    @TempDir lateinit var dir: File

    private fun limit(file: File, reason: Reason, limits: DocxLimits = DocxLimits()) =
        assertEquals(reason, assertThrows<FileLimitException> { DocxPackage.open(file, limits) }.reason)

    private fun normal() = Sample.zip(File(dir, "normal.docx"), Sample.parts())
    private fun MutableMap<String, ByteArray>.edit(name: String, f: (String) -> String) { this[name] = f(getValue(name).toString(Charsets.UTF_8)).toByteArray() }

    @Test fun `nu e arhiva, e gol sau nu e document Word`() {
        assertThrows<IOException> { DocxDocument.open(File(dir, "t.docx").apply { writeText("nu sunt un document") }) }
        assertThrows<IOException> { DocxDocument.open(File(dir, "g.docx").apply { writeBytes(ByteArray(0)) }) }
        assertThrows<InvalidDocxException> { DocxDocument.open(Sample.zip(File(dir, "z.docx"), mapOf("a.txt" to "x".toByteArray()))) }
        assertThrows<InvalidDocxException> { Sample.open(dir) { it.remove("word/document.xml") } }
    }

    @Test fun `fisier taiat la jumatate`() {
        val n = normal()
        val cut = File(dir, "taiat.docx").apply { writeBytes(n.readBytes().copyOf(n.length().toInt() / 2)) }
        assertThrows<IOException> { DocxDocument.open(cut) }
    }

    @Test fun `bomba de arhiva`() {
        val bomb = File(dir, "bomba.docx")
        ZipOutputStream(bomb.outputStream()).use { z ->
            z.putNextEntry(ZipEntry("word/media/image1.png"))
            val zeros = ByteArray(1024 * 1024)
            repeat(300) { z.write(zeros) }
            z.closeEntry()
        }
        limit(bomb, Reason.SUSPICIOUS_COMPRESSION)
        limit(bomb, Reason.PART_TOO_LARGE, DocxLimits(maxRatio = Int.MAX_VALUE))
        limit(bomb, Reason.TOTAL_TOO_LARGE, DocxLimits(maxRatio = Int.MAX_VALUE, maxPartBytes = Long.MAX_VALUE, maxTotalBytes = 50L * DocxLimits.MB))
    }

    @Test fun `prea multe parti, XML prea mare, fisier prea mare`() {
        limit(Sample.zip(File(dir, "multe.docx"), (0 until 12_000).associate { "x/$it.bin" to ByteArray(1) }), Reason.TOO_MANY_PARTS)
        limit(normal(), Reason.PART_TOO_LARGE, DocxLimits(maxXmlPartBytes = 100))
        limit(normal(), Reason.FILE_TOO_LARGE, DocxLimits(maxFileBytes = 100))
    }

    @Test fun `verificarea dupa salvare prinde un fisier scris gresit`() {
        val doc = Sample.open(dir)
        val job = doc.prepareSave()
        val good = File(dir, "bun.docx").also { f -> f.outputStream().use { job.writeTo(it) } }
        job.verify(good)
        val cut = File(dir, "scurt.docx").apply { writeBytes(good.readBytes().copyOf(good.length().toInt() / 2)) }
        assertThrows<IOException> { job.verify(cut) }
        val parts = Sample.parts()
        assertThrows<SaveCheckException> { job.verify(Sample.zip(File(dir, "a.docx"), parts - "word/styles.xml")) }
        assertThrows<SaveCheckException> { job.verify(Sample.zip(File(dir, "b.docx"), parts + ("extra.xml" to ByteArray(1)))) }
        parts.edit("word/document.xml") { it.replace("Sfârșit", "Sfarsit") }
        assertThrows<SaveCheckException> { job.verify(Sample.zip(File(dir, "c.docx"), parts)) }
    }

    @Test fun `lipsesc stilurile, listele, notele sau imaginea`() {
        for (name in listOf("word/styles.xml", "word/numbering.xml", "word/footnotes.xml", "word/media/image1.png", "word/_rels/document.xml.rels", "[Content_Types].xml")) {
            val d = Sample.open(dir) { it.remove(name) }
            assertTrue("Contractul" in d.para("Contractul").content.text, name)
            d.append(d.para("Sfârșit."), "!")
            DocxDocument.open(d.saveTo(dir)).para("Sfârșit.!")
        }
    }

    @Test fun `XML stricat sau gol in celelalte parti`() {
        for (name in listOf("word/styles.xml", "word/numbering.xml", "word/footnotes.xml", "word/_rels/document.xml.rels")) {
            for (bad in listOf("", "<<<>", "gunoi", "<w:styles><w:style w:styleId=")) {
                Sample.open(dir) { it[name] = bad.toByteArray() }.para("Sfârșit.")
            }
        }
    }

    @Test fun `stiluri care se bazeaza unul pe altul in cerc`() {
        val d = Sample.open(dir) { m ->
            m.edit("word/styles.xml") { it.replace("<w:name w:val=\"Normal\"/>", "<w:name w:val=\"Normal\"/><w:basedOn w:val=\"Heading1\"/>") }
        }
        d.append(d.para("Sfârșit."), "!")
        d.saveTo(dir)
        Sample.open(dir) { m -> m.edit("word/styles.xml") { it.replace("<w:basedOn w:val=\"Normal\"/>", "<w:basedOn w:val=\"Heading1\"/>") } }
    }

    @Test fun `numere aiurea in lista, note inexistente`() {
        Sample.open(dir) { m ->
            m.edit("word/document.xml") {
                it.replace("<w:ilvl w:val=\"0\"/>", "<w:ilvl w:val=\"99999999999\"/>").replace("<w:numId w:val=\"1\"/>", "<w:numId w:val=\"abc\"/>")
                    .replace("<w:footnoteReference w:id=\"2\"/>", "<w:footnoteReference w:id=\"777\"/>")
                    .replace("<w:gridSpan w:val=\"2\"/>", "<w:gridSpan w:val=\"-5\"/>").replace("cx=\"360000\"", "cx=\"mult\"")
            }
        }.para("Primul punct")
        Sample.open(dir) { m -> m.edit("word/document.xml") { it.replace("<w:ilvl w:val=\"0\"/>", "<w:ilvl w:val=\"-3\"/>") } }.para("Primul punct")
        Sample.open(dir) { m -> m.edit("word/document.xml") { it.replace("<w:ilvl w:val=\"0\"/>", "<w:ilvl w:val=\"50\"/>") } }.para("Primul punct")
        Sample.open(dir) { m -> m.edit("word/numbering.xml") { it.replace("<w:start w:val=\"1\"/>", "<w:start w:val=\"999999999\"/>").replace("decimal", "upperRoman") } }.para("Primul punct")
    }

    @Test fun `entitati XML otravite nu se desfac si nu citesc fisiere`() {
        val secret = File(dir, "secret.txt").apply { writeText("PAROLA") }
        val lol = "<!DOCTYPE d [<!ENTITY a \"hahahaha\"><!ENTITY b \"${"&a;".repeat(50)}\"><!ENTITY f SYSTEM \"file://${secret.path}\">]>"
        val d = Sample.open(dir) { m ->
            m["word/document.xml"] = (lol + Sample.documentXml(Sample.p(Sample.run("x &b; &f; y")))).toByteArray()
        }
        val text = d.allEditableParagraphs().joinToString { it.content.text }
        assertFalse("PAROLA" in text || "haha" in text, text)
    }

    @Test fun `tabele puse unul in altul de foarte multe ori`() {
        val n = 3000
        val open = "<w:tbl><w:tr><w:tc>".repeat(n)
        val close = "</w:tc></w:tr></w:tbl>".repeat(n)
        // Nu cerem să se deschidă. Aplicația prinde orice eroare la deschidere (și StackOverflowError) și arată un mesaj;
        // aici ne asigurăm că se termină repede, fără blocaj.
        val r = runCatching { Sample.open(dir) { it["word/document.xml"] = Sample.documentXml(open + Sample.p(Sample.run("x")) + close).toByteArray() }.saveTo(dir) }
        r.exceptionOrNull()?.let { assertTrue(it is Exception || it is StackOverflowError, "primit: ${it.javaClass}") }
    }
}
