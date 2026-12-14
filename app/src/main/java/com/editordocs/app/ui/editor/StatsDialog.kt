package com.editordocs.app.ui.editor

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
import java.util.Locale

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
    val nf = remember { NumberFormat.getIntegerInstance(Locale("ro", "RO")) }
    val standard = remember(t.chars) { String.format(Locale("ro", "RO"), "%.1f", t.chars / STANDARD_PAGE.toFloat()) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Statistici") },
        text = {
            Column {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Text("Pagini", Modifier.weight(1f))
                    when (val p = pages) {
                        null -> CircularProgressIndicator(Modifier.size(16.dp), strokeWidth = 2.dp)
                        -1 -> Text("—")
                        else -> Text(nf.format(p), fontWeight = FontWeight.SemiBold)
                    }
                }
                Line("Cuvinte", nf.format(t.words))
                Line("Caractere (cu spații)", nf.format(t.chars))
                Line("Caractere (fără spații)", nf.format(t.charsNoSpaces))
                Line("Paragrafe", nf.format(t.paragraphs))
                Tip("Pagină standard") {
                    Line("Pagini standard (1.800 caractere)", standard)
                }
                HorizontalDivider(Modifier.padding(vertical = 8.dp))
                Line("Note de subsol", nf.format(stats.footnoteCount))
                Line("Cuvinte în note", nf.format(stats.notes.words))
                Line("Tabele", nf.format(stats.tableCount))
                Line("Imagini", nf.format(stats.imageCount))
                HorizontalDivider(Modifier.padding(vertical = 8.dp))
                Row(
                    Modifier
                        .fillMaxWidth()
                        .clickable { withNotes = !withNotes },
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text("Include notele de subsol", Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
                    Spacer(Modifier.width(8.dp))
                    Switch(checked = withNotes, onCheckedChange = { withNotes = it })
                }
                Text(
                    "Numărate ca în Word. Numărul de pagini e cel din aplicație și poate diferi puțin de Word.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = 8.dp),
                )
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Închide") } },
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
