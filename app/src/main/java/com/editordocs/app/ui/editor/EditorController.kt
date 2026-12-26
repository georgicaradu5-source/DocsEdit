package com.editordocs.app.ui.editor

import com.editordocs.app.core.CommentSpot
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.BaselineShift
import androidx.compose.ui.text.style.TextDecoration
import com.editordocs.app.core.CharStyle
import com.editordocs.app.core.Chars
import com.editordocs.app.core.Container
import com.editordocs.app.core.ContainerKind
import com.editordocs.app.core.DocxDocument
import com.editordocs.app.core.EditNotice
import com.editordocs.app.core.ParagraphBlock
import com.editordocs.app.core.VertAlign
import com.mohamedrejeb.richeditor.model.RichTextState
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.launch

/** Caracter invizibil pus la începutul editorului, ca să știm când apeși Backspace la început de paragraf. */
private const val SENTINEL = '​'

/**
 * Leagă documentul de ecran. Un singur paragraf e editabil la un moment dat (cel atins);
 * restul sunt afișate. Modificările se trimit documentului la scurt timp după ce te oprești din scris.
 */
class EditorController(val doc: DocxDocument, private val scope: CoroutineScope) {

    /** Crește la fiecare schimbare a documentului (pentru reafișare). */
    var revision by mutableIntStateOf(0)
        private set

    var active by mutableStateOf<ParagraphBlock?>(null)
        private set

    var editor by mutableStateOf<RichTextState?>(null)
        private set

    /** Mărimea afișării: câți sp înseamnă un punct din document. */
    var zoom by mutableFloatStateOf(1.25f)
        private set

    /** Cerere de derulare până la un paragraf (de ex. o notă de subsol). */
    var scrollTarget by mutableStateOf<ParagraphBlock?>(null)

    /** Pe ce text stau comentariile din Word; se reface la fiecare schimbare a documentului. */
    val commentSpots: Map<ParagraphBlock, List<CommentSpot>> by derivedStateOf<Map<ParagraphBlock, List<CommentSpot>>> { if (revision < 0) emptyMap() else doc.commentSpots() }

    /** Comentariile atinse, arătate în panoul de jos (null = panoul e închis). */
    var openComments by mutableStateOf<OpenComments?>(null)

    val focusRequester = FocusRequester()

    /** Chemat chiar înainte ca un alt paragraf să devină editabil (ecranul își notează unde e). */
    var beforeActivate: ((ParagraphBlock) -> Unit)? = null

    private var activeBase = CharStyle()
    private var watchJob: Job? = null
    private var commitJob: Job? = null
    private var pendingEdits by mutableStateOf(false)
    /** Documentul are deja ce ai scris (l-a luat ciorna), dar ecranul nu s-a refăcut încă. */
    private var unshown = false
    private var ignoreChanges = false
    /** Textul din editor la ultima verificare (fără caracterul de la început). */
    private var lastText = ""

    val hasUnsavedChanges get() = pendingEdits || doc.hasUnsavedChanges

    /** Ce trebuie spus omului după o ștergere (comentariu rămas fără text, câmp dispărut), sau null. */
    var notice by mutableStateOf<EditNotice?>(null)

    fun bump() {
        unshown = false
        doc.takeNotice()?.let { notice = it }
        revision++
    }

    // ---------- Activarea unui paragraf ----------

    /** Face paragraful [p] editabil, cu cursorul la [offset]. */
    fun activate(p: ParagraphBlock, offset: Int, selectionEnd: Int = offset) {
        if (active === p && editor != null) {
            editor?.selection = TextRange(offset + 1, selectionEnd + 1)
            return
        }
        beforeActivate?.invoke(p)
        commit()
        deactivateInternal()
        val base = doc.baseStyle(p)
        val st = RichTextState()
        ignoreChanges = true
        st.setText(SENTINEL + Chars.shown(p.content.text), TextRange(1))
        // Fiecare porțiune primește stilul ei complet, ca butoanele să arate starea reală.
        val c = p.content
        var i = 0
        while (i < c.length) {
            val s = c.info[i].style
            var j = i + 1
            while (j < c.length && c.info[j].style == s) j++
            st.addSpanStyle(s.toSpanStyle(zoom), TextRange(i + 1, j + 1))
            i = j
        }
        val len = c.length
        st.selection = TextRange(offset.coerceIn(0, len) + 1, selectionEnd.coerceIn(0, len) + 1)
        ignoreChanges = false
        activeBase = base
        lastText = Chars.shown(c.text)
        active = p
        editor = st
        pendingEdits = false
        watch(p, st)
    }

    fun deactivate() {
        commit()
        deactivateInternal()
        bump()
    }

