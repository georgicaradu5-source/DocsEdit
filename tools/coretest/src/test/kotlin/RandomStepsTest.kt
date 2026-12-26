import com.editordocs.app.core.*
import org.junit.jupiter.api.Assertions.*
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import java.io.File
import kotlin.random.Random

/**
 * Pași la întâmplare, mereu aceiași (sămânța e fixă): scris, șters, note noi, Enter, unit, aliniere, Anulează, Refă.
 * Aceiași pași se fac pe trei exemplare: unul nu scrie nimic pe disc, altul scrie ciorne, altul scrie ciorne și salvează.
 * După fiecare pas, documentul din memorie trebuie să fie același la toate trei, iar ce se scrie să aibă tot ce e în el.
 */
class RandomStepsTest {
    @TempDir lateinit var dir: File

    private val steps = 60

    /** Tot ce se vede din document, plus „Anulează” și „Refă”. */
    private fun state(d: DocxDocument): List<String> =
        d.body.allParagraphs().map { p -> "${p.content.text}|${p.styles().hashCode()}|${d.paraFormat(p).align}|${p.content.marks.size}" } +
            d.footnotes.map { f -> "nota ${f.noteId}: " + f.allParagraphs().joinToString("/") { "${it.content.text}|${it.styles().hashCode()}" } } +
            "${d.footnoteNumbers} undo=${d.history.canUndo} redo=${d.history.canRedo}"

    private fun texts(d: DocxDocument) =
        d.body.allParagraphs().map { it.content.text } + d.footnotes.map { f -> "nota: " + f.allParagraphs().joinToString("/") { it.content.text } }

    /** Un pas; [r] dă aceleași numere la fiecare exemplar. Cu [drafts], ciorna se scrie și în mijlocul cuvintelor. */
    private fun step(d: DocxDocument, r: Random, drafts: Boolean) {
        fun pick() = d.allEditableParagraphs().random(r)
        fun replace(p: ParagraphBlock, from: Int, to: Int, with: String) {
            val s = p.styles(); val style = s.getOrNull(from - 1) ?: d.baseStyle(p); val t = p.content.text
            fun edit(w: String) { d.applyEdit(p, t.substring(0, from) + w + t.substring(to), s.take(from) + List(w.length) { style } + s.drop(to), caret = from + w.length) }
            if (drafts && with.length > 1) { d.history.leaveOpen { edit(with.dropLast(2)) }; d.prepareSave() }
            edit(with)
            d.history.close()
        }
        when (r.nextInt(16)) {
            0, 1, 2 -> { val p = pick(); val at = r.nextInt(p.content.length + 1); replace(p, at, at, " cuvânt${r.nextInt(1000)}") }
            3 -> { // în note se scrie mai des decât ar ieși la întâmplare
                val p = d.footnotes.flatMap { it.allParagraphs() }.randomOrNull(r) ?: return
                replace(p, p.content.length, p.content.length, " adaos${r.nextInt(1000)}")
            }
            4 -> { val p = pick(); val from = r.nextInt(p.content.length + 1); replace(p, from, r.nextInt(from, p.content.length + 1), "") }
            5, 6 -> { // șterge o trimitere
                val refs = d.body.allParagraphs().flatMap { p -> p.content.info.mapNotNull { it.atom }.filter { it.kind == AtomKind.FOOTNOTE_REF }.distinct().map { p to it } }
                val (p, atom) = refs.randomOrNull(r) ?: return
                val from = p.content.info.indexOfFirst { it.atom === atom }
                replace(p, from, from + p.content.info.count { it.atom === atom }, "")
            }
            7, 8 -> { // notă nouă, apoi textul ei
                val p = d.body.allParagraphs().random(r)
                val np = d.insertFootnote(p, r.nextInt(p.content.length + 1)).allParagraphs().first()
                if (r.nextBoolean()) replace(np, np.content.length, np.content.length, "notă nouă ${r.nextInt(1000)}")
            }
            9 -> { val p = pick(); val at = r.nextInt(p.content.length + 1); replace(p, at, at, "\n") }
            10 -> d.mergeWithPrevious(pick())
            11 -> d.setAlignment(pick(), listOf("left", "center", "right", "both").random(r))
            12, 13, 14 -> repeat(r.nextInt(1, 5)) { d.history.undo() }
            else -> repeat(r.nextInt(1, 5)) { d.history.redo() }
        }
    }

