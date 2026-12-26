package com.editordocs.app.ui

import com.editordocs.app.i18n.S
import android.graphics.Bitmap
import android.net.Uri
import android.util.Log
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.width
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.BorderColor
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Draw
import androidx.compose.material.icons.filled.PanTool
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.TextFields
import androidx.compose.material.icons.filled.Undo
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.BottomAppBar
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconToggleButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.editordocs.app.FileUtils
import com.editordocs.app.NoBackupException
import com.editordocs.app.SafeSave
import com.editordocs.app.core.FileSniffer
import com.editordocs.app.core.FileSort
import com.editordocs.app.pdf.Mark
import com.editordocs.app.pdf.PageEdits
import com.editordocs.app.pdf.PdfPages
import com.editordocs.app.core.PdfProblem
import com.editordocs.app.pdf.PdfSaver
import com.editordocs.app.pdf.lineStep
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

private enum class Tool { Hand, Pen, Highlighter, Text }

private val PenColors = listOf(
    Color(0xFF000000),
    Color(0xFF1565C0),
    Color(0xFFD32F2F),
    Color(0xFF2E7D32),
    Color(0xFFFFEB3B),
)
/* Numele culorilor sunt în S.pdf.penColorNames, în aceeași ordine ca PenColors. */

/** Grosimea creionului și mărimea textului, ca fracție din lățimea paginii. */
private const val PEN_WIDTH = 0.004f
private const val HIGHLIGHTER_WIDTH = 0.025f
private const val TEXT_SIZE = 0.025f

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PdfEditorScreen(uri: Uri, name: String, onClose: () -> Unit, guard: LeaveGuard) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val snackbar = remember { SnackbarHostState() }

    var source by remember { mutableStateOf<File?>(null) }
    var pdf by remember { mutableStateOf<PdfPages?>(null) }
    var error by remember { mutableStateOf<String?>(null) }
    /** La PDF-urile cu multe pagini: pagina pregătită, din câte. */
    var progress by remember { mutableStateOf<Pair<Int, Int>?>(null) }
    val pages = remember { mutableStateListOf<PageEdits>() }
    // Pagina pe care s-a adăugat ultima modificare (pentru butonul „Anulează”).
    val history = remember { mutableStateListOf<PageEdits>() }

    var tool by remember { mutableStateOf(Tool.Hand) }
    var color by remember { mutableStateOf(PenColors[0]) }
    // Mărirea paginilor (1 = cât lățimea ecranului) și apropierea în curs cu două degete.
    var pdfZoom by remember { mutableFloatStateOf(1f) }
    var pinch by remember { mutableFloatStateOf(1f) }
    var pinchCenter by remember { mutableStateOf(Offset.Zero) }
    val hScroll = rememberScrollState()
    var dirty by remember { mutableStateOf(false) }
    var busy by remember { mutableStateOf(false) }
    var showExitDialog by remember { mutableStateOf(false) }
    /** Ce urmează după o salvare cerută la plecare: ieșirea sau alt fișier (null = rămânem). */
    var afterSave by remember { mutableStateOf<(() -> Unit)?>(null) }
    /** Locul în care n-am scris, pentru că nu se poate face copia de siguranță; întrebăm ce facem. */
    var stopped by remember { mutableStateOf<Pair<Uri, NoBackupException>?>(null) }
    /** Alt fișier cere locul acestuia; întrebăm ce facem cu modificările. */
    var nextFile by remember { mutableStateOf<NextFile?>(null) }
    var pageToDelete by remember { mutableStateOf<PageEdits?>(null) }
    var textTarget by remember { mutableStateOf<Pair<PageEdits, Offset>?>(null) }

    // Copiem PDF-ul într-un fișier temporar și îl deschidem.
    LaunchedEffect(uri) {
        try {
            val file = withContext(Dispatchers.IO) {
                // Ștergem copiile vechi, apoi facem o copie nouă.
                context.cacheDir.listFiles { f -> f.name.startsWith("editare-") }?.forEach { it.delete() }
                val copy = File(context.cacheDir, "editare-${System.currentTimeMillis()}.pdf")
                FileUtils.openIn(context, uri).use { input -> FileUtils.copyLimited(input, copy) }
                copy
            }
            val opened = try {
                PdfPages.open(file) { page, of -> if (of >= 100) progress = page to of }
            } catch (e: PdfProblem) {
                // Nu e PDF? Poate e un alt fel de fișier, cu numele schimbat.
                val sort = if (e.reason == PdfProblem.Reason.DAMAGED) withContext(Dispatchers.IO) { FileSniffer.of(file) } else FileSort.PDF
                error = when (sort) {
                    FileSort.PDF, FileSort.DOCX, FileSort.UNKNOWN -> FileUtils.friendlyError(e)
                    else -> S.errors.special(sort)
                }
                return@LaunchedEffect
            }
            source = file
            pdf = opened
            pages.clear()
            opened.aspects.forEachIndexed { i, aspect -> pages.add(PageEdits(i, aspect)) }
        } catch (e: Throwable) {
            if (e is CancellationException) throw e
            error = S.pdf.openFailed(FileUtils.friendlyError(e))
        }
    }
    DisposableEffect(Unit) {
        onDispose { pdf?.close() }
    }

    /** [anyway]: ai ales să scriem și dacă nu se poate face copia de siguranță. */
    fun save(target: Uri, anyway: Boolean = false) {
        val file = source ?: return
        val snapshot = pages.toList()
        busy = true
        scope.launch {
            try {
                withContext(Dispatchers.IO) {
                    // Scriem întâi în aplicație, apoi copiem în locul ales și verificăm că a ieșit identic.
                    val tmp = File(context.cacheDir, "salvare.pdf")
                    try {
                        SafeSave.writeLocal(tmp) { PdfSaver.save(context, file, snapshot, it) }
                        SafeSave.overwrite(context, tmp, target, FileUtils.displayName(context, target), anyway = anyway)
                    } finally {
                        tmp.delete()
                    }
                }
                dirty = false
                busy = false
                // De aici încolo poate începe altă salvare (mesajul stă câteva secunde): nu mai umblăm la starea ei.
                val next = afterSave
                afterSave = null
                if (next != null) next() else snackbar.showSnackbar(S.pdf.saved(FileUtils.displayName(context, target)))
            } catch (e: NoBackupException) {
                // N-am scris nimic; desenele sunt pe ecran, iar plecarea cerută așteaptă răspunsul.
                busy = false
                stopped = target to e
            } catch (e: Throwable) {
                // Și când nu ajunge memoria: desenele rămân pe ecran, iar originalul nu e atins.
                if (e is CancellationException) throw e
                afterSave = null
                busy = false
                Log.w("Documente", "Salvarea PDF-ului", e)
                snackbar.showSnackbar(S.pdf.saveFailed(FileUtils.friendlyError(e)))
            }
        }
    }

    val saveLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument(FileUtils.MIME_PDF)
    ) { target -> if (target != null) save(target) else afterSave = null }

    fun askSave() = saveLauncher.launch(FileUtils.baseName(name) + S.pdf.editedSuffix + ".pdf")

    /** Plecarea cerută cu „Salvează”, spre [next]. */
    fun saveThen(next: () -> Unit) {
        when {
            !dirty -> next() // s-a terminat de salvat între timp
            else -> {
                afterSave = next
                if (!busy) askSave() // altfel așteptăm salvarea în curs: cât ține, nu se poate desena, deci are tot
            }
        }
    }

    fun addMark(page: PageEdits, mark: Mark) {
        page.marks.add(mark)
        history.add(page)
        dirty = true
    }

    BackHandler {
        if (dirty) showExitDialog = true else onClose()
    }

    guard.Hold(uri = { uri }, unsaved = { dirty }) {
        showExitDialog = false
        stopped = null
        afterSave = null
        nextFile = it
    }
    stopped?.let { (target, why) ->
        NoBackupDialog(
            why,
            onSaveAs = {
                stopped = null
                askSave()
            },
            onAnyway = {
                stopped = null
                save(target, anyway = true)
            },
            onCancel = {
                stopped = null
                afterSave = null
            },
        )
    }
    nextFile?.let { next ->
        NextFileDialog(
            name, next,
            onSave = {
                nextFile = null
                saveThen(next.open)
            },
            onDontSave = {
                nextFile = null
                next.open()
            },
            onStay = { nextFile = null },
        )
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(name, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                navigationIcon = {
                    Tip(S.common.backTip) {
                        IconButton(onClick = { if (dirty) showExitDialog = true else onClose() }) {
                            Icon(Icons.Filled.ArrowBack, contentDescription = S.common.back)
                        }
                    }
                },
                actions = {
                    Tip(S.pdf.undoLastTip) {
                        IconButton(
                            onClick = {
                                val page = history.removeLastOrNull()
                                page?.marks?.removeLastOrNull()
                            },
                            enabled = history.isNotEmpty() && !busy,
                        ) {
                            Icon(Icons.Filled.Undo, contentDescription = S.pdf.undoLast)
                        }
                    }
                    Tip(S.pdf.savePdfTip) {
                        IconButton(onClick = { askSave() }, enabled = pdf != null && !busy) {
                            Icon(Icons.Filled.Save, contentDescription = S.common.save)
                        }
                    }
                },
            )
        },
        bottomBar = {
            BottomAppBar {
                Row(
                    Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    ToolButton(Icons.Filled.PanTool, S.pdf.hand, S.pdf.handTip, tool == Tool.Hand) { tool = Tool.Hand }
                    ToolButton(Icons.Filled.Draw, S.pdf.pen, S.pdf.penTip, tool == Tool.Pen) { tool = Tool.Pen }
                    ToolButton(Icons.Filled.BorderColor, S.pdf.marker, S.pdf.markerTip, tool == Tool.Highlighter) { tool = Tool.Highlighter }
                    ToolButton(Icons.Filled.TextFields, S.pdf.text, S.pdf.textTip, tool == Tool.Text) { tool = Tool.Text }
                    PenColors.forEachIndexed { ci, c ->
                        Tip(S.pdf.colorTip(S.pdf.penColorNames[ci])) {
                        Box(
                            Modifier
                                .padding(6.dp)
                                .size(if (c == color) 32.dp else 26.dp)
                                .background(c, CircleShape)
                                .border(
                                    if (c == color) 3.dp else 1.dp,
                                    if (c == color) MaterialTheme.colorScheme.primary else Color.Gray,
                                    CircleShape,
                                )
                                .clickable { color = c }
                        )
                        }
                    }
                }
            }
        },
        snackbarHost = { SnackbarHost(snackbar) },
    ) { padding ->
        Box(
            Modifier
                .fillMaxSize()
                .padding(padding)
                .background(MaterialTheme.colorScheme.surfaceVariant)
        ) {
            val renderer = pdf
            when {
                error != null -> Text(
                    error!!,
                    modifier = Modifier
                        .align(Alignment.Center)
                        .padding(24.dp),
                )
                renderer == null -> Opening(progress, Modifier.align(Alignment.Center))
                else -> BoxWithConstraints(
                    Modifier
                        .fillMaxSize()
                        .clipToBounds()
                        .pinchToZoom(
                            onScale = { z, center ->
                                pinch = (pinch * z).coerceIn(1f / pdfZoom, 3f / pdfZoom)
                                pinchCenter = center
                            },
                            onEnd = {
                                val f = pinch
                                pinch = 1f
                                pdfZoom = (pdfZoom * f).coerceIn(1f, 3f)
                            },
                        )
                ) {
                  val viewWidth = maxWidth
                  LazyColumn(
                    modifier = Modifier
                        .fillMaxSize()
                        .graphicsLayer {
                            scaleX = pinch
                            scaleY = pinch
                            transformOrigin = if (size.width > 0f && size.height > 0f) {
                                TransformOrigin(pinchCenter.x / size.width, pinchCenter.y / size.height)
                            } else TransformOrigin.Center
                        }
                        // Mărit: paginile sunt mai late decât ecranul și le poți muta stânga-dreapta.
                        .horizontalScroll(hScroll, enabled = tool == Tool.Hand)
                        .width(viewWidth * pdfZoom),
                    // Când desenezi, pagina nu se mișcă. Alege „Derulează” ca să te muți prin document.
                    userScrollEnabled = tool == Tool.Hand,
                    contentPadding = PaddingValues(8.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    itemsIndexed(pages, key = { _, p -> p.index }) { position, page ->
                        Column {
                            Row(
                                Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    S.pdf.pageOf(position + 1, pages.size),
                                    style = MaterialTheme.typography.labelLarge,
                                    modifier = Modifier.weight(1f),
                                )
                                Tip(S.pdf.deletePageTip) {
                                    IconButton(onClick = { pageToDelete = page }, enabled = pages.size > 1) {
                                        Icon(Icons.Filled.Delete, contentDescription = S.pdf.deletePage)
                                    }
                                }
                            }
                            PdfPageView(
                                page = page,
                                pdf = renderer,
                                tool = tool,
                                color = color,
                                onMark = { addMark(page, it) },
                                onTextTap = { textTarget = page to it },
                            )
                        }
                    }
                  }
                }
            }
            // Cât se salvează, paginile nu primesc atingeri: ce ai desena acum n-ar mai ajunge în fișier.
            if (busy) Box(
                Modifier
                    .fillMaxSize()
                    .background(Color(0x88FFFFFF))
                    .pointerInput(Unit) { awaitPointerEventScope { while (true) awaitPointerEvent().changes.forEach { it.consume() } } },
                contentAlignment = Alignment.Center,
            ) { CircularProgressIndicator() }
        }
    }

    // Fereastra pentru scris text pe pagină
    textTarget?.let { (page, position) ->
        var text by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { textTarget = null },
            title = { Text(S.pdf.addTextTitle) },
            text = {
                OutlinedTextField(
                    value = text,
                    onValueChange = { text = it },
                    placeholder = { Text(S.pdf.writeHere) },
                    minLines = 2,
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        if (text.isNotBlank()) addMark(page, Mark.Note(position, text, color, TEXT_SIZE))
                        textTarget = null
                    },
                    enabled = !busy,
                ) { Text(S.pdf.add) }
            },
            dismissButton = { TextButton(onClick = { textTarget = null }) { Text(S.common.discard) } },
        )
    }

    pageToDelete?.let { page ->
        AlertDialog(
            onDismissRequest = { pageToDelete = null },
            title = { Text(S.pdf.deletePageTitle) },
            text = { Text(S.pdf.deletePageText) },
            confirmButton = {
                TextButton(onClick = {
                    pages.remove(page)
                    history.removeAll { it === page }
                    dirty = true
                    pageToDelete = null
                }, enabled = !busy) { Text(S.common.delete) }
            },
            dismissButton = { TextButton(onClick = { pageToDelete = null }) { Text(S.common.discard) } },
        )
    }

    if (showExitDialog) {
        AlertDialog(
            onDismissRequest = { showExitDialog = false },
            title = { Text(S.common.unsavedTitle) },
            text = { Text(S.pdf.saveBeforeExit) },
            confirmButton = {
                TextButton(onClick = {
                    showExitDialog = false
                    saveThen(onClose)
                }) { Text(S.common.save) }
            },
            dismissButton = {
                Row {
                    TextButton(onClick = { showExitDialog = false }) { Text(S.common.cancel) }
                    TextButton(onClick = {
                        showExitDialog = false
                        onClose()
                    }) { Text(S.common.exitWithoutSaving) }
                }
            },
        )
    }
}

