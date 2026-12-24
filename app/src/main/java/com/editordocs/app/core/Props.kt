package com.editordocs.app.core

import org.jsoup.nodes.Element

/** Cum arată un caracter: font, mărime, îngroșat etc. (valori finale, deja calculate). */
data class CharStyle(
    val font: String = "Times New Roman",
    /** Mărimea în jumătăți de punct (24 = 12pt), ca în Word. */
    val sizeHalfPt: Int = 24,
    val bold: Boolean = false,
    val italic: Boolean = false,
    val underline: Boolean = false,
    val strike: Boolean = false,
    /** Culoare "RRGGBB" sau null = automat (negru). */
    val color: String? = null,
    /** Culoare de evidențiere "RRGGBB" sau null. */
    val highlight: String? = null,
    val vertAlign: VertAlign = VertAlign.NONE,
    val caps: Boolean = false,
    val smallCaps: Boolean = false,
) {
    /** Aceleași proprietăți pe care le poate schimba editorul? */
    fun sameEditable(o: CharStyle) = FontKind.same(font, o.font) && sizeHalfPt == o.sizeHalfPt && bold == o.bold &&
        italic == o.italic && underline == o.underline && strike == o.strike && color == o.color &&
        highlight == o.highlight && vertAlign == o.vertAlign

    /** Ia proprietățile editabile de la [editable] și restul de aici. */
    fun withEditable(editable: CharStyle) = copy(
        // Editorul cunoaște doar familia fontului: dacă familia e aceeași, păstrăm numele original.
        font = if (FontKind.same(font, editable.font)) font else editable.font, sizeHalfPt = editable.sizeHalfPt, bold = editable.bold,
        italic = editable.italic, underline = editable.underline, strike = editable.strike,
        color = editable.color, highlight = editable.highlight, vertAlign = editable.vertAlign,
    )
}

enum class VertAlign { NONE, SUPER, SUB }

/** Proprietăți de caracter „parțiale”: null = nu sunt stabilite la acest nivel. */
data class RPr(
    val font: String? = null,
    val sizeHalfPt: Int? = null,
    val bold: Boolean? = null,
    val italic: Boolean? = null,
    val underline: Boolean? = null,
    val strike: Boolean? = null,
    val color: String? = null,
    val highlight: String? = null,
    val vertAlign: VertAlign? = null,
    val caps: Boolean? = null,
    val smallCaps: Boolean? = null,
    val hidden: Boolean? = null,
    val styleId: String? = null,
) {
    /** [top] peste acesta: ce e stabilit în [top] câștigă. */
    fun over(top: RPr?): RPr {
        if (top == null) return this
        return RPr(
            font = top.font ?: font,
            sizeHalfPt = top.sizeHalfPt ?: sizeHalfPt,
            bold = top.bold ?: bold,
            italic = top.italic ?: italic,
            underline = top.underline ?: underline,
            strike = top.strike ?: strike,
            color = top.color ?: color,
            highlight = top.highlight ?: highlight,
            vertAlign = top.vertAlign ?: vertAlign,
            caps = top.caps ?: caps,
            smallCaps = top.smallCaps ?: smallCaps,
            hidden = top.hidden ?: hidden,
            styleId = top.styleId ?: styleId,
        )
    }

    fun resolve(): CharStyle = CharStyle(
        font = font ?: "Times New Roman",
        sizeHalfPt = sizeHalfPt ?: 20,
        bold = bold ?: false,
        italic = italic ?: false,
        underline = underline ?: false,
        strike = strike ?: false,
        color = color?.takeIf { it != AUTO },
        highlight = highlight?.takeIf { it != NO_HIGHLIGHT },
        vertAlign = vertAlign ?: VertAlign.NONE,
        caps = caps ?: false,
        smallCaps = smallCaps ?: false,
    )

    companion object {
        const val AUTO = "auto"

        /** Citește un element w:rPr. Fonturile din temă sunt rezolvate cu [themeFonts]. */
        fun parse(rPr: Element?, themeFonts: ThemeFonts): RPr {
            if (rPr == null) return RPr()
            val fonts = rPr.child("w:rFonts")
            val font = fonts?.let {
                it.attr("w:ascii").ifEmpty { null }
                    ?: it.attr("w:hAnsi").ifEmpty { null }
                    ?: themeFonts.resolve(it.attr("w:asciiTheme").ifEmpty { it.attr("w:hAnsiTheme") })
            }
            val u = rPr.child("w:u")?.attr("w:val")
            val color = rPr.child("w:color")?.attr("w:val")?.let { v ->
                if (v == AUTO) AUTO else v.takeIf { isHex(it) }?.uppercase()
            }
            val highlight = rPr.child("w:highlight")?.attr("w:val")?.let { if (it == "none") NO_HIGHLIGHT else HIGHLIGHT_COLORS[it] }
                ?: rPr.child("w:shd")?.let { shd ->
                    val fill = shd.attr("w:fill")
                    if (isHex(fill) && shd.attr("w:val") != "nil") fill.uppercase() else null
                }
            val vert = when (rPr.child("w:vertAlign")?.attr("w:val")) {
                "superscript" -> VertAlign.SUPER
                "subscript" -> VertAlign.SUB
                "baseline" -> VertAlign.NONE
                else -> null
            }
            return RPr(
                font = font,
                sizeHalfPt = rPr.child("w:sz")?.intAttr("w:val"),
                bold = rPr.toggle("w:b"),
                italic = rPr.toggle("w:i"),
                underline = if (rPr.child("w:u") != null) u != "none" else null,
                strike = rPr.toggle("w:strike") ?: rPr.toggle("w:dstrike"),
                color = color,
                highlight = highlight,
                vertAlign = vert,
                caps = rPr.toggle("w:caps"),
                smallCaps = rPr.toggle("w:smallCaps"),
                hidden = rPr.toggle("w:vanish"),
                styleId = rPr.child("w:rStyle")?.attr("w:val"),
            )
        }

        /** Valoare specială: „fără evidențiere” stabilit explicit. */
        const val NO_HIGHLIGHT = "NONE"

        val HIGHLIGHT_COLORS = mapOf(
            "yellow" to "FFFF00", "green" to "00FF00", "cyan" to "00FFFF", "magenta" to "FF00FF",
            "blue" to "0000FF", "red" to "FF0000", "darkBlue" to "000080", "darkCyan" to "008080",
            "darkGreen" to "008000", "darkMagenta" to "800080", "darkRed" to "800000",
            "darkYellow" to "808000", "darkGray" to "808080", "lightGray" to "C0C0C0",
            "black" to "000000", "white" to "FFFFFF",
        )

        fun isHex(v: String) = v.length == 6 && v.all { it.isDigit() || it.lowercaseChar() in 'a'..'f' }
    }
}

