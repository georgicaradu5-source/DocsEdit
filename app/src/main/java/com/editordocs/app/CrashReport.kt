package com.editordocs.app

import com.editordocs.app.i18n.S
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.os.Build
import android.os.Looper
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.io.File
import java.io.PrintWriter
import java.io.StringWriter

/**
 * Dacă aplicația se închide din cauza unei erori, păstrăm detaliile într-un fișier
 * și le arătăm la următoarea pornire, ca să poată fi copiate și trimise.
 */
object CrashReport {
    private fun file(context: Context) = File(context.filesDir, "ultima_eroare.txt")

    fun install(context: Context) {
        val app = context.applicationContext
        val previous = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { thread, error ->
            try {
                val sw = StringWriter()
                error.printStackTrace(PrintWriter(sw))
                val version = try {
                    app.packageManager.getPackageInfo(app.packageName, 0).versionName
                } catch (_: Throwable) {
                    "?"
                }
                file(app).writeText(
                    "Documénté $version, Android ${Build.VERSION.RELEASE}, ${Build.MANUFACTURER} ${Build.MODEL}\n\n" +
                        sw.toString().take(20000)
                )
            } catch (_: Throwable) {
            }
            // Doar de pe firul ecranului: documentul se schimbă pe el, din altă parte l-am putea prinde pe jumătate.
            // O singură dată, chiar dacă [install] s-a chemat de mai multe ori (ecranul s-a refăcut).
            if (thread === Looper.getMainLooper().thread) runCatching { Drafts.rescue?.also { Drafts.rescue = null }?.invoke() }
            previous?.uncaughtException(thread, error)
        }
    }

    fun read(context: Context): String? = file(context).takeIf { it.exists() }?.readText()

    fun clear(context: Context) {
        file(context).delete()
    }
}

/** Arată eroarea de data trecută, cu buton de copiere. */
@Composable
fun CrashReportDialog() {
    val context = LocalContext.current
    var text by remember { mutableStateOf(CrashReport.read(context)) }
    val report = text ?: return
    fun close() {
        CrashReport.clear(context)
        text = null
    }
    AlertDialog(
        onDismissRequest = { close() },
        title = { Text(S.main.crashTitle) },
        text = {
            Text(
                "${S.main.crashText}\n\n$report",
                fontSize = 11.sp,
                modifier = Modifier
                    .heightIn(max = 360.dp)
                    .verticalScroll(rememberScrollState()),
            )
        },
        confirmButton = {
            TextButton(onClick = {
                val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                cm.setPrimaryClip(ClipData.newPlainText(S.main.crashClipLabel, report))
                close()
            }) { Text(S.main.crashCopy) }
        },
        dismissButton = {
            TextButton(onClick = { close() }) { Text(S.common.close) }
        },
    )
}
