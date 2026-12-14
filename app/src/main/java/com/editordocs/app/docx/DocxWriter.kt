package com.editordocs.app.docx

import org.jsoup.Jsoup
import org.jsoup.nodes.Element
import org.jsoup.nodes.Node
import org.jsoup.nodes.TextNode
import java.io.ByteArrayOutputStream
import java.io.OutputStream
import java.util.Locale
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

/**
 * Transformă HTML-ul din editor într-un fișier .docx care se deschide
 * în Microsoft Word, LibreOffice, Google Docs etc.
 */
object DocxWriter {

    private data class RunStyle(
        val bold: Boolean = false,
        val italic: Boolean = false,
        val underline: Boolean = false,
        val strike: Boolean = false,
        val sizePt: Double? = null,
        val color: String? = null,
        val background: String? = null,
    )

    private class ListInfo(val numId: Int, val level: Int)

    private class Builder {
        val body = StringBuilder()
        val numbering = mutableListOf<Boolean>() // pentru fiecare numId: true = buline, false = numerotată
        var bulletNumId: Int? = null

        fun newList(ordered: Boolean): Int {
            if (!ordered) {
                bulletNumId?.let { return it }
            }
            numbering.add(!ordered)
            val id = numbering.size
            if (!ordered) bulletNumId = id
            return id
        }
    }

    fun write(html: String, out: OutputStream) {
        val builder = Builder()
        val body = Jsoup.parse(html).body()
        processBlocks(body, builder, null)
        if (builder.body.isEmpty()) builder.body.append("<w:p/>")

        ZipOutputStream(out).use { zip ->
            fun put(name: String, content: String) {
                zip.putNextEntry(ZipEntry(name))
                zip.write(content.toByteArray(Charsets.UTF_8))
                zip.closeEntry()
            }
            put("[Content_Types].xml", CONTENT_TYPES)
            put("_rels/.rels", ROOT_RELS)
            put("word/_rels/document.xml.rels", DOCUMENT_RELS)
            put("word/styles.xml", STYLES)
            put("word/numbering.xml", numberingXml(builder.numbering))
            put("word/document.xml", DOCUMENT_START + builder.body + DOCUMENT_END)
        }
    }

    fun toBytes(html: String): ByteArray = ByteArrayOutputStream().also { write(html, it) }.toByteArray()

    // ---------- Blocuri (paragrafe, titluri, liste) ----------

    private fun processBlocks(container: Element, b: Builder, list: ListInfo?) {
        val loose = mutableListOf<Node>() // text care nu e într-un paragraf
        fun flushLoose() {
            if (loose.isNotEmpty()) {
                if (loose.any { !(it is TextNode && it.isBlank) }) {
                    paragraph(loose.toList(), b, align = null, heading = null, list = list)
                }
                loose.clear()
            }
        }
        for (node in container.childNodes()) {
            if (node !is Element) {
                loose.add(node); continue
            }
            when (val tag = node.tagName().lowercase(Locale.US)) {
                "p", "div", "h1", "h2", "h3", "h4", "h5", "h6", "blockquote", "pre" -> {
                    flushLoose()
                    if (node.children().any { it.tagName().lowercase(Locale.US) in BLOCK_TAGS }) {
                        processBlocks(node, b, list)
                    } else {
                        val heading = if (tag.length == 2 && tag[0] == 'h') tag[1].digitToInt() else null
                        paragraph(node.childNodes(), b, alignOf(node), heading, list)
                    }
                }
                "ul", "ol" -> {
                    flushLoose()
                    val level = if (list == null) 0 else (list.level + 1).coerceAtMost(8)
                    val numId = if (list != null && level > 0 && (tag == "ol") == !b.numbering[list.numId - 1]) {
                        list.numId
                    } else {
                        b.newList(ordered = tag == "ol")
                    }
                    val info = ListInfo(numId, level)
                    for (li in node.children()) {
                        if (li.tagName().lowercase(Locale.US) == "li") {
                            processListItem(li, b, info)
                        } else {
                            processBlocks(li, b, info)
                        }
                    }
                }
                "li" -> {
                    flushLoose()
                    processListItem(node, b, list ?: ListInfo(b.newList(false), 0))
                }
                "br" -> {
                    if (loose.isEmpty()) b.body.append("<w:p/>") else flushLoose()
                }
                "hr" -> {
                    flushLoose(); b.body.append("<w:p/>")
                }
                else -> loose.add(node)
            }
        }
        flushLoose()
    }

