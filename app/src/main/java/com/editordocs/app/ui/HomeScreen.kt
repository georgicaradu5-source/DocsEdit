package com.editordocs.app.ui

import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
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
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.NoteAdd
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.outlined.Folder
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.automirrored.outlined.HelpOutline
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.produceState
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.launch
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.editordocs.app.FileKind
import com.editordocs.app.FileLocation
import com.editordocs.app.R
import com.editordocs.app.FileUtils
import com.editordocs.app.RecentFile
import com.editordocs.app.Recents
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

private val WordBlue = Color(0xFF2B579A)
private val PdfRed = Color(0xFFC62828)

@Composable
fun HomeScreen(onNewDocument: () -> Unit, onOpenFile: (Uri) -> Unit, onAbout: () -> Unit, onGuide: () -> Unit) {
    val context = LocalContext.current
    var recents by remember { mutableStateOf(Recents.list(context)) }
    val openLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) onOpenFile(uri)
    }

    val scope = rememberCoroutineScope()

    fun openRecent(r: RecentFile) {
        // Verificarea poate dura (ex. fișiere din Google Drive), așa că o facem în fundal.
        scope.launch {
            val ok = withContext(Dispatchers.IO) { Recents.isReachable(context, r.uri) }
            if (ok) {
                onOpenFile(r.uri)
            } else {
                Toast.makeText(context, "„${r.name}” nu mai poate fi deschis (a fost mutat sau șters).", Toast.LENGTH_LONG).show()
                Recents.remove(context, r.uri)
                recents = Recents.list(context)
            }
        }
    }

    Scaffold { padding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
            contentPadding = PaddingValues(horizontal = 20.dp, vertical = 16.dp),
        ) {
            item {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.padding(top = 12.dp, bottom = 20.dp),
                ) {
                    var socialOpen by remember { mutableStateOf(false) }
                    Tip("Logo") {
                        Image(
                            painterResource(R.drawable.logo),
                            contentDescription = "Documénté: arată rețelele sociale",
                            modifier = Modifier
                                .size(40.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .clickable { socialOpen = !socialOpen },
                        )
                    }
                    SocialRow(visible = socialOpen)
                    Spacer(Modifier.weight(1f))
                    Tip("Ghid de utilizare") {
                        IconButton(onClick = onGuide) {
                            Icon(Icons.AutoMirrored.Outlined.HelpOutline, contentDescription = "Ghid de utilizare")
                        }
                    }
                    Tip("Despre aplicație") {
                        IconButton(onClick = onAbout) {
                            Icon(Icons.Outlined.Info, contentDescription = "Despre aplicație")
                        }
                    }
                }
            }
            item {
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    ActionTile(
                        icon = Icons.AutoMirrored.Filled.NoteAdd,
                        title = "Document nou",
                        modifier = Modifier.weight(1f),
                        onClick = onNewDocument,
                    )
                    ActionTile(
                        icon = Icons.Filled.FolderOpen,
                        title = "Deschide",
                        modifier = Modifier.weight(1f),
                        onClick = { openLauncher.launch(arrayOf(FileUtils.MIME_DOCX, FileUtils.MIME_PDF)) },
                    )
                }
            }
            item {
                Text(
                    "Recente",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.padding(top = 28.dp, bottom = 8.dp),
                )
            }
            if (recents.isEmpty()) {
                item {
                    Text(
                        "Fișierele pe care le deschizi vor apărea aici.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(vertical = 8.dp),
                    )
                }
            }
            items(recents, key = { it.uri.toString() }) { r ->
                RecentRow(
                    r,
                    onClick = { openRecent(r) },
                    onRemove = {
                        Recents.remove(context, r.uri)
                        recents = Recents.list(context)
                    },
                )
            }
        }
    }
}

@Composable
private fun ActionTile(icon: ImageVector, title: String, modifier: Modifier, onClick: () -> Unit) {
    Card(
        onClick = onClick,
        modifier = modifier.height(104.dp),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = Color.Transparent),
    ) {
        Column(
            Modifier
                .fillMaxSize()
                .background(BrandGradient)
                .padding(16.dp),
            verticalArrangement = Arrangement.SpaceBetween,
        ) {
            Icon(icon, contentDescription = null, tint = Color.White, modifier = Modifier.size(30.dp))
            Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold, color = Color.White)
        }
    }
}

@Composable
private fun RecentRow(r: RecentFile, onClick: () -> Unit, onRemove: () -> Unit) {
    val isPdf = r.kind == FileKind.PDF
    val context = LocalContext.current
    // Aflăm locația din nou la fiecare afișare (fișierul poate fi mutat; intrările vechi n-o au).
    val location by produceState(initialValue = r.location, r) {
        val fresh = withContext(Dispatchers.IO) {
            FileLocation.describe(context, r.uri).also { if (it.isNotEmpty()) Recents.updateLocation(context, r.uri, it) }
        }
        if (fresh.isNotEmpty()) value = fresh
    }
    Row(
        Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            Modifier
                .size(44.dp)
                .background(if (isPdf) PdfRed else WordBlue, RoundedCornerShape(12.dp)),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                if (isPdf) Icons.Filled.PictureAsPdf else Icons.Filled.Description,
                contentDescription = if (isPdf) "PDF" else "Word",
                tint = Color.White,
            )
        }
        Spacer(Modifier.width(14.dp))
        Column(Modifier.weight(1f)) {
            Text(r.name, style = MaterialTheme.typography.bodyLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
            if (location.isNotEmpty()) {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(top = 2.dp)) {
                    Icon(
                        Icons.Outlined.Folder,
                        contentDescription = "Locație",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(13.dp),
                    )
                    Spacer(Modifier.width(4.dp))
                    Text(
                        location,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            Text(
                friendlyTime(r.time),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.75f),
            )
        }
        Box {
            var menu by remember { mutableStateOf(false) }
            Tip("Opțiuni") {
                IconButton(onClick = { menu = true }) {
                    Icon(Icons.Filled.MoreVert, contentDescription = "Opțiuni")
                }
            }
            DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                TipMenuItem(
                    text = { Text("Scoate din listă") },
                    tip = "Scoate din listă",
                    onClick = {
                        menu = false
                        onRemove()
                    },
                )
            }
        }
    }
}

/** „azi, 15:30”, „ieri, 09:12” sau „12 dec. 2026”. */
private fun friendlyTime(time: Long): String {
    val ro = Locale.forLanguageTag("ro")
    val then = Calendar.getInstance().apply { timeInMillis = time }
    val now = Calendar.getInstance()
    val hour = SimpleDateFormat("HH:mm", ro).format(Date(time))
    fun sameDay(a: Calendar, b: Calendar) = a.get(Calendar.YEAR) == b.get(Calendar.YEAR) && a.get(Calendar.DAY_OF_YEAR) == b.get(Calendar.DAY_OF_YEAR)
    if (sameDay(then, now)) return "azi, $hour"
    now.add(Calendar.DAY_OF_YEAR, -1)
    if (sameDay(then, now)) return "ieri, $hour"
    return SimpleDateFormat("d MMM yyyy", ro).format(Date(time))
}
