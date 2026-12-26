package com.editordocs.app

import androidx.compose.foundation.isSystemInDarkTheme
import com.editordocs.app.i18n.S
import com.editordocs.app.i18n.I18n
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.compose.material3.AlertDialog
import androidx.activity.compose.BackHandler
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.rememberCoroutineScope
import com.editordocs.app.core.FileSort
import com.editordocs.app.ui.AboutScreen
import com.editordocs.app.ui.BackupsScreen
import com.editordocs.app.ui.GuideScreen
import com.editordocs.app.ui.AppTheme
import com.editordocs.app.ui.SplashScreen
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import com.editordocs.app.ui.DocEditorScreen
import com.editordocs.app.ui.HomeScreen
import com.editordocs.app.ui.LeaveGuard
import com.editordocs.app.ui.NextFile
import com.editordocs.app.ui.PdfEditorScreen

/** Ecranele aplicației. */
sealed interface Screen {
    data object Home : Screen
    /** [recover]: ciorna din care continuăm. [asCopy]: o copie (ex. de siguranță) deschisă doar pentru citit sau „Salvează ca…”. */
    data class Doc(
        val uri: Uri?,
        val name: String,
        val recover: Drafts.Info? = null,
        val asCopy: Boolean = false,
        /** Același document deschis din nou e alt ecran, luat de la capăt. */
        private val opening: Any = Any(),
    ) : Screen
    data object About : Screen
    data object Guide : Screen
    data object Backups : Screen
    data class Pdf(val uri: Uri, val name: String) : Screen
}

class MainActivity : ComponentActivity() {

