package com.editordocs.app.pdf

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.text.Layout
import android.text.SpannableStringBuilder
import android.text.Spanned
import android.text.StaticLayout
import android.text.TextPaint
import android.text.style.BackgroundColorSpan
import android.text.style.ForegroundColorSpan
import android.text.style.MetricAffectingSpan
import android.text.style.StrikethroughSpan
import android.text.style.UnderlineSpan
import com.editordocs.app.core.AtomKind
import com.editordocs.app.core.Block
import com.editordocs.app.core.CharStyle
import com.editordocs.app.core.Chars
import com.editordocs.app.core.Container
import com.editordocs.app.core.ContainerKind
import com.editordocs.app.core.DocxDocument
import com.editordocs.app.core.FontKind
import com.editordocs.app.core.PageSetup
import com.editordocs.app.core.ParagraphBlock
import com.editordocs.app.core.TableBlock
import com.editordocs.app.core.TableCell
import com.editordocs.app.core.VertAlign
import com.editordocs.app.ui.editor.AppFonts
import java.io.ByteArrayOutputStream

/**
 * Creează un PDF din document, cu pagini, margini, fonturi și note de subsol ca în Word.
 * Toate măsurile sunt în puncte (1/72 inch); twips / 20 = puncte.
 */
object DocPdfExporter {
    /** Creează PDF-ul. [snap] se face pe firul principal; restul poate rula în fundal. */
    fun export(context: Context, snap: DocSnapshot): ByteArray = Exporter(context, snap, draw = true).run().first!!

    /** Doar împarte documentul în pagini (fără desen), pentru afișarea paginilor în editor. */
    fun paginate(context: Context, snap: DocSnapshot): PageMap = Exporter(context, snap, draw = false).run().second
}

/** Schimbă fontul și mărimea unei porțiuni de text. */
private class RunSpan(val tf: Typeface, val size: Float, val shift: Float) : MetricAffectingSpan() {
    override fun updateDrawState(tp: TextPaint) = apply(tp)
    override fun updateMeasureState(tp: TextPaint) = apply(tp)
    private fun apply(tp: TextPaint) {
        tp.typeface = tf
        tp.textSize = size
        if (shift != 0f) tp.baselineShift += shift.toInt()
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
    val pageBreakBefore: Boolean,
    val sectionEnd: Boolean,
) {
    val imagesHeight get() = images.sumOf { it.h.toDouble() }.toFloat()
    val height get() = spaceBefore + imagesHeight + pieces.sumOf { it.layout.height.toDouble() }.toFloat() + spaceAfter
}

private class Piece(val layout: StaticLayout, val noteAt: List<Pair<Int, String>>) {
    /** Notele de subsol din rândul [line]. */
    fun notesOnLine(line: Int): List<String> =
        noteAt.filter { layout.getLineForOffset(it.first) == line }.map { it.second }
}

private class Img(val bitmap: Bitmap?, val w: Float, val h: Float, val align: String)

private class LaidTable(val rows: List<LaidRow>, val x: Float)
private class LaidRow(val cells: List<LaidCell>, val height: Float, val notes: List<String>)
private class LaidCell(val cell: CellSnap, val x: Float, val w: Float, val content: List<Any>, val shading: Int?)

private class Exporter(val context: Context, val snap: DocSnapshot, val draw: Boolean) {
    private val pdf = if (draw) PdfDocument() else null
    private val sections = snap.sections
    private var sectionIndex = 0
    private var setup: PageSetup = sections.first().first

    // Pentru harta paginilor
    private val blockPage = HashMap<Long, Int>()
    private val notesByPage = ArrayList<List<String>>()
    private val pageLabels = ArrayList<String>()

    private var page: PdfDocument.Page? = null
    private var canvas: Canvas? = null
    private var physicalPage = 0
    private var pageNumber = 0
    private var pageNumberFormat: String? = null
    /** Poziția curentă de la marginea de sus a foii. */
    private var y = 0f
    private var pageHasContent = false
    private val pageNotes = ArrayList<String>()
    private var notesHeight = 0f
    private val placedNotes = HashSet<String>()

    private val noteLayouts = HashMap<String, List<Any>>()
    private val noteContainers = snap.notes

    private val linePaint = Paint().apply { color = Color.BLACK; strokeWidth = 0.5f; style = Paint.Style.STROKE }
    private val fillPaint = Paint().apply { style = Paint.Style.FILL }

    private val left get() = setup.left / 20f
    private val contentWidth get() = setup.contentWidth / 20f
    private val bottomLimit get() = setup.height / 20f - setup.bottom / 20f - notesBlockHeight()