    private fun deactivateInternal() {
        watchJob?.cancel()
        commitJob?.cancel()
        watchJob = null
        commitJob = null
        active = null
        editor = null
    }

    private fun watch(p: ParagraphBlock, st: RichTextState) {
        watchJob = scope.launch {
            snapshotFlow { st.annotatedString }.drop(1).collect { ann ->
                if (ignoreChanges || editor !== st) return@collect
                val text = ann.text
                when {
                    !text.startsWith(SENTINEL) -> {
                        // Doar Backspace la începutul paragrafului șterge caracterul ascuns și lasă restul neatins.
                        // (Dacă ai selectat tot și ai scris peste, e o modificare obișnuită.)
                        if (text == lastText) onBackspaceAtStart(p, st) else repairStart(p, st)
                    }
                    '\n' in text -> onEnter()
                    else -> {
                        lastText = text.substring(1)
                        val sel = st.selection
                        if (sel.min == 0) st.selection = TextRange(maxOf(1, sel.start), maxOf(1, sel.end))
                        pendingEdits = true
                        scheduleCommit()
                    }
                }
            }
        }
    }

    private fun scheduleCommit() {
        commitJob?.cancel()
        commitJob = scope.launch {
            delay(900)
            commit()
        }
    }

    /** Citește textul și stilurile din editor (fără caracterul de la început). */
    private fun readEditor(st: RichTextState): Pair<String, List<CharStyle>> {
        val ann = st.annotatedString
        val full = ann.text
        val start = if (full.startsWith(SENTINEL)) 1 else 0
        val text = full.substring(start)
        val styles = Array(text.length) { activeBase }
        for (range in ann.spanStyles) {
            val from = maxOf(range.start, start)
            val to = minOf(range.end, full.length)
            for (k in from until to) styles[k - start] = styles[k - start].applySpan(range.item, zoom)
        }
        return text to styles.toList()
    }

    /** Unde e cursorul în textul dat de [readEditor], sau -1 dacă e selectată o porțiune. */
    private fun caretOf(st: RichTextState): Int {
        if (!st.selection.collapsed) return -1
        val start = if (st.annotatedString.text.startsWith(SENTINEL)) 1 else 0
        return (st.selection.max - start).coerceAtLeast(0)
    }

    /** Trimite documentului ce s-a scris în editor; de aici, „Anulează” ia separat ce mai scrii. */
    fun commit() {
        commitJob?.cancel()
        if (sendEdits() || unshown) bump()
        doc.history.close()
    }

    /**
     * La fel, dar pentru ciornă: scrisul continuă, iar „Anulează” îl ia tot, ca și cum ciorna nu s-ar fi scris.
     * Nici ecranul nu se reface acum, ci la prima pauză: o literă venită exact cât se așază lista la loc închidea aplicația.
     */
    fun commitForDraft() {
        doc.history.leaveOpen { if (sendEdits()) unshown = true }
    }

    /** Întoarce dacă documentul s-a schimbat. */
    private fun sendEdits(): Boolean {
        val p = active ?: return false
        val st = editor ?: return false
        if (!pendingEdits) return false
        val (text, styles) = readEditor(st)
        val result = doc.applyEdit(
            p, text.replace("\n", ""), styles.filterIndexed { i, _ -> text[i] != '\n' },
            caret = if ('\n' in text) -1 else caretOf(st),
        )
        pendingEdits = false
        return result.isNotEmpty()
    }

    private fun onEnter() {
        val p = active ?: return
        val st = editor ?: return
        val (text, styles) = readEditor(st)
        // Doar primul Enter contează; dacă s-au lipit mai multe rânduri, fiecare devine paragraf.
        val result = doc.applyEdit(p, text, styles, caret = caretOf(st))
        pendingEdits = false
        deactivateInternal()
        bump()
        val target = result.last()
        activate(target, 0)
    }

    /** Pune la loc caracterul ascuns de la început, păstrând ce ai scris. */
    private fun repairStart(p: ParagraphBlock, st: RichTextState) {
        val (text, styles) = readEditor(st)
        val cursor = st.selection.max
        doc.applyEdit(p, text.replace("\n", ""), styles.filterIndexed { i, _ -> text[i] != '\n' })
        pendingEdits = false
        deactivateInternal()
        bump()
        activate(p, cursor.coerceAtMost(p.content.length))
    }

    private fun onBackspaceAtStart(p: ParagraphBlock, st: RichTextState) {
        val (text, styles) = readEditor(st)
        doc.applyEdit(p, text, styles)
        doc.history.close()
        pendingEdits = false
        val merged = doc.mergeWithPrevious(p)
        deactivateInternal()
        bump()
        if (merged != null) {
            activate(merged.first, merged.second)
        } else {
            activate(p, 0) // primul paragraf: nu avem cu ce uni
        }
    }

