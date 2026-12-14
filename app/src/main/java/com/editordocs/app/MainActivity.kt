package com.editordocs.app

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.widget.Toast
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
import com.editordocs.app.ui.AppTheme
import com.editordocs.app.ui.DocEditorScreen
import com.editordocs.app.ui.HomeScreen
import com.editordocs.app.ui.PdfEditorScreen

/** Ecranele aplicației. */
sealed interface Screen {
    data object Home : Screen
    data class Doc(val uri: Uri?, val name: String) : Screen
    data class Pdf(val uri: Uri, val name: String) : Screen
}

class MainActivity : ComponentActivity() {

    /** Fișier primit prin „Deschide cu...” din alte aplicații. */
    private val incoming = mutableStateOf<Uri?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        CrashReport.install(this)
        enableEdgeToEdge()
        if (savedInstanceState == null) incoming.value = intent?.data
        setContent {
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

    fun open(uri: Uri) {
        val kind = FileUtils.kindOf(context, uri)
        Recents.add(context, uri, FileUtils.displayName(context, uri), kind)
        when (kind) {
            FileKind.PDF -> screen = Screen.Pdf(uri, FileUtils.displayName(context, uri))
            FileKind.DOCX -> screen = Screen.Doc(uri, FileUtils.displayName(context, uri))
            FileKind.OTHER -> Toast.makeText(
                context,
                "Pot deschide doar fișiere .docx și .pdf",
                Toast.LENGTH_LONG,
            ).show()
        }
    }

    val pending = incoming.value
    LaunchedEffect(pending) {
        if (pending != null) {
            open(pending)
            incoming.value = null
        }
    }

    key(screen) {
        when (val s = screen) {
            Screen.Home -> HomeScreen(
                onNewDocument = { screen = Screen.Doc(null, "Document nou.docx") },
                onOpenFile = { open(it) },
            )
            is Screen.Doc -> DocEditorScreen(
                uri = s.uri,
                initialName = s.name,
                onClose = { screen = Screen.Home },
            )
            is Screen.Pdf -> PdfEditorScreen(
                uri = s.uri,
                name = s.name,
                onClose = { screen = Screen.Home },
            )
        }
    }
}