    private fun notesBlockHeight() = if (pageNotes.isEmpty()) 0f else notesHeight + NOTE_SEPARATOR

    fun run(): Pair<ByteArray?, PageMap> {
        startSection()
        newPage()
        val blocks = snap.body
        for ((i, b) in blocks.withIndex()) {
            when (b) {
                is PSnap -> {
                    val lp = layoutParagraph(b, contentWidth)
                    val next = blocks.getOrNull(i + 1)
                    applyContextual(lp, blocks.getOrNull(i - 1), next)
                    placeParagraph(lp, next)
                    if (lp.sectionEnd) {
                        finishPage()
                        sectionIndex++
                        startSection()
                        newPage()
                    }
                }
                is TSnap -> placeTable(b.id, layoutTable(b, contentWidth))
            }
        }
        finishPage()
        val map = PageMap(blockPage, notesByPage, pageLabels)
        if (pdf == null) return null to map
        val out = ByteArrayOutputStream()
        pdf.writeTo(out)
        pdf.close()
        return out.toByteArray() to map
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
        if (pdf != null) {
            val info = PdfDocument.PageInfo.Builder((setup.width / 20f).toInt(), (setup.height / 20f).toInt(), physicalPage).create()
            page = pdf.startPage(info)
            canvas = page!!.canvas
        }
        pageOpen = true
        y = setup.top / 20f
        pageHasContent = false
        pageNotes.clear()
        notesHeight = 0f
    }

    private var pageOpen = false

    private fun finishPage() {
        if (!pageOpen) return
        pageOpen = false
        notesByPage.add(pageNotes.toList())
        val pg = page ?: return
        val c = canvas!!
        drawNotes(c)
        drawFooter(c)
        pdf!!.finishPage(pg)
        page = null
        canvas = null
    }

    private fun breakPage() {
        finishPage()
        newPage()
    }

    private fun drawNotes(c: Canvas) {
        if (pageNotes.isEmpty()) return
        var ny = setup.height / 20f - setup.bottom / 20f - notesHeight
        c.drawLine(left, ny - NOTE_SEPARATOR / 2, left + 144f, ny - NOTE_SEPARATOR / 2, linePaint)
        for (id in pageNotes) {
            for (item in noteLayouts[id].orEmpty()) {
                ny += drawFlow(c, item, left, ny)
            }
        }
    }

    private fun drawFooter(c: Canvas) {
        val tpl = sections.getOrNull(sectionIndex)?.second ?: return
        val paint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = AppFonts.typeface(context, FontKind.of(snap.footerFont), false, false)
            textSize = 11f
            color = Color.BLACK
        }
        var fy = setup.height / 20f - setup.footer / 20f - (tpl.lines.size - 1) * 13f
        for ((text, align) in tpl.lines) {
            val s = text.replace("{PAGE}", formatPageNumber(pageNumber, pageNumberFormat)).replace('\t', ' ').trim()
            val w = paint.measureText(s)
            val x = when (align) {
                "center" -> left + (contentWidth - w) / 2
                "right" -> left + contentWidth - w
                else -> left
            }
            c.drawText(s, x, fy, paint)
            fy += 13f
        }
    }

    // ---------------- Paragrafe ----------------

    private fun placeParagraph(lp: LaidPara, next: Any?) {
        if (lp.pageBreakBefore && pageHasContent) breakPage()
        // „Păstrează cu următorul” (titluri): nu lăsa titlul singur la capătul paginii.
        if (lp.keepNext && pageHasContent && next is PSnap) {
            val nextLp = layoutParagraph(next, contentWidth)
            val firstLines = nextLp.pieces.firstOrNull()?.layout?.let { l -> l.getLineBottom(minOf(1, l.lineCount - 1)).toFloat() } ?: 0f
            val need = lp.height + nextLp.spaceBefore + nextLp.imagesHeight + firstLines
            if (y + need > bottomLimit && need < pageHeightAvailable()) breakPage()
        }
        y += lp.spaceBefore
        for (img in lp.images) {
            if (y + img.h > bottomLimit && pageHasContent) breakPage()
            markBlock(lp.p.id)
            canvas?.let { drawImage(it, img, left + lp.x, lp.width, y) }
            y += img.h
            pageHasContent = true
        }
        lp.pieces.forEachIndexed { pi, piece ->
            if (pi > 0) breakPage()
            placeLines(lp, piece, pi == 0)
        }
        y += lp.spaceAfter
    }