    // ---------- Formatarea textului (paragraful activ) ----------

    private fun currentStyle(): SpanStyle? = editor?.currentSpanStyle

    val isBold get() = (currentStyle()?.fontWeight ?: if (activeBase.bold) FontWeight.Bold else FontWeight.Normal).weight >= 600
    val isItalic get() = (currentStyle()?.fontStyle ?: if (activeBase.italic) FontStyle.Italic else FontStyle.Normal) == FontStyle.Italic
    val isUnderline get() = currentStyle()?.textDecoration?.contains(TextDecoration.Underline) ?: activeBase.underline
    val isStrike get() = currentStyle()?.textDecoration?.contains(TextDecoration.LineThrough) ?: activeBase.strike
    val vertAlign: VertAlign
        get() {
            val m = currentStyle()?.baselineShift?.multiplier ?: return activeBase.vertAlign
            return if (m > 0.1f) VertAlign.SUPER else if (m < -0.1f) VertAlign.SUB else VertAlign.NONE
        }
    val currentSizePt: Float
        get() {
            val st = editor ?: return activeBase.sizeHalfPt / 2f
            val s = st.currentSpanStyle.fontSize
            val scale = if (vertAlign != VertAlign.NONE) 0.65f else 1f
            return if (s.value.isNaN() || s.value <= 0f) activeBase.sizeHalfPt / 2f else s.value / scale / zoom
        }
    val currentFontName: String
        get() = AppFonts.kindOf(currentStyle()?.fontFamily)?.displayName
            ?: com.editordocs.app.core.FontKind.of(activeBase.font).displayName

    private fun apply(style: SpanStyle) {
        val st = editor ?: return
        st.addSpanStyle(style)
        pendingEdits = true
        scheduleCommit()
    }

    fun toggleBold() = apply(SpanStyle(fontWeight = if (isBold) FontWeight.Normal else FontWeight.Bold))
    fun toggleItalic() = apply(SpanStyle(fontStyle = if (isItalic) FontStyle.Normal else FontStyle.Italic))

    private fun setDecoration(underline: Boolean, strike: Boolean) {
        val st = editor ?: return
        st.removeSpanStyle(SpanStyle(textDecoration = TextDecoration.combine(listOf(TextDecoration.Underline, TextDecoration.LineThrough))))
        st.removeSpanStyle(SpanStyle(textDecoration = TextDecoration.Underline))
        st.removeSpanStyle(SpanStyle(textDecoration = TextDecoration.LineThrough))
        val list = buildList {
            if (underline) add(TextDecoration.Underline)
            if (strike) add(TextDecoration.LineThrough)
        }
        apply(SpanStyle(textDecoration = if (list.isEmpty()) TextDecoration.None else TextDecoration.combine(list)))
    }

    fun toggleUnderline() = setDecoration(!isUnderline, isStrike)
    fun toggleStrike() = setDecoration(isUnderline, !isStrike)

    fun setVertAlign(v: VertAlign) {
        val target = if (vertAlign == v) VertAlign.NONE else v
        val sizePt = currentSizePt
        val scale = if (target != VertAlign.NONE) 0.65f else 1f
        apply(
            SpanStyle(
                baselineShift = when (target) {
                    VertAlign.SUPER -> BaselineShift.Superscript
                    VertAlign.SUB -> BaselineShift.Subscript
                    VertAlign.NONE -> BaselineShift.None
                },
                fontSize = androidx.compose.ui.unit.TextUnit(sizePt * zoom * scale, androidx.compose.ui.unit.TextUnitType.Sp),
            )
        )
    }

    fun setFontSize(pt: Float) {
        val scale = if (vertAlign != VertAlign.NONE) 0.65f else 1f
        apply(SpanStyle(fontSize = androidx.compose.ui.unit.TextUnit(pt * zoom * scale, androidx.compose.ui.unit.TextUnitType.Sp)))
    }

    fun setFont(kind: com.editordocs.app.core.FontKind) = apply(SpanStyle(fontFamily = AppFonts.family(kind)))

    fun setColor(color: androidx.compose.ui.graphics.Color) = apply(SpanStyle(color = color))

    fun setHighlight(color: androidx.compose.ui.graphics.Color) {
        val st = editor ?: return
        val range = st.selection
        if (range.collapsed) {
            apply(SpanStyle(background = color))
            return
        }
        // Editorul ascunde fundalul textului selectat. Întâi deselectăm, apoi colorăm porțiunea,
        // ca textul să fie redesenat fără selecție și culoarea să se vadă imediat.
        st.selection = TextRange(range.max)
        st.addSpanStyle(SpanStyle(background = color), range)
        pendingEdits = true
        scheduleCommit()
    }

    // ---------- Formatarea paragrafului ----------