/** Un tabulator ales în document: locul (în twips, de la marginea textului), felul și cu ce e umplut golul. */
data class TabStop(
    val pos: Int,
    /** left, center, right, decimal */
    val kind: String = "left",
    /** Semnul repetat până la următorul text (ex. punctele din cuprins) sau null. */
    val leader: Char? = null,
) {
    companion object {
        /** Tabulatorii din w:tabs; null = tabulatorul din stil de la acel loc e scos. */
        fun parse(tabs: Element?): Map<Int, TabStop?>? = tabs?.childrenNamed("w:tab")?.mapNotNull { t ->
            val pos = t.intAttr("w:pos") ?: return@mapNotNull null
            when (val kind = t.attr("w:val")) {
                "clear" -> pos to null
                "bar" -> null // o linie verticală, nu un tabulator
                else -> pos to TabStop(
                    pos,
                    when (kind) { "center", "decimal" -> kind; "right", "end" -> "right"; else -> "left" },
                    when (t.attr("w:leader")) { "dot" -> '.'; "hyphen" -> '-'; "underscore", "heavy" -> '_'; "middleDot" -> '·'; else -> null },
                )
            }
        }?.toMap()
    }
}

/** Formatarea unui paragraf (valori finale). Distanțele sunt în twips (1/20 dintr-un punct). */
data class ParaFormat(
    val styleId: String? = null,
    /** left, center, right, both */
    val align: String = "left",
    val indLeft: Int = 0,
    val indRight: Int = 0,
    /** Pozitiv = retragere prima linie, negativ = agățare (hanging). */
    val firstLine: Int = 0,
    val spaceBefore: Int = 0,
    val spaceAfter: Int = 0,
    /** Pentru lineRule "auto": 240 = un rând. Altfel, înălțimea în twips. */
    val line: Int = 240,
    val lineRule: String = "auto",
    val contextualSpacing: Boolean = false,
    val keepNext: Boolean = false,
    /** Fără un singur rând de paragraf rămas la capătul paginii sau dus pe următoarea (în Word e pornit de la sine). */
    val widowControl: Boolean = true,
    val pageBreakBefore: Boolean = false,
    val numId: String? = null,
    val ilvl: Int = 0,
    val outlineLevel: Int? = null,
    val shading: String? = null,
    /** Tabulatorii aleși în document, în ordine; după ei vin cei obișnuiți, la distanțe egale. */
    val tabs: List<TabStop> = emptyList(),
)