    private fun pageHeightAvailable() = (setup.height - setup.top - setup.bottom) / 20f

    private fun placeLines(lp: LaidPara, piece: Piece, first: Boolean) {
        val layout = piece.layout
        var line = 0
        while (line < layout.lineCount) {
            // Câte rânduri încap pe pagina curentă, cu notele lor de subsol.
            var end = line
            var extraNotes = 0f
            val newNotes = ArrayList<String>()
            while (end < layout.lineCount) {
                val lineH = (layout.getLineBottom(end) - layout.getLineTop(line)).toFloat()
                val notes = piece.notesOnLine(end).filter { it !in placedNotes && it !in newNotes }
                val notesH = notes.sumOf { noteHeight(it).toDouble() }.toFloat()
                val sep = if (pageNotes.isEmpty() && newNotes.isEmpty() && notes.isNotEmpty()) NOTE_SEPARATOR else 0f
                val limit = setup.height / 20f - setup.bottom / 20f - notesBlockHeight() - extraNotes - notesH - sep
                if (y + lineH > limit && (end > line || pageHasContent)) break
                extraNotes += notesH + sep
                newNotes.addAll(notes)
                end++
            }
            if (end == line) {
                breakPage()
                continue
            }
            markBlock(lp.p.id)
            canvas?.let { drawLines(it, lp, layout, line, end, first && line == 0) }
            y += (layout.getLineBottom(end - 1) - layout.getLineTop(line)).toFloat()
            for (n in newNotes) addNote(n)
            pageHasContent = true
            line = end
            if (line < layout.lineCount) breakPage()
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

    private fun drawLines(c: Canvas, lp: LaidPara, layout: StaticLayout, from: Int, to: Int, withLabel: Boolean) {
        val top = layout.getLineTop(from).toFloat()
        val bottom = layout.getLineBottom(to - 1).toFloat()
        val x = left + lp.x
        if (lp.shading != null) {
            fillPaint.color = lp.shading
            c.drawRect(left, y, left + contentWidth, y + bottom - top, fillPaint)
        }
        c.save()
        c.translate(x, y - top)
        c.clipRect(-x, top, lp.width + 400f, bottom)
        layout.draw(c)
        c.restore()
        if (withLabel && lp.label != null && lp.labelPaint != null) {
            c.drawText(lp.label, left + lp.labelX, y + layout.getLineBaseline(0) - top, lp.labelPaint)
        }
    }

    private fun drawImage(c: Canvas, img: Img, x: Float, width: Float, top: Float) {
        val bmp = img.bitmap ?: return
        val ix = when (img.align) {
            "center" -> x + (width - img.w) / 2
            "right" -> x + width - img.w
            else -> x
        }
        c.drawBitmap(bmp, null, RectF(ix, top, ix + img.w, top + img.h), Paint(Paint.FILTER_BITMAP_FLAG))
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
                    else -> {}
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
            appendStyled(sb, text, info.style)
            i = j
        }
        pieces.add(sb to notes)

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
            val labelEnd = labelX + labelPaint.measureText(label) + 3f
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
            Piece(
                buildLayout(text, paint, layoutWidth, f.align, f.line, f.lineRule, if (idx == 0) firstIndent else 0f, restIndent),
                noteList,
            )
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
            pageBreakBefore = f.pageBreakBefore,
            sectionEnd = p.sectionEnd,
        )
    }

    private fun buildLayout(
        text: CharSequence,
        paint: TextPaint,
        width: Float,
        align: String,
        line: Int,
        lineRule: String,
        firstIndent: Float,
        restIndent: Float,
    ): StaticLayout {
        val w = width
        val builder = StaticLayout.Builder.obtain(text, 0, text.length, paint, w.toInt().coerceAtLeast(1))
            .setAlignment(
                when (align) {
                    "center" -> Layout.Alignment.ALIGN_CENTER
                    "right" -> Layout.Alignment.ALIGN_OPPOSITE
                    else -> Layout.Alignment.ALIGN_NORMAL
                }
            )
            .setIncludePad(false)
            .setBreakStrategy(Layout.BREAK_STRATEGY_HIGH_QUALITY)
            .setHyphenationFrequency(Layout.HYPHENATION_FREQUENCY_NONE)
        if (align == "both") builder.setJustificationMode(Layout.JUSTIFICATION_MODE_INTER_WORD)
        // Retrageri: primul rând / restul rândurilor.
        if (firstIndent > 0f || restIndent > 0f) {
            builder.setIndents(intArrayOf(firstIndent.toInt(), restIndent.toInt()), intArrayOf(0, 0))
        }
        val fm = paint.fontMetrics
        val natural = fm.descent - fm.ascent
        when (lineRule) {
            "exact" -> builder.setLineSpacing(line / 20f - natural, 1f)
            "atLeast" -> builder.setLineSpacing(maxOf(0f, line / 20f - natural), 1f)
            else -> builder.setLineSpacing(0f, (line / 240f).coerceIn(0.5f, 5f))
        }
        return builder.build()
    }

