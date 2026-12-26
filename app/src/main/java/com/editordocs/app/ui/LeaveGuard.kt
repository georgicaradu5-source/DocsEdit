package com.editordocs.app.ui

import android.net.Uri
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import com.editordocs.app.i18n.S

/** Alt fișier vrea locul celui deschis: care e, cum îl cheamă și cum se trece la el. */
class NextFile(val uri: Uri, val name: String, val open: () -> Unit)

/** Ecranul cu modificări nesalvate întreabă înainte ca alt fișier (primit din altă aplicație) să-i ia locul. */
class LeaveGuard {
    private var holder: Holder? = null

    private class Holder(val uri: () -> Uri?, val unsaved: () -> Boolean, val ask: (NextFile) -> Unit)

    val unsaved get() = holder?.unsaved?.invoke() == true

    /** Trece la [next]: imediat, dacă nu e nimic de pierdut, altfel după ce răspunde omul. Fișierul deja deschis rămâne cum e. */
    fun leaveFor(next: NextFile) {
        val h = holder
        when {
            h == null -> next.open()
            h.uri() == next.uri -> {}
            h.unsaved() -> h.ask(next)
            else -> next.open()
        }
    }

    /** Pus în ecranele în care se poate pierde ceva; [uri] = fișierul deschis acum în ele. */
    @Composable
    fun Hold(uri: () -> Uri?, unsaved: () -> Boolean, ask: (NextFile) -> Unit) {
        val file by rememberUpdatedState(uri)
        val isUnsaved by rememberUpdatedState(unsaved)
        val onAsk by rememberUpdatedState(ask)
        DisposableEffect(this) {
            val mine = Holder({ file() }, { isUnsaved() }, { onAsk(it) })
            holder = mine
            onDispose { if (holder === mine) holder = null }
        }
    }
}

/** „A” are modificări nesalvate, iar „B” așteaptă să fie deschis. */
@Composable
fun NextFileDialog(current: String, next: NextFile, onSave: () -> Unit, onDontSave: () -> Unit, onStay: () -> Unit) {
    AlertDialog(
        onDismissRequest = onStay,
        title = { Text(S.common.unsavedTitle) },
        text = { Text(S.common.nextFileText(current, next.name), Modifier.verticalScroll(rememberScrollState())) },
        confirmButton = {
            Column(horizontalAlignment = Alignment.End) {
                TextButton(onClick = onSave) { Text(S.common.save) }
                TextButton(onClick = onDontSave) { Text(S.common.dontSave) }
                TextButton(onClick = onStay) { Text(S.common.stayHere) }
            }
        },
    )
}
