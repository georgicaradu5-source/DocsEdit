package com.editordocs.app.ui.editor

import com.editordocs.app.i18n.S
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.gestures.LocalBringIntoViewSpec
import androidx.compose.foundation.interaction.DragInteraction
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.platform.LocalDensity
import kotlinx.coroutines.flow.filterNotNull
import androidx.compose.runtime.withFrameNanos
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import android.graphics.Bitmap
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import com.editordocs.app.ui.pinchToZoom
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.runtime.mutableFloatStateOf
import kotlin.math.roundToInt
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.platform.LocalConfiguration
import com.editordocs.app.pdf.PageMap
import com.editordocs.app.pdf.DocSnapshot
import com.editordocs.app.pdf.DocPdfExporter
import com.editordocs.app.pdf.Pictures
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.style.LineHeightStyle
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextIndent
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import com.editordocs.app.core.Atom
import com.editordocs.app.core.AtomKind
import com.editordocs.app.core.Block
import com.editordocs.app.core.Chars
import com.editordocs.app.core.ContainerKind
import com.editordocs.app.core.ParaFormat
import com.editordocs.app.core.ParagraphBlock
import com.editordocs.app.core.TableBlock
import com.mohamedrejeb.richeditor.model.RichTextState
import com.mohamedrejeb.richeditor.ui.BasicRichTextEditor
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext

private val PageColor = Color.White
private val DeskColor = Color(0xFFE3E5E8)
private val SearchHitColor = Color(0xFFFFF59D)
private val SearchCurrentColor = Color(0xFFFF9800)
private val BreakColor = Color(0xFFB0B4BA)

