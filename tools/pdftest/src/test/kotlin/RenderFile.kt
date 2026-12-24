import com.editordocs.app.core.DocxDocument
import com.editordocs.app.pdf.DocPages
import com.editordocs.app.pdf.DocSnapshot
import org.junit.Assume.assumeTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File

/** Verificare de mână: paginile unui document, ca imagini și ca text (vezi build.gradle.kts). */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], manifest = Config.NONE)
class RenderFile {
    @Test fun render() {
        val files = System.getenv("PDFTEST_DOCX")?.split(File.pathSeparator)
        assumeTrue(files != null)
        val outs = System.getenv("PDFTEST_OUT").split(File.pathSeparator)
        files!!.zip(outs).forEach { (file, out) -> render(File(file), File(out).apply { mkdirs() }) }
    }

    private fun render(file: File, out: File) {
        val doc = DocxDocument.open(file)
        repeat(2) { val t = System.nanoTime(); DocPages.layout(Bench.fonts, DocSnapshot.of(doc), null); File(out, "timp.txt").writeText("${(System.nanoTime() - t) / 1_000_000} ms") }
        val r = Bench.render(doc, 1.4f)
        r.pages.forEachIndexed { i, p ->
            p.png(File(out, "p%03d.png".format(i + 1)))
            File(out, "p%03d.txt".format(i + 1)).writeText(p.rows.joinToString("\n") { "%.1f\t%s".format(it.first, it.second) })
        }
    }
}
