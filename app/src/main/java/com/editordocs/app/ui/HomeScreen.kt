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
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.heightIn
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import com.editordocs.app.Reach
import com.editordocs.app.core.FileSize
import kotlinx.coroutines.Job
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

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun HomeScreen(
    onNewDocument: () -> Unit,
    onOpenFile: (uri: Uri, done: () -> Unit) -> Unit,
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
        if (uri != null) onOpenFile(uri) {}
    }

    val scope = rememberCoroutineScope()
    val snackbar = remember { SnackbarHostState() }
    // Aici ajungi și după ce ai plecat cu „Anulează” încă la vedere: fișierele scoase atunci rămân scoase.
    LaunchedEffect(Unit) { withContext(Dispatchers.IO) { Recents.releasePending(context) } }

    /** Fișierul atins, cât se deschide. */
    var opening by remember { mutableStateOf<Uri?>(null) }
    var openJob by remember { mutableStateOf<Job?>(null) }
    var unreachable by remember { mutableStateOf<Pair<RecentFile, Reach>?>(null) }

    fun openRecent(r: RecentFile) {
        if (opening == r.uri) return
        openJob?.cancel()
        opening = r.uri
        // Verificarea poate dura (ex. fișiere din Google Drive), așa că o facem în fundal.
        openJob = scope.launch {
            val reach = withContext(Dispatchers.IO) { Recents.reach(context, r.uri) }
            if (reach == Reach.OK) {
                onOpenFile(r.uri) { if (opening == r.uri) opening = null }
            } else {
                opening = null
                unreachable = r to reach
            }
        }
    }

    fun remove(r: RecentFile) {
        if (opening == r.uri) {
            openJob?.cancel()
            opening = null
        }
        Recents.remove(context, r.uri)
        recents = Recents.list(context)
        scope.launch {
            snackbar.currentSnackbarData?.dismiss()
            val answer = snackbar.showSnackbar(S.home.removed, actionLabel = S.common.undo, duration = SnackbarDuration.Long)
            if (answer == SnackbarResult.ActionPerformed) {
                Recents.putBack(context, r)
                recents = Recents.list(context)
            }
            withContext(Dispatchers.IO) { Recents.release(context, r.uri) }
        }
    }

    Scaffold(snackbarHost = { SnackbarHost(snackbar) }) { padding ->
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
                // Când aplicația are pagini pe rețelele sociale, logo-ul le deschide sub el, pe rândul lor.
                val hasSocial = remember { SocialLinks.isNotEmpty() }
                var socialOpen by rememberSaveable { mutableStateOf(false) }
                Column(Modifier.padding(top = 12.dp, bottom = 20.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        val logo = Modifier.size(40.dp).clip(RoundedCornerShape(10.dp))
                        if (hasSocial) {
                            Tip(S.home.logoTip) {
                                Image(
                                    painterResource(R.drawable.logo),
                                    contentDescription = S.home.logoDescription,
                                    modifier = logo.clickable { socialOpen = !socialOpen },
                                )
                            }
                        } else {
                            // Numele aplicației e scris alături.
                            Image(painterResource(R.drawable.logo), contentDescription = null, modifier = logo)
                        }
                        Text(
                            stringResource(R.string.app_name),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier
                                .weight(1f)
                                .padding(start = 12.dp, end = 4.dp),
                        )
                        LanguageButton()
                        Tip(S.home.guideTip) {
                            IconButton(onClick = onGuide) {
                                Icon(Icons.AutoMirrored.Outlined.HelpOutline, contentDescription = S.home.guide)
                            }
                        }
                        Tip(S.home.aboutTip) {
                            IconButton(onClick = onAbout) {
                                Icon(Icons.Outlined.Info, contentDescription = S.home.about)
                            }
                        }
                    }
                    if (hasSocial) SocialPanel(visible = socialOpen)
                }
            }
            item {
                val tiles: @Composable (Modifier) -> Unit = { tile ->
                    ActionTile(Icons.AutoMirrored.Filled.NoteAdd, S.home.newDocument, tile, onNewDocument)
                    ActionTile(Icons.Filled.FolderOpen, S.home.open, tile) {
                        openLauncher.launch(arrayOf(FileUtils.MIME_DOCX, FileUtils.MIME_PDF))
                    }
                }
                if (LocalDensity.current.fontScale > 1.5f) {
                    // Text foarte mare: una sub alta, altfel cuvintele s-ar rupe în două.
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) { tiles(Modifier.fillMaxWidth()) }
                } else {
                    // Una lângă alta și la fel de înalte, chiar dacă un singur titlu trece pe rândul doi.
                    Row(Modifier.height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        tiles(Modifier.weight(1f).fillMaxHeight())
                    }
                }
            }
            item {
                // Cu text foarte mare, „Copii de siguranță” trece pe rândul următor.
                FlowRow(
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth().padding(top = 20.dp),
                ) {
                    Text(
                        S.home.recents,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.align(Alignment.CenterVertically),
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
                    opening = opening == r.uri,
                    onClick = { openRecent(r) },
                    onRemove = { remove(r) },
                )
            }
        }
        }
    }

    unreachable?.let { (r, reach) ->
        AlertDialog(
            onDismissRequest = { unreachable = null },
            title = { Text(S.home.cannotOpenTitle) },
            text = { Text(if (reach == Reach.NO_ACCESS) S.home.cannotOpenNoAccess(r.name) else S.home.cannotOpenGone(r.name)) },
            confirmButton = {
                TextButton(onClick = {
                    unreachable = null
                    openRecent(r)
                }) { Text(S.home.tryAgain) }
            },
            dismissButton = {
                TextButton(onClick = {
                    unreachable = null
                    remove(r)
                }) { Text(S.home.remove) }
            },
        )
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
    val shape = RoundedCornerShape(20.dp)
    Card(
        onClick = onClick,
        // Cel puțin 104 dp; cu textul telefonului mărit, dala crește cât îi trebuie.
        modifier = modifier.heightIn(min = 104.dp).background(BrandGradient, shape),
        shape = shape,
        colors = CardDefaults.cardColors(containerColor = Color.Transparent),
    ) {
        Icon(icon, contentDescription = null, tint = Color.White, modifier = Modifier.padding(start = 16.dp, top = 16.dp).size(30.dp))
        Spacer(Modifier.weight(1f))
        Text(
            title,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.SemiBold,
            color = Color.White,
            modifier = Modifier.padding(start = 16.dp, top = 12.dp, end = 16.dp, bottom = 16.dp),
        )
    }
}

