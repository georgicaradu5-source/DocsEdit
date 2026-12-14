package com.editordocs.app.docx

import org.jsoup.Jsoup
import org.jsoup.nodes.Element
import org.jsoup.parser.Parser
import java.io.File
import java.util.zip.ZipFile

/**
 * Citește un fișier .docx și îl transformă în HTML simplu,
 * pe care editorul îl poate afișa.
 *
 * Ce se păstrează: paragrafe, titluri, aliniere, liste, bold, italic,
 * subliniat, tăiat, mărime font, culoare text și culoare de fundal.
 * Tabelele devin rânduri de text, iar imaginile nu sunt încă afișate.
 */
object DocxReader {

    /**
     * Citim fișierul prin „cuprinsul” arhivei (ZipFile), nu pas cu pas (ZipInputStream):
     * unele programe salvează .docx-uri pe care citirea pas cu pas nu le acceptă.
     */
    fun readHtml(file: File): String {
        val parts = mutableMapOf<String, String>()
        val wanted = listOf("word/document.xml", "word/numbering.xml", "word/styles.xml")
        ZipFile(file).use { zip ->
            for (name in wanted) {
                val entry = zip.getEntry(name) ?: continue
                parts[name] = zip.getInputStream(entry).use { it.readBytes() }.toString(Charsets.UTF_8)
            }
        }
        val documentXml = parts["word/document.xml"]
            ?: throw IllegalArgumentException("Fișierul nu este un document DOCX valid.")

        val numbering = parseNumbering(parts["word/numbering.xml"])
        val headingStyles = parseHeadingStyles(parts["word/styles.xml"])
        val styleAlignments = parseStyleAlignments(parts["word/styles.xml"])

        val doc = Jsoup.parse(documentXml, "", Parser.xmlParser())
        val body = doc.getElementsByTag("w:body").first() ?: return "<p></p>"

        val out = StringBuilder()
        val ctx = Context(numbering, headingStyles, styleAlignments, out)
        processBlocks(body.children(), ctx)
        ctx.closeList()
        return if (out.isEmpty()) "<p></p>" else out.toString()
    }

    private class Context(
        val numbering: Map<String, Map<String, Boolean>>,
        val headingStyles: Map<String, Int>,
        val styleAlignments: Map<String, String>,
        val out: StringBuilder,
    ) {
        var openList: String? = null

        fun closeList() {
            openList?.let { out.append("</").append(it).append(">") }
            openList = null
        }
    }

    private fun processBlocks(elements: List<Element>, ctx: Context) {
        for (el in elements) {
            when (el.tagName()) {
                "w:p" -> processParagraph(el, ctx)
                "w:tbl" -> {
                    ctx.closeList()
                    for (row in el.getElementsByTag("w:tr")) {
                        val cells = row.children().filter { it.tagName() == "w:tc" }.map { cell ->
                            cell.getElementsByTag("w:p").joinToString(" ") { runsToHtml(it) }
                        }
                        ctx.out.append("<p>").append(cells.joinToString(" | ")).append("</p>")
                    }
                }
                "w:sdt" -> el.child("w:sdtContent")?.let { processBlocks(it.children(), ctx) }
                "w:customXml", "w:ins" -> processBlocks(el.children(), ctx)
            }
        }
    }

