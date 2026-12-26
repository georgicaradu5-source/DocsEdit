package com.editordocs.app.core

import org.jsoup.nodes.Document
import org.jsoup.nodes.Element
import java.io.File
import java.io.OutputStream

/**
 * Un document Word deschis pentru editare.
 *
 * Principiul de bază: păstrăm fișierul original exact cum e și rescriem doar paragrafele
 * pe care le modifici. Tot ce nu înțelege aplicația (note de subsol, câmpuri, comentarii,
 * antete/subsoluri, imagini, setări) rămâne neatins.
 */
/** Porțiuni marcate printr-un început și un sfârșit, cu text obișnuit între ele. */
private val markerStart = setOf("w:bookmarkStart", "w:commentRangeStart", "w:permStart", "w:moveToRangeStart", "w:moveFromRangeStart")
private val markerEnd = setOf("w:bookmarkEnd", "w:commentRangeEnd", "w:permEnd", "w:moveToRangeEnd", "w:moveFromRangeEnd")

/** Semnele modificărilor urmărite. */
private val TRACKED = listOf("w:ins", "w:del", "w:moveFrom", "w:moveTo", "w:rPrChange", "w:pPrChange")

/** Ce a dispărut fără să se vadă la ultima operație, ca aplicația să-i spună omului. [entry] = operația, pentru „Anulează”. */
class EditNotice(
    /** Comentarii rămase în document, dar fără textul la care se refereau. */
    val commentsWithoutText: Int,
    /** Câmpuri (ex. trimiteri, numere de pagină) șterse cu totul. */
    val fieldsRemoved: Int,
    val entry: History.Entry?,
)

class DocxDocument private constructor(val pkg: DocxPackage) {

    val documentPath = pkg.mainDocumentPath()
    val document: Document = Xml.parse(pkg.text(documentPath) ?: throw InvalidDocxException("Lipsește conținutul documentului."))
    private val themeFonts = ThemeFonts.parse(pkg.relatedPart(documentPath, "/theme")?.let { pkg.text(it) })

    private var stylesPath = pkg.relatedPart(documentPath, "/styles")
    private val stylesDoc: Document? = stylesPath?.let { pkg.text(it) }?.let { Xml.parse(it) }
    val styles = Styles(stylesDoc, themeFonts)

    private var numberingPath = pkg.relatedPart(documentPath, "/numbering")
    val numbering = Numbering(numberingPath?.let { pkg.text(it) }?.let { Xml.parse(it) }, styles)

    private var footnotesPath = pkg.relatedPart(documentPath, "/footnotes")
    private var footnotesDoc: Document? = footnotesPath?.let { pkg.text(it) }?.let { Xml.parse(it) }

    val body: Container
    /** Notele de subsol, în ordinea în care apar în text. */
    val footnotes = ArrayList<Container>()
    /**
     * Toate notele văzute în text de la deschidere, după id. O notă a cărei trimitere ai șters-o nu se mai arată și nu ajunge
     * în fișier, dar rămâne aici cu tot ce ai scris în ea, ca „Anulează” și „Refă” s-o poată aduce înapoi.
     */
    private val notes = HashMap<String, Container>()
    /** id notă -> număr afișat */
    var footnoteNumbers: Map<String, Int> = emptyMap()
        private set

    private var stylesModified = false
    private var numberingModified = false
    private var footnotesModified = false

    /** Crește la fiecare modificare a documentului. */
    var revision = 0
        private set

    /** Revizia salvată ultima dată (pentru a ști dacă există modificări nesalvate). */
    var savedRevision = 0

    val hasUnsavedChanges get() = revision != savedRevision

    /** Câte din [revision] sunt schimbări doar în detaliile fișierului. */
    private var detailsRevision = 0

    val history = History()

    private var labels: Map<ParagraphBlock, String> = emptyMap()

    init {
        val bodyEl = document.getElementsByTag("w:body").first() ?: throw InvalidDocxException("Documentul nu are conținut.")
        footnoteNumbers = scanFootnoteNumbersFromXml()
        body = buildContainer(bodyEl, ContainerKind.BODY, null)
        loadFootnotes()
        refreshLabels()
    }

    // =====================================================================
    // Citire
    // =====================================================================

    private fun scanFootnoteNumbersFromXml(): Map<String, Int> {
        val map = LinkedHashMap<String, Int>()
        var n = 0
        for (ref in document.getElementsByTag("w:footnoteReference")) {
            if (ref.attr("w:customMarkFollows") == "1") continue
            val id = ref.attr("w:id")
            if (id !in map) map[id] = ++n
        }
        return map
    }

    private fun buildContainer(el: Element, kind: ContainerKind, noteId: String?): Container {
        val c = Container(el, kind, noteId)
        fillBlocks(el, c)
        return c
    }

    private fun fillBlocks(parent: Element, c: Container) {
        for (child in parent.children()) {
            when (child.tagName()) {
                "w:p" -> addBlock(c, ParagraphBlock(child, parseContent(child, c.noteId)))
                "w:tbl" -> addBlock(c, buildTable(child, c.noteId))
                "w:sdt" -> child.child("w:sdtContent")?.let { fillBlocks(it, c) }
                "w:customXml" -> fillBlocks(child, c)
            }
        }
    }

    private fun addBlock(c: Container, b: Block) {
        b.container = c
        c.blocks.add(b)
    }

    private fun buildTable(tbl: Element, noteId: String?): TableBlock {
        val widths = tbl.child("w:tblGrid")?.childrenNamed("w:gridCol")?.map { it.intAttr("w:w") ?: 0 } ?: emptyList()
        val rows = ArrayList<TableRow>()
        for (tr in tbl.childrenNamed("w:tr")) {
            val header = tr.child("w:trPr")?.child("w:tblHeader") != null
            val cells = ArrayList<TableCell>()
            for (tc in tr.childrenNamed("w:tc")) {
                val tcPr = tc.child("w:tcPr")
                val vMerge = tcPr?.child("w:vMerge")?.let { it.attr("w:val").ifEmpty { "continue" } }
                cells.add(
                    TableCell(
                        el = tc,
                        content = buildContainer(tc, ContainerKind.CELL, noteId),
                        gridSpan = tcPr?.child("w:gridSpan")?.intAttr("w:val") ?: 1,
                        vMerge = vMerge,
                        shading = tcPr?.child("w:shd")?.attr("w:fill")?.takeIf { RPr.isHex(it) }?.uppercase(),
                    )
                )
            }
            rows.add(TableRow(tr, cells, header))
        }
        return TableBlock(tbl, rows, widths)
    }

    private fun loadFootnotes() {
        footnotes.clear()
        val byId = noteElements(footnotesDoc).associateBy { it.attr("w:id") }
        for ((id, _) in footnoteNumbers.entries.sortedBy { it.value }) {
            val c = notes[id] ?: byId[id]?.let { buildContainer(it, ContainerKind.FOOTNOTE, id) } ?: continue
            notes[id] = c
            footnotes.add(c)
        }
    }

    /** Notele scrise de om (fără liniile despărțitoare, care sunt tot „note” pentru Word). */
    private fun noteElements(doc: Document?): List<Element> =
        doc?.getElementsByTag("w:footnote").orEmpty().filter { fn -> fn.attr("w:type").let { it.isEmpty() || it == "normal" } }

    private fun paragraphStyleId(p: Element): String? = p.child("w:pPr")?.child("w:pStyle")?.attr("w:val")

    private fun fieldKind(e: Element): MarkKind? = when (e.tagName()) {
        "w:fldChar" -> when (e.attr("w:fldCharType")) {
            "begin" -> MarkKind.FIELD_BEGIN
            "separate" -> MarkKind.FIELD_SEPARATE
            else -> MarkKind.FIELD_END
        }
        "w:instrText", "w:delInstrText" -> MarkKind.FIELD_CODE
        else -> null
    }

    /**
     * Comentariile, după id (răspunsurile sunt în comentariul lor). Partea din fișier doar se citește, nu se rescrie niciodată;
     * dacă e stricată, documentul se deschide fără ele.
     */
    val comments: Map<String, Comment> by lazy {
        fun read(type: String) = try {
            pkg.relatedPart(documentPath, type)?.let { pkg.text(it) }?.let { Xml.parse(it) }
        } catch (_: Exception) {
            null
        }
        Comments.read(read("/comments"), read("/commentsExtended"))
    }

    /** Pe ce text stă fiecare comentariu acum. */
    fun commentSpots(): Map<ParagraphBlock, List<CommentSpot>> =
        if (comments.isEmpty()) emptyMap() else Comments.spots(listOf(body) + footnotes, comments.keys)

    /** Detaliile fișierului: titlu, autor, date, companie, proprietăți proprii… */
    fun properties(): List<DocProp> = DocProps.read(pkg)