    private fun ids(xml: String, tag: String) =
        Regex("<w:$tag\\b[^>]*>").findAll(xml).map { it.value }.filter { "w:type=" !in it }.map { Regex("w:id=\"([^\"]+)\"").find(it)!!.groupValues[1] }.toSet()
    private fun Map<String, ByteArray>.xml(name: String) = getValue(name).toString(Charsets.UTF_8).replace(" />", "/>")

    /** Fișierul are tot ce e în document, nicio notă orfană, și exact ce era la început acolo unde n-am umblat. */
    private fun assertFile(d: DocxDocument, original: List<Block>, before: Map<String, ByteArray>, at: String): Map<String, ByteArray> {
        val file = d.saveTo(dir)
        assertEquals(texts(d), texts(DocxDocument.open(file)), "$at: fișierul nu are ce e pe ecran")
        val got = Sample.unzip(file); file.delete()
        val doc = got.xml("word/document.xml"); val notes = got.xml("word/footnotes.xml")
        assertEquals(ids(doc, "footnoteReference"), ids(notes, "footnote"), "$at: note orfane sau trimiteri fără notă")
        original.forEachIndexed { i, b ->
            val whole = when (b) { is ParagraphBlock -> b.version == 0; is TableBlock -> b.rows.all { r -> r.cells.all { c -> c.content.allParagraphs().all { it.version == 0 } } } }
            if (whole && b in d.body.blocks) assertTrue(Sample.blocks[i] in doc, "$at: blocul $i s-a schimbat fără să fie atins")
        }
        for (f in d.footnotes) if (f.allParagraphs().all { it.version == 0 }) {
            val was = Regex("<w:footnote w:id=\"${f.noteId}\">.*?</w:footnote>").find(before.xml("word/footnotes.xml"))?.value ?: continue // nota e nouă
            assertTrue(was in notes, "$at: nota ${f.noteId} s-a schimbat fără să fie atinsă")
        }
        for ((name, bytes) in before) if (name !in setOf("word/document.xml", "word/footnotes.xml", "word/styles.xml", "word/numbering.xml")) {
            assertArrayEquals(bytes, got[name], "$at: partea $name s-a schimbat")
        }
        return got
    }

    private fun run(seed: Int) {
        val change = if (seed % 2 == 0) Sample::tableInNote else { _ -> } // jumătate dintre documente au și un tabel într-o notă
        val before = Sample.parts().also(change)
        val all = List(3) { Sample.open(dir, change) }
        val (plain, _, saves) = all
        val originals = all.map { it.body.blocks.toList() }
        val first = texts(plain)
        for (n in 0 until steps) {
            val at = "sămânța $seed, pasul $n"
            all.forEach { step(it, Random(seed * 1000 + n), drafts = it !== plain) }
            val chance = Random(-seed * 1000 - n)
            if (chance.nextInt(3) == 0) for (k in 1..2) assertFile(all[k], originals[k], before, "$at, ciornă")
            if (chance.nextInt(6) == 0) saves.markSaved(saves.prepareSave())
            for (k in 1..2) assertEquals(state(plain), state(all[k]), "$at: ${if (k == 1) "ciornele" else "salvările"} au schimbat documentul")
        }
        val last = texts(plain)
        val nothingToRedo = !plain.history.canRedo
        for (d in all) {
            while (d.history.canUndo) d.history.undo()
            assertEquals(first, texts(d), "sămânța $seed: Anulează tot")
        }
        for (k in 1..2) assertFile(all[k], originals[k], before, "sămânța $seed, după Anulează tot")
        for (d in all) while (d.history.canRedo) d.history.redo()
        assertTrue(all.all { texts(it) == texts(plain) }, "sămânța $seed: Refă tot")
        if (nothingToRedo) assertEquals(last, texts(plain), "sămânța $seed: Refă tot")
        val files = all.mapIndexed { k, d -> assertFile(d, originals[k], before, "sămânța $seed, la sfârșit") }
        for (k in 1..2) for ((name, bytes) in files[0]) assertArrayEquals(bytes, files[k][name], "sămânța $seed: $name diferă cu și fără ciorne")
    }

    @Test fun `pasi la intamplare - acelasi document cu si fara ciorne si salvari`() {
        for (seed in 1..60) run(seed)
    }
}
