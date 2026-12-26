package com.editordocs.app.ui.editor

import com.editordocs.app.core.CommentSpot
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.BaselineShift
import androidx.compose.ui.text.style.TextDecoration
import com.editordocs.app.core.CharStyle
import com.editordocs.app.core.Chars
import com.editordocs.app.core.Container
import com.editordocs.app.core.DocxDocument
import com.editordocs.app.core.EditNotice
import com.editordocs.app.core.ParagraphBlock
import com.editordocs.app.core.VertAlign
import com.mohamedrejeb.richeditor.model.RichTextState
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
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

    /**
     * Câmpul din care tocmai s-a plecat (Enter, alt paragraf, altă formatare). Rămâne pe ecran, nevăzut, până trece tastatura
     * la cel nou: literele venite între timp ajung încă la el, iar [carryOver] le mută la cursor.
     */
    class Leaving(val p: ParagraphBlock, val st: RichTextState) {
        /** Textul și cursorul lui la ultima mutare. */
        var text = st.annotatedString.text
        var caret = st.selection.max
    }

    var leaving by mutableStateOf<Leaving?>(null)
        private set

    init {
        // Literele trec imediat mai departe, chiar dacă noul câmp nu e încă pe ecran: altfel ar rămâne în cel nevăzut, nu în document.
        scope.launch { snapshotFlow { leaving?.st?.annotatedString }.collect { carryOver() } }
    }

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
    /** Ultimul conținut al câmpului trecut prin [settle]. */
    private var seen: AnnotatedString? = null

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
        if (active === p) { carryOver(); settle() } // poate avea și un Enter: atunci scriem deja în alt paragraf
        if (active === p && editor != null) {
            editor?.selection = TextRange(offset + 1, selectionEnd + 1)
            return
        }
        beforeActivate?.invoke(p)
        commit()
        deactivateInternal(moving = true)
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
        lastText = st.annotatedString.text.removePrefix(SENTINEL.toString())
        active = p
        editor = st
        pendingEdits = false
        watch(st)
    }

    fun deactivate() {
        commit()
        deactivateInternal()
        bump()
    }

    /** [moving]: scrisul continuă în alt câmp, vezi [leaving]. */
    private fun deactivateInternal(moving: Boolean = false) {
        watchJob?.cancel()
        commitJob?.cancel()
        watchJob = null
        commitJob = null
        val p = active
        val st = editor
        // Dacă nici câmpul de acum n-a apucat să primească tastatura, ea e tot la cel de dinainte.
        if (!moving) leaving = null else if (leaving == null && p != null && st != null) leaving = Leaving(p, st)
        active = null
        editor = null
    }

    /**
     * Câmpul [st] e pe ecran: ia ce a mai prins cel de dinainte, apoi tastatura trece la el ([focus]).
     * Întâi trebuie să fie așezat pe rânduri cu tot textul lui ([shown]): tastatura pornește de la ce e pe ecran și ar șterge restul.
     */
    suspend fun takeOver(st: RichTextState, shown: () -> String?, focus: () -> Unit) {
        for (i in 1..20) {
            if (editor !== st) return
            if (!carryOver() && shown() == st.annotatedString.text) break
            withFrameNanos { }
        }
        focus()
        leaving = null
    }

    /** Mută la cursor ce s-a mai scris (sau șters) în câmpul din care s-a plecat. Întoarce dacă a avut ce muta. */
    private fun carryOver(): Boolean {
        val from = leaving ?: return false
        val st = editor ?: return false
        val now = from.st.annotatedString.text
        if (now == from.text) return false
        var same = 0
        while (same < minOf(from.caret, now.length) && from.text[same] == now[same]) same++
        var after = 0
        while (after < minOf(from.text.length, now.length) - same && from.text[from.text.length - 1 - after] == now[now.length - 1 - after]) after++
        val deleted = from.text.length - after - same
        val typed = now.substring(same, now.length - after)
        from.text = now
        from.caret = from.st.selection.max
        val sel = st.selection
        if (deleted > 0) st.removeTextRange(TextRange((sel.min - deleted).coerceAtLeast(0), sel.max))
        insert(st, typed)
        return true
    }

    /** Pune [typed] la cursor. */
    private fun insert(st: RichTextState, typed: String) {
        if ('\n' in typed) {
            // Biblioteca află că are un singur paragraf abia când câmpul e pe ecran; până atunci, din Enter ar face spațiu.
            val (text, styles) = readEditor(st)
            val at = caretOf(st).coerceAtLeast(0)
            val style = styles.getOrNull(at - 1) ?: styles.getOrNull(at) ?: activeBase
            split(text.substring(0, at) + typed + text.substring(at), styles.take(at) + List(typed.length) { style } + styles.drop(at), at + typed.length)
        } else if (typed.isNotEmpty()) st.addTextAfterSelection(typed)
    }

    private fun watch(st: RichTextState) {
        seen = st.annotatedString
        watchJob = scope.launch { snapshotFlow { st.annotatedString }.collect { if (editor === st) settle() } }
    }

    /**
     * Ce s-a schimbat în câmp. Se cheamă la fiecare cadru, dar și înainte de a trece în alt loc:
     * un Enter sau un Backspace la început poate fi atât de nou, încât [watch] încă n-a aflat de el.
     */
    private fun settle() {
        val p = active ?: return
        val st = editor ?: return
        val ann = st.annotatedString
        if (ignoreChanges || ann === seen) return
        seen = ann
        val text = ann.text
        when {
            !text.startsWith(SENTINEL) -> {
                // Doar Backspace la începutul paragrafului șterge caracterul ascuns și lasă restul neatins
                // (poate cu litere venite imediat după el). Dacă ai selectat tot și ai scris peste, e o modificare obișnuită.
                if (text == lastText || lastText.isNotEmpty() && text.endsWith(lastText)) onBackspaceAtStart(p, st, text.length - lastText.length)
                else repairStart(p, st)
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
        carryOver()
        settle()
        commitJob?.cancel()
        if (sendEdits() || unshown) bump()
        doc.history.close()
    }

    /**
     * La fel, dar pentru ciornă: scrisul continuă, iar „Anulează” îl ia tot, ca și cum ciorna nu s-ar fi scris.
     * Nici ecranul nu se reface acum, ci la prima pauză: o literă venită exact cât se așază lista la loc închidea aplicația.
     */
    fun commitForDraft() {
        carryOver()
        doc.history.leaveOpen { if (sendEdits()) unshown = true }
    }

    /** Întoarce dacă documentul s-a schimbat. */
    private fun sendEdits(): Boolean {
        val p = active ?: return false
        val st = editor ?: return false
        val (text, styles) = readEditor(st)
        // Ultima literă poate fi atât de nouă, încât [watch] încă n-a aflat de ea.
        if (!pendingEdits && text == lastText) return false
        val result = doc.applyEdit(
            p, text.replace("\n", ""), styles.filterIndexed { i, _ -> text[i] != '\n' },
            caret = if ('\n' in text) -1 else caretOf(st),
        )
        pendingEdits = false
        lastText = text
        return result.isNotEmpty()
    }

    private fun onEnter() {
        val st = editor ?: return
        val (text, styles) = readEditor(st)
        split(text, styles, caretOf(st))
    }

    /** Paragraful activ are acum [text], cu unul sau mai multe Enter în el: îl împarte și mută scrisul unde e [caret]. */
    private fun split(text: String, styles: List<CharStyle>, caret: Int) {
        val p = active ?: return
        // Dacă s-au lipit mai multe rânduri, fiecare devine paragraf.
        val result = doc.applyEdit(p, text, styles, caret = caret)
        pendingEdits = false
        deactivateInternal(moving = true)
        bump()
        // Cursorul rămâne unde era în text: după Enter pot fi deja litere.
        val row = if (caret < 0) result.lastIndex else text.substring(0, caret).count { it == '\n' }.coerceAtMost(result.lastIndex)
        activate(result[row], if (caret < 0) 0 else caret - (text.lastIndexOf('\n', caret - 1) + 1))
    }

    /** Pune la loc caracterul ascuns de la început, păstrând ce ai scris. */
    private fun repairStart(p: ParagraphBlock, st: RichTextState) {
        val (text, styles) = readEditor(st)
        val cursor = st.selection.max
        doc.applyEdit(p, text.replace("\n", ""), styles.filterIndexed { i, _ -> text[i] != '\n' })
        pendingEdits = false
        deactivateInternal(moving = true)
        bump()
        activate(p, cursor.coerceAtMost(p.content.length))
    }

    /** [typed]: câte litere (poate și un Enter) au venit imediat după Backspace. */
    private fun onBackspaceAtStart(p: ParagraphBlock, st: RichTextState, typed: Int) {
        val (text, styles) = readEditor(st)
        doc.applyEdit(p, text.drop(typed), styles.drop(typed))
        doc.history.close()
        pendingEdits = false
        val merged = doc.mergeWithPrevious(p)
        deactivateInternal(moving = true)
        bump()
        // null = primul paragraf: nu avem cu ce uni
        activate(merged?.first ?: p, merged?.second ?: 0)
        editor?.let { insert(it, text.take(typed)) }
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
        commit() // întâi: un Enter sau un Backspace de adineauri poate muta scrisul în alt paragraf
        val p = active ?: return
        val sel = editor?.selection ?: TextRange(1)
        deactivateInternal(moving = true)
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

    /** Notele de subsol se pot pune doar în textul documentului, nu într-o altă notă (nici într-un tabel din ea). */
    val canInsertFootnote get() = active?.container?.inNote == false

    /** Inserează o notă de subsol la cursor și mută cursorul în textul notei. */
    fun insertFootnote() {
        commit()
        val p = active ?: return
        val pos = ((editor?.selection?.max ?: 1) - 1).coerceAtLeast(0)
        deactivateInternal(moving = true)
        val note: Container = doc.insertFootnote(p, pos)
        bump()
        val np = note.allParagraphs().firstOrNull() ?: return deactivateInternal()
        scrollTarget = np
        activate(np, np.content.length)
    }

    /** Inserează un paragraf gol după un bloc (ex. după un tabel) și îl activează. */
    fun insertParagraphAfter(block: com.editordocs.app.core.Block) {
        commit()
        deactivateInternal(moving = true)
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
        commit()
        val p = active
        val sel = editor?.selection
        deactivateInternal(moving = true)
        zoom = (zoom * factor).coerceIn(0.6f, 3f)
        bump()
        if (p != null && sel != null) activate(p, (sel.start - 1).coerceAtLeast(0), (sel.end - 1).coerceAtLeast(0))
    }
}