    private fun processParagraph(p: Element, ctx: Context) {
        val pPr = p.child("w:pPr")
        val inner = runsToHtml(p)

        // Aliniere: cea scrisă direct pe paragraf, altfel cea din stilul paragrafului.
        // O scriem mereu (și „left”), altfel editorul copiază alinierea paragrafului anterior.
        val styleId = pPr?.child("w:pStyle")?.attr("w:val")
        val jc = pPr?.child("w:jc")?.attr("w:val")
            ?: ctx.styleAlignments[styleId ?: ""]
            ?: ctx.styleAlignments[""]
        val styleAttr = " style=\"text-align: ${cssAlign(jc)};\""

        // Liste
        val numPr = pPr?.child("w:numPr")
        val numId = numPr?.child("w:numId")?.attr("w:val")
        if (numId != null && numId != "0") {
            val level = numPr.child("w:ilvl")?.attr("w:val") ?: "0"
            val isBullet = ctx.numbering[numId]?.get(level) ?: true
            val tag = if (isBullet) "ul" else "ol"
            if (ctx.openList != tag) {
                ctx.closeList()
                ctx.out.append("<").append(tag).append(">")
                ctx.openList = tag
            }
            ctx.out.append("<li").append(styleAttr).append(">").append(inner).append("</li>")
            return
        }
        ctx.closeList()

        // Titluri
        val headingLevel = styleId?.let { ctx.headingStyles[it] ?: guessHeadingLevel(it) }
        val tag = if (headingLevel != null) "h${headingLevel.coerceIn(1, 6)}" else "p"

        ctx.out.append("<").append(tag).append(styleAttr).append(">")
            .append(inner)
            .append("</").append(tag).append(">")
    }

    /** Transformă textul (run-urile) unui paragraf în HTML. */
    private fun runsToHtml(container: Element): String {
        val sb = StringBuilder()
        fun walk(el: Element) {
            for (child in el.children()) {
                when (child.tagName()) {
                    "w:r" -> sb.append(runToHtml(child))
                    "w:hyperlink", "w:ins", "w:smartTag", "w:sdt", "w:sdtContent",
                    "w:fldSimple", "w:customXml", "w:bdo", "w:dir" -> walk(child)
                    // "w:del" = text șters (cu urmărire modificări) -> îl ignorăm
                }
            }
        }
        walk(container)
        return sb.toString()
    }

    private fun runToHtml(run: Element): String {
        val text = StringBuilder()
        for (child in run.children()) {
            when (child.tagName()) {
                "w:t" -> text.append(escapeHtml(child.wholeText()))
                "w:tab" -> text.append("&nbsp;&nbsp;&nbsp;&nbsp;")
                "w:br", "w:cr" -> text.append("<br>")
                "w:noBreakHyphen" -> text.append("-")
            }
        }
        if (text.isEmpty()) return ""

        val rPr = run.child("w:rPr")
        var html = text.toString()
        if (rPr != null) {
            val styles = mutableListOf<String>()
            rPr.child("w:sz")?.attr("w:val")?.toIntOrNull()?.let { halfPoints ->
                val px = halfPoints / 2.0 / StyleMapping.PT_PER_PX
                styles.add("font-size: ${"%.1f".format(java.util.Locale.US, px)}px")
            }
            rPr.child("w:color")?.attr("w:val")?.takeIf { isHex(it) }?.let {
                styles.add("color: #$it")
            }
            val background = rPr.child("w:highlight")?.attr("w:val")?.let { StyleMapping.highlightToHex(it) }
                ?: rPr.child("w:shd")?.attr("w:fill")?.takeIf { isHex(it) }
            background?.let { styles.add("background-color: #$it") }

            if (isOn(rPr.child("w:strike")) || isOn(rPr.child("w:dstrike"))) html = "<s>$html</s>"
            val u = rPr.child("w:u")?.attr("w:val")
            if (rPr.child("w:u") != null && u != "none") html = "<u>$html</u>"
            if (isOn(rPr.child("w:i"))) html = "<i>$html</i>"
            if (isOn(rPr.child("w:b"))) html = "<b>$html</b>"
            if (styles.isNotEmpty()) html = "<span style=\"${styles.joinToString("; ")};\">$html</span>"
        }
        return html
    }

    private fun cssAlign(jc: String?): String = when (jc) {
        "center" -> "center"
        "right", "end" -> "right"
        "both", "distribute" -> "justify"
        else -> "left"
    }

