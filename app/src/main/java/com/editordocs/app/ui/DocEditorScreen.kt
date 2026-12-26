package com.editordocs.app.ui

import com.editordocs.app.i18n.S
import android.net.Uri
import android.util.Log
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.exclude
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Redo
import androidx.compose.material.icons.automirrored.filled.Undo
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Save
import androidx.compose.material3.AlertDialog
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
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
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.activity.ComponentActivity
import androidx.activity.compose.LocalActivity
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import com.editordocs.app.DraftKeeper
import com.editordocs.app.DraftPace
import com.editordocs.app.Drafts
import com.editordocs.app.FileUtils
import com.editordocs.app.NoBackupException
import com.editordocs.app.SafeSave
import com.editordocs.app.ScreenFile
import com.editordocs.app.Storage
import com.editordocs.app.core.Toc
import com.editordocs.app.core.DocxDocument
import com.editordocs.app.core.FileLimitException
import com.editordocs.app.core.FileSniffer
import com.editordocs.app.core.FileSort
import com.editordocs.app.pdf.DocPages
import com.editordocs.app.pdf.DocPdfExporter
import com.editordocs.app.pdf.PictureCheck
import com.editordocs.app.ui.editor.CommentsSheet
import com.editordocs.app.ui.editor.DocumentView
import com.editordocs.app.ui.editor.EditorController
import com.editordocs.app.ui.editor.FormatToolbar
import com.editordocs.app.ui.editor.FindReplaceBar
import com.editordocs.app.ui.editor.StatsDialog
import kotlinx.coroutines.Job
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.concurrent.atomic.AtomicReference

private enum class SaveState { IDLE, SAVING, SAVED }

