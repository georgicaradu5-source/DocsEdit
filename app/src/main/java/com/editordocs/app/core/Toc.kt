package com.editordocs.app.core

/**
 * Un rând din cuprins: paragraful [p] („Titlu → 12”), titlul scris în el și paragraful din text
 * la care trimite ([target], null dacă nu l-am găsit). [topBlock] e blocul din corpul documentului
 * care conține ținta (paragraful însuși sau tabelul în care se află), pentru aflarea paginii.
 */
class TocEntry(val p: ParagraphBlock, val title: String, val target: ParagraphBlock?, val topBlock: Block?)

/**
 * Găsește cuprinsul unui document. Merge pentru ambele feluri:
 * - cuprinsul automat din Word (câmp TOC): rândurile trimit la titluri prin marcaje ascunse (PAGEREF);
 * - cuprinsul scris de mână: rânduri „Titlu<tab>număr”; titlul îl căutăm în textul de după cuprins.
 */
object Toc {
    private val NUMBER = Regex("^[0-9ivxlcdmIVXLCDM]*$")
    private val PAGEREF = Regex("PAGEREF\\s+(\\S+)")

    fun find(doc: DocxDocument): List<TocEntry> {
        val blocks = doc.body.blocks
        // Paragraful -> blocul de sus (pentru paragrafele din tabele, tabelul).
        val topOf = HashMap<ParagraphBlock, Block>()
        val ordered = ArrayList<ParagraphBlock>()
        for (b in blocks) when (b) {
            is ParagraphBlock -> { topOf[b] = b; ordered.add(b) }
            is TableBlock -> b.rows.forEach { r -> r.cells.forEach { c -> c.content.allParagraphs().forEach { topOf[it] = b; ordered.add(it) } } }
        }

        // 1. Rândurile de cuprins: grupuri de cel puțin 3 paragrafe „text<tab>număr” la rând (golurile se sar).
        val top = blocks.filterIsInstance<ParagraphBlock>()
        var best: List<ParagraphBlock> = emptyList()
        var run = ArrayList<ParagraphBlock>()
        fun close() {
            if (best.isEmpty() && (run.size >= 3 || (run.isNotEmpty() && run.any { isTocStyle(doc, it) }))) best = run
            run = ArrayList()
        }
        for (p in top) {
            when {
                entryTitle(p) != null -> run.add(p)
                visible(p).isBlank() -> {}
                else -> close()
            }
            if (best.isNotEmpty()) break
        }
        close()
        if (best.isEmpty()) return emptyList()

        // 2. Ținta fiecărui rând.
        val bookmarks = HashMap<String, ParagraphBlock>()
        for (p in ordered) for (bm in p.el.getElementsByTag("w:bookmarkStart")) bookmarks.putIfAbsent(bm.attr("w:name"), p)
        val afterToc = ordered.indexOf(best.last()) + 1
        val keys = ordered.map { key(textWithLabel(doc, it)) }
        var from = afterToc
        val out = ArrayList<TocEntry>()
        for (p in best) {
            val title = entryTitle(p) ?: continue
            var target: ParagraphBlock? = pageRef(p)?.let { bookmarks[it] }
            if (target == null) {
                val k = key(title)
                val kNoNum = key(stripNumbering(title))
                fun search(start: Int): Int {
                    for (i in start until ordered.size) {
                        if (keys[i].isEmpty()) continue
                        if (keys[i] == k || (kNoNum.length >= 4 && keys[i] == kNoNum)) return i
                        // Titlu pe două rânduri („CAPITOLUL I” + „Cadrul teoretic…”).
                        val next = (i + 1 until minOf(ordered.size, i + 4)).firstOrNull { keys[it].isNotEmpty() }
                        if (next != null && (keys[i] + keys[next] == k || keys[i] + keys[next] == kNoNum)) return i
                    }
                    return -1
                }
                var i = search(from)
                if (i < 0) i = search(afterToc)
                if (i >= 0) {
                    target = ordered[i]
                    from = i + 1
                }
            }
            out.add(TocEntry(p, title, target, target?.let { topOf[it] }))
        }
        // Siguranță: dacă aproape nimic nu se potrivește, nu e un cuprins.
        return if (out.count { it.target != null } * 2 >= out.size) out else emptyList()
    }

    /** Textul vizibil al paragrafului (fără caracterele speciale). */
    private fun visible(p: ParagraphBlock): String {
        val c = p.content
        val sb = StringBuilder()
        for (i in 0 until c.length) if (c.info[i].atom == null) sb.append(c.text[i])
        return sb.toString()
    }

    /** Pentru „Titlu<tab>12” întoarce „Titlu”; null dacă paragraful nu arată ca un rând de cuprins. */
    fun entryTitle(p: ParagraphBlock): String? {
        val v = visible(p)
        val t = v.lastIndexOf('\t')
        if (t <= 0) return null
        val after = v.substring(t + 1).trim()
        if (!NUMBER.matches(after)) return null
        val title = v.substring(0, t).replace('\t', ' ').trim().trimEnd('.', '…', ' ', '_')
        return title.ifEmpty { null }
    }

    private fun isTocStyle(doc: DocxDocument, p: ParagraphBlock): Boolean {
        val id = doc.paraFormat(p).styleId ?: return false
        val name = doc.styles.displayName(id).lowercase()
        return id.lowercase().startsWith("toc") || name.startsWith("toc") || name.startsWith("cuprins")
    }

    /** Marcajul la care trimite un rând din cuprinsul automat (PAGEREF _Toc123), dacă există. */
    private fun pageRef(p: ParagraphBlock): String? {
        val instr = p.el.getElementsByTag("w:instrText").joinToString("") { it.wholeText() }
        return PAGEREF.find(instr)?.groupValues?.get(1)
    }

    private fun textWithLabel(doc: DocxDocument, p: ParagraphBlock): String {
        val label = doc.listLabel(p)
        val v = visible(p)
        return if (label.isNullOrBlank()) v else "$label $v"
    }

    /** „1.1.2 Părțile” -> „Părțile”; „Capitolul I. Cadrul” rămâne (e text, nu numerotare). */
    private fun stripNumbering(s: String) = s.replaceFirst(Regex("^\\s*([0-9]+(\\.[0-9]+)*\\.?|[IVXLCDM]+\\.)\\s+"), "")

    /** Cheia de comparare: doar litere și cifre, litere mici, ș/ț cu virgulă. */
    private fun key(s: String): String {
        val sb = StringBuilder()
        for (ch in s) {
            val c = when (ch) { 'ş' -> 'ș'; 'Ş' -> 'Ș'; 'ţ' -> 'ț'; 'Ţ' -> 'Ț'; else -> ch }
            if (c.isLetterOrDigit()) sb.append(c.lowercaseChar())
        }
        return sb.toString()
    }
}
