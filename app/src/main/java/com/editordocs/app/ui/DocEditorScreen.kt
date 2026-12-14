package com.editordocs.app.ui

import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.FormatAlignCenter
import androidx.compose.material.icons.filled.FormatAlignJustify
import androidx.compose.material.icons.filled.FormatAlignLeft
import androidx.compose.material.icons.filled.FormatAlignRight
import androidx.compose.material.icons.filled.FormatBold
import androidx.compose.material.icons.filled.FormatColorFill
import androidx.compose.material.icons.filled.FormatColorText
import androidx.compose.material.icons.filled.FormatItalic
import androidx.compose.material.icons.filled.FormatListBulleted
import androidx.compose.material.icons.filled.FormatListNumbered
import androidx.compose.material.icons.filled.FormatStrikethrough
import androidx.compose.material.icons.filled.FormatUnderlined
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Title
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconToggleButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.ParagraphStyle
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.editordocs.app.FileUtils
import com.editordocs.app.docx.DocxReader
import com.editordocs.app.docx.DocxWriter
import com.editordocs.app.pdf.PdfExporter
import com.mohamedrejeb.richeditor.model.RichTextState
import com.mohamedrejeb.richeditor.model.rememberRichTextState
import com.mohamedrejeb.richeditor.ui.BasicRichTextEditor
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private val TextColors = listOf(
    "Negru" to Color(0xFF000000),
    "Gri" to Color(0xFF666666),
    "Roșu" to Color(0xFFD32F2F),
    "Portocaliu" to Color(0xFFEF6C00),
    "Verde" to Color(0xFF2E7D32),
    "Albastru" to Color(0xFF1565C0),
    "Mov" to Color(0xFF6A1B9A),
)

private val HighlightColors = listOf(
    "Fără" to Color.Transparent,
    "Galben" to Color(0xFFFFF176),
    "Verde" to Color(0xFFB9F6CA),
    "Albastru" to Color(0xFFB3E5FC),
    "Roz" to Color(0xFFF8BBD0),
)

private val FontSizes = listOf(10, 12, 14, 16, 18, 20, 24, 28, 32, 40)

