package com.editordocs.app.ui

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Image
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.outlined.Payments
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.outlined.Email
import androidx.compose.material.icons.automirrored.outlined.HelpOutline
import androidx.compose.material.icons.outlined.LocalCafe
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.editordocs.app.R

/** Adresa de contact pentru sugestii și probleme. */
const val CONTACT_EMAIL = "georgicaradu5@gmail.com"

/** Linkul pentru „Fă-mi cinste cu o cafea” (Revolut). Gol = secțiunea nu se afișează. */
const val TIP_URL = "https://revolut.me/georgidmm"

private data class License(val name: String, val license: String, val asset: String? = null)

private val Licenses = listOf(
    License("Inter (fontul aplicației)", "SIL Open Font License 1.1", "licente/inter.txt"),
    License("Liberation Serif / Sans (fonturi pentru documente)", "SIL Open Font License 1.1", "licente/liberation.txt"),
    License("Carlito (înlocuitor pentru Calibri)", "SIL Open Font License 1.1", "licente/carlito.txt"),
    License("Jetpack Compose, AndroidX", "Apache License 2.0", "licente/apache-2.0.txt"),
    License("Compose Rich Editor", "Apache License 2.0", "licente/apache-2.0.txt"),
    License("PdfBox-Android", "Apache License 2.0", "licente/pdfbox-android.txt"),
    License("jsoup", "MIT License", "licente/jsoup-mit.txt"),
    License("Simple Icons (siglele rețelelor sociale; mărcile aparțin proprietarilor lor)", "CC0 1.0", "licente/simple-icons-cc0.txt"),
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AboutScreen(onBack: () -> Unit, onGuide: () -> Unit) {
    val context = LocalContext.current
    val version = remember { appVersion(context) }
    var licenseText by remember { mutableStateOf<Pair<String, String>?>(null) }
    var askInstall by remember { mutableStateOf(false) }
    BackHandler { onBack() }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Despre") },
                navigationIcon = {
                    Tip("Înapoi") { IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Înapoi") } }
                },
            )
        },
    ) { padding ->
        Column(
            Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
                Image(painterResource(R.drawable.logo), contentDescription = null, modifier = Modifier.size(84.dp))
                Spacer(Modifier.height(12.dp))
                Text("Documénté", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                Text("Versiunea $version", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Spacer(Modifier.height(12.dp))
                Text(
                    "Editor de documente Word (.docx) și PDF, direct pe telefon. " +
                        "Fișierele tale rămân pe telefon: aplicația nu are acces la internet și nu trimite nimic nicăieri.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            Section(
                icon = Icons.AutoMirrored.Outlined.HelpOutline,
                title = "Ghid de utilizare",
                text = "Cum funcționează fiecare parte a aplicației: editarea, formatarea, notele de subsol, căutarea, salvarea, PDF-urile.",
            ) {
                Tip("Deschide ghidul") { Button(onClick = onGuide) { Text("Deschide ghidul") } }
            }

            Section(
                icon = Icons.Outlined.Email,
                title = "Sugestii și probleme",
                text = "Ai o idee, ți-ar trebui o funcție sau ai găsit ceva ce nu merge bine? Scrie-mi, citesc tot.",
            ) {
                Tip("Trimite un e-mail") {
                    Button(onClick = { sendEmail(context, version) }) {
                        Icon(Icons.Outlined.Email, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("Trimite un e-mail")
                    }
                }
                Text(
                    CONTACT_EMAIL,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = 6.dp),
                )
            }

            if (TIP_URL.isNotEmpty()) {
                Section(
                    icon = Icons.Outlined.LocalCafe,
                    title = "Susține aplicația",
                    text = "Documénté e gratuită și fără reclame. Dacă te-a ajutat, îmi poți face cinste cu o cafea. Mulțumesc! ☕",
                ) {
                    // Iconița reală a aplicației Revolut, dacă e instalată (altfel una generică de plată).
                    val revolutIcon = remember { revolutIcon(context) }
                    Tip("Fă-mi cinste cu o cafea") {
                        Button(onClick = { if (revolutIcon != null) openRevolut(context) else askInstall = true }) {
                            if (revolutIcon != null) {
                                Image(revolutIcon, contentDescription = null, modifier = Modifier.size(20.dp).clip(CircleShape))
                            } else {
                                Icon(Icons.Outlined.Payments, contentDescription = null, modifier = Modifier.size(18.dp))
                            }
                            Spacer(Modifier.width(8.dp))
                            Text("Fă-mi cinste prin Revolut")
                        }
                    }
                    Text(
                        if (revolutIcon != null) "Se deschide aplicația Revolut." else "Se deschide Revolut (aplicația nu e instalată pe telefon).",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(top = 6.dp),
                    )
                }
            }

            Text("Licențe", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
            Column {
                Licenses.forEachIndexed { i, l ->
                    if (i > 0) HorizontalDivider()
                    Tip("Licența pentru ${l.name}: ${l.license}. Apasă ca să citești textul complet.") {
                    Column(
                        Modifier
                            .fillMaxWidth()
                            .clickable(enabled = l.asset != null) {
                                val text = try {
                                    context.assets.open(l.asset!!).bufferedReader().use { it.readText() }
                                } catch (_: Exception) {
                                    l.license
                                }
                                licenseText = l.name to text
                            }
                            .padding(vertical = 10.dp),
                    ) {
                        Text(l.name, style = MaterialTheme.typography.bodyMedium)
                        Text(
                            l.license + if (l.asset != null) " · apasă pentru text" else "",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    }
                }
            }
            Spacer(Modifier.height(8.dp))
        }
    }

    if (askInstall) {
        AlertDialog(
            onDismissRequest = { askInstall = false },
            title = { Text("Revolut nu e instalat") },
            text = {
                Text("Poți instala aplicația Revolut din Magazin Play, sau poți deschide pagina în browser, unde poți plăti și cu cardul.")
            },
            confirmButton = {
                Column(horizontalAlignment = Alignment.End) {
                    TextButton(onClick = {
                        askInstall = false
                        installRevolut(context)
                    }) { Text("Instalează Revolut") }
                    TextButton(onClick = {
                        askInstall = false
                        openLink(context, TIP_URL)
                    }) { Text("Deschide în browser") }
                    TextButton(onClick = { askInstall = false }) { Text("Anulează") }
                }
            },
        )
    }

    licenseText?.let { (title, text) ->
        AlertDialog(
            onDismissRequest = { licenseText = null },
            title = { Text(title) },
            text = {
                Text(text, style = MaterialTheme.typography.bodySmall, modifier = Modifier.verticalScroll(rememberScrollState()))
            },
            confirmButton = { TextButton(onClick = { licenseText = null }) { Text("Închide") } },
        )
    }
}

@Composable
private fun Section(icon: ImageVector, title: String, text: String, content: @Composable () -> Unit) {
    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                Spacer(Modifier.width(10.dp))
                Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
            }
            Spacer(Modifier.height(8.dp))
            Text(text, style = MaterialTheme.typography.bodyMedium)
            Spacer(Modifier.height(12.dp))
            content()
        }
    }
}

fun appVersion(context: Context): String = try {
    context.packageManager.getPackageInfo(context.packageName, 0).versionName ?: "?"
} catch (_: Exception) {
    "?"
}

private fun sendEmail(context: Context, version: String) {
    val subject = "Documénté $version – sugestie"
    val body = "\n\n\n—\nVersiunea aplicației: $version\nTelefon: ${Build.MANUFACTURER} ${Build.MODEL}\nAndroid ${Build.VERSION.RELEASE}"
    val intent = Intent(Intent.ACTION_SENDTO, Uri.parse("mailto:")).apply {
        putExtra(Intent.EXTRA_EMAIL, arrayOf(CONTACT_EMAIL))
        putExtra(Intent.EXTRA_SUBJECT, subject)
        putExtra(Intent.EXTRA_TEXT, body)
    }
    // Dacă ai o aplicație de e-mail aleasă ca implicită, se deschide direct; altfel Android te întreabă cu care.
    try {
        context.startActivity(intent)
    } catch (_: ActivityNotFoundException) {
        // Nicio aplicație de e-mail: copiem adresa, ca s-o poți lipi oriunde.
        val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as android.content.ClipboardManager
        cm.setPrimaryClip(android.content.ClipData.newPlainText("e-mail", CONTACT_EMAIL))
        Toast.makeText(context, "Nu am găsit o aplicație de e-mail. Am copiat adresa: $CONTACT_EMAIL", Toast.LENGTH_LONG).show()
    }
}

private const val REVOLUT_PACKAGE = "com.revolut.revolut"

/** Iconița aplicației Revolut instalate pe telefon, sau null dacă nu e instalată. */
private fun revolutIcon(context: Context): androidx.compose.ui.graphics.ImageBitmap? = try {
    val d = context.packageManager.getApplicationIcon(REVOLUT_PACKAGE)
    val size = 96
    val bmp = android.graphics.Bitmap.createBitmap(size, size, android.graphics.Bitmap.Config.ARGB_8888)
    val canvas = android.graphics.Canvas(bmp)
    d.setBounds(0, 0, size, size)
    d.draw(canvas)
    bmp.asImageBitmap()
} catch (_: Exception) {
    null
}

/** Deschide linkul direct în aplicația Revolut. */
private fun openRevolut(context: Context) {
    val intent = Intent(Intent.ACTION_VIEW, Uri.parse(TIP_URL)).setPackage(REVOLUT_PACKAGE)
    try {
        context.startActivity(intent)
    } catch (_: ActivityNotFoundException) {
        openLink(context, TIP_URL)
    }
}

/** Pagina Revolut din Magazin Play (sau din browser, dacă Magazin Play lipsește). */
private fun installRevolut(context: Context) {
    try {
        context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("market://details?id=$REVOLUT_PACKAGE")))
    } catch (_: ActivityNotFoundException) {
        openLink(context, "https://play.google.com/store/apps/details?id=$REVOLUT_PACKAGE")
    }
}

private fun openLink(context: Context, url: String) {
    try {
        context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
    } catch (_: ActivityNotFoundException) {
        Toast.makeText(context, "Nu am găsit un browser.", Toast.LENGTH_LONG).show()
    }
}