    /** Fișier primit prin „Deschide cu...” din alte aplicații. */
    private val incoming = mutableStateOf<Uri?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        CrashReport.install(this)
        I18n.init(this)
        enableEdgeToEdge()
        if (savedInstanceState == null) incoming.value = intent?.data
        setContent {
            // Când telefonul trece singur pe tema întunecată (sau înapoi), ora și bateria de sus trebuie să-și schimbe și ele culoarea.
            val dark = isSystemInDarkTheme()
            LaunchedEffect(dark) { enableEdgeToEdge() }
            AppTheme {
                App(incoming)
                CrashReportDialog()
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        intent.data?.let { incoming.value = it }
    }
}

@Composable
private fun App(incoming: MutableState<Uri?>) {
    val context = LocalContext.current
    var screen by remember { mutableStateOf<Screen>(Screen.Home) }

    val scope = rememberCoroutineScope()
    var showSplash by remember { mutableStateOf(true) }
    var askExit by remember { mutableStateOf(false) }
    // Ciornele rămase (aplicația a fost închisă cu modificări nesalvate), recitite la fiecare venire pe ecranul principal.
    var drafts by remember(screen == Screen.Home) { mutableStateOf(if (screen == Screen.Home) Drafts.list(context) else emptyList()) }
    /** Fișierul cerut are o ciornă: întâi întrebăm de ea, apoi, dacă renunți la ea, îl deschidem. */
    var afterDraft by remember { mutableStateOf<Screen.Doc?>(null) }
    val guard = remember { LeaveGuard() }

    var opening by remember { mutableStateOf<Job?>(null) }
    /** Numele fișierului pe care nu-l putem deschide și de ce. */
    var cannotOpen by remember { mutableStateOf<Pair<String, String>?>(null) }

    /** [done] se cheamă la sfârșit, orice s-ar întâmpla: s-a deschis, nu se poate sau s-a renunțat. */
    fun open(uri: Uri, done: () -> Unit = {}) {
        // Numele, tipul și permisiunea le aflăm în fundal: unele aplicații (ex. Drive) răspund greu.
        val from = screen
        opening?.cancel()
        opening = scope.launch {
            val (name, kind, problem) = withContext(Dispatchers.IO) {
                val n = FileUtils.displayName(context, uri)
                var k = FileUtils.kindOf(context, uri)
                var p: String? = null
                // Nici numele, nici tipul nu spun că e Word sau PDF: ne uităm în el.
                if (k == FileKind.OTHER) try {
                    when (val sort = FileUtils.identify(context, uri)) {
                        FileSort.DOCX -> k = FileKind.DOCX
                        FileSort.PDF -> k = FileKind.PDF
                        FileSort.UNKNOWN -> p = S.main.onlyDocxPdf
                        else -> p = S.errors.special(sort)
                    }
                } catch (e: Exception) {
                    p = FileUtils.friendlyError(e)
                }
                Recents.add(context, uri, n, k)
                Triple(n, k, p)
            }
            // Între timp ai trecut la altceva (ex. „Document nou”)? Nu-ți luăm ecranul din față.
            if (screen !== from) return@launch
            when (kind) {
                FileKind.PDF -> guard.leaveFor(NextFile(uri, name) { screen = Screen.Pdf(uri, name) })
                FileKind.DOCX -> guard.leaveFor(NextFile(uri, name) {
                    val target = Screen.Doc(uri, name)
                    if (Drafts.list(context).none { it.uri == uri }) screen = target
                    else {
                        afterDraft = target
                        screen = Screen.Home
                    }
                })
                FileKind.OTHER -> cannotOpen = name to problem.orEmpty()
            }
        }.also { it.invokeOnCompletion { done() } }
    }

    val pending = incoming.value
    LaunchedEffect(pending) {
        if (pending != null) {
            // Și când deschizi un fișier cu Documénté arătăm animația de pornire (dar nu peste întrebarea despre modificări).
            if (!guard.unsaved) showSplash = true
            open(pending)
            incoming.value = null
        }
    }

    key(screen) {
        when (val s = screen) {
            Screen.Home -> HomeScreen(
                onNewDocument = { screen = Screen.Doc(null, S.main.newDocumentFileName) },
                onOpenFile = { uri, done -> open(uri, done) },
                onAbout = { screen = Screen.About },
                onGuide = { screen = Screen.Guide },
                onBackups = { screen = Screen.Backups },
            )
            Screen.Backups -> BackupsScreen(
                onBack = { screen = Screen.Home },
                onOpenCopy = { copy, name ->
                    val uri = Uri.fromFile(copy.file)
                    screen = if (copy.isPdf) Screen.Pdf(uri, name) else Screen.Doc(uri, name, asCopy = true) // un PDF se salvează oricum ca fișier nou
                },
            )
            Screen.About -> AboutScreen(onBack = { screen = Screen.Home }, onGuide = { screen = Screen.Guide })
            Screen.Guide -> GuideScreen(onBack = { screen = Screen.Home })
            is Screen.Doc -> DocEditorScreen(
                uri = s.uri,
                initialName = s.name,
                onClose = { screen = Screen.Home },
                guard = guard,
                recover = s.recover,
                asCopy = s.asCopy,
            )
            is Screen.Pdf -> PdfEditorScreen(
                uri = s.uri,
                name = s.name,
                onClose = { screen = Screen.Home },
                guard = guard,
            )
        }
    }

    cannotOpen?.let { (name, why) ->
        AlertDialog(
            onDismissRequest = { cannotOpen = null },
            title = { Text(S.home.cannotOpenTitle) },
            text = { Text("$name\n\n$why") },
            confirmButton = { TextButton(onClick = { cannotOpen = null }) { Text(S.common.ok) } },
        )
    }

    val d = drafts.firstOrNull { it.uri != null && it.uri == afterDraft?.uri } ?: drafts.firstOrNull()
    if (d != null && screen == Screen.Home && !showSplash) {
        AlertDialog(
            onDismissRequest = {},
            title = { Text(S.common.unsavedTitle) },
            text = {
                Text(
                    S.main.draftMessage(
                        d.name,
                        java.text.SimpleDateFormat("d MMM, HH:mm", I18n.locale).format(java.util.Date(d.time)),
                    )
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    afterDraft = null
                    screen = Screen.Doc(d.uri, d.name, recover = d)
                }) { Text(S.main.recover) }
            },
            dismissButton = {
                TextButton(onClick = {
                    Drafts.delete(context, d.key)
                    drafts = drafts - d
                    afterDraft?.takeIf { target -> drafts.none { it.uri == target.uri } }?.let {
                        afterDraft = null
                        screen = it
                    }
                }) { Text(S.main.discardChanges) }
            },
        )
    }

    // „Înapoi” pe ecranul principal: întrebăm, apoi închidem aplicația de tot
    // (dispare și din lista de aplicații deschise).
    BackHandler(enabled = screen == Screen.Home && !showSplash) { askExit = true }
    if (askExit) {
        AlertDialog(
            onDismissRequest = { askExit = false },
            title = { Text(S.main.exitTitle) },
            text = { Text(S.main.exitText) },
            confirmButton = {
                TextButton(onClick = {
                    askExit = false
                    (context as? android.app.Activity)?.finishAndRemoveTask()
                }) { Text(S.main.exit) }
            },
            dismissButton = { TextButton(onClick = { askExit = false }) { Text(S.main.stay) } },
        )
    }

    if (showSplash) SplashScreen(onDone = { showSplash = false })
}
