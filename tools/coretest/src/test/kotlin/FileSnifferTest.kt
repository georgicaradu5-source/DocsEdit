import com.editordocs.app.core.*
import org.junit.jupiter.api.Assertions.*
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import java.io.File
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

/** Recunoaștem fișierul după conținut, ca mesajul să spună adevărul (parolă, .doc, .odt…), oricum s-ar numi. */
class FileSnifferTest {
    @TempDir lateinit var dir: File

    private fun file(bytes: ByteArray) = File(dir, "f-${System.nanoTime()}").apply { writeBytes(bytes) }

    private fun zip(vararg entries: Pair<String, String>) = File(dir, "z-${System.nanoTime()}").apply {
        ZipOutputStream(outputStream()).use { z ->
            for ((name, text) in entries) {
                z.putNextEntry(ZipEntry(name))
                z.write(text.toByteArray())
                z.closeEntry()
            }
        }
    }

    private fun office(vararg types: String) =
        zip("[Content_Types].xml" to types.joinToString("", "<Types>", "</Types>") { """<Override PartName="/x" ContentType="$it"/>""" }, "word/document.xml" to "<x/>")

    /** Un fișier în formatul vechi Office, cu intrările [names] în director. */
    private fun ole(vararg names: String): File {
        val out = ByteArray(512 * 4)
        byteArrayOf(0xD0.toByte(), 0xCF.toByte(), 0x11, 0xE0.toByte(), 0xA1.toByte(), 0xB1.toByte(), 0x1A, 0xE1.toByte()).copyInto(out)
        names.forEachIndexed { i, n ->
            val at = 1024 + i * 128
            n.toByteArray(Charsets.UTF_16LE).copyInto(out, at)
            out[at + 64] = ((n.length + 1) * 2).toByte()
        }
        return file(out)
    }

    @Test fun `documentele care se deschid`() {
        assertEquals(FileSort.DOCX, FileSniffer.of(Sample.zip(File(dir, "a.docx"), Sample.parts())))
        // Un tabel Excel pus într-un document nu îl face tabel.
        assertEquals(FileSort.DOCX, FileSniffer.of(office("application/vnd.openxmlformats-officedocument.spreadsheetml.sheet", "application/vnd.openxmlformats-officedocument.wordprocessingml.document.main+xml")))
        assertEquals(FileSort.PDF, FileSniffer.of(file("%PDF-1.7\n...".toByteArray())))
        assertEquals(FileSort.PDF, FileSniffer.of(file("\n\nresturi de la descărcare\n%PDF-1.4".toByteArray())))
    }

    @Test fun `documentele speciale`() {
        assertEquals(FileSort.PROTECTED, FileSniffer.of(ole("Root Entry", "EncryptionInfo", "EncryptedPackage")))
        assertEquals(FileSort.DOC, FileSniffer.of(ole("Root Entry", "1Table", "WordDocument")))
        assertEquals(FileSort.OTHER_OFFICE, FileSniffer.of(ole("Root Entry", "Workbook")))
        assertEquals(FileSort.OTHER_OFFICE, FileSniffer.of(ole("Root Entry", "PowerPoint Document")))
        assertEquals(FileSort.UNKNOWN, FileSniffer.of(ole("Root Entry", "Altceva")))
        assertEquals(FileSort.RTF, FileSniffer.of(file("{\\rtf1\\ansi text}".toByteArray())))
        assertEquals(FileSort.ODT, FileSniffer.of(zip("mimetype" to "application/vnd.oasis.opendocument.text", "content.xml" to "<x/>")))
        assertEquals(FileSort.OTHER_OFFICE, FileSniffer.of(zip("mimetype" to "application/vnd.oasis.opendocument.spreadsheet")))
        assertEquals(FileSort.DOTX, FileSniffer.of(office("application/vnd.openxmlformats-officedocument.wordprocessingml.template.main+xml")))
        assertEquals(FileSort.DOCM, FileSniffer.of(office("application/vnd.ms-word.document.macroEnabled.main+xml")))
        assertEquals(FileSort.DOCM, FileSniffer.of(office("application/vnd.ms-word.template.macroEnabledTemplate.main+xml")))
        assertEquals(FileSort.OTHER_OFFICE, FileSniffer.of(office("application/vnd.openxmlformats-officedocument.presentationml.presentation.main+xml")))
    }

    @Test fun `ce nu cunoastem si ce e stricat`() {
        assertEquals(FileSort.EMPTY, FileSniffer.of(file(ByteArray(0))))
        assertEquals(FileSort.UNKNOWN, FileSniffer.of(file("<html>Pagina nu există</html>".toByteArray())))
        assertEquals(FileSort.UNKNOWN, FileSniffer.of(file("text care vorbește despre WordDocument".toByteArray())))
        assertEquals(FileSort.UNKNOWN, FileSniffer.of(file("PK\u0003\u0004 descărcat pe jumătate".toByteArray(Charsets.ISO_8859_1))))
        assertEquals(FileSort.UNKNOWN, FileSniffer.of(zip("poze/1.jpg" to "x")))
        assertEquals(FileSort.UNKNOWN, FileSniffer.of(File(dir, "nu exista")))
    }

    @Test fun `un fisier mare se cauta pe bucati`() {
        // Directorul poate sta oriunde, și peste marginea dintre două bucăți citite.
        for (at in listOf(64 * 1024, 64 * 1024 - 128, 3 * 1024 * 1024)) {
            val out = ByteArray(at + 4096)
            ole().readBytes().copyInto(out, 0, 0, 512)
            "EncryptedPackage".toByteArray(Charsets.UTF_16LE).copyInto(out, at)
            out[at + 64] = 34
            assertEquals(FileSort.PROTECTED, FileSniffer.of(file(out)), "$at")
        }
    }

    @Test fun `un tip de continut urias nu umple memoria`() {
        val big = "<Types>" + " ".repeat(5_000_000) + "wordprocessingml.document.main+xml</Types>"
        assertEquals(FileSort.UNKNOWN, FileSniffer.of(zip("[Content_Types].xml" to big)))
    }

    @Test fun `marimea la care se deseneaza o pagina de PDF`() {
        assertEquals(1080 to 1528, PdfLimits.size(595, 842, 1080, 12_000_000))
        assertEquals(2000, PdfLimits.size(595, 842, 9000, 12_000_000).first)
        // Pagini foarte lungi sau late: încap în memorie, cu aceleași proporții.
        for ((w, h) in listOf(3 to 14400, 14400 to 3, 595 to 14400, 0 to 0, -5 to 10)) {
            val (a, b) = PdfLimits.size(w, h, 2000, 4_000_000)
            assertTrue(a >= 1 && b >= 1 && a.toLong() * b <= 4_000_000, "$w x $h -> $a x $b")
        }
        val (a, b) = PdfLimits.size(595, 14400, 2000, 4_000_000)
        assertEquals(595f / 14400, a.toFloat() / b, 0.001f)
    }

    @Test fun `proportiile raman in ce poate aseza ecranul`() {
        assertEquals(595f / 842, PdfLimits.aspect(595, 842))
        assertTrue(PdfLimits.aspect(3, 14400) >= 0.02f)
        assertTrue(PdfLimits.aspect(14400, 3) <= 50f)
        assertTrue(PdfLimits.aspect(0, 0) in 0.5f..1f)
    }
}