    /**
     * Schimbă detalii ale fișierului (cheia -> valoarea, scrisă ca în fișier). În rest aplicația nu le atinge niciodată,
     * deci rămân cum le-ai salvat. Întoarce false dacă nu s-a schimbat nimic.
     */
    fun setProperties(changes: Map<String, String>): Boolean {
        val before = DocProps.write(pkg, changes)
        if (before.isEmpty()) return false
        val after = before.keys.associateWith { pkg.bytes(it)!! }
        fun changed() {
            revision++
            detailsRevision++
        }
        fun restore(parts: Map<String, ByteArray>) {
            for ((name, bytes) in parts) pkg.put(name, bytes)
            changed()
        }
        history.record(History.Entry(undo = { restore(before) }, redo = { restore(after) }, focus = { null }))
        changed()
        return true
    }

    /** Câte comentarii are documentul, cu tot cu răspunsuri. */
    fun commentCount(): Int = listOfNotNull(document, footnotesDoc)
        .flatMapTo(HashSet()) { d -> d.getElementsByTag("w:commentReference").map { it.attr("w:id") } }.size

    /** Are modificări urmărite („Track changes”) neacceptate? */
    fun hasTrackedChanges(): Boolean = listOfNotNull(document, footnotesDoc)
        .any { d -> TRACKED.any { d.getElementsByTag(it).isNotEmpty() } }

    /** „w:commentRangeStart” și „w:commentRangeEnd” cu același id fac o pereche; la fel celelalte feluri. */
    private fun markerKey(e: Element): String {
        val family = e.tagName().removePrefix("w:").removeSuffix("Start").removeSuffix("End").removeSuffix("Range")
        return if (family == "comment") Mark.commentKey(e.attr("w:id")) else "$family:${e.attr("w:id")}"
    }

    /** Citește textul și formatarea unui paragraf. [noteId] = id-ul notei, dacă paragraful e într-o notă. */
    fun parseContent(p: Element, noteId: String?): ParaContent {
        val pStyle = paragraphStyleId(p)
        val text = StringBuilder()
        val info = ArrayList<CharInfo>()
        val marks = ArrayList<Mark>()

        fun addMark(kind: MarkKind, element: Element, wraps: List<Element>, key: String? = null) {
            marks.add(Mark(text.length, kind, listOf(element), wraps, key))
        }

        fun add(s: String, ci: CharInfo) {
            text.append(s)
            repeat(s.length) { info.add(ci) }
        }

        fun runShell(r: Element): Element {
            val shell = Xml.el("w:r")
            r.attributes().forEach { shell.set(it.key, it.value) }
            r.child("w:rPr")?.let { shell.appendChild(it.clone()) }
            return shell
        }

        fun addAtom(display: String, atom: Atom, style: CharStyle, src: SrcRun?, wraps: List<Element>) {
            add(display, CharInfo(style, src, wraps, atom))
        }

        fun run(r: Element, wraps: List<Element>) {
            val rPrEl = r.child("w:rPr")
            val direct = styles.parseRPr(rPrEl)
            val full = styles.runStyle(pStyle, direct)
            val eff = full.resolve()
            val src = SrcRun(r, rPrEl, eff)
            if (full.hidden == true) {
                val fields = r.children().filter { it.tagName() == "w:fldChar" || it.tagName() == "w:instrText" }
                addMark(fields.singleOrNull()?.let { fieldKind(it) } ?: MarkKind.POINT, r.clone(), wraps)
                return
            }
            val plain = CharInfo(eff, src, wraps, null)
            val pending = StringBuilder()
            fun flush() {
                if (pending.isNotEmpty()) {
                    add(pending.toString(), plain); pending.setLength(0)
                }
            }
            for (c in r.children()) {
                when (c.tagName()) {
                    "w:rPr" -> {}
                    "w:t" -> pending.append(c.wholeText().replace("\r", ""))
                    "w:tab", "w:ptab" -> pending.append('\t')
                    "w:br", "w:cr" -> {
                        val type = c.attr("w:type")
                        if (type == "page" || type == "column") {
                            flush()
                            addAtom(
                                Chars.INVISIBLE.toString(),
                                Atom(listOf(runShell(r).appendChild(c.clone())), AtomKind.PAGE_BREAK), eff, src, wraps,
                            )
                        } else {
                            pending.append(Chars.LINE_BREAK)
                        }
                    }
                    "w:noBreakHyphen" -> pending.append(Chars.NB_HYPHEN)
                    "w:softHyphen" -> pending.append(Chars.SOFT_HYPHEN)
                    "w:lastRenderedPageBreak" -> {} // doar o informație de afișare; Word o recalculează
                    "w:footnoteReference" -> {
                        flush()
                        val id = c.attr("w:id")
                        val number = footnoteNumbers[id]?.toString() ?: "*"
                        addAtom(number, Atom(listOf(runShell(r).appendChild(c.clone())), AtomKind.FOOTNOTE_REF, id), eff, src, wraps)
                    }
                    "w:endnoteReference" -> {
                        flush()
                        addAtom("*", Atom(listOf(runShell(r).appendChild(c.clone())), AtomKind.ENDNOTE_REF, c.attr("w:id")), eff, src, wraps)
                    }
                    "w:footnoteRef", "w:endnoteRef" -> {
                        flush()
                        val number = noteId?.let { footnoteNumbers[it]?.toString() } ?: "*"
                        addAtom(number, Atom(listOf(runShell(r).appendChild(c.clone())), AtomKind.NOTE_MARK, noteId), eff, src, wraps)
                    }
                    "w:sym" -> {
                        flush()
                        val shown = Symbols.char(c.attr("w:font"), c.attr("w:char")).toString()
                        addAtom(shown, Atom(listOf(runShell(r).appendChild(c.clone())), AtomKind.SYMBOL), eff, src, wraps)
                    }
                    "w:drawing", "w:pict", "w:object" -> {
                        flush()
                        val blip = c.getElementsByTag("a:blip").first()
                        val imagedata = c.getElementsByTag("v:imagedata").first()
                        val rel = blip?.attr("r:embed")?.ifEmpty { null } ?: imagedata?.attr("r:id")?.ifEmpty { null }
                        val extent = c.getElementsByTag("wp:extent").first()
                        addAtom(
                            Chars.OBJECT.toString(),
                            Atom(
                                listOf(runShell(r).appendChild(c.clone())),
                                if (rel != null) AtomKind.IMAGE else AtomKind.OBJECT,
                                imageRel = rel,
                                imageCx = extent?.attr("cx")?.toLongOrNull() ?: shapeSize(c, "width"),
                                imageCy = extent?.attr("cy")?.toLongOrNull() ?: shapeSize(c, "height"),
                            ),
                            eff, src, wraps,
                        )
                    }
                    else -> {
                        // Câmpuri (fldChar, instrText), comentarii etc.: păstrate ca atare.
                        flush()
                        val key = if (c.tagName() == "w:commentReference") Mark.commentKey(c.attr("w:id")) else null
                        addMark(fieldKind(c) ?: MarkKind.POINT, runShell(r).appendChild(c.clone()), wraps, key)
                    }
                }
            }
            flush()
        }

        fun walk(container: Element, wraps: List<Element>) {
            for (child in container.children()) {
                when (child.tagName()) {
                    "w:r" -> run(child, wraps)
                    "w:hyperlink", "w:ins", "w:smartTag", "w:fldSimple", "w:customXml", "w:dir", "w:bdo", "w:moveTo" -> {
                        val had = text.length to marks.size
                        walk(child, wraps + child)
                        // Nimic înăuntru: îl păstrăm întreg, ca semn.
                        if (had == text.length to marks.size) addMark(MarkKind.POINT, child.clone(), wraps)
                    }
                    "w:pPr", "w:proofErr" -> {}
                    in markerStart -> addMark(MarkKind.START, child.clone(), wraps, markerKey(child))
                    in markerEnd -> addMark(MarkKind.END, child.clone(), wraps, markerKey(child))
                    "m:oMath", "m:oMathPara" -> {
                        val shown = child.getElementsByTag("m:t").joinToString("") { it.wholeText() }.ifEmpty { Chars.OBJECT.toString() }
                        val base = styles.paragraphRPr(pStyle).resolve()
                        addAtom(shown, Atom(listOf(child.clone()), AtomKind.OBJECT), base.copy(italic = true), null, wraps)
                    }
                    else -> {
                        // w:del, w:sdt (în rând), alte elemente: păstrate, nu se pot edita. Se vede doar textul din w:sdt.
                        val shown = if (child.tagName() == "w:sdt") child.getElementsByTag("w:t").joinToString("") { it.wholeText() } else ""
                        if (shown.isEmpty()) {
                            addMark(MarkKind.POINT, child.clone(), wraps)
                        } else {
                            val base = styles.paragraphRPr(pStyle).resolve()
                            addAtom(shown, Atom(listOf(child.clone()), AtomKind.OBJECT), base, null, wraps)
                        }
                    }
                }
            }
        }
        walk(p, emptyList())
        return ParaContent(text.toString(), info, marks)
    }

    // =====================================================================
    // Informații pentru afișare
    // =====================================================================

