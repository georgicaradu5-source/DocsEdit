package com.editordocs.app.ui.editor

import android.graphics.Bitmap
import android.graphics.BitmapFactory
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
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.style.LineHeightStyle
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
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
import com.mohamedrejeb.richeditor.ui.BasicRichTextEditor
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext

private val PageColor = Color.White
private val DeskColor = Color(0xFFE3E5E8)
private val BreakColor = Color(0xFFB0B4BA)

/** Un rând din lista afișată. */
private sealed class DocItem(val key: Any) {
    class Para(val p: ParagraphBlock, val prevStyle: String?, val nextStyle: String?) : DocItem(p.id)
    class Table(val t: TableBlock) : DocItem(t.id)
    object NotesHeader : DocItem("notes-header")
    object End : DocItem("end")
}

@Composable
fun DocumentView(controller: EditorController, listState: LazyListState, modifier: Modifier = Modifier) {
    val doc = controller.doc
    val rev = controller.revision
    // Lățimea textului pe „foaie” (ecranul minus marginile foii).
    val pageWidth = (LocalConfiguration.current.screenWidthDp - 52).coerceAtLeast(100).dp
    val items = remember(rev) {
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
        addContainer(doc.body.blocks)
        if (doc.footnotes.isNotEmpty()) {
            list.add(DocItem.NotesHeader)
            for (note in doc.footnotes) addContainer(note.blocks)
        }
        list.add(DocItem.End)
        list
    }

    // Derulare la un paragraf cerut (notă de subsol, Anulează...).
    val target = controller.scrollTarget
    LaunchedEffect(target, rev) {
        if (target == null) return@LaunchedEffect
        val index = items.indexOfFirst { item ->
            when (item) {
                is DocItem.Para -> item.p === target
                is DocItem.Table -> item.t.rows.any { r -> r.cells.any { c -> c.content.allParagraphs().any { it === target } } }
                else -> false
            }
        }
        if (index >= 0) listState.animateScrollToItem(index)
        controller.scrollTarget = null
    }

    LazyColumn(
        state = listState,
        modifier = modifier.background(DeskColor),
        contentPadding = PaddingValues(vertical = 12.dp),
    ) {
        items(items, key = { it.key }) { item ->
            when (item) {
                is DocItem.Para -> PageStrip {
                    ParagraphView(controller, item.p, item.prevStyle, item.nextStyle, pageWidth)
                }
                is DocItem.Table -> PageStrip {
                    TableView(controller, item.t, pageWidth)
                }
                DocItem.NotesHeader -> PageStrip {
                    Column(Modifier.padding(top = 24.dp, bottom = 8.dp)) {
                        HorizontalDivider(Modifier.width(120.dp), color = Color.Gray)
                        Text(
                            "Note de subsol",
                            style = MaterialTheme.typography.labelMedium,
                            color = Color.Gray,
                            modifier = Modifier.padding(top = 4.dp),
                        )
                    }
                }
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

/** Fâșia albă a „foii”, cu margini laterale. */
@Composable
private fun PageStrip(content: @Composable () -> Unit) {
    Box(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = 8.dp)
            .background(PageColor)
            .padding(horizontal = 18.dp)
    ) {
        content()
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
                        else -> ch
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
            if (f.pageBreakBefore) PageBreakMark("pagină nouă")
            Spacer(Modifier.height(twipsToDp(top, zoom)))
            for (img in images) {
                ImageAtomView(controller, p, img, maxW - left - right, f.align) {
                    controller.activate(p, content.length)
                }
            }
            if (!imageOnly || isActive) {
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
                        if (isActive && editorState != null) {
                            BasicRichTextEditor(
                                state = editorState,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .focusRequester(controller.focusRequester),
                                textStyle = textStyle,
                                singleParagraph = true,
                                cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                                contentPadding = PaddingValues(0.dp),
                            )
                            LaunchedEffect(editorState) {
                                delay(30)
                                try {
                                    controller.focusRequester.requestFocus()
                                } catch (_: IllegalStateException) {
                                }
                            }
                        } else {
                            DisplayText(controller, p, textStyle, base, zoom)
                        }
                    }
                }
            }
            if (hasPageBreakAtom) PageBreakMark("pagină nouă")
            if (doc.hasSectionBreak(p) && p.container.kind == ContainerKind.BODY) PageBreakMark("secțiune nouă")
            Spacer(Modifier.height(twipsToDp(bottom, zoom)))
        }
    }
}

