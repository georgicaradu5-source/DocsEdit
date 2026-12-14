package com.editordocs.app.ui

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Image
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
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AboutScreen(onBack: () -> Unit, onGuide: () -> Unit) {
    val context = LocalContext.current
    val version = remember { appVersion(context) }
    var licenseText by remember { mutableStateOf<Pair<String, String>?>(null) }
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
                Tip("Trimite un e-mail") { Button(onClick = { sendEmail(context, version) }) { Text("Trimite un e-mail") } }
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
                    Tip("Fă-mi cinste cu o cafea") { Button(onClick = { openLink(context, TIP_URL) }) { Text("Fă-mi cinste cu o cafea") } }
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
    try {
        context.startActivity(intent)
    } catch (_: ActivityNotFoundException) {
        Toast.makeText(context, "Nu am găsit o aplicație de e-mail. Scrie-mi la $CONTACT_EMAIL", Toast.LENGTH_LONG).show()
    }
}

private fun openLink(context: Context, url: String) {
    try {
        context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
    } catch (_: ActivityNotFoundException) {
        Toast.makeText(context, "Nu am găsit un browser.", Toast.LENGTH_LONG).show()
    }
}