    private fun appendStyled(sb: SpannableStringBuilder, raw: String, s: CharStyle) {
        if (raw.isEmpty()) return
        val text = if (s.caps) raw.uppercase() else raw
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
        sb.setSpan(RunSpan(AppFonts.typeface(context, FontKind.of(s.font), s.bold, s.italic), size, shift), start, end, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
        s.color?.let { sb.setSpan(ForegroundColorSpan(parseColor(it)), start, end, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE) }
        s.highlight?.let { sb.setSpan(BackgroundColorSpan(parseColor(it)), start, end, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE) }
        if (s.underline) sb.setSpan(UnderlineSpan(), start, end, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
        if (s.strike) sb.setSpan(StrikethroughSpan(), start, end, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
    }

    private fun paintFor(s: CharStyle): TextPaint = TextPaint(Paint.ANTI_ALIAS_FLAG or Paint.SUBPIXEL_TEXT_FLAG).apply {
        typeface = AppFonts.typeface(context, FontKind.of(s.font), s.bold, s.italic)
        textSize = s.sizeHalfPt / 2f
        color = s.color?.let { parseColor(it) } ?: Color.BLACK
    }

    private fun loadImage(rel: String?, cx: Long, cy: Long, maxWidth: Float, fromNote: Boolean, align: String): Img {
        val bytes = rel?.let { snap.images[DocSnapshot.imageKey(it, fromNote)] }
        val bmp = bytes?.takeIf { draw || cx <= 0 || cy <= 0 }?.let {
            try {
                val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                BitmapFactory.decodeByteArray(it, 0, it.size, bounds)
                var sample = 1
                while (bounds.outWidth / sample > 2400) sample *= 2
                BitmapFactory.decodeByteArray(it, 0, it.size, BitmapFactory.Options().apply { inSampleSize = sample })
            } catch (_: Throwable) {
                null
            }
        }
        var w = if (cx > 0) cx / 12700f else (bmp?.width?.toFloat() ?: 0f) * 0.75f
        var h = if (cy > 0) cy / 12700f else (bmp?.height?.toFloat() ?: 0f) * 0.75f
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
            is PSnap -> layoutParagraph(b, width).also { applyContextual(it, blocks.getOrNull(i - 1), blocks.getOrNull(i + 1)) }
            is TSnap -> layoutTable(b, width)
            else -> null
        }
    }

    /** „Fără spațiu între paragrafe de același stil” (contextualSpacing). */
    private fun applyContextual(lp: LaidPara, prev: Any?, next: Any?) {
        if (!lp.contextual) return
        if (prev is PSnap && prev.f.styleId == lp.styleId) lp.spaceBefore = 0f
        if (next is PSnap && next.f.styleId == lp.styleId) lp.spaceAfter = 0f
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
                    val l = piece.layout
                    if (item.shading != null) {
                        fillPaint.color = item.shading
                        c.drawRect(x0, yy, x0 + item.width + item.x, yy + l.height, fillPaint)
                    }
                    c.save()
                    c.translate(x0 + item.x, yy)
                    l.draw(c)
                    c.restore()
                    if (pi == 0 && item.label != null && item.labelPaint != null) {
                        c.drawText(item.label, x0 + item.labelX, yy + l.getLineBaseline(0), item.labelPaint)
                    }
                    yy += l.height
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
        return LaidTable(rows, 0f)
    }

    private fun placeTable(id: Long, t: LaidTable) {
        y += 2f
        for (row in t.rows) {
            val notes = row.notes.filter { it !in placedNotes }
            val notesH = notes.sumOf { noteHeight(it).toDouble() }.toFloat() +
                if (pageNotes.isEmpty() && notes.isNotEmpty()) NOTE_SEPARATOR else 0f
            if (y + row.height + notesH > bottomLimit && pageHasContent) breakPage()
            markBlock(id)
            canvas?.let { drawRow(it, row, left + t.x, y) }
            y += row.height
            notes.forEach { addNote(it) }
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
        const val NOTE_SEPARATOR = 12f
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