    /** Formatarea finală a unui paragraf (stil + numerotare + formatare directă). */
    fun paraFormat(p: ParagraphBlock): ParaFormat {
        val pPrEl = p.el.child("w:pPr")
        val styleId = pPrEl?.child("w:pStyle")?.attr("w:val")
        val direct = PPr.parse(pPrEl)
        val fromStyle = styles.paragraphPPr(styleId)
        val merged = fromStyle.over(direct)
        val numId = merged.numId?.takeIf { it != "0" }
        val lvl = numbering.level(numId, merged.ilvl ?: 0)
        val withList = if (lvl != null) fromStyle.over(lvl.pPr).over(direct) else merged
        return withList.resolve(styleId ?: styles.defaultParagraphStyleId)
    }

    /** Stilul textului nou dintr-un paragraf (sau al unui paragraf gol). */
    fun baseStyle(p: ParagraphBlock): CharStyle {
        val pPrEl = p.el.child("w:pPr")
        val styleId = pPrEl?.child("w:pStyle")?.attr("w:val")
        return styles.paragraphRPr(styleId).resolve()
    }

    /** Stilul „semnului de paragraf” (dă înălțimea unui paragraf gol). */
    fun markStyle(p: ParagraphBlock): CharStyle {
        val pPrEl = p.el.child("w:pPr")
        val styleId = pPrEl?.child("w:pStyle")?.attr("w:val")
        return styles.runStyle(styleId, styles.parseRPr(pPrEl?.child("w:rPr"))).resolve()
    }

    /** Eticheta de listă („1.”, „•”) a paragrafului, dacă face parte dintr-o listă. */
    fun listLabel(p: ParagraphBlock): String? = labels[p]

    /** Stilul etichetei de listă. */
    fun listLabelStyle(p: ParagraphBlock): CharStyle {
        val f = paraFormat(p)
        val lvl = numbering.level(f.numId, f.ilvl)
        val base = styles.paragraphRPr(f.styleId).over(styles.parseRPr(p.el.child("w:pPr")?.child("w:rPr")))
        return base.over(lvl?.rPr).resolve()
    }

    fun refreshLabels() {
        val counter = numbering.Counter()
        val map = HashMap<ParagraphBlock, String>()
        for (p in body.allParagraphs()) {
            val f = paraFormat(p)
            val numId = f.numId ?: continue
            counter.next(numId, f.ilvl)?.let { map[p] = it }
        }
        labels = map
    }

    /** Dacă paragraful are un sfârșit de secțiune (sectPr), care începe pagină nouă. */
    fun hasSectionBreak(p: ParagraphBlock): Boolean = p.el.child("w:pPr")?.child("w:sectPr") != null

    /** Imaginea dintr-o relație a documentului, ca octeți. */
    fun imageBytes(relId: String, fromFootnote: Boolean = false): ByteArray? {
        val part = if (fromFootnote) footnotesPath ?: documentPath else documentPath
        val target = pkg.relationships(part)[relId]?.second ?: return null
        return pkg.bytes(target)
    }

    /** Mărimea unei imagini în stilul vechi (v:shape style="width:120pt;height:60pt"), în EMU; 0 dacă nu e scrisă. */
    private fun shapeSize(pict: Element, side: String): Long {
        val style = pict.getElementsByTag("v:imagedata").first()?.parent()?.attr("style") ?: return 0
        val m = Regex("""(?:^|;)\s*$side:\s*([\d.]+)(pt|in|cm|mm|px)""").find(style) ?: return 0
        val emu = when (m.groupValues[2]) { "in" -> 914400; "cm" -> 360000; "mm" -> 36000; "px" -> 9525; else -> 12700 }
        return ((m.groupValues[1].toDoubleOrNull() ?: 0.0) * emu).toLong()
    }

    /**
     * Între două paragrafe, Word folosește cel mai mare dintre spațiul „după” și spațiul „înainte”;
     * le adună doar dacă documentul are bifată opțiunea „Don't use HTML paragraph auto spacing”.
     */
    val addsParagraphSpacing: Boolean by lazy {
        val compat = pkg.relatedPart(documentPath, "/settings")?.let { pkg.text(it) }?.let { Xml.parse(it).getElementsByTag("w:compat").first() }
        compat?.toggle("w:doNotUseHTMLParagraphAutoSpacing") ?: false
    }

    /** Setările paginii din ultima secțiune: mărime și margini, în twips. */
    fun pageSetup(sectPr: Element? = document.getElementsByTag("w:body").first()?.child("w:sectPr")): PageSetup {
        val sz = sectPr?.child("w:pgSz")
        val mar = sectPr?.child("w:pgMar")
        val landscape = sz?.attr("w:orient") == "landscape"
        return PageSetup(
            width = sz?.intAttr("w:w") ?: if (landscape) 16838 else 11906,
            height = sz?.intAttr("w:h") ?: if (landscape) 11906 else 16838,
            top = mar?.intAttr("w:top") ?: 1440,
            bottom = mar?.intAttr("w:bottom") ?: 1440,
            left = mar?.intAttr("w:left") ?: 1440,
            right = mar?.intAttr("w:right") ?: 1440,
            footer = mar?.intAttr("w:footer") ?: 708,
            pageNumberStart = sectPr?.child("w:pgNumType")?.intAttr("w:start"),
            pageNumberFormat = sectPr?.child("w:pgNumType")?.attr("w:fmt")?.ifEmpty { null },
        )
    }

    /** Toate secțiunile: paragraful de final (sau null pentru ultima) și setările ei. */
    fun sectionSetups(): List<Pair<Element, PageSetup>> {
        val list = ArrayList<Pair<Element, PageSetup>>()
        for (s in document.getElementsByTag("w:sectPr")) list.add(s to pageSetup(s))
        return list
    }

    /** Textul subsolului implicit al unei secțiuni (cu „{PAGE}” în locul numărului de pagină). */
    fun footerTemplate(sectPr: Element?): FooterTemplate? {
        val ref = sectPr?.childrenNamed("w:footerReference")?.firstOrNull { it.attr("w:type") == "default" } ?: return null
        val target = pkg.relationships(documentPath)[ref.attr("r:id")]?.second ?: return null
        val doc = Xml.parse(pkg.text(target) ?: return null)
        val paragraphs = doc.getElementsByTag("w:p")
        val lines = ArrayList<Pair<String, String>>()
        for (p in paragraphs) {
            val sb = StringBuilder()
            var inInstr = false
            var fieldIsPage = false
            for (el in p.getAllElements()) {
                when (el.tagName()) {
                    "w:fldSimple" -> if (el.attr("w:instr").trim().startsWith("PAGE", ignoreCase = true)) {
                        sb.append("{PAGE}")
                    }
                    "w:fldChar" -> when (el.attr("w:fldCharType")) {
                        "begin" -> { inInstr = true; fieldIsPage = false }
                        "separate" -> { inInstr = false; if (fieldIsPage) sb.append("{PAGE}") }
                        "end" -> {
                            if (inInstr && fieldIsPage) sb.append("{PAGE}") // câmp scris fără rezultat
                            inInstr = false; fieldIsPage = false
                        }
                    }
                    "w:instrText" -> if (el.wholeText().trim().startsWith("PAGE", ignoreCase = true)) fieldIsPage = true
                    "w:t" -> if (!inInstr && !fieldIsPage && el.parents().none { it.tagName() == "w:fldSimple" }) sb.append(el.wholeText())
                    "w:tab" -> sb.append('\t')
                }
            }
            val align = PPr.parse(p.child("w:pPr")).align
                ?: styles.paragraphPPr(p.child("w:pPr")?.child("w:pStyle")?.attr("w:val")).align ?: "left"
            if (sb.isNotBlank()) lines.add(sb.toString() to align)
        }
        if (lines.isEmpty()) return null
        return FooterTemplate(lines)
    }

    // =====================================================================
    // Scriere înapoi în XML
    // =====================================================================

    /** Scrie conținutul paragrafului în elementul lui XML. */
    private fun writeContent(p: ParagraphBlock) {
        val el = p.el
        val pStyle = paragraphStyleId(el)
        val pPr = el.child("w:pPr")
        for (c in el.children().toList()) c.remove()
        el.textNodes().forEach { it.remove() }
        pPr?.let { el.appendChild(it) }

        val content = p.content
        // Stiva de elemente înconjurătoare deschise: (original, copie)
        val open = ArrayList<Pair<Element, Element>>()
        fun target(): Element = open.lastOrNull()?.second ?: el
        fun syncWraps(wraps: List<Element>) {
            var common = 0
            while (common < open.size && common < wraps.size && open[common].first === wraps[common]) common++
            while (open.size > common) open.removeAt(open.lastIndex)
            for (k in common until wraps.size) {
                val orig = wraps[k]
                val copy = Xml.el(orig.tagName())
                orig.attributes().forEach { copy.set(it.key, it.value) }
                target().appendChild(copy)
                open.add(orig to copy)
            }
        }

        val marks = content.marks
        var m = 0
        fun writeMarks(upTo: Int) {
            while (m < marks.size && marks[m].pos <= upTo) {
                syncWraps(marks[m].wraps)
                for (e in marks[m].elements) target().appendChild(e.clone())
                m++
            }
        }

        var i = 0
        val n = content.length
        while (i < n) {
            writeMarks(i)
            val ci = content.info[i]
            syncWraps(ci.wraps)
            val atom = ci.atom
            if (atom != null) {
                for (e in atom.elements) target().appendChild(e.clone())
                var j = i + 1
                while (j < n && content.info[j].atom === atom) j++
                i = j
                continue
            }
            var j = i + 1
            while (j < n) {
                if (m < marks.size && marks[m].pos == j) break
                val cj = content.info[j]
                if (cj.atom != null || cj.src !== ci.src || cj.style != ci.style || cj.wraps != ci.wraps) break
                j++
            }
            target().appendChild(buildRun(content.text.substring(i, j), ci, pStyle))
            i = j
        }
        writeMarks(n)
    }

