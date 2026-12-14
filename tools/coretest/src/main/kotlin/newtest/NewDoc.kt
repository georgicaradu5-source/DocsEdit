package newtest
import com.editordocs.app.core.*
import java.io.File

fun newDocTest(out: File) {
    val doc = DocxDocument.createNew()
    val p = doc.body.allParagraphs().first()
    val base = doc.baseStyle(p)
    val text = "Titlu de test\nPrimul paragraf cu text îngroșat.\nAl doilea"
    val styles = text.map { base }.toMutableList()
    for (i in 0 until 5) styles[i] = base.copy(bold = true)
    val ps = doc.applyEdit(p, text, styles)
    doc.setParagraphStyle(ps[0], doc.styles.findByName("heading 1", "paragraph")!!.id)
    doc.toggleList(ps[2], bullet = false)
    doc.insertFootnote(ps[1], 7)
    doc.setAlignment(ps[1], "both")
    val job = doc.prepareSave()
    out.outputStream().use { job.writeTo(it) }
    val re = DocxDocument.open(out)
    println("nou: paragrafe=" + re.body.allParagraphs().size + " note=" + re.footnotes.size + " eticheta=" + re.listLabel(re.body.allParagraphs()[2]))
}
