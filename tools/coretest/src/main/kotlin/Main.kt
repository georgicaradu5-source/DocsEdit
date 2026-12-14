import com.editordocs.app.core.*
import java.io.File

fun styles(p: ParagraphBlock) = p.content.info.map { it.style }

fun main(args: Array<String>) {
    if (args[0] == "safety") { safetytest.safetyTest(File(args[1])); return }
    if (args[0] == "toc") { searchtest.tocTest(File(args[1]), File(args[2])); return }
    if (args[0] == "stats") { searchtest.statsTest(File(args[1])); return }
    if (args[0] == "search") { searchtest.searchTest(File(args[1]), File(args[2])); return }
    if (args[0] == "new") { newtest.newDocTest(File(args[1])); return }
    val src = File(args[0]); val outDir = File(args[1])
    val doc = DocxDocument.open(src)
    val paras = doc.body.allParagraphs()

    // 1. Paragraf cu trimiteri la note: inserăm text la început și ștergem un cuvânt din mijloc.
    val withFn = paras.first { it.container.kind == ContainerKind.BODY && it.content.hasAtom(AtomKind.FOOTNOTE_REF) && it.content.length > 200 }
    val t = withFn.content.text
    val st = styles(withFn).toMutableList()
    var newText = "[EDITAT] " + t
    st.addAll(0, List(9) { st[0] })
    // bold pe primele 8 caractere
    for (i in 0 until 8) st[i] = st[i].copy(bold = true, color = "C00000")
    val cut = newText.indexOf(" este ")
    if (cut > 0) { newText = newText.removeRange(cut, cut + 5); repeat(5) { st.removeAt(cut) } }
    doc.applyEdit(withFn, newText, st)
    println("1. edit OK: " + withFn.content.text.take(80))

    // 2. Împărțim un paragraf „Body” în două.
    val body2 = paras.filter { doc.paraFormat(it).styleId == "style4104" }[3]
    val bt = body2.content.text
    val mid = bt.indexOf(". ", bt.length / 2) + 2
    val res = doc.applyEdit(body2, bt.substring(0, mid) + "\n" + bt.substring(mid), styles(body2).let { s -> s.subList(0, mid) + listOf(s[mid]) + s.subList(mid, s.size) })
    println("2. split -> ${res.size} paragrafe: «${res[1].content.text.take(50)}»")

    // 3. Unim paragraful următor cu cel dinainte.
    val body3 = paras.filter { doc.paraFormat(it).styleId == "style4104" }[6]
    val merged = doc.mergeWithPrevious(body3)
    println("3. merge -> cursor la ${merged?.second}")

    // 4. Aliniere centrată, stil Titlu 2, listă cu buline.
    val p4 = paras.filter { doc.paraFormat(it).styleId == "style4104" }[8]
    doc.setAlignment(p4, "center")
    val p5 = paras.filter { doc.paraFormat(it).styleId == "style4104" }[9]
    doc.setParagraphStyle(p5, doc.styles.findByName("heading 2", "paragraph")!!.id)
    val p6 = paras.filter { doc.paraFormat(it).styleId == "style4104" }[10]
    doc.toggleList(p6, bullet = true)
    println("4. formatare: ${doc.paraFormat(p4).align} / ${doc.styles.displayName(doc.paraFormat(p5).styleId)} / listă='${doc.listLabel(p6)}'")

    // 5. Notă de subsol nouă la sfârșitul unui paragraf.
    val p7 = paras.filter { doc.paraFormat(it).styleId == "style4104" }[11]
    val note = doc.insertFootnote(p7, p7.content.length)
    val np = note.allParagraphs().first()
    doc.applyEdit(np, np.content.text + "Notă adăugată din aplicație.", styles(np) + List(28) { doc.baseStyle(np) })
    println("5. notă nouă #${note.noteId}, număr ${doc.footnoteNumbers[note.noteId]}, total note ${doc.footnotes.size}")

    // 6. Ștergem o trimitere existentă (a doua notă).
    val p8 = doc.body.allParagraphs().first { p -> p.content.info.any { it.atom?.kind == AtomKind.FOOTNOTE_REF && it.atom?.noteId == "2" } }
    val idx = p8.content.info.indexOfFirst { it.atom?.noteId == "2" }
    val len = p8.content.info.count { it.atom?.noteId == "2" }
    doc.applyEdit(p8, p8.content.text.removeRange(idx, idx + len), styles(p8).toMutableList().also { l -> repeat(len) { l.removeAt(idx) } })
    println("6. notă ștearsă, total note ${doc.footnotes.size}")

    // 7. Text într-o celulă de tabel.
    val table = doc.body.blocks.filterIsInstance<TableBlock>().first()
    val cellP = table.rows[1].cells[1].content.allParagraphs().first()
    doc.applyEdit(cellP, cellP.content.text + " (modificat)", styles(cellP) + List(12) { styles(cellP).lastOrNull() ?: doc.baseStyle(cellP) })
    println("7. celulă: ${cellP.content.text}")

    // 8. Text într-o notă de subsol existentă.
    val fnP = doc.footnotes[2].allParagraphs().first()
    doc.applyEdit(fnP, fnP.content.text + " [completat]", styles(fnP) + List(12) { styles(fnP).last() })
    println("8. notă: ${fnP.content.text.take(80)}")

    // 9. Anulează + Refă pe ultima operație
    doc.history.undo(); doc.history.redo()

    val job = doc.prepareSave()
    File(outDir, "edited.docx").outputStream().use { job.writeTo(it) }
    println("salvat.")

    // Redeschidem fișierul salvat ca verificare.
    val again = DocxDocument.open(File(outDir, "edited.docx"))
    println("redeschis: paragrafe=${again.body.allParagraphs().size} note=${again.footnotes.size}")
}
