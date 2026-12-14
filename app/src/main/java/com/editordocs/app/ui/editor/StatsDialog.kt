package com.editordocs.app.ui.editor

import com.editordocs.app.i18n.S
import com.editordocs.app.i18n.I18n
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.editordocs.app.core.Statistics
import com.editordocs.app.pdf.DocPdfExporter
import com.editordocs.app.pdf.DocSnapshot
import com.editordocs.app.ui.Tip
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.text.NumberFormat

/** Câte caractere (cu spații) are o „pagină standard” (normă folosită la traduceri și lucrări). */
private const val STANDARD_PAGE = 1800

/** Fereastra „Statistici”: pagini, cuvinte, caractere, paragrafe, note, tabele, imagini. */
@Composable
fun StatsDialog(controller: EditorController, onDismiss: () -> Unit) {
    val context = LocalContext.current
    val doc = controller.doc
    var withNotes by rememberSaveable { mutableStateOf(true) }
    val stats = remember { Statistics.of(doc) }
    // Numărul de pagini cere așezarea în pagini: o facem în fundal.
    var pages by remember { mutableStateOf<Int?>(null) }
    LaunchedEffect(Unit) {
        val snap = DocSnapshot.of(doc)
        pages = try {
            withContext(Dispatchers.Default) { DocPdfExporter.paginate(context, snap).pageLabels.size }
        } catch (e: Throwable) {
            if (e is kotlinx.coroutines.CancellationException) throw e
            -1
        }
    }
    val t = if (withNotes) stats.body + stats.notes else stats.body
    val nf = NumberFormat.getIntegerInstance(I18n.locale)
    val standard = String.format(I18n.locale, "%.1f", t.chars / STANDARD_PAGE.toFloat())

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(S.stats.title) },
        text = {
            Column {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Text(S.stats.pages, Modifier.weight(1f))
                    when (val p = pages) {
                        null -> CircularProgressIndicator(Modifier.size(16.dp), strokeWidth = 2.dp)
                        -1 -> Text("—")
                        else -> Text(nf.format(p), fontWeight = FontWeight.SemiBold)
                    }
                }
                Line(S.stats.words, nf.format(t.words))
                Line(S.stats.charsWithSpaces, nf.format(t.chars))
                Line(S.stats.charsNoSpaces, nf.format(t.charsNoSpaces))
                Line(S.stats.paragraphs, nf.format(t.paragraphs))
                Tip(S.stats.standardPageTip) {
                    Line(S.stats.standardPages, standard)
                }
                HorizontalDivider(Modifier.padding(vertical = 8.dp))
                Line(S.stats.footnotes, nf.format(stats.footnoteCount))
                Line(S.stats.wordsInNotes, nf.format(stats.notes.words))
                Line(S.stats.tables, nf.format(stats.tableCount))
                Line(S.stats.images, nf.format(stats.imageCount))
                HorizontalDivider(Modifier.padding(vertical = 8.dp))
                Row(
                    Modifier
                        .fillMaxWidth()
                        .clickable { withNotes = !withNotes },
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(S.stats.includeFootnotes, Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
                    Spacer(Modifier.width(8.dp))
                    Switch(checked = withNotes, onCheckedChange = { withNotes = it })
                }
                Text(
                    S.stats.note,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = 8.dp),
                )
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text(S.common.close) } },
    )
}

@Composable
private fun Line(label: String, value: String) {
    Row(
        Modifier
            .fillMaxWidth()
            .padding(vertical = 3.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(label, Modifier.weight(1f))
        Text(value, fontWeight = FontWeight.SemiBold)
    }
}