    private fun buildRun(text: String, ci: CharInfo, pStyle: String?): Element {
        val r = Xml.el("w:r")
        ci.src?.run?.attributes()?.forEach { r.set(it.key, it.value) }
        val rPr = buildRPr(ci, pStyle)
        if (rPr.children().isNotEmpty()) r.appendChild(rPr)
        val pending = StringBuilder()
        fun flush() {
            if (pending.isNotEmpty()) {
                r.appendChild(Xml.el("w:t").set("xml:space", "preserve").text(pending.toString()))
                pending.setLength(0)
            }
        }
        for (ch in text) {
            when (ch) {
                '\t' -> { flush(); r.appendChild(Xml.el("w:tab")) }
                Chars.LINE_BREAK, '\n' -> { flush(); r.appendChild(Xml.el("w:br")) }
                Chars.NB_HYPHEN -> { flush(); r.appendChild(Xml.el("w:noBreakHyphen")) }
                Chars.SOFT_HYPHEN -> { flush(); r.appendChild(Xml.el("w:softHyphen")) }
                Chars.OBJECT, Chars.INVISIBLE -> {} // caractere speciale fără element: nu le scriem
                else -> if (ch == '\t' || ch >= ' ') pending.append(ch)
            }
        }
        flush()
        return r
    }

    /**
     * Proprietățile run-ului: pornim de la cele originale și schimbăm doar ce e diferit,
     * ca fișierul să rămână cât mai aproape de original.
     */
    private fun buildRPr(ci: CharInfo, pStyle: String?): Element {
        val src = ci.src
        val rPr = src?.rPr?.clone() ?: Xml.el("w:rPr")
        val want = ci.style
        val templ = src?.eff ?: styles.paragraphRPr(pStyle).resolve()
        if (want.sameEditable(templ)) return rPr

        val inherited = styles.paragraphRPr(pStyle)
            .over(styles.characterChain(rPr.child("w:rStyle")?.attr("w:val")))
            .resolve()

        fun setToggle(tags: List<String>, w: Boolean, inh: Boolean, t: Boolean) {
            if (w == t) return
            tags.forEach { tag -> rPr.child(tag)?.remove() }
            if (w != inh) for (tag in tags) {
                val e = Xml.el(tag)
                if (!w) e.set("w:val", "0")
                rPr.insertOrdered(e, RPR_ORDER)
            }
        }
        setToggle(listOf("w:b", "w:bCs"), want.bold, inherited.bold, templ.bold)
        setToggle(listOf("w:i", "w:iCs"), want.italic, inherited.italic, templ.italic)
        if (want.strike != templ.strike) rPr.child("w:dstrike")?.remove()
        setToggle(listOf("w:strike"), want.strike, inherited.strike, templ.strike)

        if (want.underline != templ.underline) {
            rPr.child("w:u")?.remove()
            if (want.underline != inherited.underline) {
                rPr.insertOrdered(Xml.el("w:u").set("w:val", if (want.underline) "single" else "none"), RPR_ORDER)
            }
        }
        if (want.sizeHalfPt != templ.sizeHalfPt) {
            rPr.child("w:sz")?.remove()
            rPr.child("w:szCs")?.remove()
            if (want.sizeHalfPt != inherited.sizeHalfPt) {
                rPr.insertOrdered(Xml.el("w:sz").set("w:val", want.sizeHalfPt.toString()), RPR_ORDER)
                rPr.insertOrdered(Xml.el("w:szCs").set("w:val", want.sizeHalfPt.toString()), RPR_ORDER)
            }
        }
        if (want.color != templ.color) {
            rPr.child("w:color")?.remove()
            if (want.color != inherited.color) {
                rPr.insertOrdered(Xml.el("w:color").set("w:val", want.color ?: "auto"), RPR_ORDER)
            }
        }
        if (want.highlight != templ.highlight) {
            rPr.child("w:highlight")?.remove()
            rPr.child("w:shd")?.remove()
            if (want.highlight != inherited.highlight) {
                val h = want.highlight
                if (h == null) {
                    rPr.insertOrdered(Xml.el("w:highlight").set("w:val", "none"), RPR_ORDER)
                } else {
                    val named = RPr.HIGHLIGHT_COLORS.entries.firstOrNull { it.value == h }?.key
                    if (named != null) {
                        rPr.insertOrdered(Xml.el("w:highlight").set("w:val", named), RPR_ORDER)
                    } else {
                        rPr.insertOrdered(Xml.el("w:shd").set("w:val", "clear").set("w:color", "auto").set("w:fill", h), RPR_ORDER)
                    }
                }
            }
        }
        if (want.vertAlign != templ.vertAlign) {
            rPr.child("w:vertAlign")?.remove()
            if (want.vertAlign != inherited.vertAlign) {
                val v = when (want.vertAlign) {
                    VertAlign.SUPER -> "superscript"
                    VertAlign.SUB -> "subscript"
                    VertAlign.NONE -> "baseline"
                }
                rPr.insertOrdered(Xml.el("w:vertAlign").set("w:val", v), RPR_ORDER)
            }
        }
        if (want.font != templ.font) {
            val fonts = rPr.child("w:rFonts")
            fonts?.let { f ->
                listOf("w:ascii", "w:hAnsi", "w:cs", "w:asciiTheme", "w:hAnsiTheme", "w:cstheme").forEach { f.removeAttr(it) }
                if (f.attributes().size() == 0) f.remove()
            }
            if (want.font != inherited.font) {
                val f = rPr.child("w:rFonts") ?: Xml.el("w:rFonts").also { rPr.insertOrdered(it, RPR_ORDER) }
                f.set("w:ascii", want.font).set("w:hAnsi", want.font).set("w:cs", want.font)
            }
        }
        return rPr
    }

    /** Aduce la zi XML-ul paragrafelor modificate, și în notele care nu mai au acum trimitere. Ce e pe ecran nu se schimbă. */
    private fun flushAll() {
        for (p in body.allParagraphs() + notes.values.flatMap { it.allParagraphs() }) flush(p)
    }

    private fun flush(p: ParagraphBlock) {
        if (!p.dirty) return
        writeContent(p)
        p.dirty = false
        if (p.container.inNote) footnotesModified = true
    }

    fun allEditableParagraphs(): List<ParagraphBlock> = body.allParagraphs() + footnotes.flatMap { it.allParagraphs() }

    // =====================================================================
    // Editare
    // =====================================================================

    private fun touch(p: ParagraphBlock?) {
        if (p != null) {
            p.version++
        }
        revision++
    }

    /**
     * Aplică textul și stilurile noi venite din editor pentru paragraful [p].
     * Un „\n” în text înseamnă paragraf nou. Întoarce paragrafele rezultate (primul e [p]).
     * [caret] = unde a rămas cursorul în [newText] (sau -1); ajută când textul se repetă.
     *
     * Orice ștergere trece pe aici (Backspace, selecție, tăiere, lipire peste, autocorectare), așa că aici
     * păstrăm semnele care nu se văd; vezi [carryMarks] și [takeNotice].
     */
    fun applyEdit(
        p: ParagraphBlock, newText: String, newStyles: List<CharStyle>, recordUndo: Boolean = true, caret: Int = -1,
    ): List<ParagraphBlock> = noticing { applyEditInner(p, newText, newStyles, recordUndo, caret) }

    private var notice: EditNotice? = null
    private var fieldsRemoved = 0

    /** Ce trebuie spus omului după ultima operație (o singură dată), sau null. */
    fun takeNotice(): EditNotice? = notice.also { notice = null }

    /** Rulează o editare și ține minte dacă a lăsat comentarii fără text sau a șters câmpuri. */
    private fun <T> noticing(edit: () -> T): T {
        val before = commentLengths()
        fieldsRemoved = 0
        val result = edit()
        val after = commentLengths()
        val emptied = before.count { (id, n) -> n > 0 && after[id] == 0 }
        if (emptied > 0 || fieldsRemoved > 0) notice = EditNotice(emptied, fieldsRemoved, history.last)
        return result
    }

    /** Câte caractere are textul fiecărui comentariu (care poate trece peste mai multe paragrafe). */
    private fun commentLengths(): Map<String, Int> {
        val lengths = HashMap<String, Int>()
        val open = LinkedHashSet<String>()
        for (p in body.allParagraphs()) {
            var at = 0
            for (m in p.content.marks) {
                if (m.key == null || !m.key.startsWith(Mark.commentKey("")) || m.kind == MarkKind.POINT) continue
                for (id in open) lengths[id] = lengths.getValue(id) + m.pos - at
                at = m.pos
                if (m.kind == MarkKind.START) { open.add(m.key); lengths.putIfAbsent(m.key, 0) } else open.remove(m.key)
            }
            for (id in open) lengths[id] = lengths.getValue(id) + p.content.length - at
        }
        return lengths
    }

