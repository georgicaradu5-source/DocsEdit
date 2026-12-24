package com.editordocs.app.pdf

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.text.Layout
import android.text.SpannableStringBuilder
import android.text.Spanned
import android.text.StaticLayout
import android.text.TextPaint
import android.text.style.BackgroundColorSpan
import android.text.style.ForegroundColorSpan
import android.text.style.LineHeightSpan
import android.text.style.MetricAffectingSpan
import android.text.style.StrikethroughSpan
import android.text.style.ReplacementSpan
import android.text.style.UnderlineSpan
import com.editordocs.app.core.AtomKind
import com.editordocs.app.core.Block
import com.editordocs.app.core.CharStyle
import com.editordocs.app.core.Chars
import com.editordocs.app.core.ParaFormat
import com.editordocs.app.core.TabStop
import com.editordocs.app.core.Container
import com.editordocs.app.core.ContainerKind
import com.editordocs.app.core.DocxDocument
import com.editordocs.app.core.FontKind
import com.editordocs.app.core.PageSetup
import com.editordocs.app.core.ParagraphBlock
import com.editordocs.app.core.TableBlock
import com.editordocs.app.core.TableCell
import com.editordocs.app.core.VertAlign

/** De unde ia fonturile: din aplicație sau, în teste, direct din fișiere. */
fun interface PageFonts {
    fun typeface(kind: FontKind, bold: Boolean, italic: Boolean): Typeface
}

/** Unde se desenează paginile: într-un PDF sau, în teste, pe o foaie care ține minte ce s-a scris. */
interface PageSink {
    fun startPage(width: Int, height: Int, number: Int): Canvas
    fun finishPage()
}

/**
 * Așază documentul în pagini, cu margini, fonturi și note de subsol ca în Word.
 * Cu [sink] le și desenează; fără el, doar află ce e pe fiecare pagină (pentru editor).
 * Toate măsurile sunt în puncte (1/72 inch); twips / 20 = puncte.
 */
object DocPages {
    /** [noPicture] = textul din chenarul pus în locul unei imagini care nu poate fi afișată. */
    fun layout(fonts: PageFonts, snap: DocSnapshot, sink: PageSink?, noPicture: String = ""): PageMap =
        Exporter(fonts, snap, sink, noPicture).run()

    /** Imaginile din document care nu vor apărea în PDF sau vor apărea incomplet. */
    fun checkPictures(snap: DocSnapshot): PictureCheck {
        val seen = HashMap<String?, Pictures.Shown>()
        val all = ArrayList<Pictures.Shown>()
        fun check(blocks: List<Any>) {
            for (b in blocks) when (b) {
                is PSnap -> b.content.info.mapNotNull { it.atom }.distinct().filter { it.kind == AtomKind.IMAGE }.forEach { a ->
                    val key = a.imageRel?.let { DocSnapshot.imageKey(it, b.inNote) }
                    all += seen.getOrPut(key) { snap.images[key]?.let { Pictures.check(it) } ?: Pictures.Shown.NO }
                }
                is TSnap -> b.rows.forEach { r -> r.cells.forEach { check(it.blocks) } }
            }
        }
        check(snap.body)
        snap.notes.values.forEach { check(it) }
        return PictureCheck(all.count { it == Pictures.Shown.NO }, all.count { it == Pictures.Shown.PARTLY })
    }
}

/** Câte imagini nu pot fi afișate deloc ([hidden]) și câte se văd doar în parte ([partial]). */
data class PictureCheck(val hidden: Int, val partial: Int) {
    val ok get() = hidden == 0 && partial == 0
}

/**
 * Textul se așază în twips (1/20 de punct), ca în Word, și se micșorează la desenare. În puncte, Android rotunjește
 * lățimea fiecărei litere și înălțimea fiecărui rând: literele se răresc, iar rândurile care încap la limită se rup.
 */
private const val UNIT = 20f

/** Schimbă fontul și mărimea unei porțiuni de text. */
private class RunSpan(val tf: Typeface, val size: Float, val shift: Float) : MetricAffectingSpan() {
    override fun updateDrawState(tp: TextPaint) = apply(tp)
    override fun updateMeasureState(tp: TextPaint) = apply(tp)
    private fun apply(tp: TextPaint) {
        tp.typeface = tf
        tp.textSize = size * UNIT
        if (shift != 0f) tp.baselineShift += (shift * UNIT).toInt()
    }
}

/**
 * Înălțimea cerută pentru fiecare rând („exact” sau „cel puțin”), oricât de mari sunt literele din el.
 * [natural] = de câte ori e mai înalt rândul din Word decât cel desenat de Android.
 */
private class RowHeightSpan(val height: Int, val atLeast: Boolean, val natural: Float) : LineHeightSpan {
    override fun chooseHeight(text: CharSequence, start: Int, end: Int, spanstartv: Int, lineHeight: Int, fm: Paint.FontMetricsInt) {
        val drawn = fm.descent - fm.ascent
        fm.descent += (if (atLeast) maxOf(height, Math.round(drawn * natural)) else height) - drawn
        fm.bottom = fm.descent
    }
}

/**
 * Un tabulator cu lățimea deja aflată. Android știe doar tabulatori la stânga, fără puncte.
 * [origin]: unde începe textul față de margine, ca punctele de pe rânduri diferite să cadă unele sub altele.
 */
private class TabSpan(private val leader: Char?, private val origin: Float, private val width: Int) : ReplacementSpan() {
    override fun getSize(paint: Paint, text: CharSequence?, start: Int, end: Int, fm: Paint.FontMetricsInt?): Int {
        if (fm != null) paint.getFontMetricsInt(fm)
        return width
    }

    override fun draw(c: Canvas, text: CharSequence?, start: Int, end: Int, x: Float, top: Int, y: Int, bottom: Int, paint: Paint) {
        val step = paint.measureText((leader ?: return).toString())
        val first = Math.ceil((origin + x) / step.toDouble() - 0.01).toInt()
        val last = Math.floor((origin + x + width) / step.toDouble() + 0.01).toInt()
        if (last > first) c.drawText(leader.toString().repeat(last - first), first * step - origin, y.toFloat(), paint)
    }