@Composable
private fun ToolButton(icon: androidx.compose.ui.graphics.vector.ImageVector, label: String, tip: String, selected: Boolean, onClick: () -> Unit) {
    Tip(tip) {
        IconToggleButton(checked = selected, onCheckedChange = { onClick() }) {
            Icon(icon, contentDescription = label)
        }
    }
}

/** Cât se deschide PDF-ul: la cele mari spunem unde am ajuns, iar dacă durează, că se poate ieși. */
@Composable
private fun Opening(progress: Pair<Int, Int>?, modifier: Modifier) {
    var slow by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        delay(8000)
        slow = true
    }
    Column(modifier.padding(24.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(12.dp)) {
        CircularProgressIndicator()
        progress?.let { (page, of) -> Text(S.pdf.preparing(page, of), textAlign = TextAlign.Center) }
        if (slow) Text(S.pdf.slowToOpen, textAlign = TextAlign.Center)
    }
}

@Composable
private fun PdfPageView(
    page: PageEdits,
    pdf: PdfPages,
    tool: Tool,
    color: Color,
    onMark: (Mark) -> Unit,
    onTextTap: (Offset) -> Unit,
) {
    BoxWithConstraints(
        Modifier
            .fillMaxWidth()
            .aspectRatio(page.aspect)
            .background(Color.White)
    ) {
        val widthPx = constraints.maxWidth
        var failed by remember(page.index, widthPx) { mutableStateOf(false) }
        val bitmap by produceState<Bitmap?>(null, page.index, widthPx) {
            value = pdf.render(page.index, widthPx)
            failed = value == null
        }
        val image = bitmap
        when {
            image != null -> Image(image.asImageBitmap(), contentDescription = null, modifier = Modifier.fillMaxSize())
            failed -> Text(
                S.pdf.pageFailed,
                color = Color.DarkGray,
                textAlign = TextAlign.Center,
                modifier = Modifier
                    .align(Alignment.Center)
                    .padding(24.dp),
            )
            else -> CircularProgressIndicator(Modifier.align(Alignment.Center))
        }

        var current by remember { mutableStateOf<List<Offset>>(emptyList()) }

        val gestures = when (tool) {
            Tool.Pen, Tool.Highlighter -> Modifier.pointerInput(tool, color) {
                detectDragGestures(
                    onDragStart = { current = listOf(it) },
                    onDrag = { change, _ ->
                        change.consume()
                        current = current + change.position
                    },
                    onDragEnd = {
                        val w = size.width.toFloat()
                        val h = size.height.toFloat()
                        if (current.isNotEmpty() && w > 0 && h > 0) {
                            onMark(
                                Mark.Stroke(
                                    points = current.map { Offset(it.x / w, it.y / h) },
                                    color = color,
                                    width = if (tool == Tool.Highlighter) HIGHLIGHTER_WIDTH else PEN_WIDTH,
                                    highlighter = tool == Tool.Highlighter,
                                )
                            )
                        }
                        current = emptyList()
                    },
                    onDragCancel = { current = emptyList() },
                )
            }
            Tool.Text -> Modifier.pointerInput(tool) {
                detectTapGestures { pos ->
                    val w = size.width.toFloat()
                    val h = size.height.toFloat()
                    if (w > 0 && h > 0) onTextTap(Offset(pos.x / w, pos.y / h))
                }
            }
            Tool.Hand -> Modifier
        }

        Canvas(Modifier.fillMaxSize().then(gestures)) {
            for (mark in page.marks) drawMark(mark, page.aspect)
            if (current.isNotEmpty()) {
                val w = size.width
                drawPoints(
                    current,
                    if (tool == Tool.Highlighter) color.copy(alpha = 0.35f) else color,
                    (if (tool == Tool.Highlighter) HIGHLIGHTER_WIDTH else PEN_WIDTH) * w,
                )
            }
        }
    }
}

