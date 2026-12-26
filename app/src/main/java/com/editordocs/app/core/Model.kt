package com.editordocs.app.core

import org.jsoup.nodes.Element

/** Run-ul original din care provine un caracter (îi păstrăm proprietățile la salvare). */
class SrcRun(val run: Element, val rPr: Element?, val eff: CharStyle)

enum class AtomKind { FOOTNOTE_REF, ENDNOTE_REF, NOTE_MARK, IMAGE, PAGE_BREAK, SYMBOL, OBJECT }

/**
 * Un element care se vede, dar nu e text simplu (trimitere la notă de subsol, imagine, formulă, trecere la pagină nouă).
 * Îl păstrăm exact cum era și îl afișăm ca unul sau mai multe caractere.
 */
class Atom(
    /** Elementele de scris înapoi, exact cum erau. */
    val elements: List<Element>,
    val kind: AtomKind,
    val noteId: String? = null,
    /** Pentru imagini: id-ul relației (r:embed). */
    val imageRel: String? = null,
    /** Mărimea imaginii, în EMU (1 cm = 360000). */
    val imageCx: Long = 0,
    val imageCy: Long = 0,
)

/** Informațiile unui caracter din paragraf. Multe caractere împart același obiect. */
class CharInfo(
    val style: CharStyle,
    val src: SrcRun?,
    /** Elementele care înconjoară textul (legături, inserări urmărite...), din exterior spre interior. */
    val wraps: List<Element>,
    val atom: Atom?,
)

/** Conținutul unui paragraf: textul și, pentru fiecare caracter, de unde vine și cum arată. */
class ParaContent(
    val text: String,
    val info: List<CharInfo>,
    /** Semnele care nu se văd (comentarii, bookmark-uri, câmpuri), în ordinea din document. Nu fac parte din [text]. */
    val marks: List<Mark> = emptyList(),
) {
    init {
        require(text.length == info.size)
    }

    val length get() = text.length

    /** Bucata [from, to), cu semnele ei. Un semn aflat chiar la margine intră în bucată. */
    fun sub(from: Int, to: Int) = ParaContent(
        text.substring(from, to),
        info.subList(from, to).toList(),
        marks.filter { it.pos in from..to }.map { it.with(pos = it.pos - from) },
    )

    operator fun plus(other: ParaContent) =
        ParaContent(text + other.text, info + other.info, marks + other.marks.map { it.with(pos = it.pos + length) })

    fun hasAtom(kind: AtomKind) = info.any { it.atom?.kind == kind }

    companion object {
        val EMPTY = ParaContent("", emptyList())
    }
}

/** Caractere folosite pentru elementele speciale. */
object Chars {
    /** Obiect vizibil (imagine, obiect încorporat). */
    const val OBJECT = '￼'
    /** Element care nu are un caracter al lui (trecere la pagină nouă). */
    const val INVISIBLE = '⁠'
    /** Trecere la rând nou în același paragraf (Shift+Enter în Word). */
    const val LINE_BREAK = ' '
    const val NB_HYPHEN = '‑'
    const val SOFT_HYPHEN = '­'

    /** Semnele din Windows pentru codurile 80–9F, care în Unicode nu înseamnă nimic. */
    private const val WINDOWS = "€\u0081‚ƒ„…†‡ˆ‰Š‹Œ\u008DŽ\u008F\u0090‘’“”•–—˜™š›œ\u009DžŸ"

    /**
     * Cum se arată un semn. Unele programe lasă în .docx codurile din .doc-ul vechi (ex. 85 pentru „…”): Word le arată
     * ca în Windows, altfel apar ca pătrățele. În fișier rămân cum erau.
     */
    fun shown(ch: Char): Char = if (ch in '\u0080'..'\u009F') WINDOWS[ch - '\u0080'] else ch
    fun shown(text: String): String = if (text.none { it in '\u0080'..'\u009F' }) text else String(CharArray(text.length) { shown(text[it]) })
}

// ---------- Blocuri ----------

private var nextBlockId = 1L

sealed class Block {
    val id: Long = nextBlockId++
    abstract val el: Element
    lateinit var container: Container
}

class ParagraphBlock(override val el: Element, var content: ParaContent) : Block() {
    /** Conținutul a fost schimbat și nu e încă scris în XML. */
    var dirty = false
    /** Crește la fiecare modificare (pentru reafișare). */
    var version = 0
}

class TableCell(
    val el: Element,
    val content: Container,
    val gridSpan: Int,
    /** "restart", "continue" sau null. */
    val vMerge: String?,
    val shading: String?,
)

class TableRow(val el: Element, val cells: List<TableCell>, val isHeader: Boolean)

class TableBlock(override val el: Element, val rows: List<TableRow>, val gridWidths: List<Int>) : Block()

enum class ContainerKind { BODY, CELL, FOOTNOTE }

/**
 * Un loc care conține blocuri: corpul documentului, o celulă de tabel sau o notă de subsol.
 * [noteId] = nota în care se află, și pentru celulele unui tabel din ea.
 */
class Container(val el: Element, val kind: ContainerKind, val noteId: String? = null) {
    val blocks: MutableList<Block> = ArrayList()

    /** Ține de partea cu note a fișierului, nu de textul documentului. */
    val inNote get() = noteId != null

    /** Toate paragrafele, inclusiv cele din tabele, în ordine. */
    fun allParagraphs(): List<ParagraphBlock> {
        val out = ArrayList<ParagraphBlock>()
        fun visit(c: Container) {
            for (b in c.blocks) when (b) {
                is ParagraphBlock -> out.add(b)
                is TableBlock -> b.rows.forEach { r -> r.cells.forEach { visit(it.content) } }
            }
        }
        visit(this)
        return out
    }
}