    /** Rulează o schimbare de paragraf, apoi reactivează paragraful cu cursorul în același loc. */
    private fun paragraphOp(op: (ParagraphBlock) -> Unit) {
        val p = active ?: return
        val sel = editor?.selection ?: TextRange(1)
        commit()
        deactivateInternal()
        op(p)
        bump()
        activate(p, (sel.start - 1).coerceAtLeast(0), (sel.end - 1).coerceAtLeast(0))
    }

    fun setAlignment(align: String) = paragraphOp { doc.setAlignment(it, align) }
    fun setParagraphStyle(styleId: String) = paragraphOp { doc.setParagraphStyle(it, styleId) }
    fun toggleList(bullet: Boolean) = paragraphOp { doc.toggleList(it, bullet) }
    fun changeIndent(delta: Int) = paragraphOp { doc.changeIndent(it, delta) }
    fun setLineSpacing(line: Int) = paragraphOp { doc.setLineSpacing(it, line) }
    fun togglePageBreakBefore() = paragraphOp { doc.setPageBreakBefore(it, !doc.paraFormat(it).pageBreakBefore) }

    val activeFormat get() = active?.let { doc.paraFormat(it) }

    /** Notele de subsol se pot pune doar în textul documentului (nu într-o altă notă). */
    val canInsertFootnote get() = active?.container?.kind.let { it == ContainerKind.BODY || it == ContainerKind.CELL }

    /** Inserează o notă de subsol la cursor și mută cursorul în textul notei. */
    fun insertFootnote() {
        val p = active ?: return
        val pos = ((editor?.selection?.max ?: 1) - 1).coerceAtLeast(0)
        commit()
        deactivateInternal()
        val note: Container = doc.insertFootnote(p, pos)
        bump()
        val np = note.allParagraphs().firstOrNull() ?: return
        scrollTarget = np
        activate(np, np.content.length)
    }

    /** Inserează un paragraf gol după un bloc (ex. după un tabel) și îl activează. */
    fun insertParagraphAfter(block: com.editordocs.app.core.Block) {
        commit()
        deactivateInternal()
        val np = doc.insertParagraphAfter(block)
        bump()
        activate(np, 0)
    }

    // ---------- Caută și înlocuiește ----------

    /** Rezultatele căutării, evidențiate în document (null = căutarea e închisă). */
    var searchHits by mutableStateOf<SearchHits?>(null)

    /** Termină editarea paragrafului curent, ca rezultatele căutării să fie la zi. */
    fun finishEditing() {
        if (active == null) return
        commit()
        deactivateInternal()
        bump()
    }

    /** Înlocuiește potrivirile date; întoarce câte au fost înlocuite. */
    fun replace(matches: List<com.editordocs.app.core.TextMatch>, replacement: String): Int {
        commit()
        deactivateInternal()
        val n = doc.replaceMatches(matches, replacement)
        bump()
        return n
    }

    /** Schimbă detaliile fișierului (titlu, autor…); se pot anula ca orice altă modificare. */
    fun setProperties(changes: Map<String, String>) {
        commit()
        if (doc.setProperties(changes)) bump()
    }

    /** Pune numerele de pagină noi în cuprins; întoarce câte rânduri s-au schimbat. */
    fun applyTocNumbers(updates: List<Pair<ParagraphBlock, String>>): Int {
        commit()
        deactivateInternal()
        val n = doc.setTocNumbers(updates)
        bump()
        return n
    }

    // ---------- Anulează / Refă ----------

    val canUndo get() = pendingEdits || doc.history.canUndo
    val canRedo get() = !pendingEdits && doc.history.canRedo

    fun undo() {
        commit()
        deactivateInternal()
        val focus = doc.history.undo()
        bump()
        focus?.let { scrollTarget = it }
    }

    /** „Anulează” din mesaj: readuce documentul la cum era înainte de operația [n] (și ce ai scris imediat după ea). */
    fun undoNotice(n: EditNotice) {
        val entry = n.entry ?: return
        commit()
        deactivateInternal()
        var focus: ParagraphBlock? = null
        while (entry in doc.history) focus = doc.history.undo() ?: focus
        bump()
        focus?.let { scrollTarget = it }
    }

    fun redo() {
        commit()
        deactivateInternal()
        val focus = doc.history.redo()
        bump()
        focus?.let { scrollTarget = it }
    }

    // ---------- Mărire ----------

    fun changeZoom(factor: Float) {
        val p = active
        val sel = editor?.selection
        commit()
        deactivateInternal()
        zoom = (zoom * factor).coerceIn(0.6f, 3f)
        bump()
        if (p != null && sel != null) activate(p, (sel.start - 1).coerceAtLeast(0), (sel.end - 1).coerceAtLeast(0))
    }
}
