package com.editordocs.app.ui.editor

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.gestures.BringIntoViewSpec
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.foundation.lazy.LazyListItemInfo
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.text.TextLayoutResult
import com.editordocs.app.core.ParagraphBlock
import com.mohamedrejeb.richeditor.model.RichTextState
import kotlinx.coroutines.flow.first
import kotlin.math.abs

/**
 * Ține documentul pe loc cât editezi.
 *
 * De ce există: biblioteca de interfață derulează singură lista când un câmp de text primește
 * focus, când apare tastatura și când se schimbă conținutul de deasupra (pagini recalculate,
 * note mutate la altă pagină). Pentru un paragraf lung, „aducerea în vedere” aliniază marginea
 * paragrafului întreg, nu rândul atins, iar locul unde voiai să scrii dispare din ecran.
 *
 * Aici derularea automată a bibliotecii e oprită ([NoAutoScroll]) și o facem noi, după reguli simple:
 * - paragraful atins (sau, fără editare, primul rând vizibil) rămâne în același loc pe ecran
 *   când se reface lista;
 * - lista urcă doar cât să nu fie acoperit **rândul cu cursorul** (de tastatură sau de bara de jos);
 * - la mărirea cu două degete rămâne pe loc punctul dintre degete.
 */
internal class ScrollKeeper(
    private val controller: EditorController,
    private val listState: LazyListState,
) {
    /** Un element al listei și locul lui pe ecran (față de începutul listei). */
    class Anchor(val key: Any, val offset: Int, val fraction: Float? = null)

    var anchor: Anchor? = null

    /** Câmpul de scris, ținut la zi la fiecare așezare a listei. */
    val sync = EditorSync()

    /** Elementele listei la ultima afișare (puse după fiecare compunere). */
    var items: List<DocItem> = emptyList()

    /** Zona listei pe ecran (coordonate față de fereastră). */
    var viewportTop by mutableFloatStateOf(0f)
    var viewportHeight by mutableIntStateOf(0)

    /** Editorul paragrafului activ: unde e pe ecran și cum e așezat textul. */
    private var editorFor: RichTextState? = null
    private var editorCoords: LayoutCoordinates? = null
    private var editorLayout: TextLayoutResult? = null

    /** Crește când textul din editor se reașază (ai scris ceva, rând nou...). */
    var caretTick by mutableIntStateOf(0)
        private set

    /** Cât timp apropii/depărtezi cu două degete nu mutăm nimic. */
    var pinching = false

    /** Potrivirea de căutare adusă deja în ecran (ca să n-o aducem iar la fiecare reafișare). */
    var shownMatch: Any? = null

    /** Marginea păstrată liberă deasupra și dedesubtul cursorului, în pixeli. */
    var marginPx = 48f

    fun onEditorPlaced(st: RichTextState, coords: LayoutCoordinates) {
        editorFor = st
        editorCoords = coords
    }

    fun onEditorLayout(st: RichTextState, layout: TextLayoutResult) {
        editorFor = st
        editorLayout = layout
        caretTick++
    }

    // ---------- Ancora ----------

    private fun itemContains(item: DocItem, p: ParagraphBlock): Boolean = when (item) {
        is DocItem.Para -> item.p === p
        is DocItem.Table -> item.t.rows.any { r -> r.cells.any { c -> c.content.allParagraphs().any { it === p } } }
        else -> false
    }

    fun keyFor(p: ParagraphBlock): Any? = items.firstOrNull { itemContains(it, p) }?.key

    /** Paragrafele și tabelele au chei care nu se mută; semnele de pagină și liniile notelor, da. */
    private fun isStable(info: LazyListItemInfo): Boolean {
        val item = items.getOrNull(info.index) ?: return false
        return item.key == info.key && (item is DocItem.Para || item is DocItem.Table)
    }

    private fun visibleWith(key: Any): LazyListItemInfo? {
        val info = listState.layoutInfo
        return info.visibleItemsInfo.firstOrNull {
            it.key == key && it.offset < info.viewportEndOffset && it.offset + it.size > info.viewportStartOffset
        }
    }

    /**
     * Notează ce trebuie să rămână pe loc: paragraful [preferred] dacă se vede, altfel paragraful activ,
     * altfel ancora de până acum, altfel primul paragraf vizibil.
     */
    fun record(preferred: ParagraphBlock? = null) {
        val info = listState.layoutInfo
        if (info.visibleItemsInfo.isEmpty()) return
        val pick = preferred?.let { p -> keyFor(p)?.let(::visibleWith) }
            ?: controller.active?.let { p -> keyFor(p)?.let(::visibleWith) }
            ?: anchor?.let { visibleWith(it.key) }
            ?: info.visibleItemsInfo.firstOrNull { isStable(it) && it.offset + it.size > info.viewportStartOffset }
            ?: return
        anchor = Anchor(pick.key, pick.offset)
    }

    /** Înainte de mărire: punctul de la înălțimea [y] (în listă) trebuie să rămână sub degete. */
    fun recordZoomPoint(y: Float) {
        val info = listState.layoutInfo
        val inList = y - info.beforeContentPadding
        val stable = info.visibleItemsInfo.filter { isStable(it) }
        val pick = stable.firstOrNull { inList >= it.offset && inList < it.offset + it.size }
            ?: stable.minByOrNull { abs(it.offset + it.size / 2f - inList) }
            ?: return
        val fraction = ((inList - pick.offset) / pick.size.coerceAtLeast(1)).coerceIn(0f, 1f)
        anchor = Anchor(pick.key, inList.toInt(), fraction)
    }

    /** După ce lista s-a refăcut (modificare, pagini noi, mărire): punem ancora la locul ei. */
    suspend fun restore(current: List<DocItem>) {
        items = current
        val a = anchor ?: return
        if (controller.scrollTarget != null || listState.isScrollInProgress) return
        val index = items.indexOfFirst { it.key == a.key }
        if (index < 0) {
            anchor = null
            return
        }
        listState.scrollToItem(index, -a.offset)
        if (a.fraction != null) {
            val size = visibleWith(a.key)?.size ?: 0
            val delta = a.fraction * size
            if (delta >= 1f) listState.scrollBy(delta)
        }
        anchor = null
        record()
    }

    // ---------- Cursorul ----------

    /** Paragraful în care scrii a ajuns departe de ecran (ai derulat, apoi ai apăsat Enter): îl aducem, altfel câmpul lui nu se desenează. */
    suspend fun bringActive() {
        withFrameNanos { } // întâi se așază lista cu el
        snapshotFlow { listState.isScrollInProgress }.first { !it }
        val key = controller.active?.let(::keyFor) ?: return
        if (listState.layoutInfo.visibleItemsInfo.any { it.key == key }) return
        listState.scrollToItem(items.indexOfFirst { it.key == key }, -marginPx.toInt())
        anchor = null
        record()
    }

    /** Urcă sau coboară lista doar cât să se vadă rândul cu cursorul. */
    suspend fun ensureCaretVisible() {
        if (pinching || listState.isScrollInProgress) return
        val st = controller.editor ?: return
        if (editorFor !== st) return
        val coords = editorCoords?.takeIf { it.isAttached } ?: return
        val layout = editorLayout ?: return
        val len = layout.layoutInput.text.length
        val caret = layout.getCursorRect(st.selection.end.coerceIn(0, len))
        val top = coords.localToRoot(Offset(0f, caret.top)).y
        val bottom = coords.localToRoot(Offset(0f, caret.bottom)).y
        showRange(top, bottom)
    }

    /** Aduce în ecran zona verticală [top]–[bottom] (coordonate față de fereastră), cu mișcare minimă. */
    suspend fun showRange(top: Float, bottom: Float, margin: Float = marginPx) {
        if (viewportHeight <= 0) return
        val m = margin.coerceAtMost(viewportHeight / 4f)
        val vTop = viewportTop + m
        val vBottom = viewportTop + viewportHeight - m
        val delta = when {
            bottom - top > vBottom - vTop -> top - vTop
            bottom > vBottom -> bottom - vBottom
            top < vTop -> top - vTop
            else -> 0f
        }
        if (abs(delta) < 1f) return
        listState.scrollBy(delta)
        anchor = null
        record()
    }
}

/** Lista documentului nu se mai derulează singură; [ScrollKeeper] hotărăște. */
@OptIn(ExperimentalFoundationApi::class)
internal object NoAutoScroll : BringIntoViewSpec {
    override fun calculateScrollDistance(offset: Float, size: Float, containerSize: Float): Float = 0f
}

internal val LocalScrollKeeper = staticCompositionLocalOf<ScrollKeeper?> { null }
