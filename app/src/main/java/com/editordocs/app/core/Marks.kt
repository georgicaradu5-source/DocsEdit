package com.editordocs.app.core

import org.jsoup.nodes.Element
import java.util.IdentityHashMap

enum class MarkKind {
    /** Început de porțiune (comentariu, bookmark…): ține de litera de după el. */
    START,
    /** Sfârșit de porțiune: ține de litera dinaintea lui. */
    END,
    /** Un singur loc (semnul comentariului, text șters urmărit, text ascuns…): ține de litera dinaintea lui. */
    POINT,
    FIELD_BEGIN, FIELD_CODE, FIELD_SEPARATE, FIELD_END,
}

/**
 * Un semn care nu se vede: început/sfârșit de comentariu sau bookmark, bucățile unui câmp, text șters urmărit…
 * Nu face parte din textul paragrafului, deci nu poate fi șters cu tastatura. Stă înaintea caracterului [pos].
 */
class Mark(
    val pos: Int,
    val kind: MarkKind,
    /** Elementele de scris înapoi, exact cum erau. */
    val elements: List<Element>,
    val wraps: List<Element>,
    /** Leagă începutul, sfârșitul și semnul aceleiași porțiuni (ex. "comment:3"). */
    val key: String? = null,
) {
    val isField get() = kind >= MarkKind.FIELD_BEGIN

    fun with(pos: Int = this.pos, wraps: List<Element> = this.wraps) =
        if (pos == this.pos && wraps === this.wraps) this else Mark(pos, kind, elements, wraps, key)

    companion object {
        fun commentKey(id: String) = "comment:$id"
    }
}

/** Rezultatul lui [carryMarks]: conținutul nou, cu semnele la locul lor, și câte câmpuri au dispărut cu totul. */
class Carried(val content: ParaContent, val fieldsRemoved: Int)

/**
 * Mută semnele lui [old] în textul nou. [origin] spune, pentru fiecare caracter nou, ce caracter din [old] este
 * (sau -1 dacă e text nou), în ordine crescătoare.
 *
 * - Semnele țin de literele lor: ce scrii la marginea unei porțiuni rămâne în afara ei.
 * - Dacă textul marcat e înlocuit, porțiunea trece pe textul nou; dacă e șters, semnele rămân în acel loc.
 * - Un câmp întreg în paragraf, al cărui text vizibil a fost șters tot, dispare cu totul (afară de [keepFields]).
 *   Câmpurile fără text vizibil și cele întinse pe mai multe paragrafe (cuprinsul) nu dispar niciodată.
 */