private const val NORMAL_SIZE = 16

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DocEditorScreen(uri: Uri?, initialName: String, onClose: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val snackbar = remember { SnackbarHostState() }
    val state = rememberRichTextState()

    var name by remember { mutableStateOf(initialName) }
    // Unde salvăm la „Salvează”. Un fișier deschis nu e suprascris până nu alegi tu unde salvezi.
    var saveUri by remember { mutableStateOf<Uri?>(null) }
    var loading by remember { mutableStateOf(uri != null) }
    var dirty by remember { mutableStateOf(false) }
    var busy by remember { mutableStateOf(false) }
    var showExitDialog by remember { mutableStateOf(false) }
    var closeAfterSave by remember { mutableStateOf(false) }
    var menuOpen by remember { mutableStateOf(false) }

    LaunchedEffect(uri) {
        if (uri != null) {
            try {
                val html = withContext(Dispatchers.IO) {
                    // Copiem fișierul pe telefon (în memoria temporară a aplicației), apoi îl citim.
                    val copy = java.io.File(context.cacheDir, "deschis.docx")
                    context.contentResolver.openInputStream(uri)!!.use { input ->
                        copy.outputStream().use { input.copyTo(it) }
                    }
                    try {
                        DocxReader.readHtml(copy)
                    } finally {
                        copy.delete()
                    }
                }
                state.setHtml(html)
            } catch (e: Exception) {
                snackbar.showSnackbar("Nu am putut deschide documentul: ${e.message ?: "eroare necunoscută"}")
            }
            loading = false
        }
        snapshotFlow { state.annotatedString }.drop(1).collect { dirty = true }
    }

    fun writeDocx(target: Uri) {
        val html = state.toHtml()
        busy = true
        scope.launch {
            try {
                withContext(Dispatchers.IO) {
                    context.contentResolver.openOutputStream(target, "wt")!!.use { DocxWriter.write(html, it) }
                }
                saveUri = target
                name = FileUtils.displayName(context, target)
                dirty = false
                snackbar.showSnackbar("Salvat: $name")
                if (closeAfterSave) onClose()
            } catch (e: Exception) {
                snackbar.showSnackbar("Nu am putut salva: ${e.message ?: "eroare necunoscută"}")
            } finally {
                busy = false
                closeAfterSave = false
            }
        }
    }

    val saveAsLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument(FileUtils.MIME_DOCX)
    ) { target ->
        if (target != null) writeDocx(target) else closeAfterSave = false
    }

    val exportPdfLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument(FileUtils.MIME_PDF)
    ) { target ->
        if (target != null) {
            val text = state.annotatedString
            busy = true
            scope.launch {
                try {
                    withContext(Dispatchers.IO) {
                        context.contentResolver.openOutputStream(target, "wt")!!.use { PdfExporter.export(text, it) }
                    }
                    snackbar.showSnackbar("PDF creat: ${FileUtils.displayName(context, target)}")
                } catch (e: Exception) {
                    snackbar.showSnackbar("Nu am putut crea PDF-ul: ${e.message ?: "eroare necunoscută"}")
                } finally {
                    busy = false
                }
            }
        }
    }

    fun save() {
        val target = saveUri
        if (target != null) writeDocx(target) else saveAsLauncher.launch(FileUtils.baseName(name) + ".docx")
    }

    BackHandler {
        if (dirty) showExitDialog = true else onClose()
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(name, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                navigationIcon = {
                    IconButton(onClick = { if (dirty) showExitDialog = true else onClose() }) {
                        Icon(Icons.Filled.ArrowBack, contentDescription = "Înapoi")
                    }
                },
                actions = {
                    IconButton(onClick = { save() }, enabled = !busy && !loading) {
                        Icon(Icons.Filled.Save, contentDescription = "Salvează")
                    }
                    Box {
                        IconButton(onClick = { menuOpen = true }) {
                            Icon(Icons.Filled.MoreVert, contentDescription = "Mai multe")
                        }
                        DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                            DropdownMenuItem(
                                text = { Text("Salvează ca…") },
                                onClick = {
                                    menuOpen = false
                                    saveAsLauncher.launch(FileUtils.baseName(name) + ".docx")
                                },
                            )
                            DropdownMenuItem(
                                text = { Text("Exportă ca PDF") },
                                onClick = {
                                    menuOpen = false
                                    exportPdfLauncher.launch(FileUtils.baseName(name) + ".pdf")
                                },
                            )
                        }
                    }
                },
            )
        },
        snackbarHost = { SnackbarHost(snackbar) },
    ) { padding ->
        Column(
            Modifier
                .fillMaxSize()
                .padding(padding)
                .imePadding()
        ) {
            FormatToolbar(state)
            HorizontalDivider()
            Box(
                Modifier
                    .fillMaxSize()
                    .background(MaterialTheme.colorScheme.surfaceVariant)
                    .padding(8.dp)
            ) {
                // „Foaia” albă pe care scrii
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = Color.White,
                    shadowElevation = 2.dp,
                ) {
                    if (loading) {
                        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                            CircularProgressIndicator()
                        }
                    } else {
                        BasicRichTextEditor(
                            state = state,
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(horizontal = 20.dp, vertical = 24.dp),
                            textStyle = TextStyle(color = Color.Black, fontSize = NORMAL_SIZE.sp),
                        )
                    }
                }
                if (busy) CircularProgressIndicator(Modifier.align(Alignment.Center))
            }
        }
    }

    if (showExitDialog) {
        AlertDialog(
            onDismissRequest = { showExitDialog = false },
            title = { Text("Modificări nesalvate") },
            text = { Text("Vrei să salvezi documentul înainte să ieși?") },
            confirmButton = {
                TextButton(onClick = {
                    showExitDialog = false
                    closeAfterSave = true
                    save()
                }) { Text("Salvează") }
            },
            dismissButton = {
                Row {
                    TextButton(onClick = { showExitDialog = false }) { Text("Anulează") }
                    TextButton(onClick = {
                        showExitDialog = false
                        onClose()
                    }) { Text("Ieși fără salvare") }
                }
            },
        )
    }
}

