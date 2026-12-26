import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.test.*
import com.editordocs.app.i18n.S
import org.junit.Assert.*
import org.junit.Test
import java.io.File

/** Scrisul într-o celulă de tabel, în aplicația întreagă: paragrafele noi se văd și primesc literele. */
class TableTypingTest : AppTest() {
    private fun fields() = rule.onAllNodes(hasSetTextAction())
    private fun open(): Remote {
        val table = "<w:tbl><w:tblPr/><w:tblGrid><w:gridCol w:w=\"2000\"/></w:tblGrid><w:tr><w:tc>${Sample.p(Sample.run("Celula"))}</w:tc></w:tr></w:tbl>"
        val f = Sample.zip(File(dir.root, "tabel.docx"), Sample.parts().also { it["word/document.xml"] = Sample.documentXml(Sample.p(Sample.run("Textul principal")) + table + Sample.p("")).toByteArray() })
        val a = remote("tabel.docx", f.readBytes())
        start(a, "Textul principal")
        rule.onAllNodes(hasText("Celula", substring = true)).onFirst().performTouchInput { click(centerRight - Offset(2f, 0f)) }
        waitFor("cursorul în celulă") { fields().fetchSemanticsNodes().isNotEmpty() }
        settle(300)
        return a
    }

    @Test fun `Enter intr-o celula, apoi scriu`() {
        val a = open()
        for (s in listOf("UNU", "DOI", "TREI")) {
            fields().onFirst().performTextInput("\n"); settle(300)
            assertEquals("după Enter nu mai e niciun câmp în care să scrii ($s)", 1, fields().fetchSemanticsNodes().size)
            fields().onFirst().performTextInput(s); settle(1200)
            assertTrue("$s nu se vede", shown(s))
        }
        tapIcon(S.common.save); tap(S.editor.overwrite)
        waitFor("salvarea") { runCatching { a.text }.getOrDefault("").contains("TREI") }
        for (s in listOf("Celula", "UNU", "DOI", "TREI")) assertTrue("$s lipsește din fișier", s in a.text)
    }

    @Test fun `Anuleaza si Refa intr-o celula`() {
        open()
        fields().onFirst().performTextInput("\n"); settle(300); fields().onFirst().performTextInput("UNU"); settle(1200)
        tapIcon(S.common.undo); settle(500); assertFalse("UNU încă se vede", shown("UNU"))
        tapIcon(S.common.undo); settle(500); assertTrue(shown("Celula"))
        tapIcon(S.common.redo); settle(300); tapIcon(S.common.redo); settle(500); assertTrue("UNU nu s-a întors", shown("UNU"))
    }
}