/** Un rând din lista afișată. */
internal sealed class DocItem(val key: Any) {
    /** [gone]: nu mai e în document (s-a unit cu cel de dinainte), dar mai ține câmpul din care tocmai s-a plecat. */
    class Para(val p: ParagraphBlock, val prevStyle: String?, val nextStyle: String?, val gone: Boolean = false) : DocItem(p.id)
    class Table(val t: TableBlock) : DocItem(t.id)
    object NotesHeader : DocItem("notes-header")
    /** Linia scurtă de deasupra notelor de subsol ale unei pagini. */
    class PageNotes(page: Int) : DocItem("notes-$page")
    /** Sfârșitul unei pagini și începutul următoarei. */
    class PageBreak(page: Int, val label: String) : DocItem("page-$page")
    object End : DocItem("end")
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun DocumentView(controller: EditorController, listState: LazyListState, modifier: Modifier = Modifier) {
    val doc = controller.doc
    val rev = controller.revision
    // Lățimea textului pe „foaie” (ecranul minus marginile foii).
    val pageWidth = (LocalConfiguration.current.screenWidthDp - 52).coerceAtLeast(100).dp
    // Împărțirea în pagini se calculează în fundal, după fiecare modificare (cu o mică pauză).
    val context = LocalContext.current
    var pageMap by remember { mutableStateOf<PageMap?>(null) }
    LaunchedEffect(rev) {
        delay(if (pageMap == null) 0 else 1200)
        val snap = DocSnapshot.of(doc)
        pageMap = try {
            withContext(Dispatchers.Default) { DocPdfExporter.paginate(context, snap) }
        } catch (e: Throwable) {
            if (e is kotlinx.coroutines.CancellationException) throw e
            null
        }
    }
    val map = pageMap
    val items = remember(rev, map) {
        val list = ArrayList<DocItem>()
        fun addContainer(blocks: List<Block>) {
            val formats = blocks.map { (it as? ParagraphBlock)?.let { p -> doc.paraFormat(p).styleId } }
            blocks.forEachIndexed { i, b ->
                when (b) {
                    is ParagraphBlock -> list.add(DocItem.Para(b, formats.getOrNull(i - 1), formats.getOrNull(i + 1)))
                    is TableBlock -> list.add(DocItem.Table(b))
                }
            }
        }
        val notesById = doc.footnotes.associateBy { it.noteId }
        val shown = HashSet<String>()
        if (map != null) {
            // Ca în Word: paginile una după alta, cu notele de subsol la sfârșitul fiecărei pagini.
            fun notesOf(page: Int) {
                val ids = map.notesByPage.getOrNull(page).orEmpty().filter { it in notesById && it !in shown }
                if (ids.isEmpty()) return
                list.add(DocItem.PageNotes(page))
                for (id in ids) {
                    shown.add(id)
                    addContainer(notesById.getValue(id).blocks)
                }
            }
            var current = 0
            val bodyBlocks = doc.body.blocks
            val formats = bodyBlocks.map { (it as? ParagraphBlock)?.let { p -> doc.paraFormat(p).styleId } }
            bodyBlocks.forEachIndexed { i, b ->
                val page = map.blockPage[b.id]
                if (page != null && page > current) {
                    for (pg in current until page) notesOf(pg)
                    list.add(DocItem.PageBreak(page, map.pageLabels.getOrElse(page) { (page + 1).toString() }))
                    current = page
                }
                when (b) {
                    is ParagraphBlock -> list.add(DocItem.Para(b, formats.getOrNull(i - 1), formats.getOrNull(i + 1)))
                    is TableBlock -> list.add(DocItem.Table(b))
                }
            }
            for (pg in current until map.notesByPage.size) notesOf(pg)
        } else {
            addContainer(doc.body.blocks)
        }
        // Notele încă neașezate (de ex. una tocmai adăugată), la final.
        val rest = doc.footnotes.filter { it.noteId !in shown }
        if (rest.isNotEmpty()) {
            list.add(DocItem.NotesHeader)
            for (note in rest) addContainer(note.blocks)
        }
        list.add(DocItem.End)
        list
    }

    val leaving = controller.leaving
    val shown = remember(items, leaving, controller.active) {
        val gone = leaving?.p?.takeIf { it.container.kind != ContainerKind.CELL && it !in it.container.blocks }
        // Chiar după cel în care scrii: lista nu ține ce e departe de ecran, iar literele n-ar mai avea unde ajunge.
        val at = items.indexOfFirst { it is DocItem.Para && it.p === controller.active }
        if (gone == null || at < 0) items
        else items.take(at + 1) + DocItem.Para(gone, null, null, gone = true) + items.drop(at + 1)
    }

    // Documentul stă pe loc cât editezi: vezi ScrollKeeper.
    val keeper = remember(controller, listState) { ScrollKeeper(controller, listState) }
    keeper.marginPx = with(LocalDensity.current) { 40.dp.toPx() }
    SideEffect { keeper.items = shown }
    DisposableEffect(keeper) {
        // Înainte ca un paragraf să devină editabil, notăm unde e pe ecran, ca să rămână acolo.
        controller.beforeActivate = { p -> if (keeper.anchor?.fraction == null) keeper.record(p) }
        onDispose { controller.beforeActivate = null }
    }
    // Lista s-a refăcut (modificare, pagini recalculate, mărire): paragraful rămâne unde era.
    LaunchedEffect(items) { keeper.restore(shown) }
    LaunchedEffect(controller.editor) { keeper.bringActive() }
    LaunchedEffect(keeper) {
        // Când tragi cu degetul, tu hotărăști unde stă documentul.
        launch {
            listState.interactionSource.interactions.collect {
                if (it is DragInteraction.Start) keeper.anchor = null
            }
        }
        // La oprirea derulării notăm din nou ce se vede.
        launch {
            snapshotFlow { listState.isScrollInProgress }.collect { if (!it) keeper.record() }
        }
        // Tastatura sau bara de formatare micșorează zona: urcăm doar cât să se vadă cursorul.
        launch {
            var previous = 0
            snapshotFlow { keeper.viewportHeight }.collect { h ->
                if (h < previous && controller.active != null) keeper.ensureCaretVisible()
                previous = h
            }
        }
        // Ai scris, ai trecut pe rândul următor, ai mutat cursorul: rândul cu cursorul rămâne vizibil.
        launch {
            snapshotFlow { keeper.caretTick to controller.editor?.selection }.collect {
                keeper.ensureCaretVisible()
            }
        }
    }

    // Derulare la un paragraf cerut (notă de subsol, Anulează...).
    val target = controller.scrollTarget
    LaunchedEffect(target, rev) {
        if (target == null) return@LaunchedEffect
        keeper.anchor = null
        val index = shown.indexOfFirst { item ->
            when (item) {
                is DocItem.Para -> item.p === target
                is DocItem.Table -> item.t.rows.any { r -> r.cells.any { c -> c.content.allParagraphs().any { it === target } } }
                else -> false
            }
        }
        if (index >= 0) listState.animateScrollToItem(index)
        controller.scrollTarget = null
        keeper.record(target)
    }

    // Cât timp ții două degete pe ecran, documentul se mărește ca imagine; când le ridici,
    // textul se așază din nou la noua mărime (clar, nu pixelat).
    var pinch by remember { mutableFloatStateOf(1f) }
    var pinchCenter by remember { mutableStateOf(Offset.Zero) }
    Box(
        modifier
            .background(DeskColor)
            .clipToBounds()
            .onGloballyPositioned { coords ->
                val b = coords.boundsInRoot()
                keeper.viewportTop = b.top
                keeper.viewportHeight = coords.size.height
            }
            .pinchToZoom(
                onScale = { z, center ->
                    keeper.pinching = true
                    pinch = (pinch * z).coerceIn(0.6f / controller.zoom, 3f / controller.zoom)
                    pinchCenter = center
                },
                onEnd = {
                    val f = pinch
                    pinch = 1f
                    keeper.pinching = false
                    if (kotlin.math.abs(f - 1f) > 0.03f) {
                        // Punctul dintre degete rămâne pe loc după ce textul se reașază.
                        keeper.recordZoomPoint(pinchCenter.y)
                        controller.changeZoom(f)
                    }
                },
            )
    ) {
    CompositionLocalProvider(
        LocalBringIntoViewSpec provides NoAutoScroll,
        LocalScrollKeeper provides keeper,
    ) {
    LazyColumn(
        state = listState,
        modifier = Modifier
            .syncBeforeLayout(keeper.sync)
            .fillMaxSize()
            .graphicsLayer {
                scaleX = pinch
                scaleY = pinch
                transformOrigin = if (size.width > 0f && size.height > 0f) {
                    TransformOrigin(pinchCenter.x / size.width, pinchCenter.y / size.height)
                } else TransformOrigin.Center
            },
        contentPadding = PaddingValues(vertical = 12.dp),
    ) {
        items(shown, key = { it.key }) { item ->
            when (item) {
                is DocItem.Para -> PageStrip(if (item.gone) Modifier.unseen() else Modifier) {
                    ParagraphView(controller, item.p, item.prevStyle, item.nextStyle, pageWidth)
                }
                is DocItem.Table -> PageStrip {
                    TableView(controller, item.t, pageWidth)
                }
                DocItem.NotesHeader -> PageStrip {
                    Column(Modifier.padding(top = 24.dp, bottom = 8.dp)) {
                        HorizontalDivider(Modifier.width(120.dp), color = Color.Gray)
                        Text(
                            S.editor.footnotesHeader,
                            style = MaterialTheme.typography.labelMedium,
                            color = Color.Gray,
                            modifier = Modifier.padding(top = 4.dp),
                        )
                    }
                }
                is DocItem.PageNotes -> PageStrip {
                    Box(Modifier.padding(top = 18.dp, bottom = 6.dp)) {
                        HorizontalDivider(Modifier.width(120.dp), color = Color.Gray)
                    }
                }
                is DocItem.PageBreak -> PageGap(item.label)
                DocItem.End -> PageStrip {
                    // Zonă goală la final: atingerea ei pune cursorul la sfârșitul textului.
                    Box(
                        Modifier
                            .fillMaxWidth()
                            .height(160.dp)
                            .clickable {
                                when (val last = doc.body.blocks.lastOrNull()) {
                                    is ParagraphBlock -> controller.activate(last, last.content.length)
                                    null -> {}
                                    else -> controller.insertParagraphAfter(last)
                                }
                            }
                    )
                }
            }
        }
    }
    }
    }
}

/** Fâșia albă a „foii”, cu margini laterale. */
@Composable
private fun PageStrip(modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    Box(
        modifier
            .fillMaxWidth()
            .padding(horizontal = 8.dp)
            .background(PageColor)
            .padding(horizontal = 18.dp)
    ) {
        content()
    }
}

/** Spațiul gri dintre două pagini, cu numărul paginii care începe. */
@Composable
private fun PageGap(label: String) {
    Column(Modifier.fillMaxWidth()) {
        Box(
            Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp)
                .height(20.dp)
                .background(PageColor)
        )
        Box(Modifier.fillMaxWidth().height(26.dp), contentAlignment = Alignment.Center) {
            Text("${S.editor.page} $label", color = Color(0xFF6B7078), fontSize = 11.sp)
        }
        Box(
            Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp)
                .height(20.dp)
                .background(PageColor)
        )
    }
}