/** Bara cu butoane de formatare, ca în Word. */
@Composable
private fun FormatToolbar(state: RichTextState) {
    val span = state.currentSpanStyle
    val paragraph = state.currentParagraphStyle

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState())
            .padding(horizontal = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        // Stil paragraf: Normal / Titluri
        MenuButton(Icons.Filled.Title, "Stil") { close ->
            listOf(
                Triple("Normal", NORMAL_SIZE, FontWeight.Normal),
                Triple("Titlu 1", 28, FontWeight.Bold),
                Triple("Titlu 2", 22, FontWeight.Bold),
                Triple("Titlu 3", 18, FontWeight.Bold),
            ).forEach { (label, size, weight) ->
                DropdownMenuItem(
                    text = { Text(label, fontSize = size.sp, fontWeight = weight) },
                    onClick = {
                        state.addSpanStyle(SpanStyle(fontSize = size.sp, fontWeight = weight))
                        close()
                    },
                )
            }
        }

        // Mărime font
        val currentSize = if (span.fontSize == TextUnit.Unspecified) NORMAL_SIZE else span.fontSize.value.toInt()
        Box {
            var open by remember { mutableStateOf(false) }
            TextButton(onClick = { open = true }) { Text("$currentSize") }
            DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
                FontSizes.forEach { size ->
                    DropdownMenuItem(
                        text = { Text("$size") },
                        onClick = {
                            state.addSpanStyle(SpanStyle(fontSize = size.sp))
                            open = false
                        },
                    )
                }
            }
        }

        Toggle(Icons.Filled.FormatBold, "Îngroșat", span.fontWeight == FontWeight.Bold) {
            state.toggleSpanStyle(SpanStyle(fontWeight = FontWeight.Bold))
        }
        Toggle(Icons.Filled.FormatItalic, "Cursiv", span.fontStyle == FontStyle.Italic) {
            state.toggleSpanStyle(SpanStyle(fontStyle = FontStyle.Italic))
        }
        Toggle(
            Icons.Filled.FormatUnderlined, "Subliniat",
            span.textDecoration?.contains(TextDecoration.Underline) == true,
        ) {
            state.toggleSpanStyle(SpanStyle(textDecoration = TextDecoration.Underline))
        }
        Toggle(
            Icons.Filled.FormatStrikethrough, "Tăiat",
            span.textDecoration?.contains(TextDecoration.LineThrough) == true,
        ) {
            state.toggleSpanStyle(SpanStyle(textDecoration = TextDecoration.LineThrough))
        }

        MenuButton(Icons.Filled.FormatColorText, "Culoare text") { close ->
            TextColors.forEach { (label, color) ->
                DropdownMenuItem(
                    text = { Text(label) },
                    leadingIcon = { ColorDot(color) },
                    onClick = {
                        state.addSpanStyle(SpanStyle(color = color))
                        close()
                    },
                )
            }
        }
        MenuButton(Icons.Filled.FormatColorFill, "Evidențiere") { close ->
            HighlightColors.forEach { (label, color) ->
                DropdownMenuItem(
                    text = { Text(label) },
                    leadingIcon = { ColorDot(color) },
                    onClick = {
                        state.addSpanStyle(SpanStyle(background = color))
                        // Editorul ascunde culoarea de fundal cât timp textul e selectat,
                        // așa că deselectăm textul ca să se vadă imediat rezultatul.
                        state.selection = TextRange(state.selection.max)
                        close()
                    },
                )
            }
        }

        Spacer(Modifier.width(4.dp))

        Toggle(Icons.Filled.FormatAlignLeft, "Aliniere stânga", paragraph.textAlign == TextAlign.Left || paragraph.textAlign == TextAlign.Start) {
            state.addParagraphStyle(ParagraphStyle(textAlign = TextAlign.Left))
        }
        Toggle(Icons.Filled.FormatAlignCenter, "Centrat", paragraph.textAlign == TextAlign.Center) {
            state.addParagraphStyle(ParagraphStyle(textAlign = TextAlign.Center))
        }
        Toggle(Icons.Filled.FormatAlignRight, "Aliniere dreapta", paragraph.textAlign == TextAlign.Right || paragraph.textAlign == TextAlign.End) {
            state.addParagraphStyle(ParagraphStyle(textAlign = TextAlign.Right))
        }
        Toggle(Icons.Filled.FormatAlignJustify, "Aliniere stânga-dreapta", paragraph.textAlign == TextAlign.Justify) {
            state.addParagraphStyle(ParagraphStyle(textAlign = TextAlign.Justify))
        }

        Toggle(Icons.Filled.FormatListBulleted, "Listă cu buline", state.isUnorderedList) {
            state.toggleUnorderedList()
        }
        Toggle(Icons.Filled.FormatListNumbered, "Listă numerotată", state.isOrderedList) {
            state.toggleOrderedList()
        }
    }
}

@Composable
private fun Toggle(icon: ImageVector, description: String, checked: Boolean, onClick: () -> Unit) {
    IconToggleButton(checked = checked, onCheckedChange = { onClick() }) {
        Icon(icon, contentDescription = description)
    }
}

@Composable
private fun MenuButton(
    icon: ImageVector,
    description: String,
    items: @Composable (close: () -> Unit) -> Unit,
) {
    Box {
        var open by remember { mutableStateOf(false) }
        IconButton(onClick = { open = true }) { Icon(icon, contentDescription = description) }
        DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
            items { open = false }
        }
    }
}

@Composable
private fun ColorDot(color: Color) {
    Box(
        Modifier
            .size(20.dp)
            .background(if (color == Color.Transparent) Color.White else color, CircleShape)
            .border(1.dp, Color.Gray, CircleShape)
    )
}
