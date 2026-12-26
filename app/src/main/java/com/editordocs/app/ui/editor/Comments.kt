package com.editordocs.app.ui.editor

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Comment
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.editordocs.app.core.Chars
import com.editordocs.app.core.Comment as WordComment
import com.editordocs.app.core.CommentDate
import com.editordocs.app.core.CommentSpot
import com.editordocs.app.core.ParaContent
import com.editordocs.app.core.ParagraphBlock
import com.editordocs.app.i18n.I18n
import com.editordocs.app.i18n.S
import java.text.SimpleDateFormat
import java.util.GregorianCalendar

// Pagina e albă și în tema întunecată, deci culorile de pe ea sunt mereu aceleași.
private val CommentFill = Color(0xFFE4DEFF)
private val CommentLine = Color(0xFF5B3FD6)

/** Comentariile atinse: pe ce text stau ([spots]) și unde s-a atins, ca de aici să poți trece la editare. */
class OpenComments(val p: ParagraphBlock, val offset: Int, val spots: List<CommentSpot>)

/** Dreptunghiurile textului [start, end), câte unul pe rând. */
private fun lineBoxes(l: TextLayoutResult, s: CommentSpot): List<Rect> {
    val end = minOf(s.end, l.layoutInput.text.length)
    if (s.start >= end) return emptyList()
    return (l.getLineForOffset(s.start)..l.getLineForOffset(end - 1)).mapNotNull { line ->
        val from = maxOf(s.start, l.getLineStart(line))
        val to = minOf(end, l.getLineEnd(line, visibleEnd = true))
        if (to <= from) return@mapNotNull null
        val a = l.getBoundingBox(from)
        val b = l.getBoundingBox(to - 1)
        Rect(minOf(a.left, b.left), l.getLineTop(line), maxOf(a.right, b.right), l.getLineBottom(line))
    }
}

/** Colorează textul comentat. Linia de jos se vede și acolo unde textul are deja altă culoare de fundal. */
fun Modifier.commentMarks(spots: List<CommentSpot>, layout: () -> TextLayoutResult?): Modifier =
    if (spots.isEmpty()) this else drawWithContent {
        val boxes = layout()?.let { l -> spots.flatMap { lineBoxes(l, it) } }.orEmpty()
        for (b in boxes) drawRect(CommentFill, b.topLeft, b.size)
        drawContent()
        val line = 1.5.dp.toPx()
        for (b in boxes) drawRect(CommentLine, Offset(b.left, b.bottom - line), Size(b.width, line))
    }

/** Comentariile de sub deget. [slop] = cât de alături poți atinge, pentru cele de pe o literă sau două. */
fun commentsAt(l: TextLayoutResult?, spots: List<CommentSpot>, pos: Offset, slop: Float): List<CommentSpot> =
    if (l == null) emptyList() else spots.filter { s ->
        lineBoxes(l, s).any { pos.x in it.left - slop..it.right + slop && pos.y in it.top..it.bottom }
    }

/** Comentariul stă doar pe o imagine (sau pe ceva care nu se vede)? Atunci nu e text de colorat și îi punem un buton. */
fun CommentSpot.hasNoText(c: ParaContent): Boolean =
    c.text.substring(start.coerceAtMost(c.length), end.coerceAtMost(c.length))
        .all { it == Chars.OBJECT || it == Chars.INVISIBLE || it.isWhitespace() }

/** Butonul de sub o imagine care are comentarii. */
@Composable
fun CommentButton(onClick: () -> Unit) {
    TextButton(onClick = onClick) {
        Icon(Icons.AutoMirrored.Outlined.Comment, contentDescription = null, tint = CommentLine, modifier = Modifier.size(18.dp))
        Spacer(Modifier.width(6.dp))
        Text(S.editor.comment, color = CommentLine)
    }
}

/** Panoul de jos cu comentariile atinse. Doar de citit. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CommentsSheet(controller: EditorController, open: OpenComments) {
    fun close() {
        controller.openComments = null
    }
    ModalBottomSheet(onDismissRequest = { close() }) {
        Column(
            Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(start = 20.dp, end = 20.dp, bottom = 12.dp)
        ) {
            val threads = open.spots.mapNotNull { s -> controller.doc.comments[s.id]?.let { s to it } }
            threads.forEachIndexed { i, (spot, comment) ->
                if (i > 0) HorizontalDivider(Modifier.padding(vertical = 12.dp))
                val quote = open.p.content.text.let { it.substring(spot.start.coerceAtMost(it.length), spot.end.coerceAtMost(it.length)) }
                    .filter { it != Chars.OBJECT && it != Chars.INVISIBLE }.replace(Chars.LINE_BREAK, ' ').trim()
                if (quote.isNotEmpty()) {
                    Text(
                        S.editor.commentOn(Chars.shown(quote)),
                        style = MaterialTheme.typography.bodySmall,
                        fontStyle = FontStyle.Italic,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(bottom = 10.dp),
                    )
                }
                CommentView(comment)
                for (reply in comment.replies) {
                    Row(Modifier.height(IntrinsicSize.Min).padding(top = 12.dp)) {
                        Box(Modifier.width(3.dp).fillMaxHeight().background(MaterialTheme.colorScheme.outlineVariant))
                        Spacer(Modifier.width(12.dp))
                        CommentView(reply)
                    }
                }
            }
            TextButton(
                onClick = {
                    close()
                    controller.activate(open.p, open.offset)
                },
                modifier = Modifier.align(Alignment.End).padding(top = 8.dp),
            ) { Text(S.editor.editCommentedText) }
        }
    }
}

@Composable
private fun CommentView(c: WordComment) {
    Column {
        Text(
            c.author.ifEmpty { S.editor.commentNoAuthor },
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.SemiBold,
        )
        val details = listOfNotNull(c.date?.let(::dateText), S.editor.commentResolved.takeIf { c.resolved }).joinToString(" · ")
        if (details.isNotEmpty()) {
            Text(details, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        SelectionContainer {
            Text(
                c.text.ifEmpty { S.editor.commentNoText },
                style = MaterialTheme.typography.bodyLarge,
                modifier = Modifier.padding(top = 6.dp),
            )
        }
    }
}

/** „20 dec. 2026, 10:15”, exact ora din fișier. */
private fun dateText(d: CommentDate): String =
    SimpleDateFormat("d MMM yyyy, HH:mm", I18n.locale).format(GregorianCalendar(d.year, d.month - 1, d.day, d.hour, d.minute).time)
