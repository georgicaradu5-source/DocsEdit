package com.editordocs.app.core

import org.jsoup.nodes.Document
import org.jsoup.nodes.Element
import java.util.IdentityHashMap

/** Data unui comentariu, așa cum o arată Word (ora locală a celui care l-a scris). */
data class CommentDate(val year: Int, val month: Int, val day: Int, val hour: Int, val minute: Int)

/** Un comentariu din Word. Doar se citește: în fișier rămâne exact cum era. */
class Comment(
    val id: String,
    /** Poate fi gol. */
    val author: String,
    val date: CommentDate?,
    val text: String,
    /** Răspunsurile, în ordinea în care au fost scrise. */
    val replies: List<Comment> = emptyList(),
    /** Marcat „Rezolvat” în Word. */
    val resolved: Boolean = false,
)

/** Textul din paragraf [start, end) pe care stă comentariul [id]. */
data class CommentSpot(val start: Int, val end: Int, val id: String)

object Comments {
    private val DATE = Regex("""(\d{4})-(\d\d)-(\d\d)T(\d\d):(\d\d).*""")

    /** Comentariile după id, cu răspunsurile la locul lor. [extended] spune cine cui răspunde și ce e rezolvat. */
    fun read(comments: Document?, extended: Document?): Map<String, Comment> {
        val elements = LinkedHashMap<String, Element>()
        val byPara = HashMap<String, String>()
        for (e in comments?.getElementsByTag("w:comment").orEmpty()) {
            val id = e.attr("w:id").ifEmpty { null } ?: continue
            elements[id] = e
            for (p in e.getElementsByTag("w:p")) p.attr("w14:paraId").ifEmpty { null }?.let { byPara[it] = id }
        }
        val parent = HashMap<String, String>()
        val resolved = HashSet<String>()
        for (x in extended?.getElementsByTag("w15:commentEx").orEmpty()) {
            val id = byPara[x.attr("w15:paraId")] ?: continue
            byPara[x.attr("w15:paraIdParent")]?.let { if (it != id) parent[id] = it }
            if (x.attr("w15:done") in setOf("1", "true")) resolved.add(id)
        }
        /** Primul comentariu din discuție. */
        fun root(id: String): String {
            val seen = HashSet<String>()
            var at = id
            while (seen.add(at)) at = parent[at] ?: return at
            return seen.min() // răspunsuri în cerc (fișier stricat): oricare, dar mereu același
        }
        val threads = elements.keys.groupBy(::root)
        fun one(id: String, replies: List<Comment>) = elements.getValue(id).let { e ->
            Comment(id, e.attr("w:author").trim(), date(e.attr("w:date")), text(e), replies, id in resolved)
        }
        return threads.mapValues { (first, all) -> one(first, all.filter { it != first }.map { one(it, emptyList()) }) }
    }

    private fun date(s: String): CommentDate? {
        val (y, m, d, h, min) = DATE.matchEntire(s)?.destructured ?: return null
        return CommentDate(y.toInt(), m.toInt(), d.toInt(), h.toInt(), min.toInt())
            .takeIf { it.month in 1..12 && it.day in 1..31 && it.hour < 24 && it.minute < 60 }
    }

    private fun text(comment: Element): String = comment.getElementsByTag("w:p").joinToString("\n") { p ->
        val sb = StringBuilder()
        for (e in p.getAllElements()) when (e.tagName()) {
            "w:t" -> sb.append(Chars.shown(e.wholeText()))
            "w:tab" -> if (e.parent()?.tagName() == "w:r") sb.append('\t')
            "w:br", "w:cr" -> sb.append('\n')
            "w:noBreakHyphen" -> sb.append('-')
            "w:sym" -> sb.append(Symbols.char(e.attr("w:font"), e.attr("w:char")))
        }
        sb.toString()
    }.trim()

    /**
     * Unde stau comentariile: pentru fiecare paragraf, bucățile de text comentate. Un comentariu poate trece peste mai multe
     * paragrafe, iar începutul și sfârșitul lui pot sta și între paragrafe. Cel fără text marcat stă pe cuvântul de lângă semnul lui.
     */
    fun spots(containers: List<Container>, known: Set<String>): Map<ParagraphBlock, List<CommentSpot>> {
        val out = IdentityHashMap<ParagraphBlock, MutableList<CommentSpot>>()
        /** Unde e semnul fiecărui comentariu, pentru cele care n-au text marcat. */
        val places = LinkedHashMap<String, Pair<ParagraphBlock, Int>>()
        val prefix = Mark.commentKey("")
        for (c in containers) {
            val byEl = IdentityHashMap<Element, ParagraphBlock>()
            for (p in c.allParagraphs()) byEl[p.el] = p
            val open = LinkedHashSet<String>()
            // Un început fără sfârșit (fișier stricat) nu evidențiază tot restul documentului.
            val ended = HashSet<String>()
            for (p in byEl.values) for (m in p.content.marks) if (m.kind == MarkKind.END) m.key?.let { ended.add(it.removePrefix(prefix)) }
            for (e in c.el.getElementsByTag("w:commentRangeEnd")) ended.add(e.attr("w:id"))

            fun paragraph(p: ParagraphBlock) {
                val starts = HashMap<String, Int>()
                for (id in open) starts[id] = 0
                fun close(id: String, at: Int) {
                    val from = starts.remove(id) ?: return
                    if (at > from) out.getOrPut(p) { ArrayList() }.add(CommentSpot(from, at, id))
                }
                for (m in p.content.marks) {
                    val id = m.key?.takeIf { it.startsWith(prefix) }?.removePrefix(prefix)?.takeIf { it in known } ?: continue
                    when (m.kind) {
                        MarkKind.START -> if (id in ended) { open.add(id); starts[id] = m.pos }
                        MarkKind.END -> { close(id, m.pos); open.remove(id) }
                        else -> places.putIfAbsent(id, p to m.pos)
                    }
                }
                for (id in open) close(id, p.content.length)
            }

            fun walk(parent: Element) {
                for (e in parent.children()) when (e.tagName()) {
                    "w:p" -> byEl[e]?.let(::paragraph)
                    "w:commentRangeStart" -> e.attr("w:id").let { if (it in known && it in ended) open.add(it) }
                    "w:commentRangeEnd" -> open.remove(e.attr("w:id"))
                    "w:tbl", "w:tr", "w:tc", "w:sdt", "w:sdtContent", "w:customXml", "w:ins", "w:moveTo" -> walk(e)
                }
            }
            walk(c.el)
        }
        val shown = out.values.flatMapTo(HashSet()) { list -> list.map { it.id } }
        for ((id, place) in places) {
            if (id in shown) continue
            val (p, at) = place
            word(p.content.text, at)?.let { (from, to) -> out.getOrPut(p) { ArrayList() }.add(CommentSpot(from, to, id)) }
        }
        for (list in out.values) list.sortWith(compareBy({ it.start }, { it.end }))
        return out
    }

    /** Cuvântul care se termină la [at] sau, dacă nu e niciunul, cel de după. */
    private fun word(text: String, at: Int): Pair<Int, Int>? {
        var end = at
        while (end > 0 && text[end - 1].isWhitespace()) end--
        if (end > 0) {
            var from = end
            while (from > 0 && !text[from - 1].isWhitespace()) from--
            return from to end
        }
        var from = at
        while (from < text.length && text[from].isWhitespace()) from++
        var to = from
        while (to < text.length && !text[to].isWhitespace()) to++
        return if (to > from) from to to else null
    }
}