private fun DrawScope.drawMark(mark: Mark, aspect: Float) {
    val w = size.width
    val h = size.height
    when (mark) {
        is Mark.Stroke -> drawPoints(
            mark.points.map { Offset(it.x * w, it.y * h) },
            if (mark.highlighter) mark.color.copy(alpha = 0.35f) else mark.color,
            mark.width * w,
        )
        is Mark.Note -> {
            val paint = android.graphics.Paint().apply {
                isAntiAlias = true
                textSize = mark.size * w
                color = mark.color.toArgb()
            }
            val step = lineStep(mark, aspect) * h
            mark.text.split('\n').forEachIndexed { i, line ->
                drawContext.canvas.nativeCanvas.drawText(
                    line,
                    mark.position.x * w,
                    mark.position.y * h + i * step,
                    paint,
                )
            }
        }
    }
}

private fun DrawScope.drawPoints(points: List<Offset>, color: Color, width: Float) {
    if (points.size == 1) {
        drawCircle(color, radius = width / 2, center = points[0])
        return
    }
    val path = Path().apply {
        moveTo(points[0].x, points[0].y)
        for (p in points.drop(1)) lineTo(p.x, p.y)
    }
    drawPath(path, color, style = Stroke(width = width, cap = StrokeCap.Round, join = StrokeJoin.Round))
}
