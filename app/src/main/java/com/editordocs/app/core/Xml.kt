package com.editordocs.app.core

import org.jsoup.Jsoup
import org.jsoup.nodes.Document
import org.jsoup.nodes.Element
import org.jsoup.nodes.Entities
import org.jsoup.parser.Parser

/** Funcții mici pentru lucrul cu XML-ul din fișierele .docx (WordprocessingML). */
object Xml {
    const val W_NS = "http://schemas.openxmlformats.org/wordprocessingml/2006/main"
    const val R_NS = "http://schemas.openxmlformats.org/officeDocument/2006/relationships"

    fun parse(xml: String): Document {
        val doc = Jsoup.parse(xml, "", Parser.xmlParser())
        doc.outputSettings()
            .prettyPrint(false)
            .syntax(Document.OutputSettings.Syntax.xml)
            .escapeMode(Entities.EscapeMode.xhtml)
            .charset("UTF-8")
        return doc
    }

    fun serialize(doc: Document): String = doc.outerHtml()

    /** Creează un element nou (ex. "w:r"), fără să-l atașeze undeva. */
    fun el(tag: String): Element = Element(org.jsoup.parser.Tag.valueOf(tag, org.jsoup.parser.ParseSettings.preserveCase), "")
}

fun Element.child(tag: String): Element? {
    for (c in children()) if (c.tagName() == tag) return c
    return null
}

fun Element.childrenNamed(tag: String): List<Element> = children().filter { it.tagName() == tag }

/** Valoarea atributului w:val al copilului [tag], sau null. */
fun Element.childVal(tag: String): String? = child(tag)?.attr("w:val")

/** Pentru proprietăți de tip „pornit/oprit” (w:b, w:i...): null dacă lipsesc. */
fun Element.toggle(tag: String): Boolean? {
    val c = child(tag) ?: return null
    val v = c.attr("w:val")
    return !(v == "0" || v == "false" || v == "off" || v == "none")
}

fun Element.intAttr(name: String): Int? = attr(name).takeIf { it.isNotEmpty() }?.toDoubleOrNull()?.toInt()

/** Returnează copilul [tag], creându-l dacă lipsește (în ordinea corectă cerută de Word). */
fun Element.getOrCreate(tag: String, order: List<String>): Element {
    child(tag)?.let { return it }
    val created = Xml.el(tag)
    insertOrdered(created, order)
    return created
}

/** Inserează [child] respectând ordinea elementelor cerută de schema Word. */
fun Element.insertOrdered(child: Element, order: List<String>) {
    val rank = order.indexOf(child.tagName()).let { if (it < 0) Int.MAX_VALUE else it }
    for (existing in children()) {
        val r = order.indexOf(existing.tagName()).let { if (it < 0) Int.MAX_VALUE else it }
        if (r > rank) {
            existing.before(child)
            return
        }
    }
    appendChild(child)
}

/** Ordinea elementelor din w:rPr (din specificația OOXML). */
val RPR_ORDER = listOf(
    "w:rStyle", "w:rFonts", "w:b", "w:bCs", "w:i", "w:iCs", "w:caps", "w:smallCaps", "w:strike",
    "w:dstrike", "w:outline", "w:shadow", "w:emboss", "w:imprint", "w:noProof", "w:snapToGrid",
    "w:vanish", "w:webHidden", "w:color", "w:spacing", "w:w", "w:kern", "w:position", "w:sz",
    "w:szCs", "w:highlight", "w:u", "w:effect", "w:bdr", "w:shd", "w:fitText", "w:vertAlign",
    "w:rtl", "w:cs", "w:em", "w:lang", "w:eastAsianLayout", "w:specVanish", "w:oMath", "w:rPrChange",
)

/** Ordinea elementelor din w:pPr. */
val PPR_ORDER = listOf(
    "w:pStyle", "w:keepNext", "w:keepLines", "w:pageBreakBefore", "w:framePr", "w:widowControl",
    "w:numPr", "w:suppressLineNumbers", "w:pBdr", "w:shd", "w:tabs", "w:suppressAutoHyphens",
    "w:kinsoku", "w:wordWrap", "w:overflowPunct", "w:topLinePunct", "w:autoSpaceDE", "w:autoSpaceDN",
    "w:bidi", "w:adjustRightInd", "w:snapToGrid", "w:spacing", "w:ind", "w:contextualSpacing",
    "w:mirrorIndents", "w:suppressOverlap", "w:jc", "w:textDirection", "w:textAlignment",
    "w:textboxTightWrap", "w:outlineLvl", "w:divId", "w:cnfStyle", "w:rPr", "w:sectPr", "w:pPrChange",
)

/** Ordinea elementelor din w:p (pPr trebuie să fie primul). */
val P_ORDER = listOf("w:pPr")

/**
 * Pune un atribut păstrând literele mari (w:abstractNumId, w:lineRule...).
 * `attr(cheie, valoare)` din Jsoup transformă cheia în litere mici pentru elementele încă neatașate.
 */
fun Element.set(key: String, value: String): Element {
    attributes().put(key, value)
    return this
}