@Composable
private fun RecentRow(r: RecentFile, opening: Boolean, onClick: () -> Unit, onRemove: () -> Unit) {
    val isPdf = r.kind == FileKind.PDF
    val context = LocalContext.current
    // Aflăm locația și mărimea din nou la fiecare afișare (fișierul poate fi mutat sau schimbat; intrările vechi nu le au).
    val details by produceState(initialValue = r.location to r.size, r) {
        value = withContext(Dispatchers.IO) {
            val location = FileLocation.describe(context, r.uri)
            val size = Recents.sizeOf(context, r.uri)
            Recents.updateDetails(context, r.uri, location, size)
            location.ifEmpty { r.location } to (if (size > 0) size else r.size)
        }
    }
    val (location, size) = details
    Row(
        Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .semantics { if (opening) stateDescription = S.home.opening }
            .padding(vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            Modifier
                .size(44.dp)
                .background(if (isPdf) PdfRed else WordBlue, RoundedCornerShape(12.dp)),
            contentAlignment = Alignment.Center,
        ) {
            if (opening) {
                CircularProgressIndicator(Modifier.size(24.dp), color = Color.White, strokeWidth = 2.5.dp)
            } else {
                Icon(
                    if (isPdf) Icons.Filled.PictureAsPdf else Icons.Filled.Description,
                    contentDescription = if (isPdf) "PDF" else "Word",
                    tint = Color.White,
                )
            }
        }
        Spacer(Modifier.width(14.dp))
        Column(Modifier.weight(1f)) {
            FileName(r.name)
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
                friendlyTime(r.time) + if (size > 0) " · " + FileSize.text(size, I18n.locale) else "",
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
            IconButton(onClick = { open = true }) {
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