    companion object {
        /** Ține locul tabulatorului în text (pe „\t” Android l-ar așeza singur). */
        const val MARK = '\uFFFC'
    }
}

/** Un paragraf așezat (fără împărțire în pagini). */
private class LaidPara(
    val p: PSnap,
    /** Bucăți de text; după fiecare, în afară de ultima, urmează pagină nouă. */
    val pieces: List<Piece>,
    val images: List<Img>,
    val label: String?,
    val labelPaint: TextPaint?,
    /** Unde începe textul, față de marginea stângă a zonei. */
    val x: Float,
    val labelX: Float,
    val width: Float,
    var spaceBefore: Float,
    var spaceAfter: Float,
    val styleId: String?,
    val contextual: Boolean,
    val shading: Int?,
    val keepNext: Boolean,
    val widowControl: Boolean,
    val pageBreakBefore: Boolean,
    val sectionEnd: Boolean,
) {
    val imagesHeight get() = images.sumOf { it.h.toDouble() }.toFloat()
    val height get() = spaceBefore + imagesHeight + pieces.sumOf { it.height.toDouble() }.toFloat() + spaceAfter
}

/**
 * Textul unui paragraf care poate trece pe pagina următoare. La desenare arată doar rândurile paginii ([shown]):
 * altfel, rândurile vecine ajung și ele în PDF, ascunse, și apar de două ori la căutare și la copiere.
 */
private class PageText(private val all: SpannableStringBuilder) : Spanned by all {
    var shown: IntRange? = null
    /** Cât se caută locurile de rupere, „://” e ascuns: Android ține adresele web întregi, Word le rupe. */
    var breaking = false
    override fun get(index: Int): Char {
        val c = all[index]
        return when {
            shown?.contains(index) == false -> ' '
            breaking && c == ':' && all.startsWith("://", index) -> ';' // are aceeași lățime
            else -> c
        }
    }
    override fun toString() = all.toString()
}

/** O bucată de text așezată pe rânduri. Toate înălțimile sunt în puncte. */
private class Piece(val layout: StaticLayout, val text: PageText, val noteAt: List<Pair<Int, String>>, private val spacing: LineSpacing) {
    val lineCount = layout.lineCount
    /** StaticLayout nu pune spațierea și după ultimul rând; Word o pune, altfel paragrafele se lipesc. */
    private val lastExtra = (lineCount - 1).let { l -> spacing.extra((layout.getLineDescent(l) - layout.getLineAscent(l)).toFloat()) }

    fun top(line: Int): Float = layout.getLineTop(line) / UNIT
    fun bottom(line: Int): Float = (layout.getLineBottom(line) + if (line == lineCount - 1) lastExtra else 0f) / UNIT
    /**
     * Până unde trebuie să fie loc pe pagină ca rândul să încapă. Ca în Word, spațierea mai mare de un rând
     * care vine sub ultimul rând al paginii poate ieși în margine.
     */
    fun needed(line: Int): Float = bottom(line) - spacing.loose((layout.getLineBottom(line) - layout.getLineTop(line)).toFloat(), line == lineCount - 1) / UNIT
    val height get() = bottom(lineCount - 1)
    val firstBaseline get() = layout.getLineBaseline(0) / UNIT

    /** Desenează rândurile [from, to), ca și cum tot textul ar începe la originea foii. */
    fun draw(c: Canvas, from: Int = 0, to: Int = lineCount) {
        c.scale(1 / UNIT, 1 / UNIT)
        if (from > 0 || to < lineCount) text.shown = layout.getLineStart(from) until layout.getLineEnd(to - 1)
        layout.draw(c)
        text.shown = null
    }

    /** Notele de subsol din rândul [line]. */
    fun notesOnLine(line: Int): List<String> =
        noteAt.filter { layout.getLineForOffset(it.first) == line }.map { it.second }
}

/** Spațierea dintre rânduri: înălțimea rândului × [mult] + [add] (în unități de așezare). */
private class LineSpacing(val mult: Float, val add: Float, /** [mult] pentru spațierea „la un rând”. */ private val single: Float = mult) {
    fun extra(natural: Float) = natural * (mult - 1) + add
    /** Cât din rând e doar spațiere peste „la un rând”; [height] o cuprinde deja, dacă rândul nu e ultimul ([bare]). */
    fun loose(height: Float, bare: Boolean) = ((if (bare) height else (height - add) / mult) * (mult - single)).coerceAtLeast(0f)
}

private class Img(val bitmap: Bitmap?, val w: Float, val h: Float, val align: String)

private class LaidTable(val rows: List<LaidRow>, val x: Float, heads: Int) {
    /** Câte rânduri de la început rămân împreună: capul de tabel (sau primul rând) și rândul de sub el. */
    val together = minOf(rows.size, maxOf(heads, 1) + 1)
}
private class LaidRow(val cells: List<LaidCell>, val height: Float, val notes: List<String>)
private class LaidCell(val cell: CellSnap, val x: Float, val w: Float, val content: List<Any>, val shading: Int?)

private class Exporter(val fonts: PageFonts, val snap: DocSnapshot, val sink: PageSink?, val noPicture: String) {
    private val sections = snap.sections
    private var sectionIndex = 0
    private var setup: PageSetup = sections.first().first

    // Pentru harta paginilor
    private val blockPage = HashMap<Long, Int>()
    private val notesByPage = ArrayList<List<String>>()
    private val pageLabels = ArrayList<String>()

    private var canvas: Canvas? = null
    private var physicalPage = 0
    private var pageNumber = 0
    private var pageNumberFormat: String? = null
    /** Poziția curentă de la marginea de sus a foii. */
    private var y = 0f
    private var pageHasContent = false
    /** Pagina a început pentru că nu mai era loc (nu printr-o trecere cerută la pagină nouă). */
    private var overflowed = false
    private val pageNotes = ArrayList<String>()
    private var notesHeight = 0f
    private val placedNotes = HashSet<String>()

    private val noteLayouts = HashMap<String, List<Any>>()
    private val noteContainers = snap.notes

    private val linePaint = Paint().apply { color = Color.BLACK; strokeWidth = 0.5f; style = Paint.Style.STROKE }
    private val framePaint = Paint(linePaint).apply { color = Color.GRAY }
    private val fillPaint = Paint().apply { style = Paint.Style.FILL }