    private fun applyEditInner(
        p: ParagraphBlock, newText: String, newStyles: List<CharStyle>, recordUndo: Boolean, caret: Int,
    ): List<ParagraphBlock> {
        val before = p.content
        val merged = mergeContent(before, newText, newStyles, baseStyle(p), caret)
        val pieces = splitOnNewlines(merged)
        if (pieces.size == 1) {
            if (sameContent(before, pieces[0])) return listOf(p)
            setContent(p, pieces[0])
            if (recordUndo) history.record(contentEntry(p, before, pieces[0]))
            if (before.hasAtom(AtomKind.FOOTNOTE_REF) || pieces[0].hasAtom(AtomKind.FOOTNOTE_REF)) refreshFootnotes()
            return listOf(p)
        }
        // Paragraful a fost împărțit în mai multe (Enter).
        val created = ArrayList<ParagraphBlock>()
        var prev = p
        for (k in 1 until pieces.size) {
            val np = newParagraphAfter(prev, pieces[k], atEnd = pieces[k - 1].length > 0 && k == pieces.size - 1 && pieces[k].length == 0)
            created.add(np)
            prev = np
        }
        moveSectionBreakTo(p, created.last())
        setContent(p, pieces[0])
        refreshLabels()
        if (recordUndo) {
            val firstAfter = pieces[0]
            history.record(History.Entry(
                undo = {
                    created.asReversed().forEach { removeBlock(it) }
                    moveSectionBreakTo(created.last(), p)
                    setContent(p, before)
                    refreshLabels(); refreshFootnotes()
                },
                redo = {
                    var anchor: Block = p
                    for (c in created) { insertBlockAfter(anchor, c); anchor = c }
                    moveSectionBreakTo(p, created.last())
                    setContent(p, firstAfter)
                    refreshLabels(); refreshFootnotes()
                },
                focus = { created.lastOrNull() ?: p },
            ))
        }
        refreshFootnotes()
        return listOf(p) + created
    }

    /**
     * Înlocuiește potrivirile găsite cu [replacement] (Caută și înlocuiește).
     * Textul nou ia formatarea primului caracter înlocuit; elementele invizibile din interior
     * (marcaje, câmpuri) rămân. Toate se anulează dintr-o dată, cu un singur „Anulează”.
     * Întoarce câte înlocuiri s-au făcut.
     */
    fun replaceMatches(matches: List<TextMatch>, replacement: String): Int = noticing { replaceMatchesInner(matches, replacement) }

    private fun replaceMatchesInner(matches: List<TextMatch>, replacement: String): Int {
        val repl = replacement.replace("\r", "").replace('\n', ' ')
        val changes = ArrayList<Triple<ParagraphBlock, ParaContent, ParaContent>>()
        var count = 0
        for ((p, ms) in matches.groupBy { it.p }) {
            val before = p.content
            val b = Rebuild(before)
            for (m in ms.sortedBy { it.start }) {
                if (m.start < b.next || m.end > before.length || m.start >= m.end) continue
                // Nu atingem trimiteri la note, imagini etc.
                if ((m.start until m.end).any { before.info[it].atom != null }) continue
                val first = before.info[m.start]
                b.keepTo(m.start)
                b.insert(repl, CharInfo(first.style, first.src, first.wraps, null))
                b.next = m.end
                count++
            }
            if (b.next == 0) continue
            val after = b.finish()
            setContent(p, after)
            changes.add(Triple(p, before, after))
        }
        if (changes.isEmpty()) return 0
        history.record(History.Entry(
            undo = { changes.forEach { (p, b, _) -> setContent(p, b) } },
            redo = { changes.forEach { (p, _, a) -> setContent(p, a) } },
            focus = { changes.first().first },
        ))
        return count
    }

    /** Construiește un conținut nou din bucăți păstrate din [old] și text nou, cu semnele la locul lor. */
    private inner class Rebuild(val old: ParaContent) {
        private val text = StringBuilder()
        private val info = ArrayList<CharInfo>()
        private val origin = ArrayList<Int>()
        /** Primul caracter din [old] încă nefolosit; îl muți mai departe ca să sari (să ștergi) o bucată. */
        var next = 0

        fun keepTo(end: Int) {
            for (i in next until end) { text.append(old.text[i]); info.add(old.info[i]); origin.add(i) }
            next = end
        }

        fun insert(s: String, ci: CharInfo) {
            for (ch in s) { text.append(ch); info.add(ci); origin.add(-1) }
        }

        fun finish(keepFields: Boolean = false): ParaContent {
            keepTo(old.length)
            val c = carryMarks(old, text.toString(), info, origin.toIntArray(), keepFields)
            fieldsRemoved += c.fieldsRemoved
            return c.content
        }
    }

    /**
     * Pune numerele de pagină noi în rândurile cuprinsului (textul de după ultimul tab).
     * Numărul nou ia formatarea celui vechi; marcajele câmpurilor (cuprinsul automat) rămân.
     * Toate schimbările se anulează cu un singur „Anulează”. Întoarce câte rânduri s-au schimbat.
     */
    fun setTocNumbers(updates: List<Pair<ParagraphBlock, String>>): Int {
        val changes = ArrayList<Triple<ParagraphBlock, ParaContent, ParaContent>>()
        for ((p, number) in updates) {
            val c = p.content
            var tab = -1
            for (i in c.length - 1 downTo 0) if (c.text[i] == '\t' && c.info[i].atom == null) { tab = i; break }
            if (tab < 0) continue
            val nums = (tab + 1 until c.length).filter { c.info[it].atom == null && !c.text[it].isWhitespace() }
            val b = Rebuild(c)
            if (nums.isNotEmpty()) {
                val from = nums.first()
                val to = nums.last() + 1
                if (c.text.substring(from, to) == number || (from until to).any { c.info[it].atom != null }) continue
                val first = c.info[from]
                b.keepTo(from)
                b.insert(number, CharInfo(first.style, first.src, first.wraps, null))
                b.next = to
            } else {
                // Fără număr încă: îl adăugăm la sfârșit, doar dacă după tab nu sunt câmpuri.
                if ((tab + 1 until c.length).any { c.info[it].atom != null } || c.marks.any { it.isField && it.pos > tab }) continue
                val t = c.info[tab]
                b.keepTo(c.length)
                b.insert(number, CharInfo(t.style, t.src, t.wraps, null))
            }
            // Numărul paginii poate fi rezultatul unui câmp: câmpul rămâne.
            val after = b.finish(keepFields = true)
            setContent(p, after)
            changes.add(Triple(p, c, after))
        }
        if (changes.isEmpty()) return 0
        history.record(History.Entry(
            undo = { changes.forEach { (p, b, _) -> setContent(p, b) } },
            redo = { changes.forEach { (p, _, a) -> setContent(p, a) } },
            focus = { changes.first().first },
        ))
        return changes.size
    }

    private fun sameContent(a: ParaContent, b: ParaContent): Boolean {
        if (a.text != b.text) return false
        for (i in 0 until a.length) {
            val x = a.info[i]
            val y = b.info[i]
            if (x === y) continue
            if (x.atom !== y.atom || x.src !== y.src || x.style != y.style || x.wraps != y.wraps) return false
        }
        return true
    }

