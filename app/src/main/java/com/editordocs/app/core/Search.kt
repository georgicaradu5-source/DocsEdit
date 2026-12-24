package com.editordocs.app.core

import java.text.Normalizer

/** O potrivire găsită: caracterele [start, end) din paragraful [p]. [order] = al câtelea paragraf din document. */
class TextMatch(val p: ParagraphBlock, val start: Int, val end: Int, val order: Int)

/** Opțiunile căutării. */
data class SearchOptions(
    /** „Aa”: literele mari și mici contează. */
    val matchCase: Boolean = false,
    /** „ă = a”: „sa” găsește și „să”, „Ști” găsește și „Sti”. */
    val ignoreDiacritics: Boolean = false,
    /** Doar cuvinte întregi („lea” nu găsește „leasing”). */
    val wholeWord: Boolean = false,
)

/** Căutarea textului în tot documentul: corp, tabele și note de subsol. */
object TextSearch {

    fun find(doc: DocxDocument, query: String, opt: SearchOptions): List<TextMatch> {
        val q = buildString { query.replace("\n", " ").forEach { append(norm(it, opt)) } }
        if (q.isEmpty()) return emptyList()
        val out = ArrayList<TextMatch>()
        val paragraphs = doc.body.allParagraphs() + doc.footnotes.flatMap { it.allParagraphs() }
        paragraphs.forEachIndexed { order, p ->
            val c = p.content
            // Căutăm doar în textul propriu-zis; elementele speciale (marcaje, câmpuri, trimiteri) le sărim,
            // ca un marcaj invizibil din mijlocul unui cuvânt să nu împiedice găsirea lui.
            val sb = StringBuilder(c.length)
            val idx = IntArray(c.length)
            for (i in 0 until c.length) {
                if (c.info[i].atom == null) {
                    idx[sb.length] = i
                    sb.append(norm(c.text[i], opt))
                }
            }
            var from = 0
            while (from <= sb.length - q.length) {
                val k = sb.indexOf(q, from)
                if (k < 0) break
                val endK = k + q.length
                if (opt.wholeWord && (isWordChar(sb.getOrNull(k - 1)) || isWordChar(sb.getOrNull(endK)))) {
                    from = k + 1
                    continue
                }
                out.add(TextMatch(p, idx[k], idx[endK - 1] + 1, order))
                from = endK
            }
        }
        return out
    }

    private fun isWordChar(c: Char?) = c != null && (c.isLetterOrDigit() || c == '_')

    /** Forma „comparabilă” a unui caracter (un caracter rămâne un caracter, ca pozițiile să corespundă). */
    private fun norm(ch: Char, opt: SearchOptions): Char {
        var c = when (val seen = Chars.shown(ch)) {
            // Variantele cu sedilă și cu virgulă ale lui ș/ț sunt aceeași literă.
            'ş' -> 'ș'; 'Ş' -> 'Ș'; 'ţ' -> 'ț'; 'Ţ' -> 'Ț'
            ' ', ' ', ' ', '\t' -> ' '
            '‘', '’', '‚' -> '\''
            '“', '”', '„' -> '"'
            '–', '—' -> '-'
            else -> seen
        }
        if (!opt.matchCase) c = c.lowercaseChar()
        if (opt.ignoreDiacritics && c.code > 127) {
            val d = Normalizer.normalize(c.toString(), Normalizer.Form.NFD)
            if (d.isNotEmpty() && d[0].isLetter()) c = d[0]
        }
        return c
    }
}