    /** Linia de deasupra notelor ocupă, ca în Word, un rând în stilul obișnuit al documentului. */
    private val noteSeparator = textPaint(fonts.typeface(FontKind.of(snap.normal.font), false, false), snap.normal.sizeHalfPt / 2f)
        .fontMetrics.let { (it.descent - it.ascent + it.leading) / UNIT }

    private val left get() = setup.left / 20f
    private val contentWidth get() = setup.contentWidth / 20f
    private val bottomLimit get() = bottomEdge() - notesBlockHeight()

    /** Marginea de jos a textului. Ca în Word, un subsol mai înalt decât marginea împinge textul în sus. */
    private fun bottomEdge(): Float {
        val lines = sections.getOrNull(sectionIndex)?.second?.lines?.size ?: 0
        val footerTop = if (lines == 0) 0f else setup.footer / 20f + lines * FOOTER_LINE
        return setup.height / 20f - maxOf(setup.bottom / 20f, footerTop)
    }

    private fun notesBlockHeight() = if (pageNotes.isEmpty()) 0f else notesHeight + noteSeparator

    fun run(): PageMap {
        startSection()
        newPage()
        val blocks = snap.body
        for ((i, b) in blocks.withIndex()) {
            when (b) {
                is PSnap -> {
                    val lp = laid(i) as LaidPara
                    if (lp.pageBreakBefore && pageHasContent) breakPage(overflow = false)
                    if (lp.keepNext && !((blocks.getOrNull(i - 1) as? PSnap)?.f?.keepNext ?: false)) keepTogether(i)
                    // Paragraful gol care doar încheie secțiunea nu ocupă loc (ca în Word).
                    if (lp.sectionEnd && b.content.length == 0 && pageHasContent) markBlock(b.id) else placeParagraph(lp)
                    if (lp.sectionEnd) {
                        finishPage()
                        sectionIndex++
                        startSection()
                        newPage()
                    }
                }
                is TSnap -> placeTable(b.id, laid(i) as LaidTable)
            }
            ahead.remove(i)
        }
        finishPage()
        return PageMap(blockPage, notesByPage, pageLabels)
    }

    /** Blocurile din corp așezate deja, cât timp ne uităm înainte pentru „Păstrează cu următorul”. */
    private val ahead = HashMap<Int, Any>()

    private fun laid(i: Int): Any = ahead.getOrPut(i) {
        val blocks = snap.body
        when (val b = blocks[i]) {
            is PSnap -> layoutParagraph(b, contentWidth).also { applyNeighbours(it, blocks.getOrNull(i - 1), blocks.getOrNull(i + 1)) }
            is TSnap -> layoutTable(b, contentWidth)
            else -> error("bloc necunoscut")
        }
    }

    /**
     * „Păstrează cu următorul”: titlurile de la [from] (oricâte la rând) merg pe aceeași pagină cu primele două rânduri
     * de text de sub ele sau cu primul rând de tabel. Dacă nu încap nici pe o pagină goală, curg normal.
     */
    private fun keepTogether(from: Int) {
        if (!pageHasContent) return
        val room = bottomEdge() - setup.top / 20f
        val notes = LinkedHashSet<String>()
        var need = 0f
        var i = from
        while (i < snap.body.size && need <= room) {
            val item = laid(i)
            if (item is LaidTable) {
                val first = tableStart(item, room - need)
                need += TABLE_GAP + first.sumOf { it.height.toDouble() }.toFloat()
                first.forEach { notes += it.notes }
                break
            }
            val lp = item as LaidPara
            if (i > from && lp.pageBreakBefore) break
            val whole = lp.keepNext && lp.pieces.size <= 1 && !lp.sectionEnd
            need += lp.spaceBefore + lp.imagesHeight
            lp.pieces.firstOrNull()?.let { first ->
                val last = if (whole) first.lineCount - 1 else minOf(1, first.lineCount - 1)
                need += if (whole) first.bottom(last) else first.needed(last)
                for (l in 0..last) notes += first.notesOnLine(l)
            }
            if (!whole) break
            need += lp.spaceAfter
            i++
        }
        val fresh = notes.filter { it !in placedNotes }
        val notesNeed = fresh.sumOf { noteHeight(it).toDouble() }.toFloat()
        val separator = if (pageNotes.isEmpty() && fresh.isNotEmpty()) noteSeparator else 0f
        if (y + need + notesNeed + separator > bottomLimit && need + notesNeed + noteSeparator <= room) breakPage()
    }

    /** Ține minte pagina pe care apare prima dată blocul [id]. */
    private fun markBlock(id: Long) {
        if (id !in blockPage) blockPage[id] = physicalPage - 1
    }

    // ---------------- Pagini ----------------

    private fun startSection() {
        val s = sections.getOrNull(sectionIndex)
        setup = s?.first ?: setup
        setup.pageNumberStart?.let { pageNumber = it - 1 }
        pageNumberFormat = setup.pageNumberFormat
    }

    private fun newPage() {
        physicalPage++
        pageNumber++
        pageLabels.add(formatPageNumber(pageNumber, pageNumberFormat))
        canvas = sink?.startPage((setup.width / 20f).toInt(), (setup.height / 20f).toInt(), physicalPage)
        pageOpen = true
        y = setup.top / 20f
        pageHasContent = false
        overflowed = false
        pageNotes.clear()
        notesHeight = 0f
    }

    private var pageOpen = false

    private fun finishPage() {
        if (!pageOpen) return
        pageOpen = false
        notesByPage.add(pageNotes.toList())
        val c = canvas ?: return
        drawNotes(c)
        drawFooter(c)
        sink!!.finishPage()
        canvas = null
    }

    private fun breakPage(overflow: Boolean = true) {
        finishPage()
        newPage()
        overflowed = overflow
    }

    private fun drawNotes(c: Canvas) {
        if (pageNotes.isEmpty()) return
        var ny = bottomEdge() - notesHeight
        c.drawLine(left, ny - noteSeparator / 2, left + 144f, ny - noteSeparator / 2, linePaint)
        for (id in pageNotes) {
            for (item in noteLayouts[id].orEmpty()) {
                ny += drawFlow(c, item, left, ny)
            }
        }
    }