    /** Combină conținutul vechi cu textul nou, păstrând originea fiecărui caracter. */
    private fun mergeContent(old: ParaContent, edited: String, newStyles: List<CharStyle>, base: CharStyle, caret: Int): ParaContent {
        // Editorul arată semnele vechi din Windows ca semne obișnuite ([Chars.shown]); cele neatinse rămân cum erau.
        val map = mapChars(Chars.shown(old.text), Chars.shown(edited), caret)
        val newText = String(CharArray(edited.length) { if (map[it] >= 0) old.text[map[it]] else edited[it] })
        // Atomii supraviețuiesc doar dacă toate caracterele lor au rămas, în ordine.
        val inverse = IntArray(old.length) { -1 }
        for (j in map.indices) if (map[j] >= 0) inverse[map[j]] = j
        val surviving = HashSet<Atom>()
        run {
            var i = 0
            while (i < old.length) {
                val atom = old.info[i].atom
                if (atom == null) { i++; continue }
                var j = i
                while (j < old.length && old.info[j].atom === atom) j++
                var ok = true
                for (k in i until j) {
                    if (inverse[k] < 0 || (k > i && inverse[k] != inverse[k - 1] + 1)) { ok = false; break }
                }
                if (ok) surviving.add(atom)
                i = j
            }
        }
        val text = StringBuilder()
        val info = ArrayList<CharInfo>()
        val origin = ArrayList<Int>()
        var lastSrc: CharInfo? = null
        for (j in newText.indices) {
            val ch = newText[j]
            val oi = map[j]
            val oldInfo = if (oi >= 0) old.info[oi] else null
            val atom = oldInfo?.atom
            if (atom != null) {
                if (atom in surviving) {
                    text.append(ch); info.add(oldInfo); origin.add(oi); lastSrc = oldInfo
                }
                continue // atom distrus: îi eliminăm și resturile
            }
            if (ch == Chars.OBJECT || ch == Chars.INVISIBLE) continue // caractere speciale fără atom
            val styleFromEditor = newStyles.getOrNull(j) ?: base
            if (oldInfo != null) {
                val style = oldInfo.style.withEditable(styleFromEditor)
                val ci = if (style == oldInfo.style) oldInfo else CharInfo(style, oldInfo.src, oldInfo.wraps, null)
                text.append(ch); info.add(ci); origin.add(oi); lastSrc = oldInfo
            } else {
                // Text nou: ia run-ul vecinului (cel dinainte, sau primul de după).
                val neighbour = lastSrc?.takeIf { it.atom == null }
                    ?: (j + 1 until newText.length).firstNotNullOfOrNull { k -> map[k].takeIf { it >= 0 }?.let { old.info[it] }?.takeIf { it.atom == null } }
                    ?: old.info.firstOrNull { it.atom == null }
                val extraFrom = neighbour?.style ?: base
                val wraps = if (neighbour != null && lastSrc === neighbour) {
                    // în interiorul unei legături, textul nou rămâne în legătură doar dacă și urmează legătura
                    val next = (j + 1 until newText.length).firstNotNullOfOrNull { k -> map[k].takeIf { it >= 0 }?.let { old.info[it] } }
                    if (next != null && next.wraps == neighbour.wraps) neighbour.wraps else neighbour.wraps.filter { it.tagName() == "w:ins" }
                } else emptyList()
                val style = extraFrom.withEditable(styleFromEditor)
                text.append(ch); info.add(CharInfo(style, neighbour?.src, wraps, null)); origin.add(-1)
            }
        }
        val carried = carryMarks(old, text.toString(), info, withoutChanceMatches(old.text, text.toString(), origin.toIntArray()))
        fieldsRemoved += carried.fieldsRemoved
        return carried.content
    }

    private fun splitOnNewlines(c: ParaContent): List<ParaContent> {
        if ('\n' !in c.text) return listOf(c)
        val out = ArrayList<ParaContent>()
        var start = 0
        for (i in c.text.indices) {
            if (c.text[i] == '\n' && c.info[i].atom == null) {
                out.add(c.sub(start, i)); start = i + 1
            }
        }
        out.add(c.sub(start, c.length))
        return out
    }

    private fun setContent(p: ParagraphBlock, c: ParaContent) {
        p.content = c
        p.dirty = true
        touch(p)
    }

    private fun contentEntry(p: ParagraphBlock, before: ParaContent, after: ParaContent) = History.Entry(
        undo = { setContent(p, before); refreshFootnotes() },
        redo = { setContent(p, after); refreshFootnotes() },
        focus = { p },
    )

    /** Creează un paragraf nou după [after], cu aceleași proprietăți de paragraf. */
    private fun newParagraphAfter(after: ParagraphBlock, content: ParaContent, atEnd: Boolean): ParagraphBlock {
        val el = Xml.el("w:p")
        after.el.attributes().forEach { if (it.key.startsWith("w14:paraId").not() && it.key.startsWith("w14:textId").not()) el.set(it.key, it.value) }
        after.el.child("w:pPr")?.clone()?.let { pPr ->
            pPr.child("w:sectPr")?.remove()
            // După un titlu, Word continuă cu stilul „următor” (de obicei Normal).
            if (atEnd && content.length == 0) {
                val styleId = pPr.child("w:pStyle")?.attr("w:val")
                val next = styleId?.let { styles.byId[it]?.next }
                if (next != null && next != styleId) {
                    pPr.child("w:pStyle")?.set("w:val", next)
                }
            }
            el.appendChild(pPr)
        }
        val np = ParagraphBlock(el, content)
        np.container = after.container
        insertBlockAfter(after, np)
        np.dirty = true
        touch(np)
        return np
    }

    private fun insertBlockAfter(anchor: Block, b: Block) {
        anchor.el.after(b.el)
        val list = anchor.container.blocks
        val idx = list.indexOf(anchor)
        list.add(if (idx < 0) list.size else idx + 1, b)
        b.container = anchor.container
        touch(b as? ParagraphBlock)
    }

    private fun removeBlock(b: Block) {
        b.el.remove()
        b.container.blocks.remove(b)
        revision++
    }

    /** Mută sfârșitul de secțiune (dacă există) de pe [from] pe [to]. */
    private fun moveSectionBreakTo(from: ParagraphBlock, to: ParagraphBlock) {
        val sect = from.el.child("w:pPr")?.child("w:sectPr") ?: return
        sect.remove()
        val pPr = to.el.child("w:pPr") ?: Xml.el("w:pPr").also { to.el.prependChild(it) }
        pPr.insertOrdered(sect, PPR_ORDER)
    }

    /** Paragraful de dinaintea lui [p] din același loc, dacă există. */
    fun previousParagraph(p: ParagraphBlock): ParagraphBlock? {
        val list = p.container.blocks
        val idx = list.indexOf(p)
        return if (idx > 0) list[idx - 1] as? ParagraphBlock else null
    }

    fun nextParagraph(p: ParagraphBlock): ParagraphBlock? {
        val list = p.container.blocks
        val idx = list.indexOf(p)
        return if (idx >= 0 && idx + 1 < list.size) list[idx + 1] as? ParagraphBlock else null
    }

    /**
     * Unește paragraful [p] cu cel dinainte (Backspace la începutul paragrafului).
     * Întoarce paragraful rezultat și poziția cursorului, sau null dacă nu se poate.
     */
    fun mergeWithPrevious(p: ParagraphBlock): Pair<ParagraphBlock, Int>? {
        val prev = previousParagraph(p) ?: return null
        // Un paragraf gol dinaintea unei liste: doar scoatem paragraful din listă.
        val prevBefore = prev.content
        val pBefore = p.content
        val prevPPr = prev.el.child("w:pPr")?.clone()
        val joined = prevBefore + pBefore
        val idx = p.container.blocks.indexOf(p)
        val hadSect = p.el.child("w:pPr")?.child("w:sectPr") != null
        removeBlock(p)
        if (hadSect) moveSectionBreakTo(p, prev)
        setContent(prev, joined)
        refreshLabels()
        history.record(History.Entry(
            undo = {
                if (hadSect) moveSectionBreakTo(prev, p)
                prev.el.after(p.el)
                p.container.blocks.add(idx.coerceAtMost(p.container.blocks.size), p)
                setContent(prev, prevBefore)
                prevPPr?.let { orig -> prev.el.child("w:pPr")?.replaceWith(orig.clone()) }
                setContent(p, pBefore)
                refreshLabels()
            },
            redo = {
                removeBlock(p)
                if (hadSect) moveSectionBreakTo(p, prev)
                setContent(prev, joined)
                refreshLabels()
            },
            focus = { prev },
        ))
        return prev to prevBefore.length
    }

    /** Șterge un paragraf gol de după un tabel sau o imagine etc. (nu se folosește pentru text). */
    fun insertParagraphAfter(block: Block): ParagraphBlock {
        val el = Xml.el("w:p")
        val np = ParagraphBlock(el, ParaContent.EMPTY)
        np.container = block.container
        insertBlockAfter(block, np)
        np.dirty = true
        refreshLabels()
        history.record(History.Entry(
            undo = { removeBlock(np); refreshLabels() },
            redo = { insertBlockAfter(block, np); refreshLabels() },
            focus = { np },
        ))
        return np
    }

    // ---------- Formatarea paragrafului ----------

    /**
     * Schimbă proprietățile paragrafului ([change] primește elementul w:pPr).
     * Scrie întâi textul în XML, apoi îl recitește, ca stilurile noi să se aplice corect.
     */
    private fun changePPr(p: ParagraphBlock, change: (Element) -> Unit) {
        flush(p)
        val beforePPr = p.el.child("w:pPr")?.clone()
        val beforeContent = p.content
        val pPr = p.el.child("w:pPr") ?: Xml.el("w:pPr").also { p.el.prependChild(it) }
        change(pPr)
        if (pPr.children().isEmpty() && pPr.attributes().size() == 0) pPr.remove()
        val afterPPr = p.el.child("w:pPr")?.clone()
        reparse(p)
        val afterContent = p.content
        refreshLabels()
        history.record(History.Entry(
            undo = { replacePPr(p, beforePPr); p.content = beforeContent; reparseKeepingText(p); refreshLabels() },
            redo = { replacePPr(p, afterPPr); p.content = afterContent; reparseKeepingText(p); refreshLabels() },
            focus = { p },
        ))
    }

    private fun replacePPr(p: ParagraphBlock, pPr: Element?) {
        p.el.child("w:pPr")?.remove()
        if (pPr != null) p.el.prependChild(pPr.clone())
    }

