package com.editordocs.app.ui

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import com.editordocs.app.NoBackupException
import com.editordocs.app.i18n.S

/** De ce n-a mers o scriere și ce s-a întâmplat cu fișierul: rămâne pe ecran destul cât să-l citești, sau până îl închizi. */
suspend fun SnackbarHostState.showFailure(text: String) = showSnackbar(text, withDismissAction = true, duration = SnackbarDuration.Long)

/** Ne-am oprit înainte să scriem peste un fișier, pentru că versiunea lui de acum nu se poate păstra: omul hotărăște. */
@Composable
fun NoBackupDialog(why: NoBackupException, onSaveAs: () -> Unit, onAnyway: () -> Unit, onCancel: () -> Unit) {
    AlertDialog(
        onDismissRequest = onCancel,
        title = { Text(S.backups.cannotKeepTitle) },
        text = { Text(S.backups.cannotKeepText(why.name, why.noSpace), Modifier.verticalScroll(rememberScrollState())) },
        confirmButton = {
            Column(horizontalAlignment = Alignment.End) {
                TextButton(onClick = onSaveAs) { Text(S.editor.saveAs) }
                TextButton(onClick = onAnyway) { Text(S.backups.saveAnyway) }
                TextButton(onClick = onCancel) { Text(S.common.discard) }
            }
        },
    )
}