@Composable
private fun DisplayText(
    controller: EditorController,
    p: ParagraphBlock,
    style: TextStyle,
    base: com.editordocs.app.core.CharStyle,
    zoom: Float,
) {
    val version = p.version
    val text = remember(version, zoom) { displayText(p, zoom) }
    var layout by remember { mutableStateOf<TextLayoutResult?>(null) }
    val empty = text.isEmpty()
    val markStyle = remember(version) { controller.doc.markStyle(p) }
    Text(
        text = if (empty) AnnotatedString(" ") else text,
        style = if (empty) style.copy(fontSize = (markStyle.sizeHalfPt / 2f * zoom).sp) else style,
        onTextLayout = { layout = it },
        modifier = Modifier
            .fillMaxWidth()
            .pointerInput(p.id, version) {
                detectTapGestures { pos ->
                    val l = layout
                    val offset = if (empty || l == null) 0 else l.getOffsetForPosition(pos).coerceIn(0, p.content.length)
                    val atom = p.content.info.getOrNull(offset)?.atom ?: p.content.info.getOrNull(offset - 1)?.atom
                    if (!openNote(controller, atom)) controller.activate(p, offset)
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
    val bitmap by produceState<Bitmap?>(null, atom) {
        value = withContext(Dispatchers.IO) {
            val bytes = atom.imageRel?.let { doc.imageBytes(it, fromNote) } ?: return@withContext null
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
            var sample = 1
            while (bounds.outWidth / sample > 1600) sample *= 2
            BitmapFactory.decodeByteArray(bytes, 0, bytes.size, BitmapFactory.Options().apply { inSampleSize = sample })
        }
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
                contentDescription = "Imagine",
                contentScale = ContentScale.Fit,
                modifier = Modifier
                    .size(w, h)
                    .clickable(onClick = onClick),
            )
        } else {
            Box(
                Modifier
                    .size(minOf(wDp * scale, maxWidth), 40.dp)
                    .background(Color(0xFFF0F0F0))
                    .clickable(onClick = onClick)
            )
        }
    }
}

@Composable
private fun TableView(controller: EditorController, t: TableBlock, width: Dp) {
    val widths = t.gridWidths
    val totalUnits = if (widths.isNotEmpty()) widths.sum().coerceAtLeast(1) else t.rows.maxOfOrNull { r -> r.cells.sumOf { it.gridSpan } }?.coerceAtLeast(1) ?: 1
    Column(
        Modifier
            .fillMaxWidth()
            .padding(vertical = 6.dp)
            .border(0.5.dp, Color.Gray)
    ) {
        for (row in t.rows) {
            Row(
                Modifier
                    .fillMaxWidth()
                    .height(IntrinsicSize.Min)
            ) {
                var col = 0
                for (cell in row.cells) {
                    val w = if (widths.isNotEmpty()) {
                        widths.subList(col.coerceAtMost(widths.size), (col + cell.gridSpan).coerceAtMost(widths.size)).sum()
                    } else cell.gridSpan
                    col += cell.gridSpan
                    val cellWidth = (width * (w.coerceAtLeast(1).toFloat() / totalUnits) - 8.dp).coerceAtLeast(24.dp)
                    Box(
                        Modifier
                            .weight(w.coerceAtLeast(1).toFloat())
                            .fillMaxHeight()
                            .border(0.5.dp, Color.Gray)
                            .then(if (cell.shading != null) Modifier.background(hexToColor(cell.shading)) else Modifier)
                            .padding(horizontal = 4.dp, vertical = 2.dp)
                    ) {
                        if (cell.vMerge != "continue") {
                            Column(verticalArrangement = Arrangement.Top) {
                                val blocks = cell.content.blocks
                                blocks.forEachIndexed { i, b ->
                                    when (b) {
                                        is ParagraphBlock -> ParagraphView(
                                            controller, b,
                                            (blocks.getOrNull(i - 1) as? ParagraphBlock)?.let { controller.doc.paraFormat(it).styleId },
                                            (blocks.getOrNull(i + 1) as? ParagraphBlock)?.let { controller.doc.paraFormat(it).styleId },
                                            cellWidth,
                                        )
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
}
