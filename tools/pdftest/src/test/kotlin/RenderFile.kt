import com.editordocs.app.core.DocxDocument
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
        val file = System.getenv("PDFTEST_DOCX")
        assumeTrue(file != null)
        val out = File(System.getenv("PDFTEST_OUT")).apply { mkdirs() }
        val r = Bench.render(DocxDocument.open(File(file!!)), 1.4f)
        r.pages.forEachIndexed { i, p ->
            p.png(File(out, "p%03d.png".format(i + 1)))
            File(out, "p%03d.txt".format(i + 1)).writeText(p.rows.joinToString("\n") { "%.1f\t%s".format(it.first, it.second) })
        }
    }
}