    private fun drawFooter(c: Canvas) {
        val tpl = sections.getOrNull(sectionIndex)?.second ?: return
        val paint = textPaint(fonts.typeface(FontKind.of(snap.normal.font), false, false), 11f)
        // Ultimul rând stă cu partea de jos la distanța cerută de marginea foii.
        var fy = setup.height / 20f - setup.footer / 20f - paint.fontMetrics.descent / UNIT - (tpl.lines.size - 1) * FOOTER_LINE
        for ((text, align) in tpl.lines) {
            val s = text.replace("{PAGE}", formatPageNumber(pageNumber, pageNumberFormat)).replace('\t', ' ').trim()
            val w = paint.measureText(s) / UNIT
            val x = when (align) {
                "center" -> left + (contentWidth - w) / 2
                "right" -> left + contentWidth - w
                else -> left
            }
            drawText(c, s, x, fy, paint)
            fy += FOOTER_LINE
        }
    }

    private fun drawText(c: Canvas, text: String, x: Float, y: Float, paint: TextPaint) {
        c.save()
        c.translate(x, y)
        c.scale(1 / UNIT, 1 / UNIT)
        c.drawText(text, 0f, 0f, paint)
        c.restore()
    }

    // ---------------- Paragrafe ----------------

    private fun placeParagraph(lp: LaidPara) {
        // Ca în Word: paragraful ajuns sus pentru că nu mai era loc nu mai are și spațiu înainte.
        val before = if (overflowed && !pageHasContent) 0f else lp.spaceBefore
        // Când începutul nu încape, trecem pe pagina următoare înainte să punem spațiul.
        if (pageHasContent && !fits(lp, before)) {
            breakPage()
        } else {
            y += before
        }
        for (img in lp.images) {
            if (y + img.h > bottomLimit && pageHasContent) breakPage()
            markBlock(lp.p.id)
            canvas?.let { drawImage(it, img, left + lp.x, lp.width, y) }
            y += img.h
            pageHasContent = true
        }
        lp.pieces.forEachIndexed { pi, piece ->
            if (pi > 0) breakPage(overflow = false)
            placeLines(lp, piece, pi == 0)
        }
        y += lp.spaceAfter
    }

    /** Încape începutul paragrafului (imaginea sau primele rânduri, cu notele lor) pe pagina curentă? */
    private fun fits(lp: LaidPara, before: Float): Boolean {
        val piece = lp.pieces.firstOrNull()
        // Fără un singur rând rămas jos: 2 rânduri, sau tot paragraful dacă are 3 (altfel ar rămâne unul dincolo).
        val last = if (piece == null || !lp.widowControl) 0 else if (piece.lineCount <= 3) piece.lineCount - 1 else 1
        val notes = if (piece == null || lp.images.isNotEmpty()) emptyList()
            else (0..last).flatMap { piece.notesOnLine(it) }.distinct().filter { it !in placedNotes }
        val separator = if (pageNotes.isEmpty() && notes.isNotEmpty()) noteSeparator else 0f
        val start = lp.images.firstOrNull()?.h ?: piece?.needed(last) ?: 0f
        return y + before + start + notes.sumOf { noteHeight(it).toDouble() }.toFloat() + separator <= bottomLimit
    }

    private fun pageHeightAvailable() = bottomEdge() - setup.top / 20f

    private fun placeLines(lp: LaidPara, piece: Piece, first: Boolean) {
        var line = 0
        while (line < piece.lineCount) {
            // Câte rânduri încap pe pagina curentă, cu notele lor de subsol.
            var end = line
            var extraNotes = 0f
            val newNotes = ArrayList<String>()
            while (end < piece.lineCount) {
                val lineH = piece.needed(end) - piece.top(line)
                val notes = piece.notesOnLine(end).filter { it !in placedNotes && it !in newNotes }
                val notesH = notes.sumOf { noteHeight(it).toDouble() }.toFloat()
                val sep = if (pageNotes.isEmpty() && newNotes.isEmpty() && notes.isNotEmpty()) noteSeparator else 0f
                val limit = bottomLimit - extraNotes - notesH - sep
                if (y + lineH > limit && (end > line || pageHasContent)) break
                extraNotes += notesH + sep
                newNotes.addAll(notes)
                end++
            }
            if (lp.widowControl && end < piece.lineCount) {
                // Cel puțin două rânduri pe pagina următoare și cel puțin două rămase aici.
                var fit = end
                if (piece.lineCount - fit < 2) fit--
                if (line == 0 && fit < 2) fit = if (pageHasContent) 0 else end
                if (fit != end && (fit > line || pageHasContent)) {
                    end = fit.coerceAtLeast(line)
                    newNotes.retainAll((line until end).flatMap { piece.notesOnLine(it) }.toSet())
                }
            }
            if (end == line) {
                breakPage()
                continue
            }
            markBlock(lp.p.id)
            canvas?.let { drawLines(it, lp, piece, line, end, first && line == 0) }
            y += piece.bottom(end - 1) - piece.top(line)
            for (n in newNotes) addNote(n)
            pageHasContent = true
            line = end
            if (line < piece.lineCount) breakPage()
        }
    }

    private fun addNote(id: String) {
        if (pageNotes.isEmpty()) notesHeight = 0f
        pageNotes.add(id)
        placedNotes.add(id)
        notesHeight += noteHeight(id)
    }

    private fun noteHeight(id: String): Float {
        val items = noteLayouts.getOrPut(id) {
            val c = noteContainers[id] ?: return 0f
            layoutContainer(c, contentWidth)
        }
        return items.sumOf { flowHeight(it).toDouble() }.toFloat()
    }

    private fun drawLines(c: Canvas, lp: LaidPara, piece: Piece, from: Int, to: Int, withLabel: Boolean) {
        val top = piece.top(from)
        val bottom = piece.bottom(to - 1)
        val x = left + lp.x
        if (lp.shading != null) {
            fillPaint.color = lp.shading
            c.drawRect(left, y, left + contentWidth, y + bottom - top, fillPaint)
        }
        c.save()
        c.translate(x, y - top)
        c.clipRect(-x, top, lp.width + 400f, bottom)
        piece.draw(c, from, to)
        c.restore()
        if (withLabel && lp.label != null && lp.labelPaint != null) {
            drawText(c, lp.label, left + lp.labelX, y + piece.firstBaseline - top, lp.labelPaint)
        }
    }