/** O scriere în [target] oprită pentru că nu se poate face copia de siguranță. [pdf] = PDF-ul gata făcut, dacă pe el îl scriam. */
private class Stopped(val target: Uri, val why: NoBackupException, val isSaveAs: Boolean = false, val pdf: ByteArray? = null)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DocEditorScreen(
    uri: Uri?,
    initialName: String,
    onClose: () -> Unit,
    guard: LeaveGuard,
    /** Ciorna din care continuăm (uri și initialName sunt ale documentului ei). */
    recover: Drafts.Info? = null,
    /** Deschidem o copie (ex. o copie de siguranță): „Salvează” cere mereu un loc nou. */
    asCopy: Boolean = false,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val snackbar = remember { SnackbarHostState() }
    // Mesajul cu „Anulează” are locul lui: nu așteaptă la coadă după celelalte mesaje.
    val noticeSnackbar = remember { SnackbarHostState() }
    // Avertismentul de la deschidere, cât e pe ecran sau la coadă.
    var openingWarning by remember { mutableStateOf<Job?>(null) }
    val listState = rememberLazyListState()

    var name by remember { mutableStateOf(initialName) }
    var controller by remember { mutableStateOf<EditorController?>(null) }
    var loadError by remember { mutableStateOf<String?>(null) }
    // Unde salvează „Salvează”: fișierul deschis (dacă telefonul ne lasă să scriem în el).
    var saveUri by remember { mutableStateOf(if (asCopy) null else uri) }
    // Am suprascris deja originalul? Atunci copia de la deschidere nu mai e versiunea de pe disc.
    var savedOverOriginal by remember { mutableStateOf(false) }
    var saveState by remember { mutableStateOf(SaveState.IDLE) }
    /** Fișierul ales la „Salvează ca…” cât se scria altă salvare. */
    var saveAsNext by remember { mutableStateOf<Uri?>(null) }
    /** Scrierea oprită pentru că nu se poate face copia de siguranță; întrebăm ce facem. */
    var stopped by remember { mutableStateOf<Stopped?>(null) }
    /** Câte salvări s-au terminat, reușite sau nu. */
    var savesEnded by remember { mutableIntStateOf(0) }
    /** Câte salvări au reușit de la deschidere. */
    var savedTimes by remember { mutableIntStateOf(0) }
    var exporting by remember { mutableStateOf(false) }
    var tocBusy by remember { mutableStateOf(false) }
    var tocResult by remember { mutableStateOf<TocResult?>(null) }
    var showExitDialog by remember { mutableStateOf(false) }
    /** Ce urmează după o salvare cerută la plecare: ieșirea sau alt fișier (null = rămânem). */
    var afterSave by remember { mutableStateOf<(() -> Unit)?>(null) }
    /** Alt fișier cere locul acestuia; întrebăm ce facem cu modificările. */
    var nextFile by remember { mutableStateOf<NextFile?>(null) }
    var menuOpen by remember { mutableStateOf(false) }
    var searchOpen by remember { mutableStateOf(false) }
    var statsOpen by remember { mutableStateOf(false) }
    var detailsOpen by remember { mutableStateOf(false) }
    // Înainte de fiecare suprascriere a fișierului original întrebăm, dacă nu ai cerut altfel.
    var overwriteConfirmed by remember { mutableStateOf(false) }
    var dontAskAgain by remember { mutableStateOf(false) }
    var askOverwrite by remember { mutableStateOf(false) }

    // Fișierul original copiat în aplicație (pentru copia de siguranță).
    val original = remember { ScreenFile(Storage.temp(context.cacheDir, "original", "docx")) }
    val originalCopy = original.file
    DisposableEffect(Unit) { onDispose { original.release() } }

    // Ciorna acestui document; o continuăm pe cea recuperată.
    val draft = remember { DraftKeeper(context, recover?.key ?: Drafts.newKey()) }
    /** Ce e deja în ciornă: revizia documentului și fișierul de care ține. */
    val drafted = remember { AtomicReference<Pair<Int, Uri?>?>(null) }

    LaunchedEffect(uri) {
        // Avem fișierul întreg în aplicație? Atunci, dacă nu se deschide, putem spune ce e de fapt.
        var copied = false
        try {
            val doc = withContext(Dispatchers.IO) {
                if (recover != null) {
                    // Recuperare: deschidem ciorna. Originalul îl copiem doar pentru copia de siguranță.
                    originalCopy.delete()
                    if (uri != null) {
                        try {
                            FileUtils.openIn(context, uri).use { input -> FileUtils.copyLimited(input, originalCopy) }
                        } catch (_: Exception) {
                            originalCopy.delete()
                        }
                    }
                    val opened = Storage.temp(context.cacheDir, "ciorna", "docx")
                    try {
                        Drafts.file(context, recover.key).copyTo(opened)
                        DocxDocument.open(opened, FileUtils.docxLimits()).also { it.savedRevision = -1 }
                    } finally {
                        opened.delete()
                    }
                } else if (uri == null) {
                    DocxDocument.createNew()
                } else {
                    FileUtils.openIn(context, uri).use { input -> FileUtils.copyLimited(input, originalCopy) }
                    copied = true
                    DocxDocument.open(originalCopy, FileUtils.docxLimits())
                }.also { it.comments } // citite aici, în fundal
            }
            // Ciorna recuperată are deja tot: fără asta, un document care închide aplicația ar lăsa câte o ciornă la fiecare încercare.
            if (recover != null) drafted.set(doc.revision to saveUri)
            controller = EditorController(doc, scope)
            if (recover != null) snackbar.showSnackbar(S.editor.draftRecovered)
            // Spunem din capul locului ce are documentul și nu se vede aici.
            val hidden = withContext(Dispatchers.Default) { doc.commentCount() to doc.hasTrackedChanges() }
            val readable = doc.comments.isNotEmpty()
            val warning = listOfNotNull(
                hidden.first.takeIf { it > 0 }?.let { if (readable) S.editor.hasComments(it) else S.editor.hasLostComments(it) },
                S.editor.hasTrackedChanges.takeIf { hidden.second },
            ).joinToString(" ")
            if (warning.isNotEmpty()) openingWarning = scope.launch {
                snackbar.showSnackbar(warning, withDismissAction = true, duration = SnackbarDuration.Long)
            }
        } catch (e: Throwable) {
            if (e is kotlinx.coroutines.CancellationException) throw e
            val sort = if (copied && e !is FileLimitException && e !is OutOfMemoryError) withContext(Dispatchers.IO) { FileSniffer.of(originalCopy) } else FileSort.DOCX
            loadError = if (sort == FileSort.DOCX) S.editor.openFailed(FileUtils.friendlyError(e)) else S.errors.special(sort)
        }
    }

    val c = controller
    // Citim revizia ca titlul („nesalvat”) să se actualizeze.
    val unsaved = c != null && c.revision >= 0 && c.hasUnsavedChanges

    // O ștergere a lăsat un comentariu fără text sau a luat cu ea un câmp: o spunem o dată, cu „Anulează”.
    val notice = c?.notice
    LaunchedEffect(notice) {
        if (c == null || notice == null) return@LaunchedEffect
        openingWarning?.cancel() // îi face loc
        val answer = noticeSnackbar.showSnackbar(
            listOfNotNull(
                notice.commentsWithoutText.takeIf { it > 0 }?.let { S.editor.commentLostText(it) },
                notice.fieldsRemoved.takeIf { it > 0 }?.let { S.editor.fieldRemoved(it) },
            ).joinToString(" "),
            actionLabel = S.common.undo,
            duration = SnackbarDuration.Long,
        )
        if (answer == SnackbarResult.ActionPerformed) c.undoNotice(notice)
        if (c.notice === notice) c.notice = null
    }

    var writingDraft by remember { mutableStateOf<Job?>(null) }
    val draftPace = remember { DraftPace() }

    /** Scrie ciorna, dacă ai modificări care nu sunt încă în ea (atunci întoarce true). Se termină și dacă între timp pleci din aplicație. */
    fun writeDraft(): Boolean {
        val ctl = controller ?: return false
        if (!ctl.hasUnsavedChanges) return false
        val start = System.nanoTime()
        ctl.commitForDraft()
        val target = saveUri
        if (drafted.get() == ctl.doc.revision to target) return false
        val job = ctl.doc.prepareSave()
        val number = draft.next()
        val n = name
        val content = job.revision to target
        drafted.set(content)
        val prepared = System.nanoTime()
        writingDraft = Drafts.background.launch {
            try {
                val bytes = draft.write(number, job, target, n)
                draftPace.wrote((prepared - start) / 1_000_000, bytes)
                // Doar cifre, pentru măsurători (tools/emulator): nimic din document.
                Log.i("Documente", "ciornă: ecran ${(prepared - start) / 1_000_000} ms, scriere ${(System.nanoTime() - prepared) / 1_000_000} ms, ${bytes / 1024} KB")
            } catch (_: Exception) {
                drafted.compareAndSet(content, null) // mai încercăm la următoarea
            }
        }
        return true
    }

    // Dacă aplicația se închide din eroare, mai încercăm o dată să păstrăm ce n-a apucat să intre în ciornă.
    DisposableEffect(Unit) {
        val rescue = fun() {
            val ctl = controller ?: return
            runCatching { ctl.commitForDraft() } // poate chiar editorul a dat eroarea; atunci rămâne ce are documentul
            if (!ctl.hasUnsavedChanges) return
            val good = drafted.get() == ctl.doc.revision to saveUri && writingDraft?.isActive != true
            if (!good) draft.rescue(ctl.doc.prepareSave(), saveUri, name)
        }
        Drafts.rescue = rescue
        onDispose { if (Drafts.rescue === rescue) Drafts.rescue = null }
    }

    // Ciorna se scrie din când în când ([DraftPace]), și dacă scrii fără pauză...
    LaunchedEffect(c) {
        if (c == null) return@LaunchedEffect
        var since = 0L // de la ultima ciornă
        while (true) {
            delay(DraftPace.SHORTEST)
            since += DraftPace.SHORTEST
            if (since >= draftPace.pause && writingDraft?.isActive != true && writeDraft()) since = 0
        }
    }
    // ...și imediat ce aplicația nu se mai vede: de atunci telefonul o poate închide oricând.
    val lifecycle = (LocalActivity.current as? ComponentActivity)?.lifecycle
    DisposableEffect(lifecycle) {
        val observer = LifecycleEventObserver { _, event -> if (event == Lifecycle.Event.ON_STOP) writeDraft() }
        lifecycle?.addObserver(observer)
        onDispose { lifecycle?.removeObserver(observer) }
    }

    /**
     * Plecarea din editor, spre ecranul principal sau spre alt fișier; ciorna nu mai trebuie (s-a salvat sau ai ales să renunți).
     * Dacă documentul nu s-a deschis încă (sau nu se poate deschide), n-ai ales nimic: ciorna rămâne.
     */
    fun leave(next: () -> Unit = onClose) {
        if (controller != null) draft.drop()
        next()
    }

    /** [anyway]: ai ales să scriem și dacă nu se poate face copia de siguranță. */
    fun writeTo(target: Uri, isSaveAs: Boolean, anyway: Boolean = false) {
        val ctl = controller ?: return
        if (saveState == SaveState.SAVING) {
            if (isSaveAs) saveAsNext = target // locul ales de tine nu se pierde: scriem acolo imediat după salvarea în curs
            return
        }
        snackbar.currentSnackbarData?.dismiss() // „Nu am putut salva” de data trecută nu mai e adevărat
        ctl.commit()
        // Pregătirea e rapidă și se face aici; scrierea fișierului se face în fundal,
        // ca să poți continua să lucrezi.
        val job = ctl.doc.prepareSave()
        saveState = SaveState.SAVING
        scope.launch {
            try {
                withContext(Dispatchers.IO) {
                    // 1. Scriem documentul într-un fișier temporar și verificăm că e identic cu ce trebuia scris.
                    val tmp = Storage.temp(context.cacheDir, "salvare", "docx")
                    try {
                        SafeSave.writeLocal(tmp) { job.writeTo(it) }
                        job.verify(tmp)
                    } catch (e: Exception) {
                        tmp.delete()
                        throw SafeSave.SaveException(SafeSave.Failure.NOT_TOUCHED, e)
                    }
                    // 2. Păstrăm versiunea de acum a fișierului (copie de siguranță), copiem peste el și verificăm;
                    // dacă nu iese, punem la loc versiunea de dinainte. Și la „Salvează ca…” poți alege un fișier care există.
                    try {
                        original.use {
                            SafeSave.overwrite(
                                context, tmp, target,
                                name = if (isSaveAs) FileUtils.displayName(context, target) else name,
                                known = originalCopy.takeIf { target == uri && !savedOverOriginal },
                                anyway = anyway,
                            )
                        }
                    } finally {
                        tmp.delete()
                    }
                }
                if (target == uri) savedOverOriginal = true
                ctl.doc.markSaved(job)
                ctl.bump()
                saveUri = target
                name = FileUtils.displayName(context, target)
                saveState = SaveState.SAVED
                savedTimes++
                savesEnded++
                if (!ctl.hasUnsavedChanges) draft.drop() // altfel ciorna rămâne: are ce ai scris cât se salva
                if (afterSave != null || saveAsNext != null) return@launch // urmează plecarea sau a doua salvare (mai jos)
                // Un fișier nou: poate vrei să-i pui titlul sau autorul.
                if (isSaveAs) scope.launch {
                    val answer = snackbar.showSnackbar(S.details.savedAs(name), actionLabel = S.details.button, duration = SnackbarDuration.Short)
                    if (answer == SnackbarResult.ActionPerformed) {
                        controller?.finishEditing()
                        detailsOpen = true
                    }
                }
                delay(2500)
                if (saveState == SaveState.SAVED) saveState = SaveState.IDLE
            } catch (e: Throwable) {
                saveState = SaveState.IDLE
                savesEnded++
                if (e is NoBackupException) {
                    // N-am scris nimic. Dacă ai ales între timp „Salvează ca…”, asta e deja răspunsul.
                    if (saveAsNext == null) stopped = Stopped(target, e, isSaveAs)
                    return@launch
                }
                afterSave = null
                if (!isSaveAs && target == saveUri && e is Exception && e !is SafeSave.SaveException && !Storage.isFull(e)) {
                    // Nu avem voie să scriem în fișierul deschis: cerem alt loc.
                    saveUri = null
                    snackbar.showFailure(S.editor.cannotWriteOriginal)
                } else {
                    snackbar.showFailure(S.editor.saveFailed(FileUtils.friendlyError(e)))
                }
            }
        }
    }

    val saveAsLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument(FileUtils.MIME_DOCX)
    ) { target ->
        if (target != null) writeTo(target, isSaveAs = true) else afterSave = null
    }

    // Imaginile care nu vor apărea întregi în PDF (întrebarea de dinainte de export); null = nicio întrebare pe ecran.
    var pictureProblems by remember { mutableStateOf<PictureCheck?>(null) }
    /** PDF-ul gata făcut, cât alegi alt loc pentru el. */
    var readyPdf by remember { mutableStateOf<ByteArray?>(null) }

    /** Face PDF-ul (sau îl ia pe cel gata făcut, [ready]) și îl scrie în [target]. */
    fun writePdf(target: Uri, ready: ByteArray?, anyway: Boolean = false) {
        val ctl = controller
        if (ctl != null) {
            ctl.commit()
            // Copia documentului se face aici; așezarea în pagini rulează în fundal.
            val snap = if (ready == null) com.editordocs.app.pdf.DocSnapshot.of(ctl.doc) else null
            exporting = true
            scope.launch {
                try {
                    // Așezarea în pagini și desenul rulează în fundal, pe copia făcută mai sus.
                    val bytes = ready ?: withContext(Dispatchers.Default) { DocPdfExporter.export(context, snap!!) }
                    val question = withContext(Dispatchers.IO) {
                        val tmp = Storage.temp(context.cacheDir, "export", "pdf")
                        try {
                            SafeSave.writeLocal(tmp) { it.write(bytes) }
                            try {
                                SafeSave.overwrite(context, tmp, target, FileUtils.displayName(context, target), anyway = anyway)
                                null
                            } catch (e: NoBackupException) {
                                Stopped(target, e, pdf = bytes)
                            }
                        } finally {
                            tmp.delete()
                        }
                    }
                    if (question != null) stopped = question
                    else snackbar.showSnackbar(S.editor.pdfCreated(FileUtils.displayName(context, target)))
                } catch (e: Throwable) {
                    scope.launch { snackbar.showFailure(S.editor.pdfFailed(FileUtils.friendlyError(e))) }
                } finally {
                    exporting = false
                }
            }
        }
    }

    val exportPdfLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument(FileUtils.MIME_PDF)
    ) { target ->
        val ready = readyPdf
        readyPdf = null
        if (target != null) writePdf(target, ready)
    }

    /** Alege unde se salvează PDF-ul; întâi spune dacă documentul are imagini care nu vor apărea întregi. */
    fun exportPdf() {
        val ctl = controller ?: return
        ctl.commit()
        val snap = com.editordocs.app.pdf.DocSnapshot.of(ctl.doc)
        scope.launch {
            val check = withContext(Dispatchers.Default) { DocPages.checkPictures(snap) }
            if (!check.ok) pictureProblems = check else exportPdfLauncher.launch(FileUtils.baseName(name) + ".pdf")
        }
    }

    /** Actualizează cuprinsul: pune la fiecare rând pagina pe care se află acum titlul. */
    fun updateToc() {
        val ctl = controller ?: return
        ctl.finishEditing()
        val entries = Toc.find(ctl.doc)
        if (entries.isEmpty()) {
            tocResult = TocResult(0, 0, emptyList(), noToc = true)
            return
        }
        val snap = com.editordocs.app.pdf.DocSnapshot.of(ctl.doc)
        tocBusy = true
        scope.launch {
            try {
                val map = withContext(Dispatchers.Default) { DocPdfExporter.paginate(context, snap) }
                val updates = entries.mapNotNull { e ->
                    val page = e.topBlock?.let { map.blockPage[it.id] } ?: return@mapNotNull null
                    e.p to map.pageLabels.getOrElse(page) { (page + 1).toString() }
                }
                val changed = ctl.applyTocNumbers(updates)
                tocResult = TocResult(changed, updates.size, entries.filter { it.target == null }.map { it.title })
            } catch (e: Throwable) {
                if (e is kotlinx.coroutines.CancellationException) throw e
                snackbar.showSnackbar(S.editor.tocFailed(FileUtils.friendlyError(e)))
            } finally {
                tocBusy = false
            }
        }
    }

    fun save() {
        val target = saveUri
        when {
            // Se scrie deja; ce ai adăugat între timp se salvează după ea.
            saveState == SaveState.SAVING -> {}
            target == null -> saveAsLauncher.launch(FileUtils.baseName(name) + ".docx")
            target == uri && !overwriteConfirmed -> askOverwrite = true
            else -> writeTo(target, isSaveAs = false)
        }
    }

    // „Salvează ca…” ales cât se scria altă salvare.
    LaunchedEffect(savesEnded) {
        val target = saveAsNext ?: return@LaunchedEffect
        saveAsNext = null
        saveState = SaveState.IDLE
        writeTo(target, isSaveAs = true)
    }
    // Plecarea cerută cu „Salvează”: abia când tot ce ai scris e în fișier. Dacă ai mai scris cât se salva, mai salvăm o dată.
    LaunchedEffect(savedTimes) {
        val next = afterSave ?: return@LaunchedEffect
        if (saveState == SaveState.SAVING) return@LaunchedEffect // a început a doua salvare; plecăm după ea
        saveState = SaveState.IDLE
        if (controller?.hasUnsavedChanges == true) save() else leave(next)
    }

    fun requestClose() {
        if (controller?.hasUnsavedChanges == true) showExitDialog = true else leave()
    }

    BackHandler { requestClose() }

    guard.Hold(uri = { saveUri }, unsaved = { controller?.hasUnsavedChanges == true }) {
        showExitDialog = false
        askOverwrite = false
        stopped = null
        afterSave = null
        nextFile = it
    }
    nextFile?.let { next ->
        NextFileDialog(
            name, next,
            onSave = {
                nextFile = null
                detailsOpen = false // întrebarea despre suprascriere se vede doar în editor
                afterSave = next.open
                save()
            },
            onDontSave = {
                nextFile = null
                leave(next.open)
            },
            onStay = { nextFile = null },
        )
    }

    stopped?.let { s ->
        NoBackupDialog(
            s.why,
            onSaveAs = {
                stopped = null
                val copy = FileUtils.baseName(s.why.name) + S.editor.copySuffix
                if (s.pdf == null) saveAsLauncher.launch("$copy.docx")
                else {
                    readyPdf = s.pdf
                    exportPdfLauncher.launch("$copy.pdf")
                }
            },
            onAnyway = {
                stopped = null
                if (s.pdf == null) writeTo(s.target, s.isSaveAs, anyway = true) else writePdf(s.target, s.pdf, anyway = true)
            },
            onCancel = {
                stopped = null
                if (s.pdf == null) afterSave = null
            },
        )
    }

    // Detaliile fișierului țin tot ecranul; documentul rămâne deschis dedesubt, derulat unde era.
    if (detailsOpen && c != null) {
        FileDetailsScreen(c, name, saveUri ?: uri.takeIf { !asCopy }, onClose = { detailsOpen = false })
        return
    }

    // Cât editezi un paragraf, „Înapoi” doar închide editarea.
    BackHandler(enabled = controller?.active != null) { controller?.deactivate() }
    // Cu căutarea deschisă, „Înapoi” o închide.
    BackHandler(enabled = searchOpen && controller?.active == null) { searchOpen = false }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(name, maxLines = 1, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.titleMedium)
                        val status = when {
                            saveState == SaveState.SAVING -> S.common.savingState
                            saveState == SaveState.SAVED -> S.common.savedState
                            unsaved -> S.common.unsavedState
                            else -> null
                        }
                        if (status != null) {
                            Text(status, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                },
                navigationIcon = {
                    Tip(S.common.backTip) {
                        IconButton(onClick = { requestClose() }) {
                            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = S.common.back)
                        }
                    }
                },
                actions = {
                    if (c != null) {
                        Tip(S.common.undoTip) {
                            IconButton(onClick = { c.undo() }, enabled = c.canUndo) {
                                Icon(Icons.AutoMirrored.Filled.Undo, contentDescription = S.common.undo)
                            }
                        }
                        Tip(S.common.redoTip) {
                            IconButton(onClick = { c.redo() }, enabled = c.canRedo) {
                                Icon(Icons.AutoMirrored.Filled.Redo, contentDescription = S.common.redo)
                            }
                        }
                    }
                    Tip(S.editor.saveTip) {
                        IconButton(onClick = { save() }, enabled = c != null && saveState != SaveState.SAVING) {
                            Icon(Icons.Filled.Save, contentDescription = S.common.save)
                        }
                    }
                    Box {
                        Tip(S.editor.moreTip) {
                            IconButton(onClick = { menuOpen = true }) {
                                Icon(Icons.Filled.MoreVert, contentDescription = S.editor.more)
                            }
                        }
                        DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                            TipMenuItem(
                                text = { Text(S.editor.findReplace) },
                                tip = S.editor.findReplaceTip,
                                enabled = c != null,
                                onClick = {
                                    menuOpen = false
                                    searchOpen = true
                                },
                            )
                            TipMenuItem(
                                text = { Text(S.editor.updateToc) },
                                tip = S.editor.updateTocTip,
                                enabled = c != null && !tocBusy,
                                onClick = {
                                    menuOpen = false
                                    updateToc()
                                },
                            )
                            TipMenuItem(
                                text = { Text(S.editor.statistics) },
                                tip = S.editor.statisticsTip,
                                enabled = c != null,
                                onClick = {
                                    menuOpen = false
                                    // Paragraful în lucru se închide, ca numărătoarea să fie la zi.
                                    c?.finishEditing()
                                    statsOpen = true
                                },
                            )
                            TipMenuItem(
                                text = { Text(S.details.title) },
                                tip = S.details.menuTip,
                                enabled = c != null,
                                onClick = {
                                    menuOpen = false
                                    c?.finishEditing()
                                    detailsOpen = true
                                },
                            )
                            TipMenuItem(
                                text = { Text(S.editor.saveAs) },
                                tip = S.editor.saveAsTip,
                                enabled = c != null,
                                onClick = {
                                    menuOpen = false
                                    saveAsLauncher.launch(FileUtils.baseName(name) + ".docx")
                                },
                            )
                            TipMenuItem(
                                text = { Text(S.editor.zoomNormal) },
                                tip = S.editor.zoomNormalTip,
                                enabled = c != null && kotlin.math.abs(c.zoom - 1.25f) > 0.01f,
                                onClick = {
                                    menuOpen = false
                                    c?.let { it.changeZoom(1.25f / it.zoom) }
                                },
                            )
                            TipMenuItem(
                                text = { Text(S.editor.exportPdf) },
                                tip = S.editor.exportPdfTip,
                                enabled = c != null && !exporting,
                                onClick = {
                                    menuOpen = false
                                    exportPdf()
                                },
                            )
                        }
                    }
                },
            )
        },
        snackbarHost = {
            // Deasupra tastaturii, altfel mesajele nu se văd cât scrii. Bara de jos a telefonului e deja socotită.
            Column(Modifier.windowInsetsPadding(WindowInsets.ime.exclude(WindowInsets.navigationBars))) {
                SnackbarHost(snackbar)
                SnackbarHost(noticeSnackbar)
            }
        },
    ) { padding ->
        Column(
            Modifier
                .fillMaxSize()
                .padding(padding)
                // Fără asta, bara de jos a telefonului s-ar aduna de două ori și ar lăsa o bandă goală deasupra tastaturii.
                .consumeWindowInsets(padding)
                .imePadding()
        ) {
            when {
                loadError != null -> Box(Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
                    Text(loadError.orEmpty())
                }
                c == null -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator()
                }
                else -> {
                    if (searchOpen) {
                        FindReplaceBar(
                            c,
                            onClose = { searchOpen = false },
                            onMessage = { msg -> scope.launch { snackbar.showSnackbar(msg) } },
                        )
                    }
                    Box(Modifier.weight(1f)) {
                        DocumentView(c, listState, Modifier.fillMaxSize())
                        if (exporting || tocBusy) {
                            Column(
                                Modifier
                                    .fillMaxSize()
                                    .background(Color(0x88FFFFFF))
                                    .pointerInput(Unit) { awaitPointerEventScope { while (true) awaitPointerEvent() } },
                                verticalArrangement = Arrangement.Center,
                                horizontalAlignment = Alignment.CenterHorizontally,
                            ) {
                                CircularProgressIndicator()
                                Text(if (exporting) S.editor.creatingPdf else S.editor.paginating, modifier = Modifier.padding(top = 8.dp))
                            }
                        }
                    }
                    // Bara de formatare apare jos (deasupra tastaturii) doar cât editezi.
                    if (c.active != null) FormatToolbar(c)
                }
            }
        }
    }

    tocResult?.let { r -> TocResultDialog(r, onDismiss = { tocResult = null }) }

    c?.openComments?.let { CommentsSheet(c, it) }

    if (statsOpen && c != null) StatsDialog(c, onDismiss = { statsOpen = false })

    if (askOverwrite) {
        AlertDialog(
            onDismissRequest = {
                askOverwrite = false
                afterSave = null
            },
            title = { Text(S.editor.overwriteTitle) },
            text = {
                Column {
                    Text(S.editor.overwriteText(name))
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(top = 8.dp),
                    ) {
                        Checkbox(checked = dontAskAgain, onCheckedChange = { dontAskAgain = it })
                        Text(S.editor.dontAskAgain, style = MaterialTheme.typography.bodySmall)
                    }
                }
            },
            confirmButton = {
                Column(horizontalAlignment = Alignment.End) {
                    TextButton(onClick = {
                        askOverwrite = false
                        if (dontAskAgain) overwriteConfirmed = true
                        saveUri?.let { writeTo(it, isSaveAs = false) }
                    }) { Text(S.editor.overwrite) }
                    TextButton(onClick = {
                        askOverwrite = false
                        saveAsLauncher.launch(FileUtils.baseName(name) + S.editor.copySuffix + ".docx")
                    }) { Text(S.editor.saveAs) }
                    TextButton(onClick = {
                        askOverwrite = false
                        afterSave = null
                    }) { Text(S.common.cancel) }
                }
            },
        )
    }

    pictureProblems?.let { check ->
        AlertDialog(
            onDismissRequest = { pictureProblems = null },
            title = { Text(S.editor.pictureProblemsTitle) },
            text = {
                Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (check.hidden > 0) Text(S.editor.hiddenPictures(check.hidden))
                    if (check.partial > 0) Text(S.editor.partialPictures(check.partial))
                    Text(S.editor.pictureProblemsHint, style = MaterialTheme.typography.bodySmall)
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    pictureProblems = null
                    exportPdfLauncher.launch(FileUtils.baseName(name) + ".pdf")
                }) { Text(S.editor.exportAnyway) }
            },
            dismissButton = { TextButton(onClick = { pictureProblems = null }) { Text(S.common.cancel) } },
        )
    }

    if (showExitDialog) {
        AlertDialog(
            onDismissRequest = { showExitDialog = false },
            title = { Text(S.common.unsavedTitle) },
            text = { Text(S.editor.saveBeforeExit) },
            confirmButton = {
                TextButton(onClick = {
                    showExitDialog = false
                    afterSave = onClose
                    save()
                }) { Text(S.common.save) }
            },
            dismissButton = {
                Row {
                    TextButton(onClick = { showExitDialog = false }) { Text(S.common.cancel) }
                    TextButton(onClick = {
                        showExitDialog = false
                        leave()
                    }) { Text(S.common.exitWithoutSaving) }
                }
            },
        )
    }
}

/** Rezultatul actualizării cuprinsului, pentru fereastra de după. */
private class TocResult(val changed: Int, val checked: Int, val missing: List<String>, val noToc: Boolean = false)

@Composable
private fun TocResultDialog(r: TocResult, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (r.noToc) S.editor.tocNotFoundTitle else S.editor.tocUpdatedTitle) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                if (r.noToc) {
                    Text(S.editor.tocNotFoundText)
                } else {
                    Text(S.editor.tocChanged(r.changed, r.checked))
                    if (r.changed > 0) {
                        Text(S.editor.tocUndoHint, style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(top = 6.dp))
                    }
                    if (r.missing.isNotEmpty()) {
                        Text(
                            S.editor.tocMissingHeader,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.padding(top = 12.dp, bottom = 4.dp),
                        )
                        r.missing.forEach { Text("• $it", style = MaterialTheme.typography.bodySmall) }
                        Text(
                            S.editor.tocMissingHint,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(top = 8.dp),
                        )
                    }
                    Text(
                        S.editor.tocPagesNote,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(top = 8.dp),
                    )
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text(S.common.ok) } },
    )
}
