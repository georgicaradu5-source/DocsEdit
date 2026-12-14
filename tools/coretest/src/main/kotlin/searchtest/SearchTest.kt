package searchtest
import com.editordocs.app.core.*
import java.io.File

fun allText(d: DocxDocument) = (d.body.allParagraphs() + d.footnotes.flatMap { it.allParagraphs() }).joinToString("\n") { it.content.text }

fun searchTest(src: File, out: File) {
    val doc = DocxDocument.open(src)
    val orig = allText(doc)
    val notesBefore = doc.footnotes.size
    val a = TextSearch.find(doc, "leasing", SearchOptions())
    val b = TextSearch.find(doc, "Leasing", SearchOptions(matchCase = true))
    val c = TextSearch.find(doc, "operatiunilor", SearchOptions(ignoreDiacritics = true))
    val c0 = TextSearch.find(doc, "operatiunilor", SearchOptions())
    val w = TextSearch.find(doc, "lea", SearchOptions(wholeWord = true))
    val inNotes = a.count { it.p.container.kind == ContainerKind.FOOTNOTE }
    println("leasing: ${a.size} (în note: $inNotes), Leasing (Aa): ${b.size}, operatiunilor ă=a: ${c.size} / fără: ${c0.size}, 'lea' cuvânt întreg: ${w.size}")
    // match text check
    a.take(3).forEach { println("  «" + it.p.content.text.substring(it.start, it.end) + "»") }
    // înlocuire una
    val one = doc.replaceMatches(listOf(a[0]), "LEASING-UNU")
    println("înlocuit unul: $one -> «${a[0].p.content.text.substring(a[0].start, a[0].start + 11)}»")
    val rest = TextSearch.find(doc, "leasing", SearchOptions())
    val n = doc.replaceMatches(rest, "închiriere financiară")
    val after = TextSearch.find(doc, "leasing", SearchOptions())
    println("înlocuite toate: $n, rămase: ${after.size} (ex: ${after.take(3).map { m -> m.p.content.text.substring(maxOf(0,m.start-10), minOf(m.p.content.length, m.end+10)) }})")
    println("note: $notesBefore -> ${doc.footnotes.size}")
    // save + reopen
    val job = doc.prepareSave(); out.outputStream().use { job.writeTo(it) }
    val re = DocxDocument.open(out)
    println("redeschis: 'închiriere financiară' x${TextSearch.find(re, "închiriere financiară", SearchOptions()).size}, note ${re.footnotes.size}, leasing rămas ${TextSearch.find(re, "leasing", SearchOptions()).size}")
    // undo
    doc.history.undo(); doc.history.undo()
    println("după 2x Anulează, text identic cu originalul: ${allText(doc) == orig}")
}

fun statsTest(src: File) {
    val d = DocxDocument.open(src)
    val s = Statistics.of(d)
    println("corp: cuvinte ${s.body.words}, caractere ${s.body.chars}, fără spații ${s.body.charsNoSpaces}, paragrafe ${s.body.paragraphs}")
    println("note: ${s.footnoteCount}, cuvinte ${s.notes.words}, caractere ${s.notes.chars}; tabele ${s.tableCount}, imagini ${s.imageCount}")
}

fun tocTest(src: File, out: File) {
    val d = DocxDocument.open(src)
    val entries = Toc.find(d)
    println("rânduri cuprins: ${entries.size}, găsite: ${entries.count { it.target != null }}")
    entries.forEach { e -> println("  «${e.title.take(55)}» -> ${e.target?.content?.text?.take(45)?.let { "«$it»" } ?: "NEGĂSIT"}") }
    val before = entries.map { it.p.content.text }
    val n = d.setTocNumbers(entries.mapIndexed { i, e -> e.p to (if (e.target != null) (i + 3).toString() else "") }.filter { it.second.isNotEmpty() })
    println("schimbate: $n")
    entries.take(4).forEach { println("   " + it.p.content.text.replace("\t", " → ")) }
    val job = d.prepareSave(); out.outputStream().use { job.writeTo(it) }
    val re = DocxDocument.open(out)
    println("redeschis: " + Toc.find(re).take(3).joinToString(" | ") { it.p.content.text.replace("\t", "→") })
    d.history.undo()
    println("după Anulează identic: ${entries.map { it.p.content.text } == before}")
}
