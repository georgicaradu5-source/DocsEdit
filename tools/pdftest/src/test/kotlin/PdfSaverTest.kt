import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import com.editordocs.app.core.PdfProblem
import com.editordocs.app.pdf.Mark
import com.editordocs.app.pdf.PageEdits
import com.editordocs.app.pdf.PdfSaver
import com.tom_roush.pdfbox.android.PDFBoxResourceLoader
import com.tom_roush.pdfbox.pdmodel.PDDocument
import com.tom_roush.pdfbox.pdmodel.PDPage
import com.tom_roush.pdfbox.text.PDFTextStripper
import org.junit.Assert.*
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.Implementation
import org.robolectric.annotation.Implements
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.InputStream

/** Pe telefon, fișierele bibliotecii vin din APK; aici, din folderul în care le-a despachetat Gradle. */
@Implements(PDFBoxResourceLoader::class)
class PdfResources {
    companion object {
        val asked = ArrayList<String>()

        @JvmStatic
        @Implementation
        fun getStream(path: String): InputStream {
            asked.add(path)
            return File(System.getProperty("pdfbox.assets"), path).inputStream()
        }
    }
}

/** Salvarea unui PDF cu desene, texte și pagini șterse. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], manifest = Config.NONE, instrumentedPackages = ["com.tom_roush.pdfbox.android"], shadows = [PdfResources::class])
class PdfSaverTest {
    @get:Rule val dir = TemporaryFolder()

    @Before fun clear() = PdfResources.asked.clear()

    /** Un PDF scris de mână: [pages] pagini, din care lipsesc cele din [missing]. */
    private fun pdf(pages: Int, missing: Set<Int> = emptySet()): File {
        val objects = ArrayList<String>()
        objects += "<< /Type /Catalog /Pages 2 0 R >>"
        objects += "<< /Type /Pages /Count $pages /Kids [${(0 until pages).joinToString(" ") { "${4 + 2 * it} 0 R" }}] >>"
        objects += "<< /Type /Font /Subtype /Type1 /BaseFont /Helvetica >>"
        for (i in 0 until pages) {
            val text = "BT /F1 24 Tf 72 740 Td (Pagina $i) Tj ET"
            objects += if (i in missing) "null" else "<< /Type /Page /Parent 2 0 R /MediaBox [0 0 595 842] /Contents ${5 + 2 * i} 0 R /Resources << /Font << /F1 3 0 R >> >> >>"
            objects += "<< /Length ${text.length} >>\nstream\n$text\nendstream"
        }
        val out = StringBuilder("%PDF-1.4\n")
        val at = objects.mapIndexed { i, o -> out.length.also { out.append("${i + 1} 0 obj\n$o\nendobj\n") } }
        val xref = out.length
        out.append("xref\n0 ${objects.size + 1}\n0000000000 65535 f \n")
        at.forEach { out.append("%010d 00000 n \n".format(it)) }
        out.append("trailer\n<< /Size ${objects.size + 1} /Root 1 0 R >>\nstartxref\n$xref\n%%EOF\n")
        return dir.newFile().apply { writeText(out.toString()) }
    }

    private fun line() = Mark.Stroke(listOf(Offset(.1f, .1f), Offset(.5f, .5f)), Color(1f, 0f, 0f), .004f, highlighter = false)

    private fun save(file: File, pages: List<PageEdits>): ByteArray =
        ByteArrayOutputStream().also { PdfSaver.save(RuntimeEnvironment.getApplication(), file, pages, it) }.toByteArray()

    private fun content(p: PDPage) = p.contents.use { String(it.readBytes(), Charsets.ISO_8859_1) }

    @Test fun `un desen se adauga peste pagina, fara sa caute fonturi`() {
        val pages = List(3) { PageEdits(it, .7f) }
        pages[1].marks.add(line())
        val saved = save(pdf(3), pages)
        assertEquals("fonturile nu sunt necesare pentru un desen", emptyList<String>(), PdfResources.asked.filter { "afm" in it || it.endsWith(".ttf") })
        PDDocument.load(saved).use { doc ->
            assertEquals(3, doc.numberOfPages)
            assertTrue("(Pagina 1) Tj" in content(doc.getPage(1)))
            assertTrue("1 0 0 RG" in content(doc.getPage(1)))
            assertFalse("1 0 0 RG" in content(doc.getPage(0)))
        }
    }

    @Test fun `fisierul in care scriem ramane deschis pentru verificare`() {
        // SafeSave forțează scrierea pe disc după ce PDF-ul e gata; cu fișierul închis, salvarea ar da eroare.
        val target = dir.newFile()
        java.io.FileOutputStream(target).use { out ->
            PdfSaver.save(RuntimeEnvironment.getApplication(), pdf(1), listOf(PageEdits(0, .7f)), out)
            out.fd.sync()
        }
        PDDocument.load(target).use { assertEquals(1, it.numberOfPages) }
    }

    @Test fun `paginile sterse lipsesc, celelalte raman`() {
        val saved = save(pdf(4), listOf(PageEdits(0, .7f), PageEdits(2, .7f)))
        PDDocument.load(saved).use { doc ->
            assertEquals(listOf("Pagina 0", "Pagina 2"), doc.pages.map { Regex("Pagina \\d").find(content(it))!!.value })
        }
    }

    @Test fun `textul adaugat e in fisier`() {
        val pages = listOf(PageEdits(0, .7f))
        pages[0].marks.add(Mark.Note(Offset(.1f, .5f), "Aprobat\nIon", Color(0f, 0f, 0f), .025f))
        PDDocument.load(save(pdf(1), pages)).use { doc ->
            val text = PDFTextStripper().getText(doc)
            assertTrue(text, "Aprobat" in text && "Ion" in text && "Pagina 0" in text)
        }
    }

    @Test fun `un PDF cu pagini lipsa nu se rescrie gresit`() {
        // Pagina 0 lipsește: pagina 1 de pe ecran ar fi prima din fișier, iar desenul ar ajunge pe alta.
        val pages = List(3) { PageEdits(it, .7f) }
        pages[1].marks.add(line())
        assertProblem { save(pdf(3, missing = setOf(0)), pages) }
    }

    @Test fun `un PDF stricat spune ca nu se poate rescrie`() {
        val broken = dir.newFile().apply { writeText("%PDF-1.4\nrestul s-a pierdut") }
        assertProblem { save(broken, listOf(PageEdits(0, .7f))) }
    }

    private fun assertProblem(run: () -> Unit) = try {
        run()
        fail("trebuia să spună că PDF-ul nu se poate rescrie")
    } catch (e: PdfProblem) {
        assertEquals(PdfProblem.Reason.CANNOT_REWRITE, e.reason)
    }
}
