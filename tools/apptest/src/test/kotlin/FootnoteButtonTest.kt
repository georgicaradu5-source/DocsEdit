import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.test.*
import com.editordocs.app.i18n.S
import org.junit.Assert.assertEquals
import org.junit.Test
import java.io.File

/** Butonul „Notă¹”: Word nu permite o notă într-o altă notă, nici într-un tabel din ea (b7 în ROADMAP.md, „A14”). */
class FootnoteButtonTest : AppTest() {
    private fun offeredAt(text: String): Boolean {
        waitText(text)
        // La capătul rândului: în altă parte poate fi numărul notei, iar atingerea lui te mută la ea (sau înapoi la text).
        rule.onAllNodes(hasText(text, substring = true)).onFirst().performTouchInput { click(centerRight - Offset(4f, 0f)) }
        waitFor("cursorul în „$text”") { rule.onAllNodes(hasSetTextAction() and hasText(text, substring = true)).fetchSemanticsNodes().isNotEmpty() }
        rule.waitForIdle()
        return rule.onAllNodes(hasText(S.toolbar.footnote) and hasClickAction() and isEnabled()).fetchSemanticsNodes().isNotEmpty()
    }

    @Test fun `butonul de nota e oprit in note, si in tabelul dintr-o nota`() {
        val table = "<w:tbl><w:tblPr/><w:tblGrid><w:gridCol w:w=\"2000\"/></w:tblGrid><w:tr><w:tc>${Sample.p(Sample.run("În tabelul din text"))}</w:tc></w:tr></w:tbl>"
        val f = Sample.zip(File(dir.root, "note.docx"), Sample.parts().also {
            it["word/document.xml"] = Sample.documentXml(Sample.p(Sample.run("Textul principal") + Sample.note(1) + Sample.note(2) + Sample.run(" merge mai departe.")) + table + Sample.p("")).toByteArray()
            Sample.tableInNote(it)
        })
        start(remote("note.docx", f.readBytes()), "Textul principal")
        val offered = listOf("Textul principal", "În tabelul din text", "Legea leasingului", "În tabelul din notă").associateWith { offeredAt(it) }
        assertEquals(mapOf("Textul principal" to true, "În tabelul din text" to true, "Legea leasingului" to false, "În tabelul din notă" to false), offered)
    }
}