    private fun processListItem(li: Element, b: Builder, list: ListInfo) {
        val inline = mutableListOf<Node>()
        var wrote = false
        for (node in li.childNodes()) {
            val tag = (node as? Element)?.tagName()?.lowercase(Locale.US)
            if (tag == "ul" || tag == "ol") {
                if (inline.isNotEmpty() || !wrote) {
                    paragraph(inline.toList(), b, alignOf(li), null, list); inline.clear(); wrote = true
                }
                processBlocks(Element("div").appendChild(node.clone()), b, list)
            } else if (tag == "p" || tag == "div") {
                inline.addAll(node.childNodes())
            } else {
                inline.add(node)
            }
        }
        if (inline.isNotEmpty() || !wrote) paragraph(inline, b, alignOf(li), null, list)
    }

    private fun paragraph(nodes: List<Node>, b: Builder, align: String?, heading: Int?, list: ListInfo?) {
        val p = b.body
        p.append("<w:p>")
        val pPr = StringBuilder()
        if (heading != null) pPr.append("<w:pStyle w:val=\"Heading$heading\"/>")
        if (list != null) {
            pPr.append("<w:numPr><w:ilvl w:val=\"${list.level}\"/><w:numId w:val=\"${list.numId}\"/></w:numPr>")
        }
        if (align != null) pPr.append("<w:jc w:val=\"$align\"/>")
        if (pPr.isNotEmpty()) p.append("<w:pPr>").append(pPr).append("</w:pPr>")
        val base = if (heading != null) RunStyle(bold = true) else RunStyle()
        for (node in nodes) inline(node, base, p)
        p.append("</w:p>")
    }

    private fun alignOf(el: Element): String? {
        val css = parseCss(el.attr("style"))
        val value = css["text-align"] ?: el.attr("align").ifEmpty { null } ?: return null
        return when (value.lowercase(Locale.US)) {
            "center" -> "center"
            "right", "end" -> "right"
            "justify" -> "both"
            else -> null
        }
    }

    // ---------- Text în interiorul paragrafelor ----------

    private fun inline(node: Node, style: RunStyle, out: StringBuilder) {
        when (node) {
            is TextNode -> {
                val text = node.wholeText.replace('\n', ' ')
                if (text.isNotEmpty()) run(text, style, out)
            }
            is Element -> {
                val tag = node.tagName().lowercase(Locale.US)
                if (tag == "br") {
                    out.append("<w:r><w:br/></w:r>"); return
                }
                var s = when (tag) {
                    "b", "strong" -> style.copy(bold = true)
                    "i", "em", "cite" -> style.copy(italic = true)
                    "u", "ins" -> style.copy(underline = true)
                    "s", "strike", "del" -> style.copy(strike = true)
                    "font" -> node.attr("color").let { c ->
                        if (c.isNotEmpty()) style.copy(color = StyleMapping.cssColorToHex(c) ?: style.color) else style
                    }
                    else -> style
                }
                s = applyCss(s, parseCss(node.attr("style")))
                for (child in node.childNodes()) inline(child, s, out)
            }
        }
    }

