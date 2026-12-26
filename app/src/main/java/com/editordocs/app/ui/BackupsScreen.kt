package com.editordocs.app.ui

import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.OpenInNew
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.DeleteSweep
import androidx.compose.material.icons.outlined.Folder
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.Restore
import androidx.compose.material.icons.outlined.SaveAs
import androidx.compose.material.icons.outlined.Shield
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.editordocs.app.Backups
import com.editordocs.app.BackupSort
import com.editordocs.app.ListOrder
import com.editordocs.app.FileLocation
import com.editordocs.app.FileUtils
import com.editordocs.app.NoBackupException
import com.editordocs.app.SafeSave
import com.editordocs.app.Storage
import com.editordocs.app.core.FileSize
import com.editordocs.app.i18n.I18n
import com.editordocs.app.i18n.S
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Date

/** Copia [info] n-a fost scrisă în [target], pentru că ce e acolo nu se poate păstra. [restoring]: se restaura, nu se salva ca fișier nou. */
private class StoppedCopy(val info: Backups.Info, val target: Uri, val why: NoBackupException, val restoring: Boolean)

/**
 * Copiile de siguranță (Word și PDF) făcute înainte de fiecare suprascriere, grupate pe documente.
 * Fiecare copie se poate deschide, salva ca fișier nou, restaura peste original sau șterge.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BackupsScreen(onBack: () -> Unit, onOpenCopy: (copy: Backups.Info, name: String) -> Unit) {
    BackHandler { onBack() }
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val snackbar = remember { SnackbarHostState() }

    var reload by remember { mutableIntStateOf(0) }
    var backups by remember { mutableStateOf<List<Backups.Info>?>(null) }
    LaunchedEffect(reload) {
        backups = withContext(Dispatchers.IO) { Backups.list(context) }
    }

    var busy by remember { mutableStateOf(false) }
    var toRestore by remember { mutableStateOf<Backups.Info?>(null) }
    var toDelete by remember { mutableStateOf<Backups.Info?>(null) }
    var askDeleteAll by remember { mutableStateOf(false) }
    var toSave by remember { mutableStateOf<Backups.Info?>(null) }

    var stopped by remember { mutableStateOf<StoppedCopy?>(null) }

    /** [anyway], aici și la restaurare: ai ales să scriem și dacă nu se poate păstra ce e acum în fișier. */
    fun saveCopy(info: Backups.Info, target: Uri, anyway: Boolean = false) {
        snackbar.currentSnackbarData?.dismiss()
        busy = true
        scope.launch {
            try {
                withContext(Dispatchers.IO) {
                    Backups.using(info.file) { SafeSave.overwrite(context, info.file, target, FileUtils.displayName(context, target), anyway = anyway) }
                }
                snackbar.showSnackbar(S.backups.saved(FileUtils.displayName(context, target)))
            } catch (e: NoBackupException) {
                stopped = StoppedCopy(info, target, e, restoring = false)
            } catch (e: Throwable) {
                scope.launch { snackbar.showFailure(S.backups.saveFailed(FileUtils.friendlyError(e))) }
            } finally {
                busy = false
            }
        }
    }

    fun chosen(target: Uri?) {
        val info = toSave
        toSave = null
        if (target != null && info != null) saveCopy(info, target)
    }
    val saveDocxLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument(FileUtils.MIME_DOCX), ::chosen)
    val savePdfLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument(FileUtils.MIME_PDF), ::chosen)

    /** Numele propus pentru o copie deschisă sau salvată ca fișier nou. */
    fun nameOf(info: Backups.Info) =
        S.backups.copyBaseName(FileUtils.baseName(info.name), shortTime(info.time)) + (if (info.isPdf) ".pdf" else ".docx")

    fun saveAs(info: Backups.Info) {
        toSave = info
        (if (info.isPdf) savePdfLauncher else saveDocxLauncher).launch(nameOf(info))
    }

    fun restore(info: Backups.Info, anyway: Boolean = false) {
        val uri = info.uri ?: return
        snackbar.currentSnackbarData?.dismiss()
        busy = true
        scope.launch {
            try {
                withContext(Dispatchers.IO) {
                    // Versiunea de acum a documentului devine și ea o copie, ca restaurarea să poată fi anulată.
                    // Dacă lista e plină, ea n-are voie s-o scoată tocmai pe cea pe care o restaurăm.
                    Backups.using(info.file) { SafeSave.overwrite(context, info.file, uri, info.name, anyway = anyway) }
                }
                snackbar.showSnackbar(S.backups.restored(info.name))
            } catch (e: NoBackupException) {
                stopped = StoppedCopy(info, uri, e, restoring = true)
            } catch (e: Throwable) {
                val access = !Storage.isFull(e) && (e is SecurityException || e is java.io.FileNotFoundException)
                scope.launch { snackbar.showFailure(if (access) S.backups.restoreNoAccess else S.backups.restoreFailed(FileUtils.friendlyError(e))) }
            } finally {
                busy = false
                reload++
            }
        }
    }

    var sort by remember { mutableStateOf(ListOrder.backupSort(context)) }

    val rowFor: @Composable (Backups.Info, Boolean) -> Unit = { info, showName ->
        BackupRow(
            info,
            showName = showName,
            enabled = !busy,
            onOpen = { onOpenCopy(info, nameOf(info)) },
            onRestore = { toRestore = info },
            onSaveAs = { saveAs(info) },
            onDelete = { toDelete = info },
        )
    }

    Scaffold(
        snackbarHost = { SnackbarHost(snackbar) },
        topBar = {
            TopAppBar(
                title = { Text(S.backups.title, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                navigationIcon = {
                    Tip(S.common.backTip) {
                        IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = S.common.back) }
                    }
                },
                actions = {
                    if (!backups.isNullOrEmpty()) {
                        Tip(S.backups.deleteAllTip) {
                            IconButton(onClick = { askDeleteAll = true }, enabled = !busy) {
                                Icon(Icons.Outlined.DeleteSweep, contentDescription = S.backups.deleteAll)
                            }
                        }
                    }
                },
            )
        },
    ) { padding ->
        val list = backups
        LazyColumn(
            Modifier
                .fillMaxSize()
                .padding(padding),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
        ) {
            item {
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
                    modifier = Modifier.fillMaxWidth().padding(bottom = 12.dp),
                ) {
                    Row(Modifier.padding(16.dp), verticalAlignment = Alignment.Top) {
                        Icon(Icons.Outlined.Shield, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        Spacer(Modifier.width(12.dp))
                        Text(S.backups.intro, style = MaterialTheme.typography.bodyMedium)
                    }
                }
            }
            if (busy) {
                item {
                    Box(Modifier.fillMaxWidth().padding(8.dp), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator(Modifier.size(28.dp))
                    }
                }
            }
            when {
                list == null -> item {
                    Box(Modifier.fillMaxWidth().padding(24.dp), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
                }
                list.isEmpty() -> item {
                    Text(
                        S.backups.empty,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(vertical = 16.dp),
                    )
                }
                else -> {
                    // Butonul de sortare apare mereu când există copii (nu doar de la două),
                    // la stânga, sub explicație, ca în Recente: să se vadă și să nu fie confundat cu „Șterge tot”.
                    run {
                        item(key = "sort") {
                            Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.CenterStart) {
                                SortButton(
                                    tip = S.backups.sortTip,
                                    current = sort,
                                    options = BackupSort.entries,
                                    label = {
                                        when (it) {
                                            BackupSort.DOCUMENT -> S.backups.sortByDocument
                                            BackupSort.NEWEST -> S.backups.sortNewest
                                            BackupSort.OLDEST -> S.backups.sortOldest
                                            BackupSort.LARGEST -> S.backups.sortLargest
                                        }
                                    },
                                    onSelect = {
                                        sort = it
                                        ListOrder.setBackupSort(context, it)
                                    },
                                    contentPadding = PaddingValues(start = 0.dp, end = 8.dp),
                                )
                            }
                        }
                    }
                    if (sort == BackupSort.DOCUMENT) {
                        // Grupăm pe documente; grupurile apar în ordinea celei mai noi copii.
                        val groups = list.groupBy { it.group }.values.toList()
                        for (group in groups) {
                            val first = group.first()
                            item(key = "g:" + first.group) { GroupHeader(first, group.size) }
                            items(group, key = { it.file.path }) { info -> rowFor(info, false) }
                        }
                    } else {
                        // O singură listă; fiecare rând spune și al cărui document e copia.
                        val sorted = when (sort) {
                            BackupSort.OLDEST -> list.sortedBy { it.time }
                            BackupSort.LARGEST -> list.sortedWith(compareByDescending<Backups.Info> { it.size }.thenByDescending { it.time })
                            else -> list.sortedByDescending { it.time }
                        }
                        items(sorted, key = { it.file.path }) { info -> rowFor(info, true) }
                    }
                }
            }
        }
    }

    toRestore?.let { info ->
        AlertDialog(
            onDismissRequest = { toRestore = null },
            icon = { Icon(Icons.Outlined.Restore, contentDescription = null) },
            title = { Text(S.backups.restoreTitle) },
            text = { Text(S.backups.restoreText(info.name, fullTime(info.time))) },
            confirmButton = {
                TextButton(onClick = {
                    toRestore = null
                    restore(info)
                }) { Text(S.backups.restore) }
            },
            dismissButton = { TextButton(onClick = { toRestore = null }) { Text(S.common.cancel) } },
        )
    }
    stopped?.let { s ->
        NoBackupDialog(
            s.why,
            onSaveAs = {
                stopped = null
                saveAs(s.info)
            },
            onAnyway = {
                stopped = null
                if (s.restoring) restore(s.info, anyway = true) else saveCopy(s.info, s.target, anyway = true)
            },
            onCancel = { stopped = null },
        )
    }
    toDelete?.let { info ->
        AlertDialog(
            onDismissRequest = { toDelete = null },
            title = { Text(S.backups.deleteTitle) },
            text = { Text(S.backups.deleteText(fullTime(info.time))) },
            confirmButton = {
                TextButton(onClick = {
                    toDelete = null
                    Backups.delete(info)
                    reload++
                }) { Text(S.common.delete, color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = { TextButton(onClick = { toDelete = null }) { Text(S.common.cancel) } },
        )
    }
    if (askDeleteAll) {
        AlertDialog(
            onDismissRequest = { askDeleteAll = false },
            title = { Text(S.backups.deleteAllTitle) },
            text = { Text(S.backups.deleteAllText) },
            confirmButton = {
                TextButton(onClick = {
                    askDeleteAll = false
                    backups.orEmpty().forEach(Backups::delete)
                    reload++
                }) { Text(S.backups.deleteAll, color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = { TextButton(onClick = { askDeleteAll = false }) { Text(S.common.cancel) } },
        )
    }
}

@Composable
private fun GroupHeader(info: Backups.Info, count: Int) {
    Column(Modifier.fillMaxWidth().padding(top = 16.dp, bottom = 4.dp)) {
        Text(
            info.name,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.SemiBold,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(top = 2.dp)) {
            if (info.location.isNotEmpty()) {
                Icon(
                    Icons.Outlined.Folder,
                    contentDescription = S.home.location,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(13.dp),
                )
                Spacer(Modifier.width(4.dp))
                Text(
                    FileLocation.localize(info.location) + " · ",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false),
                )
            }
            Text(S.backups.count(count), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        if (info.uri == null) {
            Text(
                S.backups.oldCopyNoOriginal,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = 2.dp),
            )
        }
        HorizontalDivider(Modifier.padding(top = 8.dp))
    }
}

@Composable
private fun BackupRow(
    info: Backups.Info,
    showName: Boolean,
    enabled: Boolean,
    onOpen: () -> Unit,
    onRestore: () -> Unit,
    onSaveAs: () -> Unit,
    onDelete: () -> Unit,
) {
    Row(
        Modifier
            .fillMaxWidth()
            .clickable(enabled = enabled, onClick = onOpen)
            .padding(vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            Modifier
                .size(40.dp)
                .background(if (info.isPdf) PdfRed else WordBlue, RoundedCornerShape(10.dp)),
            contentAlignment = Alignment.Center,
        ) {
            Icon(Icons.Outlined.History, contentDescription = if (info.isPdf) "PDF" else "Word", tint = Color.White)
        }
        Spacer(Modifier.width(14.dp))
        Column(Modifier.weight(1f)) {
            if (showName) {
                FileName(info.name)
                Text(
                    fullTime(info.time) + " · " + FileSize.text(info.size, I18n.locale),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            } else {
                Text(fullTime(info.time), style = MaterialTheme.typography.bodyLarge)
                Text(
                    FileSize.text(info.size, I18n.locale),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        Box {
            var menu by remember { mutableStateOf(false) }
            Tip(S.home.optionsTip) {
                IconButton(onClick = { menu = true }, enabled = enabled) {
                    Icon(Icons.Filled.MoreVert, contentDescription = S.home.options)
                }
            }
            DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                TipMenuItem(
                    text = { Text(S.backups.open) },
                    tip = S.backups.openTip,
                    leadingIcon = { Icon(Icons.AutoMirrored.Outlined.OpenInNew, contentDescription = null) },
                    onClick = { menu = false; onOpen() },
                )
                if (info.uri != null) {
                    TipMenuItem(
                        text = { Text(S.backups.restore) },
                        tip = S.backups.restoreTip,
                        leadingIcon = { Icon(Icons.Outlined.Restore, contentDescription = null) },
                        onClick = { menu = false; onRestore() },
                    )
                }
                TipMenuItem(
                    text = { Text(S.backups.saveAs) },
                    tip = S.backups.saveAsTip,
                    leadingIcon = { Icon(Icons.Outlined.SaveAs, contentDescription = null) },
                    onClick = { menu = false; onSaveAs() },
                )
                TipMenuItem(
                    text = { Text(S.common.delete) },
                    tip = S.backups.deleteTip,
                    leadingIcon = { Icon(Icons.Outlined.Delete, contentDescription = null) },
                    onClick = { menu = false; onDelete() },
                )
            }
        }
    }
}

/** „14 dec. 2026, 15:30:12” (cu secunde: două salvări pot fi în același minut). */
private fun fullTime(time: Long): String = SimpleDateFormat("d MMM yyyy, HH:mm:ss", I18n.locale).format(Date(time))

/** Pentru nume de fișier: „2026-12-14 15.30”. */
private fun shortTime(time: Long): String = SimpleDateFormat("yyyy-MM-dd HH.mm", I18n.locale).format(Date(time))

