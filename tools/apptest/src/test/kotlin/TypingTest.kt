import android.os.Looper
import android.view.View
import android.view.ViewGroup
import android.view.inputmethod.EditorInfo
import androidx.activity.compose.setContent
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.node.RootForTest
import androidx.test.core.app.ActivityScenario
import com.editordocs.app.MainActivity
import com.editordocs.app.core.DocxDocument
import com.editordocs.app.i18n.I18n
import com.editordocs.app.ui.editor.DocumentView
import com.editordocs.app.ui.editor.EditorController
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows
import org.robolectric.annotation.Config
import java.io.File
import java.time.Duration
import kotlin.random.Random

/**
 * Scris fără pauză. Aici ecranul merge cu pașii lui adevărați, unul câte unul, fără regula de teste Compose (care îi strânge la un loc):
 * o literă poate cădea între oricare doi, ca pe telefon.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "ro-w411dp-h891dp-xhdpi")
class TypingTest {
    @get:Rule val dir = TemporaryFolder()

    private fun rootOf(v: View): View? =
        if (v is RootForTest) v else (v as? ViewGroup)?.let { g -> (0 until g.childCount).firstNotNullOfOrNull { rootOf(g.getChildAt(it)) } }

    /** Scrie [letters] litere și face [between] din când în când, tot între doi pași ai ecranului. */
    private fun type(letters: Int, between: (EditorController) -> Unit) {
        I18n.init(RuntimeEnvironment.getApplication())
        val f = Sample.zip(File(dir.root, "scris.docx"), Sample.parts().also {
            it["word/document.xml"] = Sample.documentXml((1..30).joinToString("") { i -> Sample.p(Sample.run("Paragraful $i, destul de lung cât să treacă pe rândul următor.")) }).toByteArray()
        })
        val doc = DocxDocument.open(f)
        val p = doc.body.blocks.filterIsInstance<com.editordocs.app.core.ParagraphBlock>()[1]
        val before = p.content.text
        val main = Shadows.shadowOf(Looper.getMainLooper())
        val random = Random(1)
        // Erorile din desenarea ecranului ajung aici, nu la cel care a cerut pasul.
        var closed: Throwable? = null
        Thread.currentThread().setUncaughtExceptionHandler { _, e -> if (closed == null) closed = e }
        ActivityScenario.launch(MainActivity::class.java).onActivity { a ->
            var c: EditorController? = null
            a.setContent {
                val scope = rememberCoroutineScope()
                DocumentView(remember { EditorController(doc, scope).also { c = it } }, rememberLazyListState())
            }
            fun wait() = repeat(30) { main.idleFor(Duration.ofMillis(20)); Thread.sleep(5) }
            wait()
            c!!.activate(p, 0)
            wait()
            val root = rootOf(a.window.decorView)!!
            var typed = 0
            while (typed < letters) {
                when (random.nextInt(24)) {
                    in 0..3 -> { root.onCreateInputConnection(EditorInfo())!!.commitText("w", 1); typed++ }
                    4 -> between(c!!)
                }
                main.runOneTask()
                closed?.let { throw AssertionError("aplicația s-a închis după $typed litere", it) }
            }
            wait()
            c!!.commit()
            assertEquals("w".repeat(letters) + before, p.content.text)
        }
    }

    @Test fun `ciorne scrise cat scriu fara pauza - aplicatia nu se inchide si nu lipseste nicio litera`() = type(400) { it.commitForDraft() }
}