    /** Recitește conținutul din XML după o schimbare a stilului paragrafului. */
    private fun reparse(p: ParagraphBlock) {
        p.content = parseContent(p.el, p.container.noteId)
        p.dirty = false
        if (p.container.inNote) footnotesModified = true
        touch(p)
    }

    private fun reparseKeepingText(p: ParagraphBlock) {
        writeContent(p)
        reparse(p)
    }

    fun setAlignment(p: ParagraphBlock, align: String) = changePPr(p) { pPr ->
        pPr.child("w:jc")?.remove()
        val styleAlign = styles.paragraphPPr(pPr.child("w:pStyle")?.attr("w:val")).align ?: "left"
        if (align != styleAlign) pPr.insertOrdered(Xml.el("w:jc").set("w:val", align), PPR_ORDER)
    }

    fun setParagraphStyle(p: ParagraphBlock, styleId: String) = changePPr(p) { pPr ->
        pPr.child("w:pStyle")?.remove()
        if (styleId != styles.defaultParagraphStyleId) {
            pPr.insertOrdered(Xml.el("w:pStyle").set("w:val", styleId), PPR_ORDER)
        }
    }

    /** Pornește/oprește lista cu buline ([bullet]) sau numerotată pentru paragraf. */
    fun toggleList(p: ParagraphBlock, bullet: Boolean) {
        val f = paraFormat(p)
        val inSameKind = f.numId != null && numbering.isBullet(f.numId, f.ilvl) == bullet
        val numId = if (inSameKind) null else numbering.ensureList(bullet) { createNumberingPart() }
        numberingModified = true
        changePPr(p) { pPr ->
            pPr.child("w:numPr")?.remove()
            if (numId == null) {
                // Dacă stilul paragrafului are listă, o oprim explicit.
                if (styles.paragraphPPr(pPr.child("w:pStyle")?.attr("w:val")).numId != null) {
                    val np = Xml.el("w:numPr")
                    np.appendChild(Xml.el("w:numId").set("w:val", "0"))
                    pPr.insertOrdered(np, PPR_ORDER)
                }
            } else {
                val np = Xml.el("w:numPr")
                np.appendChild(Xml.el("w:ilvl").set("w:val", f.ilvl.coerceIn(0, 8).toString()))
                np.appendChild(Xml.el("w:numId").set("w:val", numId))
                pPr.insertOrdered(np, PPR_ORDER)
            }
        }
    }

    /** Mărește (+1) sau micșorează (-1) retragerea paragrafului, sau nivelul în listă. */
    fun changeIndent(p: ParagraphBlock, delta: Int) {
        val f = paraFormat(p)
        if (f.numId != null) {
            val newLevel = (f.ilvl + delta).coerceIn(0, 8)
            if (newLevel == f.ilvl) return
            changePPr(p) { pPr ->
                val np = pPr.getOrCreate("w:numPr", PPR_ORDER)
                np.child("w:ilvl")?.remove()
                np.prependChild(Xml.el("w:ilvl").set("w:val", newLevel.toString()))
                if (np.child("w:numId") == null) np.appendChild(Xml.el("w:numId").set("w:val", f.numId))
                // retragerea vine din nivelul listei
                pPr.child("w:ind")?.let { ind -> ind.removeAttr("w:left"); ind.removeAttr("w:start"); if (ind.attributes().size() == 0) ind.remove() }
            }
            return
        }
        val newLeft = (f.indLeft + delta * 720).coerceAtLeast(0)
        changePPr(p) { pPr ->
            val ind = pPr.getOrCreate("w:ind", PPR_ORDER)
            ind.removeAttr("w:start")
            ind.set("w:left", newLeft.toString())
        }
    }

    /** Spațiere între rânduri: 240 = 1 rând, 360 = 1,5 rânduri etc. */
    fun setLineSpacing(p: ParagraphBlock, line: Int) = changePPr(p) { pPr ->
        val sp = pPr.getOrCreate("w:spacing", PPR_ORDER)
        sp.set("w:line", line.toString()).set("w:lineRule", "auto")
    }

    /** Pagină nouă înainte de paragraf. */
    fun setPageBreakBefore(p: ParagraphBlock, on: Boolean) = changePPr(p) { pPr ->
        pPr.child("w:pageBreakBefore")?.remove()
        if (on) pPr.insertOrdered(Xml.el("w:pageBreakBefore"), PPR_ORDER)
    }

    // ---------- Note de subsol ----------

    /** Inserează o notă de subsol nouă în paragraful [p], la poziția [at]. Întoarce nota. */
    fun insertFootnote(p: ParagraphBlock, at: Int): Container {
        val fdoc = footnotesDoc ?: createFootnotesPart()
        val root = fdoc.getElementsByTag("w:footnotes").first()!!
        val ids = root.getElementsByTag("w:footnote").mapNotNull { it.attr("w:id").toIntOrNull() }
        val newId = ((ids.maxOrNull() ?: 0) + 1).coerceAtLeast(1).toString()
        val refStyle = ensureFootnoteStyle(character = true)
        val textStyle = ensureFootnoteStyle(character = false)

        val fn = Xml.el("w:footnote").set("w:id", newId)
        val fp = Xml.el("w:p")
        val fpPr = Xml.el("w:pPr")
        fpPr.appendChild(Xml.el("w:pStyle").set("w:val", textStyle))
        fp.appendChild(fpPr)
        val markRun = Xml.el("w:r")
        markRun.appendChild(Xml.el("w:rPr").appendChild(Xml.el("w:rStyle").set("w:val", refStyle)))
        markRun.appendChild(Xml.el("w:footnoteRef"))
        fp.appendChild(markRun)
        fp.appendChild(Xml.el("w:r").appendChild(Xml.el("w:t").set("xml:space", "preserve").text(" ")))
        fn.appendChild(fp)
        root.appendChild(fn)
        footnotesModified = true

        // Trimiterea din text
        val refRun = Xml.el("w:r")
        refRun.appendChild(Xml.el("w:rPr").appendChild(Xml.el("w:rStyle").set("w:val", refStyle)))
        refRun.appendChild(Xml.el("w:footnoteReference").set("w:id", newId))
        val pStyle = paragraphStyleId(p.el)
        val refStyleEff = styles.runStyle(pStyle, RPr(styleId = refStyle)).resolve()
            .let { if (it.vertAlign == VertAlign.NONE) it.copy(vertAlign = VertAlign.SUPER) else it }
        val atom = Atom(listOf(refRun), AtomKind.FOOTNOTE_REF, newId)
        val before = p.content
        val pos = at.coerceIn(0, before.length)
        val wraps = if (pos > 0) before.info[pos - 1].wraps else emptyList()
        val after = Rebuild(before).run {
            keepTo(pos)
            insert("*", CharInfo(refStyleEff, null, wraps, atom))
            finish()
        }
        setContent(p, after)
        refreshFootnotes()
        val container = footnotes.first { it.noteId == newId }
        history.record(History.Entry(
            undo = { setContent(p, before); refreshFootnotes() },
            redo = { setContent(p, after); refreshFootnotes() },
            focus = { p },
        ))
        return container
    }

    private fun createFootnotesPart(): Document {
        val xml = """<?xml version="1.0" encoding="UTF-8" standalone="yes"?><w:footnotes xmlns:w="${Xml.W_NS}" xmlns:r="${Xml.R_NS}"><w:footnote w:type="separator" w:id="-1"><w:p><w:pPr><w:spacing w:after="0" w:line="240" w:lineRule="auto"/></w:pPr><w:r><w:separator/></w:r></w:p></w:footnote><w:footnote w:type="continuationSeparator" w:id="0"><w:p><w:pPr><w:spacing w:after="0" w:line="240" w:lineRule="auto"/></w:pPr><w:r><w:continuationSeparator/></w:r></w:p></w:footnote></w:footnotes>"""
        val path = "word/footnotes.xml"
        pkg.putText(path, xml)
        pkg.addRelationship(documentPath, "http://schemas.openxmlformats.org/officeDocument/2006/relationships/footnotes", path)
        pkg.addContentTypeOverride(path, "application/vnd.openxmlformats-officedocument.wordprocessingml.footnotes+xml")
        footnotesPath = path
        val doc = Xml.parse(xml)
        footnotesDoc = doc
        return doc
    }

    private fun createNumberingPart(): Document {
        val xml = """<?xml version="1.0" encoding="UTF-8" standalone="yes"?><w:numbering xmlns:w="${Xml.W_NS}" xmlns:r="${Xml.R_NS}"></w:numbering>"""
        val path = "word/numbering.xml"
        pkg.putText(path, xml)
        pkg.addRelationship(documentPath, "http://schemas.openxmlformats.org/officeDocument/2006/relationships/numbering", path)
        pkg.addContentTypeOverride(path, "application/vnd.openxmlformats-officedocument.wordprocessingml.numbering+xml")
        numberingPath = path
        return Xml.parse(xml)
    }