fun carryMarks(old: ParaContent, text: String, info: List<CharInfo>, origin: IntArray, keepFields: Boolean = false): Carried {
    if (old.marks.isEmpty() && old.info.none { it.wraps.isNotEmpty() }) return Carried(ParaContent(text, info), 0)
    val n = old.length
    val inverse = IntArray(n) { -1 }
    for (j in origin.indices) if (origin[j] >= 0) inverse[origin[j]] = j

    // 1. Câmpurile al căror text vizibil a dispărut.
    val gone = HashSet<Int>()
    var fieldsRemoved = 0
    if (!keepFields) {
        for ((from, to) in wholeFields(old.marks)) {
            if (from in gone) continue // era în alt câmp, care a dispărut
            val a = old.marks[from].pos
            val b = old.marks[to].pos
            if (b > a && (a until b).all { inverse[it] < 0 }) {
                for (k in from..to) if (old.marks[k].isField) gone.add(k)
                fieldsRemoved++
            }
        }
    }

    // 2. Câmpurile simple (w:fldSimple) și legăturile înconjoară textul; cele rămase fără text nu mai înconjoară nimic.
    val hadText = identitySet()
    val hasText = identitySet()
    for (i in 0 until n) {
        hadText.addAll(old.info[i].wraps)
        if (inverse[i] >= 0) hasText.addAll(old.info[i].wraps)
    }
    val lostFields = identitySet()
    if (!keepFields) hadText.filterTo(lostFields) { it.tagName() == "w:fldSimple" && it !in hasText }
    fieldsRemoved += lostFields.size
    val newInfo = if (lostFields.isEmpty()) info else info.map { ci ->
        if (ci.wraps.none { it in lostFields }) ci
        else CharInfo(ci.style, ci.src, ci.wraps.filter { it !in lostFields }, ci.atom)
    }
    newInfo.forEach { hasText.addAll(it.wraps) }
    fun keptWraps(w: List<Element>) =
        if (w.none { it in lostFields || (it.tagName() == "w:hyperlink" && it in hadText && it !in hasText) }) w
        else w.filter { it !in lostFields && !(it.tagName() == "w:hyperlink" && it in hadText && it !in hasText) }

    // 3. Locul nou al fiecărui semn.
    val before = IntArray(n + 1) // ultimul caracter rămas dinaintea poziției (sau -1)
    before[0] = -1
    for (i in 0 until n) before[i + 1] = if (inverse[i] >= 0) i else before[i]
    val after = IntArray(n + 1) // primul caracter rămas de la poziție încolo (sau n)
    after[n] = n
    for (i in n - 1 downTo 0) after[i] = if (inverse[i] >= 0) i else after[i + 1]

    val marks = old.marks.filterIndexed { i, _ -> i !in gone }
    val pos = IntArray(marks.size) { i ->
        val m = marks[i]
        val l = before[m.pos]
        val r = after[m.pos]
        val left = if (l < 0) 0 else inverse[l] + 1
        val right = if (r == n) text.length else inverse[r]
        val deleted = r > l + 1
        when (m.kind) {
            MarkKind.END, MarkKind.POINT, MarkKind.FIELD_END -> if (deleted && m.pos == r) right else left
            else -> if (deleted && m.pos == l + 1) left else right
        }
    }
    // Perechile rămân în ordine: începutul nu trece după sfârșit, iar semnul comentariului nu ajunge înaintea lui.
    val ends = HashMap<String, Int>()
    for (i in marks.indices) if (marks[i].kind == MarkKind.END) marks[i].key?.let { ends[it] = pos[i] }
    for (i in marks.indices) {
        val end = marks[i].key?.let { ends[it] } ?: continue
        if (marks[i].kind == MarkKind.START) pos[i] = minOf(pos[i], end)
        if (marks[i].kind == MarkKind.POINT) pos[i] = maxOf(pos[i], end)
    }
    var limit = text.length
    for (i in marks.indices.reversed()) if (marks[i].isField) {
        limit = minOf(limit, pos[i]); pos[i] = limit
    }
    val placed = marks.mapIndexed { i, m -> m.with(pos[i], keptWraps(m.wraps)) }.sortedBy { it.pos }
    return Carried(ParaContent(text, newInfo, placed), fieldsRemoved)
}

/** Câmpurile cu început și sfârșit în același paragraf, ca perechi de indici în [marks]; cele din afară întâi. */
private fun wholeFields(marks: List<Mark>): List<Pair<Int, Int>> {
    class Open(val at: Int, val inCode: Boolean) { var separated = false }
    val open = ArrayList<Open>()
    val out = ArrayList<Pair<Int, Int>>()
    marks.forEachIndexed { i, m ->
        when (m.kind) {
            // Un câmp aflat în instrucțiunea altuia nu dispare singur: ar strica instrucțiunea.
            MarkKind.FIELD_BEGIN -> open.add(Open(i, open.lastOrNull()?.let { !it.separated } ?: false))
            MarkKind.FIELD_SEPARATE -> open.lastOrNull()?.separated = true
            MarkKind.FIELD_END -> open.removeLastOrNull()?.let { if (!it.inCode) out.add(it.at to i) }
            else -> {}
        }
    }
    return out.sortedBy { it.first }
}

private fun identitySet(): MutableSet<Element> = java.util.Collections.newSetFromMap(IdentityHashMap())