    private fun applyCss(style: RunStyle, css: Map<String, String>): RunStyle {
        var s = style
        css["font-weight"]?.let { w ->
            s = s.copy(bold = w == "bold" || w == "bolder" || (w.toIntOrNull() ?: 400) >= 600)
        }
        css["font-style"]?.let { s = s.copy(italic = it == "italic" || it == "oblique") }
        (css["text-decoration"] ?: css["text-decoration-line"])?.let { d ->
            if (d.contains("underline")) s = s.copy(underline = true)
            if (d.contains("line-through")) s = s.copy(strike = true)
        }
        css["font-size"]?.let { StyleMapping.cssSizeToPt(it) }?.let { s = s.copy(sizePt = it) }
        css["color"]?.let { StyleMapping.cssColorToHex(it) }?.let { s = s.copy(color = it) }
        css["background-color"]?.let { s = s.copy(background = StyleMapping.cssColorToHex(it)) }
        return s
    }

    private fun run(text: String, s: RunStyle, out: StringBuilder) {
        out.append("<w:r>")
        val rPr = StringBuilder()
        if (s.bold) rPr.append("<w:b/>")
        if (s.italic) rPr.append("<w:i/>")
        if (s.strike) rPr.append("<w:strike/>")
        s.color?.let { rPr.append("<w:color w:val=\"$it\"/>") }
        s.sizePt?.let {
            val half = (it * 2).let { v -> Math.round(v) }.coerceIn(2, 3276)
            rPr.append("<w:sz w:val=\"$half\"/><w:szCs w:val=\"$half\"/>")
        }
        if (s.underline) rPr.append("<w:u w:val=\"single\"/>")
        s.background?.let { rPr.append("<w:shd w:val=\"clear\" w:color=\"auto\" w:fill=\"$it\"/>") }
        if (rPr.isNotEmpty()) out.append("<w:rPr>").append(rPr).append("</w:rPr>")
        out.append("<w:t xml:space=\"preserve\">").append(escapeXml(text)).append("</w:t>")
        out.append("</w:r>")
    }

    private fun parseCss(style: String): Map<String, String> =
        style.split(';').mapNotNull { decl ->
            val i = decl.indexOf(':')
            if (i <= 0) null
            else decl.substring(0, i).trim().lowercase(Locale.US) to decl.substring(i + 1).trim().lowercase(Locale.US)
        }.toMap()

    private fun escapeXml(s: String) = s
        .replace("&", "&amp;")
        .replace("<", "&lt;")
        .replace(">", "&gt;")
        .replace("\"", "&quot;")
        .filter { it == '\t' || it >= ' ' } // caractere de control nu sunt permise în XML

    private val BLOCK_TAGS = setOf("p", "div", "ul", "ol", "h1", "h2", "h3", "h4", "h5", "h6", "blockquote", "pre")

    // ---------- Părțile fixe ale fișierului .docx ----------

    private fun numberingXml(lists: List<Boolean>): String {
        val sb = StringBuilder()
        sb.append("""<?xml version="1.0" encoding="UTF-8" standalone="yes"?>""")
        sb.append("""<w:numbering xmlns:w="http://schemas.openxmlformats.org/wordprocessingml/2006/main">""")
        // abstractNum 0 = buline, abstractNum 1 = numere
        sb.append("""<w:abstractNum w:abstractNumId="0"><w:multiLevelType w:val="hybridMultilevel"/>""")
        val bullets = listOf("•", "◦", "▪")
        for (lvl in 0..8) {
            sb.append("""<w:lvl w:ilvl="$lvl"><w:start w:val="1"/><w:numFmt w:val="bullet"/>""")
            sb.append("""<w:lvlText w:val="${bullets[lvl % 3]}"/><w:lvlJc w:val="left"/>""")
            sb.append("""<w:pPr><w:ind w:left="${720 * (lvl + 1)}" w:hanging="360"/></w:pPr></w:lvl>""")
        }
        sb.append("</w:abstractNum>")
        sb.append("""<w:abstractNum w:abstractNumId="1"><w:multiLevelType w:val="hybridMultilevel"/>""")
        val formats = listOf("decimal", "lowerLetter", "lowerRoman")
        for (lvl in 0..8) {
            sb.append("""<w:lvl w:ilvl="$lvl"><w:start w:val="1"/><w:numFmt w:val="${formats[lvl % 3]}"/>""")
            sb.append("""<w:lvlText w:val="%${lvl + 1}."/><w:lvlJc w:val="left"/>""")
            sb.append("""<w:pPr><w:ind w:left="${720 * (lvl + 1)}" w:hanging="360"/></w:pPr></w:lvl>""")
        }
        sb.append("</w:abstractNum>")
        lists.forEachIndexed { index, isBullet ->
            val id = index + 1
            sb.append("""<w:num w:numId="$id"><w:abstractNumId w:val="${if (isBullet) 0 else 1}"/>""")
            if (!isBullet) {
                sb.append("""<w:lvlOverride w:ilvl="0"><w:startOverride w:val="1"/></w:lvlOverride>""")
            }
            sb.append("</w:num>")
        }
        sb.append("</w:numbering>")
        return sb.toString()
    }