@Composable
private fun PageBreakMark(label: String) {
    Row(
        Modifier
            .fillMaxWidth()
            .padding(vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        HorizontalDivider(Modifier.weight(1f), color = BreakColor)
        Text(label, color = BreakColor, fontSize = 11.sp, modifier = Modifier.padding(horizontal = 8.dp))
        HorizontalDivider(Modifier.weight(1f), color = BreakColor)
    }
}

fun twipsToDp(twips: Int, zoom: Float): Dp = (twips / 20f * zoom).dp

/** Stilul de bază al textului unui paragraf. */
fun paragraphTextStyle(f: ParaFormat, base: com.editordocs.app.core.CharStyle, zoom: Float, firstLine: Float, rest: Float): TextStyle {
    val sizeSp = base.sizeHalfPt / 2f * zoom
    val lineHeight = when (f.lineRule) {
        "exact" -> (f.line / 20f * zoom).sp
        "atLeast" -> maxOf(f.line / 20f * zoom, sizeSp * 1.15f).sp
        else -> (f.line / 240f * 1.15f).coerceAtLeast(0.8f).em
    }
    return TextStyle(
        fontFamily = AppFonts.family(base.font),
        fontSize = sizeSp.sp,
        color = Color.Black,
        textAlign = when (f.align) {
            "center" -> TextAlign.Center
            "right" -> TextAlign.Right
            "both" -> TextAlign.Justify
            else -> TextAlign.Left
        },
        lineHeight = lineHeight,
        lineHeightStyle = LineHeightStyle(LineHeightStyle.Alignment.Center, LineHeightStyle.Trim.None),
        textIndent = TextIndent(firstLine = firstLine.sp, restLine = rest.sp),
    )
}

/** Textul paragrafului pregătit pentru afișare (aceeași lungime ca în document). */
private fun displayText(p: ParagraphBlock, zoom: Float): AnnotatedString = buildAnnotatedString {
    val c = p.content
    var i = 0
    while (i < c.length) {
        val s = c.info[i].style
        var j = i + 1
        while (j < c.length && c.info[j].style == s) j++
        withStyle(s.toSpanStyle(zoom)) {
            for (k in i until j) {
                append(
                    when (val ch = c.text[k]) {
                        Chars.OBJECT -> Chars.INVISIBLE
                        Chars.LINE_BREAK -> '\n'
                        else -> Chars.shown(ch)
                    }
                )
            }
        }
        i = j
    }
}

@Composable
fun ParagraphView(controller: EditorController, p: ParagraphBlock, prevStyle: String?, nextStyle: String?, maxW: Dp) {
    val doc = controller.doc
    val zoom = controller.zoom
    val rev = controller.revision
    val version = p.version
    val f = remember(version, rev) { doc.paraFormat(p) }
    val base = remember(version, rev) { doc.baseStyle(p) }
    val label = remember(version, rev) { doc.listLabel(p) }
    val labelStyle = remember(version, rev, label) { label?.let { doc.listLabelStyle(p) } }
    val isActive = controller.active === p
    val editorState = controller.editor
    val leaving = controller.leaving?.takeIf { it.p === p }
    val content = p.content
    val images = remember(version) { content.info.mapNotNull { it.atom }.distinct().filter { it.kind == AtomKind.IMAGE } }
    val hasPageBreakAtom = remember(version) { content.hasAtom(AtomKind.PAGE_BREAK) }
    val imageOnly = images.isNotEmpty() && content.text.all { it == Chars.OBJECT || it == Chars.INVISIBLE || it.isWhitespace() }

    val top = if (f.contextualSpacing && prevStyle == f.styleId) 0 else f.spaceBefore
    val bottom = if (f.contextualSpacing && nextStyle == f.styleId) 0 else f.spaceAfter

    // Fără BoxWithConstraints: paragrafele stau și în tabele, unde se cer măsurători intrinseci.
    Box(Modifier.fillMaxWidth()) {
        val maxIndent = maxW * 0.4f
        val left = minOf(twipsToDp(f.indLeft, zoom), maxIndent)
        val right = minOf(twipsToDp(f.indRight, zoom), maxW * 0.2f)
        val hanging = if (f.firstLine < 0) minOf(twipsToDp(-f.firstLine, zoom), left) else 0.dp
        val firstLineSp = if (f.firstLine > 0) minOf(f.firstLine / 20f * zoom, maxIndent.value) else 0f
        val textStyle = paragraphTextStyle(
            f, base, zoom,
            firstLine = if (label == null) firstLineSp else 0f,
            rest = if (label == null) hanging.value else 0f,
        )
        Column(
            Modifier
                .fillMaxWidth()
                .then(if (f.shading != null) Modifier.background(hexToColor(f.shading)) else Modifier)
        ) {
            if (f.pageBreakBefore) PageBreakMark(S.editor.pageBreak)
            Spacer(Modifier.height(twipsToDp(top, zoom)))
            for (img in images) {
                ImageAtomView(controller, p, img, maxW - left - right, f.align) {
                    controller.activate(p, content.length)
                }
            }
            // Comentariile puse pe o imagine: nu e text de colorat, deci un buton sub ea.
            val onPicture = controller.commentSpots[p].orEmpty().filter { it.hasNoText(content) }
            if (onPicture.isNotEmpty()) CommentButton { controller.openComments = OpenComments(p, onPicture.first().end, onPicture) }
            if (!imageOnly || isActive || leaving != null) {
                Row(Modifier.padding(start = left - hanging, end = right)) {
                    if (label != null && labelStyle != null) {
                        Text(
                            text = label,
                            style = TextStyle(
                                fontFamily = AppFonts.family(labelStyle.font),
                                fontSize = (labelStyle.sizeHalfPt / 2f * zoom).sp,
                                fontWeight = if (labelStyle.bold) androidx.compose.ui.text.font.FontWeight.Bold else null,
                                color = labelStyle.color?.let { hexToColor(it) } ?: Color.Black,
                                lineHeight = textStyle.lineHeight,
                                lineHeightStyle = textStyle.lineHeightStyle,
                            ),
                            modifier = Modifier.widthIn(min = hanging).padding(end = 4.dp),
                        )
                    }
                    Box(Modifier.weight(1f)) {
                        // Întâi câmpul din care tocmai s-a plecat (nevăzut), apoi cel în care scrii.
                        for (st in listOfNotNull(leaving?.st, editorState.takeIf { isActive })) key(st) {
                            EditorField(controller, st, textStyle, current = st === editorState)
                        }
                        if (!isActive || editorState == null) DisplayText(controller, p, textStyle, base, zoom)
                    }
                }
            }
            if (hasPageBreakAtom) PageBreakMark(S.editor.pageBreak)
            Spacer(Modifier.height(twipsToDp(bottom, zoom)))
        }
    }
}

/** Câmpul în care scrii, sau ([current] = false) cel din care tocmai s-a plecat; vezi [EditorController.leaving] și [EditorSync]. */
@Composable
private fun EditorField(controller: EditorController, st: RichTextState, textStyle: TextStyle, current: Boolean) {
    val keeper = LocalScrollKeeper.current
    val text = keeper?.sync?.track(st)
    val shown = remember { arrayOfNulls<String>(1) }
    val onLayout = remember(text, current) {
        { layout: TextLayoutResult ->
            shown[0] = layout.layoutInput.text.text
            if (current) keeper?.onEditorLayout(st, layout)
        }
    }
    val focus = remember { FocusRequester() }
    Box(if (current) Modifier else Modifier.unseen()) {
        BasicRichTextEditor(
            state = st,
            modifier = Modifier
                .fillMaxWidth()
                .onGloballyPositioned { if (current) keeper?.onEditorPlaced(st, it) }
                .focusRequester(focus),
            onTextLayout = onLayout,
            textStyle = textStyle,
            singleParagraph = true,
            cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
            contentPadding = PaddingValues(0.dp),
        )
    }
    if (current) LaunchedEffect(st) {
        controller.takeOver(st, shown = { shown[0] }) {
            try {
                focus.requestFocus()
            } catch (_: IllegalStateException) {
            } catch (_: IllegalArgumentException) {
                // Încă neașezat pe rânduri, după atâta așteptare: tastatura vine la atingerea următoare.
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun DisplayText(
    controller: EditorController,
    p: ParagraphBlock,
    style: TextStyle,
    base: com.editordocs.app.core.CharStyle,
    zoom: Float,
) {
    val version = p.version
    val plain = remember(version, zoom) { displayText(p, zoom) }
    var layout by remember { mutableStateOf<TextLayoutResult?>(null) }
    // Rezultatele căutării din acest paragraf: galben, iar cel curent portocaliu.
    val hits = controller.searchHits
    val mine = hits?.byPara?.get(p)
    val text = remember(plain, mine, hits?.current) {
        if (mine == null) plain else buildAnnotatedString {
            append(plain)
            for ((i, m) in mine) {
                if (m.end <= plain.length) {
                    addStyle(
                        SpanStyle(background = if (i == hits.current) SearchCurrentColor else SearchHitColor, color = Color.Black),
                        m.start, m.end,
                    )
                }
            }
        }
    }
    // Dacă potrivirea curentă e aici, o aducem în ecran (paragrafele lungi pot depăși ecranul).
    // O singură dată pentru fiecare potrivire: altfel documentul ar sări înapoi la ea
    // de fiecare dată când paragraful reapare pe ecran.
    val current = hits?.currentMatch?.takeIf { it.p === p }
    val keeper = LocalScrollKeeper.current
    val coordsHolder = remember { arrayOfNulls<LayoutCoordinates>(1) }
    LaunchedEffect(current) {
        if (current == null || keeper == null || keeper.shownMatch === current) return@LaunchedEffect
        // Întâi se termină saltul la paragraf, apoi potrivirea se aduce în ecran.
        snapshotFlow { controller.scrollTarget }.first { it == null }
        val l = snapshotFlow { layout }.filterNotNull().first()
        withFrameNanos { }
        if (current.start >= l.layoutInput.text.length) return@LaunchedEffect
        val coords = coordsHolder[0]?.takeIf { it.isAttached } ?: return@LaunchedEffect
        val box = l.getBoundingBox(current.start)
        keeper.shownMatch = current
        keeper.showRange(
            coords.localToRoot(Offset(0f, box.top)).y,
            coords.localToRoot(Offset(0f, box.bottom)).y,
            margin = 160f,
        )
    }
    val comments = controller.commentSpots[p].orEmpty()
    val empty = text.isEmpty()
    val markStyle = remember(version) { controller.doc.markStyle(p) }
    Text(
        text = if (empty) AnnotatedString(" ") else text,
        style = if (empty) style.copy(fontSize = (markStyle.sizeHalfPt / 2f * zoom).sp) else style,
        onTextLayout = { layout = it },
        modifier = Modifier
            .fillMaxWidth()
            .onGloballyPositioned { coordsHolder[0] = it }
            .commentMarks(comments) { layout }
            .semantics {
                if (comments.isNotEmpty()) customActions = listOf(
                    CustomAccessibilityAction(S.editor.readComments) {
                        controller.openComments = OpenComments(p, comments.first().end, comments)
                        true
                    }
                )
            }
            .pointerInput(p.id, version, comments) {
                detectTapGestures { pos ->
                    val l = layout
                    val offset = if (empty || l == null) 0 else l.getOffsetForPosition(pos).coerceIn(0, p.content.length)
                    val atom = p.content.info.getOrNull(offset)?.atom ?: p.content.info.getOrNull(offset - 1)?.atom
                    if (openNote(controller, atom)) return@detectTapGestures
                    // Textul comentat: întâi comentariul; din panou poți trece la editare.
                    val touched = commentsAt(l, comments, pos, 8.dp.toPx())
                    if (touched.isEmpty()) controller.activate(p, offset)
                    else controller.openComments = OpenComments(p, offset, touched)
                }
            },
    )
}

/** Atingerea numărului unei note: mergi la notă (sau înapoi la text). */
private fun openNote(controller: EditorController, atom: Atom?): Boolean {
    val doc = controller.doc
    when (atom?.kind) {
        AtomKind.FOOTNOTE_REF -> {
            val note = doc.footnotes.firstOrNull { it.noteId == atom.noteId } ?: return false
            controller.deactivate()
            controller.scrollTarget = note.allParagraphs().firstOrNull()
            return true
        }
        AtomKind.NOTE_MARK -> {
            val ref = doc.body.allParagraphs().firstOrNull { p ->
                p.content.info.any { it.atom?.kind == AtomKind.FOOTNOTE_REF && it.atom.noteId == atom.noteId }
            } ?: return false
            controller.deactivate()
            controller.scrollTarget = ref
            return true
        }
        else -> return false
    }
}

@Composable
private fun ImageAtomView(
    controller: EditorController,
    p: ParagraphBlock,
    atom: Atom,
    maxWidth: Dp,
    align: String,
    onClick: () -> Unit,
) {
    val doc = controller.doc
    val zoom = controller.zoom
    val fromNote = p.container.kind == ContainerKind.FOOTNOTE
    var failed by remember(atom) { mutableStateOf(false) }
    val bitmap by produceState<Bitmap?>(null, atom) {
        value = withContext(Dispatchers.IO) { atom.imageRel?.let { doc.imageBytes(it, fromNote) }?.let { Pictures.decode(it, 1600) } }
        failed = value == null
    }
    val wDp = if (atom.imageCx > 0) (atom.imageCx / 12700f * zoom).dp else maxWidth
    val hDp = if (atom.imageCx > 0 && atom.imageCy > 0) wDp * (atom.imageCy.toFloat() / atom.imageCx) else 0.dp
    val scale = if (wDp > maxWidth && wDp.value > 0f) maxWidth / wDp else 1f
    Box(
        Modifier.fillMaxWidth(),
        contentAlignment = when (align) {
            "center" -> Alignment.Center
            "right" -> Alignment.CenterEnd
            else -> Alignment.CenterStart
        },
    ) {
        val b = bitmap
        if (b != null) {
            val w = wDp * scale
            val h = if (hDp > 0.dp) hDp * scale else w * (b.height.toFloat() / b.width.coerceAtLeast(1))
            Image(
                bitmap = b.asImageBitmap(),
                contentDescription = S.editor.image,
                contentScale = ContentScale.Fit,
                modifier = Modifier
                    .size(w, h)
                    .clickable(onClick = onClick),
            )
        } else {
            // Cât se încarcă, un loc gri; dacă nu poate fi afișată, un chenar care spune asta (la fel și în PDF).
            Box(
                Modifier
                    .size(minOf(wDp * scale, maxWidth), if (failed && hDp > 0.dp) (hDp * scale).coerceAtLeast(40.dp) else 40.dp)
                    .background(Color(0xFFF0F0F0))
                    .then(if (failed) Modifier.border(1.dp, Color.Gray) else Modifier)
                    .clickable(onClick = onClick),
                contentAlignment = Alignment.Center,
            ) {
                if (failed) Text(
                    S.editor.pictureNotShown,
                    color = Color.DarkGray,
                    style = MaterialTheme.typography.bodySmall,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.padding(horizontal = 4.dp),
                )
            }
        }
    }
}

@Composable
private fun TableView(controller: EditorController, t: TableBlock, width: Dp) {
    val rev = controller.revision // același tabel, dar poate cu alte paragrafe: fără asta, Compose nu l-ar desena din nou
    val widths = t.gridWidths
    val totalUnits = if (widths.isNotEmpty()) widths.sum().coerceAtLeast(1) else t.rows.maxOfOrNull { r -> r.cells.sumOf { it.gridSpan } }?.coerceAtLeast(1) ?: 1
    Column(
        Modifier
            .fillMaxWidth()
            .padding(vertical = 6.dp)
    ) {
        for (row in t.rows) {
            // Lățimea fiecărei celule, ca fracție din lățimea tabelului.
            var col = 0
            val fractions = row.cells.map { cell ->
                val w = if (widths.isNotEmpty()) {
                    widths.subList(col.coerceAtMost(widths.size), (col + cell.gridSpan).coerceAtMost(widths.size)).sum()
                } else cell.gridSpan
                col += cell.gridSpan
                w.coerceAtLeast(1).toFloat() / totalUnits
            }
            val sum = fractions.sum().coerceAtLeast(0.0001f)
            val norm = fractions.map { it / sum }
            TableRowLayout(
                fractions = norm,
                shadings = row.cells.map { c -> c.shading?.let { hexToColor(it) } },
                continues = row.cells.map { it.vMerge == "continue" },
            ) {
                row.cells.forEachIndexed { ci, cell ->
                    val cellWidth = (width * norm[ci] - 8.dp).coerceAtLeast(24.dp)
                    Column(Modifier.padding(horizontal = 4.dp, vertical = 2.dp)) {
                        if (cell.vMerge != "continue") {
                            val blocks = remember(cell, rev) { cell.content.blocks.toList() }
                            // Unit cu cel de dinainte, dar literele mai ajung o clipă la el; vezi [EditorController.leaving].
                            val gone = controller.leaving?.p?.takeIf { it.container === cell.content && it !in blocks }
                            for (b in if (gone == null) blocks else blocks + gone) key(b.id) {
                                val i = blocks.indexOf(b)
                                when (b) {
                                    is ParagraphBlock -> Box(if (b === gone) Modifier.unseen() else Modifier) {
                                        ParagraphView(
                                            controller, b,
                                            (blocks.getOrNull(i - 1) as? ParagraphBlock)?.let { controller.doc.paraFormat(it).styleId },
                                            (blocks.getOrNull(i + 1).takeIf { b !== gone } as? ParagraphBlock)?.let { controller.doc.paraFormat(it).styleId },
                                            cellWidth,
                                        )
                                    }
                                    is TableBlock -> TableView(controller, b, cellWidth)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

/**
 * Un rând de tabel: fiecare celulă primește lățimea ei, rândul ia înălțimea celei mai înalte celule,
 * iar chenarele se desenează pe toată înălțimea rândului.
 */
@Composable
private fun TableRowLayout(
    fractions: List<Float>,
    shadings: List<Color?>,
    continues: List<Boolean>,
    content: @Composable () -> Unit,
) {
    val lineColor = Color.Gray
    Layout(
        content = content,
        modifier = Modifier
            .fillMaxWidth()
            .drawBehind {
                val stroke = 0.5.dp.toPx().coerceAtLeast(1f)
                var x = 0f
                fractions.forEachIndexed { i, f ->
                    val w = size.width * f
                    shadings.getOrNull(i)?.let { drawRect(it, Offset(x, 0f), Size(w, size.height)) }
                    x += w
                }
                x = 0f
                drawLine(lineColor, Offset(0f, 0f), Offset(0f, size.height), stroke)
                fractions.forEachIndexed { i, f ->
                    val w = size.width * f
                    // la celulele unite cu cea de deasupra nu desenăm linia de sus
                    if (continues.getOrNull(i) != true) drawLine(lineColor, Offset(x, 0f), Offset(x + w, 0f), stroke)
                    drawLine(lineColor, Offset(x, size.height), Offset(x + w, size.height), stroke)
                    x += w
                    drawLine(lineColor, Offset(x, 0f), Offset(x, size.height), stroke)
                }
            },
    ) { measurables, constraints ->
        val total = constraints.maxWidth
        val xs = IntArray(measurables.size + 1)
        var acc = 0f
        for (i in measurables.indices) {
            acc += fractions.getOrElse(i) { 0f }
            xs[i + 1] = if (i == measurables.lastIndex) total else (acc * total).roundToInt().coerceIn(xs[i], total)
        }
        val placeables = measurables.mapIndexed { i, m ->
            val w = (xs[i + 1] - xs[i]).coerceAtLeast(0)
            m.measure(Constraints(minWidth = w, maxWidth = w, minHeight = 0, maxHeight = Constraints.Infinity))
        }
        val height = placeables.maxOfOrNull { it.height } ?: 0
        layout(total, height) {
            placeables.forEachIndexed { i, pl -> pl.place(xs[i], 0) }
        }
    }
}