/** Proprietăți de paragraf „parțiale”. */
data class PPr(
    val align: String? = null,
    val indLeft: Int? = null,
    val indRight: Int? = null,
    val firstLine: Int? = null,
    val spaceBefore: Int? = null,
    val spaceAfter: Int? = null,
    val line: Int? = null,
    val lineRule: String? = null,
    val contextualSpacing: Boolean? = null,
    val keepNext: Boolean? = null,
    val widowControl: Boolean? = null,
    val pageBreakBefore: Boolean? = null,
    val numId: String? = null,
    val ilvl: Int? = null,
    val outlineLevel: Int? = null,
    val shading: String? = null,
    /** Vezi [TabStop.parse]. */
    val tabs: Map<Int, TabStop?>? = null,
) {
    fun over(top: PPr?): PPr {
        if (top == null) return this
        return PPr(
            align = top.align ?: align,
            indLeft = top.indLeft ?: indLeft,
            indRight = top.indRight ?: indRight,
            firstLine = top.firstLine ?: firstLine,
            spaceBefore = top.spaceBefore ?: spaceBefore,
            spaceAfter = top.spaceAfter ?: spaceAfter,
            line = top.line ?: line,
            lineRule = top.lineRule ?: lineRule,
            contextualSpacing = top.contextualSpacing ?: contextualSpacing,
            keepNext = top.keepNext ?: keepNext,
            widowControl = top.widowControl ?: widowControl,
            pageBreakBefore = top.pageBreakBefore ?: pageBreakBefore,
            numId = top.numId ?: numId,
            ilvl = top.ilvl ?: ilvl,
            outlineLevel = top.outlineLevel ?: outlineLevel,
            shading = top.shading ?: shading,
            tabs = if (tabs == null || top.tabs == null) top.tabs ?: tabs else tabs + top.tabs,
        )
    }

    fun resolve(styleId: String?): ParaFormat = ParaFormat(
        styleId = styleId,
        align = align ?: "left",
        indLeft = indLeft ?: 0,
        indRight = indRight ?: 0,
        firstLine = firstLine ?: 0,
        spaceBefore = spaceBefore ?: 0,
        spaceAfter = spaceAfter ?: 0,
        line = line ?: 240,
        lineRule = lineRule ?: "auto",
        contextualSpacing = contextualSpacing ?: false,
        keepNext = keepNext ?: false,
        widowControl = widowControl ?: true,
        pageBreakBefore = pageBreakBefore ?: false,
        numId = numId?.takeIf { it != "0" },
        ilvl = ilvl ?: 0,
        outlineLevel = outlineLevel,
        shading = shading,
        tabs = tabs?.values?.filterNotNull()?.sortedBy { it.pos }.orEmpty(),
    )

    companion object {
        fun parse(pPr: Element?): PPr {
            if (pPr == null) return PPr()
            val ind = pPr.child("w:ind")
            val spacing = pPr.child("w:spacing")
            val numPr = pPr.child("w:numPr")
            val firstLine = ind?.let {
                it.intAttr("w:hanging")?.let { h -> -h } ?: it.intAttr("w:firstLine")
            }
            val align = pPr.child("w:jc")?.attr("w:val")?.let {
                when (it) {
                    "center" -> "center"
                    "right", "end" -> "right"
                    "both", "distribute", "lowKashida", "mediumKashida", "highKashida", "thaiDistribute" -> "both"
                    else -> "left"
                }
            }
            return PPr(
                align = align,
                indLeft = ind?.let { it.intAttr("w:left") ?: it.intAttr("w:start") },
                indRight = ind?.let { it.intAttr("w:right") ?: it.intAttr("w:end") },
                firstLine = firstLine,
                spaceBefore = spacing?.intAttr("w:before"),
                spaceAfter = spacing?.intAttr("w:after"),
                line = spacing?.intAttr("w:line"),
                lineRule = spacing?.attr("w:lineRule")?.ifEmpty { null } ?: spacing?.intAttr("w:line")?.let { "auto" },
                contextualSpacing = pPr.toggle("w:contextualSpacing"),
                keepNext = pPr.toggle("w:keepNext"),
                widowControl = pPr.toggle("w:widowControl"),
                pageBreakBefore = pPr.toggle("w:pageBreakBefore"),
                numId = numPr?.child("w:numId")?.attr("w:val"),
                ilvl = numPr?.child("w:ilvl")?.intAttr("w:val"),
                outlineLevel = pPr.child("w:outlineLvl")?.intAttr("w:val"),
                shading = pPr.child("w:shd")?.attr("w:fill")?.takeIf { RPr.isHex(it) }?.uppercase(),
                tabs = TabStop.parse(pPr.child("w:tabs")),
            )
        }
    }
}

/** Fonturile temei documentului (pentru „minorHAnsi”, „majorHAnsi” etc.). */
class ThemeFonts(private val major: String?, private val minor: String?) {
    fun resolve(themeRef: String): String? = when {
        themeRef.isEmpty() -> null
        themeRef.startsWith("major") -> major
        themeRef.startsWith("minor") -> minor
        else -> null
    }

    companion object {
        fun parse(themeXml: String?): ThemeFonts {
            if (themeXml == null) return ThemeFonts(null, null)
            val doc = Xml.parse(themeXml)
            fun latin(tag: String) = doc.getElementsByTag(tag).first()
                ?.children()?.firstOrNull { it.tagName() == "a:latin" }?.attr("typeface")?.ifEmpty { null }
            return ThemeFonts(latin("a:majorFont"), latin("a:minorFont"))
        }
    }
}