    /** Găsește (sau creează) stilul pentru notele de subsol. Întoarce id-ul stilului. */
    private fun ensureFootnoteStyle(character: Boolean): String {
        val name = if (character) "footnote reference" else "footnote text"
        styles.findByName(name, if (character) "character" else "paragraph")?.let { return it.id }
        val sdoc = stylesDoc ?: return if (character) "FootnoteReference" else "FootnoteText"
        val root = sdoc.getElementsByTag("w:styles").first()!!
        val id = if (character) "FootnoteReference" else "FootnoteText"
        val s = Xml.el("w:style").set("w:type", if (character) "character" else "paragraph").set("w:styleId", id)
        s.appendChild(Xml.el("w:name").set("w:val", name))
        if (character) {
            s.appendChild(Xml.el("w:rPr").appendChild(Xml.el("w:vertAlign").set("w:val", "superscript")))
        } else {
            styles.defaultParagraphStyleId?.let { s.appendChild(Xml.el("w:basedOn").set("w:val", it)) }
            val pPr = Xml.el("w:pPr")
            pPr.appendChild(Xml.el("w:spacing").set("w:after", "0").set("w:line", "240").set("w:lineRule", "auto"))
            s.appendChild(pPr)
            val rPr = Xml.el("w:rPr")
            rPr.appendChild(Xml.el("w:sz").set("w:val", "20"))
            rPr.appendChild(Xml.el("w:szCs").set("w:val", "20"))
            s.appendChild(rPr)
        }
        root.appendChild(s)
        stylesModified = true
        styles.reload()
        return id
    }

    /** Renumerotează notele de subsol după ordinea trimiterilor din text. */
    fun refreshFootnotes() {
        val numbers = LinkedHashMap<String, Int>()
        var n = 0
        for (p in body.allParagraphs()) {
            for (ci in p.content.info) {
                val a = ci.atom ?: continue
                if (a.kind == AtomKind.FOOTNOTE_REF && a.noteId != null && a.noteId !in numbers) numbers[a.noteId] = ++n
            }
        }
        val changed = numbers != footnoteNumbers
        footnoteNumbers = numbers
        if (!changed && footnotes.size == numbers.size) return
        // Actualizăm numerele afișate în paragrafe.
        for (p in body.allParagraphs()) renumberAtoms(p, null)
        loadFootnotes()
        for (c in footnotes) for (p in c.allParagraphs()) renumberAtoms(p, c.noteId)
        revision++
    }

    private fun renumberAtoms(p: ParagraphBlock, noteId: String?) {
        val c = p.content
        if (c.info.none { it.atom?.kind == AtomKind.FOOTNOTE_REF || it.atom?.kind == AtomKind.NOTE_MARK }) return
        val text = StringBuilder()
        val info = ArrayList<CharInfo>()
        val moved = IntArray(c.length + 1)
        var i = 0
        var changed = false
        while (i < c.length) {
            val ci = c.info[i]
            val a = ci.atom
            if (a != null && (a.kind == AtomKind.FOOTNOTE_REF || a.kind == AtomKind.NOTE_MARK)) {
                var j = i
                while (j < c.length && c.info[j].atom === a) j++
                val id = if (a.kind == AtomKind.NOTE_MARK) noteId ?: a.noteId else a.noteId
                val shown = id?.let { footnoteNumbers[it]?.toString() } ?: "*"
                if (shown != c.text.substring(i, j)) changed = true
                for (k in i until j) moved[k] = text.length
                text.append(shown)
                repeat(shown.length) { info.add(ci) }
                i = j
            } else {
                moved[i] = text.length; text.append(c.text[i]); info.add(ci); i++
            }
        }
        if (changed) {
            moved[c.length] = text.length
            p.content = ParaContent(text.toString(), info, c.marks.map { it.with(pos = moved[it.pos]) })
            p.version++
        }
    }

    /** Notele de subsol, așa cum ajung în fișier: fără cele la care nu mai trimite nimic din text. În memorie rămân toate. */
    private fun footnotesForFile(): Document? {
        val referenced = document.getElementsByTag("w:footnoteReference").mapTo(HashSet()) { it.attr("w:id") }
        fun orphans(doc: Document) = noteElements(doc).filter { it.attr("w:id") !in referenced }
        val doc = footnotesDoc ?: return null
        if (orphans(doc).isEmpty()) return if (footnotesModified) doc else null
        return doc.clone().also { copy -> orphans(copy).forEach { it.remove() } }
    }

    // =====================================================================
    // Salvare
    // =====================================================================

    /**
     * Pregătește fișierul de salvat (rapid, pe firul principal): scrie paragrafele modificate
     * și transformă în text doar părțile schimbate. Scrierea propriu-zisă se face apoi în fundal.
     *
     * Se cheamă și pentru ciornă, oricând: documentul din memorie, cu „Anulează” și „Refă”, rămâne exact cum era.
     */
    fun prepareSave(): SaveJob {
        flushAll()
        val parts = LinkedHashMap<String, ByteArray>()
        pkg.names.forEach { parts[it] = pkg.bytes(it)!! }
        // Dacă s-au schimbat doar detaliile fișierului, textul rămâne în fișier octet cu octet.
        if (revision != detailsRevision) {
            parts[documentPath] = Xml.serialize(document).toByteArray(Charsets.UTF_8)
            footnotesPath?.let { path -> footnotesForFile()?.let { parts[path] = Xml.serialize(it).toByteArray(Charsets.UTF_8) } }
        }
        if (numberingModified) numberingPath?.let { path -> numbering.doc?.let { parts[path] = Xml.serialize(it).toByteArray(Charsets.UTF_8) } }
        if (stylesModified) stylesPath?.let { path -> stylesDoc?.let { parts[path] = Xml.serialize(it).toByteArray(Charsets.UTF_8) } }
        return SaveJob(DocxPackage.fromParts(parts), revision)
    }

    fun markSaved(job: SaveJob) {
        savedRevision = job.revision
    }

    class SaveJob(private val snapshot: DocxPackage, val revision: Int) {
        fun writeTo(out: OutputStream) = snapshot.write(out)

        /** Verifică fișierul [file] scris cu [writeTo]: arhivă întreagă, aceleași părți, aceiași octeți. */
        fun verify(file: File) = DocxPackage.verifyWritten(file, snapshot)
    }

    companion object {
        fun open(file: File, limits: DocxLimits = DocxLimits()): DocxDocument = DocxDocument(DocxPackage.open(file, limits))

        /** Un document nou, gol (Times New Roman 12, pagină A4). */
        fun createNew(): DocxDocument = DocxDocument(Template.newPackage())
    }
}

data class PageSetup(
    val width: Int,
    val height: Int,
    val top: Int,
    val bottom: Int,
    val left: Int,
    val right: Int,
    val footer: Int,
    val pageNumberStart: Int?,
    val pageNumberFormat: String?,
) {
    val contentWidth get() = width - left - right
}

/** Liniile subsolului: (text cu „{PAGE}”, aliniere). */
class FooterTemplate(val lines: List<Pair<String, String>>)

/** Istoricul modificărilor, pentru Anulează / Refă. */
class History {
    class Entry(undo: () -> Unit, redo: () -> Unit, focus: () -> ParagraphBlock?) {
        var undo = undo; private set
        var redo = redo; private set
        var focus = focus; private set

        /** Operația [next], făcută după aceasta, devine parte din ea: se anulează și se refac împreună. */
        internal fun join(next: Entry) {
            val (u, r) = undo to redo
            undo = { next.undo(); u() }
            redo = { r(); next.redo() }
            focus = next.focus
        }
    }

    private val undoStack = ArrayList<Entry>()
    private val redoStack = ArrayList<Entry>()
    /** Operația care încă nu s-a terminat: următoarea i se alătură. Vezi [leaveOpen]. */
    private var open: Entry? = null

    /** Ultima operație înregistrată (cea pe care o anulează „Anulează”). */
    val last get() = undoStack.lastOrNull()

    /** Mai poate fi anulată operația [e]? */
    operator fun contains(e: Entry) = e in undoStack

    val canUndo get() = undoStack.isNotEmpty()
    val canRedo get() = redoStack.isNotEmpty()

    fun record(e: Entry) {
        val unfinished = open?.takeIf { it === last }
        if (unfinished != null) unfinished.join(e) else undoStack.add(e)
        if (undoStack.size > 200) undoStack.removeAt(0)
        redoStack.clear()
        open = null
        recorded = true
    }

    private var recorded = false

    /**
     * Ce schimbă [edit] e doar începutul unei operații (scrisul de până la ciornă): ce se înregistrează după ea,
     * până la [close], i se alătură. Așa „Anulează” face același lucru ca și cum ciorna nu s-ar fi scris.
     */
    fun leaveOpen(edit: () -> Unit) {
        recorded = false
        edit()
        if (recorded) open = last
    }

    /** Operația în curs s-a terminat. */
    fun close() {
        open = null
    }

    fun undo(): ParagraphBlock? {
        close()
        val e = undoStack.removeLastOrNull() ?: return null
        e.undo()
        redoStack.add(e)
        return e.focus()
    }

    fun redo(): ParagraphBlock? {
        close()
        val e = redoStack.removeLastOrNull() ?: return null
        e.redo()
        undoStack.add(e)
        return e.focus()
    }
}