    /**
     * styleId -> aliniere (valoarea w:jc), urmărind și stilurile de bază (basedOn).
     * Cheia "" ține alinierea stilului implicit al documentului.
     */
    private fun parseStyleAlignments(xml: String?): Map<String, String> {
        if (xml == null) return emptyMap()
        val doc = Jsoup.parse(xml, "", Parser.xmlParser())
        val own = mutableMapOf<String, String>()
        val basedOn = mutableMapOf<String, String>()
        var defaultId: String? = null
        for (style in doc.getElementsByTag("w:style")) {
            if (style.attr("w:type") != "paragraph") continue
            val id = style.attr("w:styleId")
            if (style.attr("w:default") == "1") defaultId = id
            style.child("w:pPr")?.child("w:jc")?.attr("w:val")?.let { own[id] = it }
            style.child("w:basedOn")?.attr("w:val")?.let { basedOn[id] = it }
        }
        val result = mutableMapOf<String, String>()
        for (id in own.keys + basedOn.keys) {
            var current: String = id
            for (step in 0 until 20) {
                val found = own[current]
                if (found != null) {
                    result[id] = found
                    break
                }
                current = basedOn[current] ?: break
            }
        }
        defaultId?.let { d -> result[d]?.let { result[""] = it } }
        return result
    }

    private fun isOn(el: Element?): Boolean {
        if (el == null) return false
        val v = el.attr("w:val")
        return v.isEmpty() || (v != "0" && v != "false" && v != "off")
    }

    private fun isHex(v: String) = v.length == 6 && v.all { it.isDigit() || it.lowercaseChar() in 'a'..'f' }

    private fun guessHeadingLevel(styleId: String): Int? {
        val match = Regex("(?i)^(heading|titlu|berschrift|titre|t[ií]tulo)\\s*(\\d)$").find(styleId)
        if (match != null) return match.groupValues[2].toInt()
        if (styleId.equals("Title", ignoreCase = true)) return 1
        return null
    }

    /** numId -> (nivel -> este listă cu buline?) */
    private fun parseNumbering(xml: String?): Map<String, Map<String, Boolean>> {
        if (xml == null) return emptyMap()
        val doc = Jsoup.parse(xml, "", Parser.xmlParser())
        val abstract = mutableMapOf<String, Map<String, Boolean>>()
        for (an in doc.getElementsByTag("w:abstractNum")) {
            val levels = mutableMapOf<String, Boolean>()
            for (lvl in an.getElementsByTag("w:lvl")) {
                val fmt = lvl.child("w:numFmt")?.attr("w:val")
                levels[lvl.attr("w:ilvl")] = fmt == null || fmt == "bullet" || fmt == "none"
            }
            abstract[an.attr("w:abstractNumId")] = levels
        }
        val result = mutableMapOf<String, Map<String, Boolean>>()
        for (num in doc.getElementsByTag("w:num")) {
            val absId = num.child("w:abstractNumId")?.attr("w:val") ?: continue
            abstract[absId]?.let { result[num.attr("w:numId")] = it }
        }
        return result
    }

    /** styleId -> nivel titlu (1..6), citit din styles.xml */
    private fun parseHeadingStyles(xml: String?): Map<String, Int> {
        if (xml == null) return emptyMap()
        val doc = Jsoup.parse(xml, "", Parser.xmlParser())
        val result = mutableMapOf<String, Int>()
        for (style in doc.getElementsByTag("w:style")) {
            if (style.attr("w:type") != "paragraph") continue
            val id = style.attr("w:styleId")
            val name = style.child("w:name")?.attr("w:val")?.lowercase() ?: ""
            val fromName = Regex("^heading (\\d)$").find(name)?.groupValues?.get(1)?.toInt()
                ?: if (name == "title") 1 else null
            val outline = style.child("w:pPr")?.child("w:outlineLvl")?.attr("w:val")?.toIntOrNull()
            val level = fromName ?: outline?.let { it + 1 }
            if (level != null && level in 1..6) result[id] = level
        }
        return result
    }

    private fun escapeHtml(s: String): String = s
        .replace("&", "&amp;")
        .replace("<", "&lt;")
        .replace(">", "&gt;")
        .replace("  ", " &nbsp;")

    private fun Element.child(tag: String): Element? = children().firstOrNull { it.tagName() == tag }
}
