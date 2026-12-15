package com.editordocs.app.ui

import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.outlined.Translate
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.widthIn
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.res.stringResource
import com.editordocs.app.i18n.S
import com.editordocs.app.i18n.Lang
import com.editordocs.app.i18n.I18n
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
import androidx.compose.material3.TextButton
import androidx.compose.material.icons.outlined.History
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
import com.editordocs.app.ListOrder
import com.editordocs.app.RecentFilter
import com.editordocs.app.RecentSort
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.material3.FilterChip
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

private val WordBlue = Color(0xFF2B579A)
private val PdfRed = Color(0xFFC62828)

@Composable
fun HomeScreen(
    onNewDocument: () -> Unit,
    onOpenFile: (Uri) -> Unit,
    onAbout: () -> Unit,
    onGuide: () -> Unit,
    onBackups: () -> Unit,
) {
    val context = LocalContext.current
    var recents by remember { mutableStateOf(Recents.list(context)) }
    var sort by remember { mutableStateOf(ListOrder.recentSort(context)) }
    var filter by remember { mutableStateOf(ListOrder.recentFilter(context)) }
    // Limba face parte din cheie: numele de locații traduse se ordonează altfel.
    val shown = remember(recents, sort, filter, I18n.lang) {
        ListOrder.arrange(recents, sort, filter) { FileLocation.localize(it.location) }
    }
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
                Toast.makeText(context, S.home.cannotOpenAnymore(r.name), Toast.LENGTH_LONG).show()
                Recents.remove(context, r.uri)
                recents = Recents.list(context)
            }
        }
    }

    Scaffold { padding ->
        // Pe tabletă (sau telefon întors) conținutul nu se întinde pe toată lățimea: rămâne o coloană centrată.
        Box(
            Modifier
                .fillMaxSize()
                .padding(padding),
            contentAlignment = Alignment.TopCenter,
        ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxHeight()
                .widthIn(max = 640.dp)
                .fillMaxWidth(),
            contentPadding = PaddingValues(horizontal = 20.dp, vertical = 16.dp),
        ) {
            item {
                // Rândul de sus: logo-ul și numele, apoi limba, ghidul și Despre.
                // Iconițele sociale se deschid sub el, pe rândul lor (nu se mai înghesuie aici).
                var socialOpen by rememberSaveable { mutableStateOf(false) }
                Column(Modifier.padding(top = 12.dp, bottom = 20.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Tip(S.home.logoTip) {
                            Image(
                                painterResource(R.drawable.logo),
                                contentDescription = S.home.logoDescription,
                                modifier = Modifier
                                    .size(40.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .clickable { socialOpen = !socialOpen },
                            )
                        }
                        Text(
                            stringResource(R.string.app_name),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier
                                .weight(1f)
                                .padding(horizontal = 12.dp),
                        )
                        LanguageButton()
                        Tip(S.home.guideTip) {
                            IconButton(onClick = onGuide, modifier = Modifier.size(40.dp)) {
                                Icon(Icons.AutoMirrored.Outlined.HelpOutline, contentDescription = S.home.guide)
                            }
                        }
                        Tip(S.home.aboutTip) {
                            IconButton(onClick = onAbout, modifier = Modifier.size(40.dp)) {
                                Icon(Icons.Outlined.Info, contentDescription = S.home.about)
                            }
                        }
                    }
                    SocialPanel(visible = socialOpen)
                }
            }
            item {
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    ActionTile(
                        icon = Icons.AutoMirrored.Filled.NoteAdd,
                        title = S.home.newDocument,
                        modifier = Modifier.weight(1f),
                        onClick = onNewDocument,
                    )
                    ActionTile(
                        icon = Icons.Filled.FolderOpen,
                        title = S.home.open,
                        modifier = Modifier.weight(1f),
                        onClick = { openLauncher.launch(arrayOf(FileUtils.MIME_DOCX, FileUtils.MIME_PDF)) },
                    )
                }
            }
            item {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.padding(top = 20.dp, bottom = 0.dp),
                ) {
                    Text(
                        S.home.recents,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.weight(1f),
                    )
                    Tip(S.home.backupsTip) {
                        TextButton(onClick = onBackups) {
                            Icon(Icons.Outlined.History, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(S.home.backups, style = MaterialTheme.typography.labelLarge)
                        }
                    }
                }
            }
            if (recents.size >= 2) {
                item {
                    // Filtrul apare doar când are sens: sunt și documente Word, și PDF-uri (sau e deja ales).
                    val mixed = recents.any { it.kind == FileKind.PDF } && recents.any { it.kind == FileKind.DOCX }
                    RecentsControls(
                        sort = sort,
                        filter = filter,
                        showFilter = mixed || filter != RecentFilter.ALL,
                        onSort = {
                            sort = it
                            ListOrder.setRecentSort(context, it)
                        },
                        onFilter = {
                            filter = it
                            ListOrder.setRecentFilter(context, it)
                        },
                    )
                }
            }
            if (recents.isNotEmpty() && shown.isEmpty()) {
                item {
                    Text(
                        S.home.filterEmpty,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(vertical = 8.dp),
                    )
                }
            }
            if (recents.isEmpty()) {
                item {
                    Text(
                        S.home.recentsEmpty,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(vertical = 8.dp),
                    )
                }
            }
            items(shown, key = { it.uri.toString() }) { r ->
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
}

/** Sortarea și filtrul Word / PDF de deasupra listei Recente. */
@OptIn(ExperimentalLayoutApi::class, androidx.compose.material3.ExperimentalMaterial3Api::class)
@Composable
private fun RecentsControls(
    sort: RecentSort,
    filter: RecentFilter,
    showFilter: Boolean,
    onSort: (RecentSort) -> Unit,
    onFilter: (RecentFilter) -> Unit,
) {
    // Două rânduri fixe: filtrul sus, sortarea dedesubt. Așa butonul de sortare stă mereu în același loc,
    // oricât de lung e numele ordinii alese. Pe ecran îngust sau cu text mărit, filtrele trec pe rândul următor.
    Column(Modifier.fillMaxWidth().padding(top = 4.dp, bottom = 4.dp)) {
        if (showFilter) {
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                for (f in RecentFilter.entries) {
                    Tip(S.home.filterTip) {
                        FilterChip(
                            selected = filter == f,
                            onClick = { onFilter(f) },
                            label = {
                                Text(
                                    when (f) {
                                        RecentFilter.ALL -> S.home.filterAll
                                        RecentFilter.WORD -> "Word"
                                        RecentFilter.PDF -> "PDF"
                                    }
                                )
                            },
                        )
                    }
                }
            }
        }
        SortButton(
            tip = S.home.sortTip,
            current = sort,
            options = RecentSort.entries,
            label = {
                when (it) {
                    RecentSort.RECENT -> S.home.sortRecent
                    RecentSort.NAME_AZ -> S.home.sortNameAz
                    RecentSort.NAME_ZA -> S.home.sortNameZa
                    RecentSort.TYPE -> S.home.sortType
                    RecentSort.LOCATION -> S.home.sortLocation
                }
            },
            onSelect = onSort,
            // Iconița de sortare aliniată cu marginea filtrului și a listei.
            contentPadding = PaddingValues(start = 0.dp, end = 8.dp),
        )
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
                        contentDescription = S.home.location,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(13.dp),
                    )
                    Spacer(Modifier.width(4.dp))
                    Text(
                        FileLocation.localize(location),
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
            Tip(S.home.optionsTip) {
                IconButton(onClick = { menu = true }) {
                    Icon(Icons.Filled.MoreVert, contentDescription = S.home.options)
                }
            }
            DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                TipMenuItem(
                    text = { Text(S.home.removeFromList) },
                    tip = S.home.removeFromListTip,
                    onClick = {
                        menu = false
                        onRemove()
                    },
                )
            }
        }
    }
}