    private const val CONTENT_TYPES = """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<Types xmlns="http://schemas.openxmlformats.org/package/2006/content-types">
<Default Extension="rels" ContentType="application/vnd.openxmlformats-package.relationships+xml"/>
<Default Extension="xml" ContentType="application/xml"/>
<Override PartName="/word/document.xml" ContentType="application/vnd.openxmlformats-officedocument.wordprocessingml.document.main+xml"/>
<Override PartName="/word/styles.xml" ContentType="application/vnd.openxmlformats-officedocument.wordprocessingml.styles+xml"/>
<Override PartName="/word/numbering.xml" ContentType="application/vnd.openxmlformats-officedocument.wordprocessingml.numbering+xml"/>
</Types>"""

    private const val ROOT_RELS = """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">
<Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/officeDocument" Target="word/document.xml"/>
</Relationships>"""

    private const val DOCUMENT_RELS = """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">
<Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/styles" Target="styles.xml"/>
<Relationship Id="rId2" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/numbering" Target="numbering.xml"/>
</Relationships>"""

    private val STYLES = buildString {
        append("""<?xml version="1.0" encoding="UTF-8" standalone="yes"?>""")
        append("""<w:styles xmlns:w="http://schemas.openxmlformats.org/wordprocessingml/2006/main">""")
        append("""<w:docDefaults><w:rPrDefault><w:rPr><w:rFonts w:ascii="Calibri" w:hAnsi="Calibri" w:eastAsia="Calibri" w:cs="Calibri"/>""")
        append("""<w:sz w:val="24"/><w:szCs w:val="24"/><w:lang w:val="ro-RO"/></w:rPr></w:rPrDefault>""")
        append("""<w:pPrDefault><w:pPr><w:spacing w:after="120" w:line="276" w:lineRule="auto"/></w:pPr></w:pPrDefault></w:docDefaults>""")
        append("""<w:style w:type="paragraph" w:default="1" w:styleId="Normal"><w:name w:val="Normal"/><w:qFormat/></w:style>""")
        val sizes = listOf(40, 32, 28, 26, 24, 24)
        for (i in 1..6) {
            append("""<w:style w:type="paragraph" w:styleId="Heading$i"><w:name w:val="heading $i"/>""")
            append("""<w:basedOn w:val="Normal"/><w:next w:val="Normal"/><w:qFormat/>""")
            append("""<w:pPr><w:keepNext/><w:spacing w:before="240" w:after="120"/><w:outlineLvl w:val="${i - 1}"/></w:pPr>""")
            append("""<w:rPr><w:b/><w:sz w:val="${sizes[i - 1]}"/><w:szCs w:val="${sizes[i - 1]}"/></w:rPr></w:style>""")
        }
        append("</w:styles>")
    }

    private const val DOCUMENT_START = """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<w:document xmlns:w="http://schemas.openxmlformats.org/wordprocessingml/2006/main" xmlns:r="http://schemas.openxmlformats.org/officeDocument/2006/relationships"><w:body>"""

    private const val DOCUMENT_END = """<w:sectPr><w:pgSz w:w="11906" w:h="16838"/><w:pgMar w:top="1440" w:right="1440" w:bottom="1440" w:left="1440" w:header="708" w:footer="708" w:gutter="0"/></w:sectPr></w:body></w:document>"""
}
