package com.editordocs.app.core

import org.jsoup.nodes.Document
import org.jsoup.nodes.Element

/** Un stil din styles.xml. */
class StyleDef(
    val id: String,
    val type: String,
    val name: String,
    val basedOn: String?,
    val next: String?,
    val pPr: PPr,
    val rPr: RPr,
    val isDefault: Boolean,
    val quickFormat: Boolean,
    val hidden: Boolean,
)

/**
 * Stilurile documentului. Calculează formatarea finală a paragrafelor și caracterelor,
 * urmând lanțul de stiluri („basedOn”), ca Word.
 */
class Styles(val doc: Document?, private val themeFonts: ThemeFonts) {
    val byId = LinkedHashMap<String, StyleDef>()
    var defaultRPr = RPr()
        private set
    var defaultPPr = PPr()
        private set
    var defaultParagraphStyleId: String? = null
        private set

    private val pChainCache = java.util.concurrent.ConcurrentHashMap<String, Pair<PPr, RPr>>()
    private val cChainCache = java.util.concurrent.ConcurrentHashMap<String, RPr>()

    init {
        reload()
    }

    fun reload() {
        byId.clear()
        pChainCache.clear()
        cChainCache.clear()
        val root = doc ?: return
        root.getElementsByTag("w:docDefaults").first()?.let { dd ->
            defaultRPr = RPr.parse(dd.child("w:rPrDefault")?.child("w:rPr"), themeFonts)
            defaultPPr = PPr.parse(dd.child("w:pPrDefault")?.child("w:pPr"))
        }
        for (s in root.getElementsByTag("w:style")) {
            val id = s.attr("w:styleId")
            val type = s.attr("w:type")
            val def = StyleDef(
                id = id,
                type = type,
                name = s.child("w:name")?.attr("w:val") ?: id,
                basedOn = s.child("w:basedOn")?.attr("w:val"),
                next = s.child("w:next")?.attr("w:val"),
                pPr = PPr.parse(s.child("w:pPr")),
                rPr = RPr.parse(s.child("w:rPr"), themeFonts),
                isDefault = s.attr("w:default") == "1" || s.attr("w:default") == "true",
                quickFormat = s.child("w:qFormat") != null,
                hidden = s.child("w:semiHidden") != null || s.child("w:hidden") != null,
            )
            byId[id] = def
            if (type == "paragraph" && def.isDefault) defaultParagraphStyleId = id
        }
    }

    /** Proprietățile de paragraf și caracter ale unui stil de paragraf, cu tot lanțul. */
    private fun paragraphChain(styleId: String?): Pair<PPr, RPr> {
        val id = styleId ?: defaultParagraphStyleId ?: return PPr() to RPr()
        pChainCache[id]?.let { return it }
        val chain = ArrayList<StyleDef>()
        var current: StyleDef? = byId[id] ?: byId[defaultParagraphStyleId ?: ""]
        val seen = HashSet<String>()
        while (current != null && seen.add(current.id)) {
            chain.add(current)
            current = current.basedOn?.let { byId[it] }
        }
        var p = PPr()
        var r = RPr()
        for (def in chain.asReversed()) {
            p = p.over(def.pPr)
            r = r.over(def.rPr)
        }
        val result = p to r
        pChainCache[id] = result
        return result
    }

    /** Proprietățile unui stil de caracter, cu tot lanțul (fără valorile implicite). */
    fun characterChain(styleId: String?): RPr {
        if (styleId == null) return RPr()
        cChainCache[styleId]?.let { return it }
        val chain = ArrayList<StyleDef>()
        var current = byId[styleId]
        val seen = HashSet<String>()
        while (current != null && seen.add(current.id)) {
            chain.add(current)
            current = current.basedOn?.let { byId[it] }
        }
        var r = RPr()
        for (def in chain.asReversed()) r = r.over(def.rPr)
        cChainCache[styleId] = r
        return r
    }

    /** Proprietățile de paragraf (fără cele directe și fără numerotare). */
    fun paragraphPPr(styleId: String?): PPr = defaultPPr.over(paragraphChain(styleId).first)

    /** Proprietățile de caracter moștenite de textul unui paragraf cu stilul [styleId]. */
    fun paragraphRPr(styleId: String?): RPr = defaultRPr.over(paragraphChain(styleId).second)

    /** Stilul efectiv de caracter pentru un run cu w:rPr [direct] într-un paragraf cu stilul [pStyle]. */
    fun runStyle(pStyle: String?, direct: RPr): RPr =
        paragraphRPr(pStyle).over(characterChain(direct.styleId)).over(direct)

    fun parseRPr(el: Element?): RPr = RPr.parse(el, themeFonts)

    val paragraphStyles: List<StyleDef> get() = byId.values.filter { it.type == "paragraph" }

    /** Caută un stil după nume (ex. "heading 1", "footnote text"), fără să conteze literele mari. */
    fun findByName(name: String, type: String): StyleDef? =
        byId.values.firstOrNull { it.type == type && it.name.equals(name, ignoreCase = true) }

    /** Nivelul de titlu (1..9) al unui stil, dacă e un stil de titlu. */
    fun headingLevel(styleId: String?): Int? {
        val def = byId[styleId ?: return null] ?: return null
        Regex("^heading ([1-9])$", RegexOption.IGNORE_CASE).find(def.name)?.let { return it.groupValues[1].toInt() }
        if (def.name.equals("Title", ignoreCase = true)) return 0
        return paragraphPPr(styleId).outlineLevel?.takeIf { it in 0..8 }?.plus(1)
    }

    /** Numele stilului, tradus pentru stilurile cunoscute din Word (implicit în română). */
    fun displayName(styleId: String?, names: StyleNames = StyleNames.RO): String {
        val def = byId[styleId ?: defaultParagraphStyleId ?: ""] ?: return names.normal
        val n = def.name
        Regex("^heading ([1-9])$", RegexOption.IGNORE_CASE).find(n)?.let { return names.heading(it.groupValues[1].toInt()) }
        return names.known[n.lowercase()] ?: n.substringBefore('_')
    }
}

/** Numele afișate pentru stilurile cunoscute din Word, într-o anumită limbă. */
class StyleNames(
    val normal: String,
    val heading: (Int) -> String,
    /** După numele intern din Word, scris cu litere mici (ex. "list paragraph"). */
    val known: Map<String, String>,
) {
    companion object {
        val RO = StyleNames(
            normal = "Normal",
            heading = { "Titlu $it" },
            known = mapOf(
                "normal" to "Normal",
                "title" to "Titlu document",
                "subtitle" to "Subtitlu",
                "list paragraph" to "Paragraf listă",
                "quote" to "Citat",
                "footnote text" to "Text notă de subsol",
                "caption" to "Legendă",
                "no spacing" to "Fără spațiere",
            ),
        )
        val EN = StyleNames(
            normal = "Normal",
            heading = { "Heading $it" },
            known = mapOf(
                "normal" to "Normal",
                "title" to "Title",
                "subtitle" to "Subtitle",
                "list paragraph" to "List Paragraph",
                "quote" to "Quote",
                "footnote text" to "Footnote Text",
                "caption" to "Caption",
                "no spacing" to "No Spacing",
            ),
        )
    }
}