/** Butonul de limbă: un meniu cu Română / English. Schimbarea se vede imediat. */
@Composable
private fun LanguageButton() {
    val context = LocalContext.current
    Box {
        var open by remember { mutableStateOf(false) }
        Tip(S.home.languageTip) {
            IconButton(onClick = { open = true }, modifier = Modifier.size(40.dp)) {
                Icon(Icons.Outlined.Translate, contentDescription = S.home.languageTip)
            }
        }
        DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
            Lang.entries.forEach { lang ->
                val current = lang == I18n.lang
                TipMenuItem(
                    text = {
                        Text(
                            lang.nativeName,
                            fontWeight = if (current) FontWeight.SemiBold else FontWeight.Normal,
                            modifier = Modifier.width(110.dp),
                        )
                    },
                    tip = lang.tip,
                    leadingIcon = {
                        Text(lang.code.uppercase(), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                    },
                    trailingIcon = if (current) {
                        { Icon(Icons.Filled.Check, contentDescription = null, tint = MaterialTheme.colorScheme.primary) }
                    } else null,
                    onClick = {
                        open = false
                        I18n.set(context, lang)
                    },
                )
            }
        }
    }
}

/** „azi, 15:30”, „ieri, 09:12” sau „12 dec. 2026”. */
private fun friendlyTime(time: Long): String {
    val locale = I18n.locale
    val then = Calendar.getInstance().apply { timeInMillis = time }
    val now = Calendar.getInstance()
    val hour = SimpleDateFormat("HH:mm", locale).format(Date(time))
    fun sameDay(a: Calendar, b: Calendar) = a.get(Calendar.YEAR) == b.get(Calendar.YEAR) && a.get(Calendar.DAY_OF_YEAR) == b.get(Calendar.DAY_OF_YEAR)
    if (sameDay(then, now)) return S.home.today(hour)
    now.add(Calendar.DAY_OF_YEAR, -1)
    if (sameDay(then, now)) return S.home.yesterday(hour)
    return SimpleDateFormat("d MMM yyyy", locale).format(Date(time))
}
