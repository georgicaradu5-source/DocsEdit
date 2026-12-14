package com.editordocs.app.core

/** Numărătorile unui text, socotite ca în Word. */
class TextStats(
    val words: Int,
    val chars: Int,
    val charsNoSpaces: Int,
    /** Paragrafe care au text (cele goale nu se numără, ca în Word). */
    val paragraphs: Int,
) {
    operator fun plus(o: TextStats) =
        TextStats(words + o.words, chars + o.chars, charsNoSpaces + o.charsNoSpaces, paragraphs + o.paragraphs)
}

/** Statisticile documentului (pentru ecranul „Statistici”). */
class DocStats(
    val body: TextStats,
    val notes: TextStats,
    val footnoteCount: Int,
    val tableCount: Int,
    val imageCount: Int,
)

object Statistics {
    private val NOTE_KINDS = setOf(AtomKind.FOOTNOTE_REF, AtomKind.ENDNOTE_REF, AtomKind.NOTE_MARK)

    fun of(doc: DocxDocument): DocStats {
        val bodyParas = doc.body.allParagraphs()
        val noteParas = doc.footnotes.flatMap { it.allParagraphs() }
        var tables = 0
        fun countTables(c: Container) {
            for (b in c.blocks) if (b is TableBlock) {
                tables++
                b.rows.forEach { r -> r.cells.forEach { countTables(it.content) } }
            }
        }
        countTables(doc.body)
        val images = bodyParas.sumOf { p -> p.content.info.mapNotNull { it.atom }.distinct().count { it.kind == AtomKind.IMAGE } }
        return DocStats(text(bodyParas), text(noteParas), doc.footnotes.size, tables, images)
    }

    /** Cuvinte = secvențe fără spații (ca în Word); caracterele speciale (note, imagini, marcaje) nu se numără. */
    fun text(paragraphs: List<ParagraphBlock>): TextStats {
        var words = 0
        var chars = 0
        var noSpace = 0
        var paras = 0
        for (p in paragraphs) {
            val c = p.content
            var inWord = false
            var any = false
            var lastAtom: Atom? = null
            for (i in 0 until c.length) {
                val atom = c.info[i].atom
                if (atom != null) {
                    // Numărul unei note de subsol (în text și jos, la notă) contează ca un caracter, ca în Word.
                    if (atom !== lastAtom && atom.kind in NOTE_KINDS) {
                        chars++
                        noSpace++
                    }
                    lastAtom = atom
                    continue
                }
                lastAtom = null
                val ch = c.text[i]
                if (ch == Chars.SOFT_HYPHEN) continue
                chars++
                val space = ch.isWhitespace() || ch == ' ' || ch == Chars.LINE_BREAK
                if (space) {
                    inWord = false
                } else {
                    noSpace++
                    any = true
                    if (!inWord) {
                        words++
                        inWord = true
                    }
                }
            }
            if (any) paras++
        }
        return TextStats(words, chars, noSpace, paras)
    }
}