    private fun drawImage(c: Canvas, img: Img, x: Float, width: Float, top: Float) {
        val ix = when (img.align) {
            "center" -> x + (width - img.w) / 2
            "right" -> x + width - img.w
            else -> x
        }
        val rect = RectF(ix, top, ix + img.w, top + img.h)
        if (img.bitmap != null) c.drawBitmap(img.bitmap, null, rect, Paint(Paint.FILTER_BITMAP_FLAG))
        else drawNoPicture(c, rect)
    }

    /** În locul unei imagini care nu poate fi afișată: un chenar cât ea, cu un text (micșorat dacă nu încape). */
    private fun drawNoPicture(c: Canvas, rect: RectF) {
        val paint = textPaint(fonts.typeface(FontKind.SANS, false, false), 9f).apply { color = Color.DKGRAY }
        val room = minOf((rect.width() - 6f) / (paint.measureText(noPicture) / UNIT).coerceAtLeast(1f), (rect.height() - 2f) / 11f)
        c.drawRect(rect, framePaint)
        if (room <= 0f) return
        paint.textSize *= minOf(1f, room)
        drawText(c, noPicture, rect.centerX() - paint.measureText(noPicture) / UNIT / 2, rect.centerY() + paint.textSize / UNIT * 0.35f, paint)
    }

    /** Așază un paragraf în lățimea [areaWidth]. */
    private fun layoutParagraph(p: PSnap, areaWidth: Float): LaidPara {
        val f = p.f
        val base = p.base
        val label = p.label
        val content = p.content

        val leftInd = (f.indLeft / 20f).coerceIn(0f, areaWidth * 0.6f)
        val rightInd = (f.indRight / 20f).coerceIn(0f, areaWidth * 0.3f)
        val hanging = if (f.firstLine < 0) (-f.firstLine / 20f).coerceAtMost(leftInd) else 0f
        val firstExtra = if (f.firstLine > 0) (f.firstLine / 20f).coerceAtMost(areaWidth * 0.5f) else 0f
        val width = (areaWidth - leftInd - rightInd).coerceAtLeast(40f)

        // Textul, împărțit la trecerile la pagină nouă.
        val pieces = ArrayList<Pair<SpannableStringBuilder, MutableList<Pair<Int, String>>>>()
        var sb = SpannableStringBuilder()
        var notes = ArrayList<Pair<Int, String>>()
        val images = ArrayList<Img>()
        var i = 0
        while (i < content.length) {
            val info = content.info[i]
            val atom = info.atom
            if (atom != null) {
                // toate caracterele aceluiași element
                var j = i + 1
                while (j < content.length && content.info[j].atom === atom) j++
                when (atom.kind) {
                    AtomKind.PAGE_BREAK -> {
                        pieces.add(sb to notes)
                        sb = SpannableStringBuilder()
                        notes = ArrayList()
                    }
                    AtomKind.IMAGE -> images.add(loadImage(atom.imageRel, atom.imageCx, atom.imageCy, width, p.inNote, f.align))
                    AtomKind.FOOTNOTE_REF, AtomKind.ENDNOTE_REF, AtomKind.NOTE_MARK -> {
                        if (atom.kind == AtomKind.FOOTNOTE_REF && atom.noteId != null) notes.add(sb.length to atom.noteId)
                        appendStyled(sb, content.text.substring(i, j), info.style)
                    }
                    // Semnul arătat e ales de noi: „majuscule” nu îl schimbă.
                    AtomKind.SYMBOL -> appendStyled(sb, content.text.substring(i, j), info.style.copy(caps = false))
                    AtomKind.OBJECT -> {}
                }
                i = j
                continue
            }
            var j = i + 1
            while (j < content.length && content.info[j].atom == null && content.info[j].style == info.style) j++
            val text = content.text.substring(i, j)
                .replace(Chars.LINE_BREAK, '\n')
                .replace(Chars.INVISIBLE.toString(), "")
                .replace(Chars.OBJECT.toString(), "")
                .replace(Chars.SOFT_HYPHEN.toString(), "")
                .replace('\t', TabSpan.MARK)
            appendStyled(sb, text, info.style)
            i = j
        }
        // O imagine singură în paragraf nu are și un rând gol sub ea.
        if (images.isEmpty() || pieces.isNotEmpty() || sb.any { !it.isWhitespace() && it != TabSpan.MARK }) pieces.add(sb to notes)

        val empty = content.length == 0 || pieces.all { it.first.isEmpty() }
        val paintStyle = if (empty) p.mark else base
        val paint = paintFor(paintStyle)

        val labelPaint = label?.let { paintFor(p.labelStyle ?: base) }
        val x: Float
        val layoutWidth: Float
        val firstIndent: Float
        val restIndent: Float
        var labelX = 0f
        if (label != null && labelPaint != null) {
            // Eticheta (1., •) stă la începutul primului rând; textul începe la retragerea stângă
            // sau, dacă eticheta e mai lată, la următorul tab (din 36 în 36 de puncte).
            labelX = leftInd - hanging + firstExtra
            val labelEnd = labelX + labelPaint.measureText(label) / UNIT + 3f
            x = leftInd
            layoutWidth = width
            firstIndent = if (labelEnd <= leftInd) 0f else (Math.ceil(labelEnd / 36.0).toFloat() * 36f - leftInd).coerceAtMost(width / 2)
            restIndent = 0f
        } else if (hanging > 0f) {
            x = leftInd - hanging
            layoutWidth = width + hanging
            firstIndent = 0f
            restIndent = hanging
        } else {
            x = leftInd
            layoutWidth = width
            firstIndent = firstExtra
            restIndent = 0f
        }
        val layouts = pieces.mapIndexed { idx, (text, noteList) ->
            val spacing = lineSpacing(paint, f.line, f.lineRule, text)
            val first = if (idx == 0) firstIndent else 0f
            placeTabs(text, paint, f, x, layoutWidth, if (label == null && hanging > 0f) leftInd else null, restIndent) { before ->
                buildLayout(PageText(before), paint, layoutWidth, "left", spacing, first, restIndent)
            }
            val pageText = PageText(text)
            Piece(buildLayout(pageText, paint, layoutWidth, f.align, spacing, first, restIndent), pageText, noteList, spacing)
        }

        return LaidPara(
            p = p,
            pieces = layouts,
            images = images,
            label = label,
            labelPaint = labelPaint,
            x = x,
            labelX = labelX,
            width = layoutWidth,
            spaceBefore = f.spaceBefore / 20f,
            spaceAfter = f.spaceAfter / 20f,
            styleId = f.styleId,
            contextual = f.contextualSpacing,
            shading = f.shading?.let { parseColor(it) },
            keepNext = f.keepNext,
            widowControl = f.widowControl,
            pageBreakBefore = f.pageBreakBefore,
            sectionEnd = p.sectionEnd,
        )
    }

    /**
     * Dă fiecărui tabulator lățimea lui, ca în Word: până la primul loc ales în document care vine după text sau, dacă
     * nu mai e niciunul, până la următorul obișnuit. Locurile se măsoară de la margine; textul începe la [x] de ea.
     * [hang] e retragerea rândurilor următoare, care ține și ea loc de tabulator; [rest] e aceeași, față de [x].
     * [layout] așază textul de dinainte.
     */
    private fun placeTabs(
        text: SpannableStringBuilder, paint: TextPaint, f: ParaFormat, x: Float, width: Float, hang: Float?, rest: Float,
        layout: (SpannableStringBuilder) -> StaticLayout,
    ) {
        val edge = (x + width) * UNIT
        val stops = f.tabs + listOfNotNull(hang?.let { TabStop(Math.round(it * 20)) })
        // Rotunjirile pot lăsa textul cu puțin înaintea unui loc la care a ajuns deja.
        fun after(at: Float) = stops.filter { it.pos / 20f * UNIT > at + 4 }.minByOrNull { it.pos }
            ?: TabStop(Math.round((Math.floor((at + 4.0) / (TAB * UNIT)) + 1) * TAB * 20).toInt())
        var count = 0
        for (i in text.indices) {
            if (text[i] != TabSpan.MARK) continue
            if (++count > MAX_TABS) {
                text.setSpan(TabSpan(null, x * UNIT, (TAB * UNIT).toInt()), i, i + 1, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
                continue
            }
            val at = x * UNIT + layout(SpannableStringBuilder(text, 0, i)).getPrimaryHorizontal(i)
            val stop = after(at)
            if (stop.kind == "left" && stop.pos / 20f * UNIT > edge + 1) {
                // Nu mai încape: tabulatorul trece pe rândul următor și se măsoară de la începutul lui.
                val start = (x + rest) * UNIT
                val w = maxOf(after(start).pos / 20f * UNIT - start, edge - at + 2).coerceAtMost(edge - start)
                text.setSpan(TabSpan(stop.leader, x * UNIT, w.toInt()), i, i + 1, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
                continue
            }
            // Textul care se așază față de tabulator: până la următorul tabulator sau până la capătul rândului.
            val end = (i + 1 until text.length).firstOrNull { text[it] == TabSpan.MARK || text[it] == '\n' } ?: text.length
            fun wide(to: Int) = if (to > i + 1) Layout.getDesiredWidth(text, i + 1, to, paint) else 0f
            val segment = wide(end)
            val before = when (stop.kind) {
                "right" -> segment
                "center" -> segment / 2
                "decimal" -> wide((i + 1 until end).firstOrNull { text[it] == ',' || text[it] == '.' } ?: end)
                else -> 0f
            }
            var w = stop.pos / 20f * UNIT - before - at
            // Textul de după nu trece de margine, dacă are loc până la ea.
            if (stop.kind != "left") w = minOf(w, edge - at - segment)
            w = minOf(w, edge - at)
            text.setSpan(TabSpan(stop.leader, x * UNIT, Math.floor(w.toDouble()).toInt().coerceAtLeast(1) - 1), i, i + 1, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
        }
    }

    private fun buildLayout(
        text: PageText,
        paint: TextPaint,
        width: Float,
        align: String,
        spacing: LineSpacing,
        firstIndent: Float,
        restIndent: Float,
    ): StaticLayout {
        val builder = StaticLayout.Builder.obtain(text, 0, text.length, paint, Math.round(width * UNIT).coerceAtLeast(1))
            .setLineSpacing(spacing.add, spacing.mult)
            .setAlignment(
                when (align) {
                    "center" -> Layout.Alignment.ALIGN_CENTER
                    "right" -> Layout.Alignment.ALIGN_OPPOSITE
                    else -> Layout.Alignment.ALIGN_NORMAL
                }
            )
            .setIncludePad(false)
            .setBreakStrategy(Layout.BREAK_STRATEGY_SIMPLE)
            .setHyphenationFrequency(Layout.HYPHENATION_FREQUENCY_NONE)
        if (align == "both") builder.setJustificationMode(Layout.JUSTIFICATION_MODE_INTER_WORD)
        // Retrageri: primul rând / restul rândurilor.
        if (firstIndent > 0f || restIndent > 0f) {
            builder.setIndents(intArrayOf(Math.round(firstIndent * UNIT), Math.round(restIndent * UNIT)), intArrayOf(0, 0))
        }
        text.breaking = true
        return builder.build().also { text.breaking = false }
    }

    private fun lineSpacing(paint: TextPaint, line: Int, rule: String, text: SpannableStringBuilder): LineSpacing {
        val fm = paint.fontMetrics
        val drawn = fm.descent - fm.ascent
        // Android lasă deoparte distanța dintre rânduri cerută de font („leading”); Word o adună la înălțimea rândului.
        val natural = drawn + fm.leading
        if (rule != "auto" && text.isNotEmpty()) {
            text.setSpan(RowHeightSpan(line, rule == "atLeast", natural / drawn), 0, text.length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
            return LineSpacing(1f, 0f)
        }
        return when (rule) {
            "exact" -> LineSpacing(1f, line.toFloat() - drawn)
            "atLeast" -> LineSpacing(1f, maxOf(natural, line.toFloat()) - drawn)
            else -> LineSpacing((line / 240f).coerceIn(0.5f, 5f) * natural / drawn, 0f, natural / drawn)
        }
    }

    private fun appendStyled(sb: SpannableStringBuilder, raw: String, s: CharStyle) {
        if (raw.isEmpty()) return
        val text = Chars.shown(if (s.caps) raw.uppercase() else raw)
        val start = sb.length
        sb.append(text)
        val end = sb.length
        val scripted = s.vertAlign != VertAlign.NONE
        val size = s.sizeHalfPt / 2f * (if (scripted) 0.65f else 1f)
        val shift = when (s.vertAlign) {
            VertAlign.SUPER -> -s.sizeHalfPt / 2f * 0.35f
            VertAlign.SUB -> s.sizeHalfPt / 2f * 0.15f
            VertAlign.NONE -> 0f
        }
        sb.setSpan(RunSpan(fonts.typeface(FontKind.of(s.font), s.bold, s.italic), size, shift), start, end, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
        s.color?.let { sb.setSpan(ForegroundColorSpan(parseColor(it)), start, end, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE) }
        s.highlight?.let { sb.setSpan(BackgroundColorSpan(parseColor(it)), start, end, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE) }
        if (s.underline) sb.setSpan(UnderlineSpan(), start, end, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
        if (s.strike) sb.setSpan(StrikethroughSpan(), start, end, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
    }

    private fun paintFor(s: CharStyle): TextPaint =
        textPaint(fonts.typeface(FontKind.of(s.font), s.bold, s.italic), s.sizeHalfPt / 2f).apply {
            color = s.color?.let { parseColor(it) } ?: Color.BLACK
        }

    /** Fără litere legate („ti”, „fi” într-un singur semn): Word nu le leagă, iar la copierea din PDF se pierd. */
    private fun textPaint(tf: Typeface, size: Float) = TextPaint(Paint.ANTI_ALIAS_FLAG or Paint.SUBPIXEL_TEXT_FLAG or Paint.LINEAR_TEXT_FLAG).apply {
        typeface = tf
        textSize = size * UNIT
        color = Color.BLACK
        hinting = Paint.HINTING_OFF
        fontFeatureSettings = "'liga' 0, 'clig' 0"
    }

    private fun loadImage(rel: String?, cx: Long, cy: Long, maxWidth: Float, fromNote: Boolean, align: String): Img {
        val bytes = rel?.let { snap.images[DocSnapshot.imageKey(it, fromNote)] }
        val sized = cx > 0 && cy > 0
        val bmp = bytes?.takeIf { sink != null || !sized }?.let { Pictures.decode(it, 2400) }
        var w = if (cx > 0) cx / 12700f else bmp?.let { it.width * 0.75f } ?: 200f
        var h = if (cy > 0) cy / 12700f else bmp?.let { it.height * 0.75f } ?: 60f
        if (w > maxWidth && w > 0f) {
            h *= maxWidth / w
            w = maxWidth
        }
        val maxH = pageHeightAvailable() * 0.95f
        if (h > maxH && h > 0f) {
            w *= maxH / h
            h = maxH
        }
        return Img(bmp, w, h, align)
    }

    // ---------------- Conținut fără pagini (celule, note) ----------------

    private fun layoutContainer(blocks: List<Any>, width: Float): List<Any> = blocks.mapIndexedNotNull { i, b ->
        when (b) {
            is PSnap -> layoutParagraph(b, width).also { applyNeighbours(it, blocks.getOrNull(i - 1), blocks.getOrNull(i + 1)) }
            is TSnap -> layoutTable(b, width)
            else -> null
        }
    }

    /** Spațiile față de vecini: „fără spațiu între paragrafe de același stil” și cel mai mare dintre „după” și „înainte”. */
    private fun applyNeighbours(lp: LaidPara, prev: Any?, next: Any?) {
        if (prev is PSnap) {
            val sameStyle = prev.f.styleId == lp.styleId
            val prevAfter = if (sameStyle && prev.f.contextualSpacing) 0f else prev.f.spaceAfter / 20f
            if (sameStyle && lp.contextual) lp.spaceBefore = 0f
            else if (!snap.addsParagraphSpacing) lp.spaceBefore = (lp.spaceBefore - prevAfter).coerceAtLeast(0f)
        }
        if (lp.contextual && next is PSnap && next.f.styleId == lp.styleId) lp.spaceAfter = 0f
    }

    private fun flowHeight(item: Any): Float = when (item) {
        is LaidPara -> item.height
        is LaidTable -> item.rows.sumOf { it.height.toDouble() }.toFloat()
        else -> 0f
    }

    /** Desenează un element fără să-l împartă pe pagini. Întoarce înălțimea. */
    private fun drawFlow(c: Canvas, item: Any, x0: Float, y0: Float): Float {
        when (item) {
            is LaidPara -> {
                var yy = y0 + item.spaceBefore
                for (img in item.images) {
                    drawImage(c, img, x0 + item.x, item.width, yy)
                    yy += img.h
                }
                item.pieces.forEachIndexed { pi, piece ->
                    if (item.shading != null) {
                        fillPaint.color = item.shading
                        c.drawRect(x0, yy, x0 + item.width + item.x, yy + piece.height, fillPaint)
                    }
                    c.save()
                    c.translate(x0 + item.x, yy)
                    piece.draw(c)
                    c.restore()
                    if (pi == 0 && item.label != null && item.labelPaint != null) {
                        drawText(c, item.label, x0 + item.labelX, yy + piece.firstBaseline, item.labelPaint)
                    }
                    yy += piece.height
                }
                return item.height
            }
            is LaidTable -> {
                var yy = y0
                for (row in item.rows) {
                    drawRow(c, row, x0 + item.x, yy)
                    yy += row.height
                }
                return yy - y0
            }
        }
        return 0f
    }

    // ---------------- Tabele ----------------

    private fun layoutTable(t: TSnap, areaWidth: Float): LaidTable {
        val grid = t.gridWidths.map { it / 20f }
        val total = grid.sum()
        val scale = if (total > areaWidth || total <= 0f) areaWidth / total.coerceAtLeast(1f) else 1f
        val cols = if (grid.isEmpty()) null else grid.map { it * scale }
        val rows = t.rows.map { row ->
            val n = row.cells.sumOf { it.gridSpan }.coerceAtLeast(1)
            var col = 0
            var cx = 0f
            val cells = row.cells.map { cell ->
                val w = if (cols != null) {
                    cols.subList(col.coerceAtMost(cols.size), (col + cell.gridSpan).coerceAtMost(cols.size)).sum()
                        .takeIf { it > 0f } ?: (areaWidth / n * cell.gridSpan)
                } else areaWidth / n * cell.gridSpan
                col += cell.gridSpan
                val inner = (w - 2 * CELL_PAD).coerceAtLeast(10f)
                val content = if (cell.vMerge == "continue") emptyList() else layoutContainer(cell.blocks, inner)
                val lc = LaidCell(cell, cx, w, content, cell.shading?.let { parseColor(it) })
                cx += w
                lc
            }
            val h = cells.maxOfOrNull { c -> c.content.sumOf { flowHeight(it).toDouble() }.toFloat() + 2 * CELL_PAD_V } ?: 0f
            val notes = cells.flatMap { c ->
                c.content.allParagraphs().flatMap { p ->
                    p.content.info.mapNotNull { ci -> ci.atom?.takeIf { it.kind == AtomKind.FOOTNOTE_REF }?.noteId }
                }
            }.distinct()
            LaidRow(cells, h, notes)
        }
        return LaidTable(rows, 0f, t.rows.takeWhile { it.isHeader }.size)
    }

    /** Rândurile de la începutul tabelului care rămân pe aceeași pagină, dacă încap în [room]; altfel, doar primul. */
    private fun tableStart(t: LaidTable, room: Float): List<LaidRow> {
        val rows = t.rows.take(t.together)
        val notes = rows.flatMap { it.notes }.distinct()
        val need = TABLE_GAP + rows.sumOf { it.height.toDouble() } + notes.sumOf { noteHeight(it).toDouble() } + noteSeparator
        return if (need <= room) rows else rows.take(1)
    }

    private fun placeTable(id: Long, t: LaidTable) {
        y += TABLE_GAP
        val start = tableStart(t, pageHeightAvailable())
        t.rows.forEachIndexed { i, row ->
            // Capul de tabel nu rămâne singur jos pe pagină: trece mai departe odată cu primul rând.
            val group = if (i == 0) start else listOf(row)
            val need = group.sumOf { it.height.toDouble() }.toFloat()
            val fresh = group.flatMap { it.notes }.distinct().filter { it !in placedNotes }
            val notesH = fresh.sumOf { noteHeight(it).toDouble() }.toFloat() +
                if (pageNotes.isEmpty() && fresh.isNotEmpty()) noteSeparator else 0f
            if (y + need + notesH > bottomLimit && pageHasContent) breakPage()
            markBlock(id)
            canvas?.let { drawRow(it, row, left + t.x, y) }
            y += row.height
            row.notes.filter { it !in placedNotes }.forEach { addNote(it) }
            pageHasContent = true
        }
        y += 4f
    }

    private fun drawRow(c: Canvas, row: LaidRow, x0: Float, y0: Float) {
        for (cell in row.cells) {
            val rect = RectF(x0 + cell.x, y0, x0 + cell.x + cell.w, y0 + row.height)
            if (cell.shading != null) {
                fillPaint.color = cell.shading
                c.drawRect(rect, fillPaint)
            }
            var yy = y0 + CELL_PAD_V
            for (item in cell.content) yy += drawFlow(c, item, rect.left + CELL_PAD, yy)
            // Chenare: la celulele unite pe verticală nu desenăm linia dintre ele.
            c.drawLine(rect.left, rect.top, rect.left, rect.bottom, linePaint)
            c.drawLine(rect.right, rect.top, rect.right, rect.bottom, linePaint)
            c.drawLine(rect.left, rect.bottom, rect.right, rect.bottom, linePaint)
            if (cell.cell.vMerge != "continue") c.drawLine(rect.left, rect.top, rect.right, rect.top, linePaint)
        }
    }

    companion object {
        const val FOOTER_LINE = 13f
        const val TABLE_GAP = 2f
        /** Tabulatorii obișnuiți din Word: din 1,27 în 1,27 cm. */
        const val TAB = 36f
        /** De la atâția tabulatori într-un paragraf, restul au lățime fixă (fiecare cere o așezare a textului de dinainte). */
        const val MAX_TABS = 200
        const val CELL_PAD = 5.4f
        const val CELL_PAD_V = 1f

        fun parseColor(hex: String): Int = try {
            (0xFF000000.toInt()) or hex.toInt(16)
        } catch (_: NumberFormatException) {
            Color.BLACK
        }

        fun formatPageNumber(n: Int, fmt: String?): String = when (fmt) {
            "lowerRoman" -> roman(n).lowercase()
            "upperRoman" -> roman(n)
            "lowerLetter" -> letter(n).lowercase()
            "upperLetter" -> letter(n)
            else -> n.toString()
        }

        private fun roman(n0: Int): String {
            if (n0 <= 0) return n0.toString()
            var n = n0
            val sb = StringBuilder()
            val v = intArrayOf(1000, 900, 500, 400, 100, 90, 50, 40, 10, 9, 5, 4, 1)
            val s = arrayOf("M", "CM", "D", "CD", "C", "XC", "L", "XL", "X", "IX", "V", "IV", "I")
            for (i in v.indices) while (n >= v[i]) { sb.append(s[i]); n -= v[i] }
            return sb.toString()
        }

        private fun letter(n: Int): String {
            if (n <= 0) return n.toString()
            val ch = 'A' + (n - 1) % 26
            return ch.toString().repeat((n - 1) / 26 + 1)
        }
    }
}

private fun List<Any>.allParagraphs(): List<PSnap> = flatMap { item ->
    when (item) {
        is LaidPara -> listOf(item.p)
        is LaidTable -> item.rows.flatMap { r -> r.cells.flatMap { it.content.allParagraphs() } }
        else -> emptyList()
    }
}
