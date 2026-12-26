package com.editordocs.app.ui

import android.content.res.Configuration
import android.net.Uri
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.LocalActivity
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.DatePickerState
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import com.editordocs.app.FileLocation
import com.editordocs.app.Recents
import com.editordocs.app.core.DocProp
import com.editordocs.app.core.FileSize
import com.editordocs.app.core.PropFormat
import com.editordocs.app.core.PropKind
import com.editordocs.app.core.PropPart
import com.editordocs.app.i18n.I18n
import com.editordocs.app.i18n.S
import com.editordocs.app.ui.editor.EditorController
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.time.Instant
import java.time.ZoneId
import java.time.ZoneOffset

private val ABOUT = setOf("title", "subject", "creator", "keywords", "category", "description", "contentStatus", "language", "identifier", "version")
private val HISTORY = setOf("created", "modified", "lastModifiedBy", "lastPrinted", "revision", "TotalTime")
private val COMPANY = setOf("Company", "Manager", "Application", "AppVersion", "Template")

/**
 * Detaliile fișierului: tot ce ține minte .docx-ul despre el (titlu, autor, date, firmă, proprietăți proprii).
 * Ce schimbi intră în document când ieși de aici și în fișier când salvezi. „Anulează” din editor le aduce înapoi.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FileDetailsScreen(controller: EditorController, name: String, uri: Uri?, onClose: () -> Unit) {
    val context = LocalContext.current
    val format = remember(I18n.lang) { PropFormat(ZoneId.systemDefault(), S.details.datePattern) }
    val props = remember { controller.doc.properties() }
    /** Ce ai scris, pe cheia detaliului. */
    val typed = remember { mutableStateMapOf<String, String>() }
    var wrong by remember { mutableStateOf<DocProp?>(null) }

    fun text(p: DocProp) = typed[p.key] ?: format.show(p)
    fun isWrong(p: DocProp) = typed[p.key]?.let { it != format.show(p) && format.raw(p, it) == null } ?: false

    /** Trece în document ce ai scris bine; ce ai pus la loc cum era se scrie exact cum era. */
    fun apply() {
        val good = props.filter { it.key in typed && !isWrong(it) }
        controller.setProperties(good.associate { it.key to if (text(it) == format.show(it)) it.value else format.raw(it, text(it)).orEmpty() })
    }

    fun finish() {
        wrong = props.firstOrNull(::isWrong)
        if (wrong != null) return
        apply()
        onClose()
    }

    // Dacă pleci din aplicație cu ecranul deschis, ce ai scris ajunge în ciorna documentului.
    val lifecycle = (LocalActivity.current as? ComponentActivity)?.lifecycle
    DisposableEffect(lifecycle) {
        val observer = LifecycleEventObserver { _, event -> if (event == Lifecycle.Event.ON_PAUSE) apply() }
        lifecycle?.addObserver(observer)
        onDispose { lifecycle?.removeObserver(observer) }
    }

    BackHandler { finish() }

    val place by produceState("" to 0L, uri) {
        if (uri != null) value = withContext(Dispatchers.IO) { FileLocation.describe(context, uri) to Recents.sizeOf(context, uri) }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(S.details.title, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                navigationIcon = {
                    Tip(S.common.backTip) {
                        IconButton(onClick = { finish() }) { Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = S.common.back) }
                    }
                },
                actions = {
                    Tip(S.details.doneTip) { TextButton(onClick = { finish() }) { Text(S.details.done) } }
                },
            )
        },
    ) { padding ->
        Box(
            Modifier
                .fillMaxSize()
                .padding(padding)
                .consumeWindowInsets(padding)
                .imePadding(),
            contentAlignment = Alignment.TopCenter,
        ) {
            Column(
                Modifier
                    .widthIn(max = 640.dp)
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Text(S.details.note, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)

                SectionTitle(S.details.fileSection)
                ReadOnly(S.details.fileName, name)
                val (location, size) = place
                if (location.isNotEmpty()) ReadOnly(S.home.location, FileLocation.localize(location))
                if (size > 0) ReadOnly(S.details.fileSize, FileSize.text(size, I18n.locale))
                if (uri == null) ReadOnly(S.home.location, S.details.notSavedYet)

                val field: @Composable (DocProp) -> Unit = { p ->
                    PropField(p, text(p), isWrong(p), format) { typed[p.key] = it }
                }
                val standard = props.filter { it.part != PropPart.CUSTOM }
                SectionTitle(S.details.aboutSection)
                standard.filter { it.name in ABOUT }.forEach { field(it) }
                SectionTitle(S.details.historySection)
                standard.filter { it.name in HISTORY }.forEach { field(it) }
                SectionTitle(S.details.companySection)
                standard.filter { it.name in COMPANY }.forEach { field(it) }

                val own = props.filter { it.part == PropPart.CUSTOM }
                if (own.isNotEmpty()) {
                    SectionTitle(S.details.customSection)
                    own.forEach { field(it) }
                }

                // Numărătorile și cele tehnice: Word le recalculează singur; le arătăm doar la cerere.
                val other = standard.filter { it.name !in ABOUT && it.name !in HISTORY && it.name !in COMPANY }
                if (other.isNotEmpty()) {
                    var showOther by remember { mutableStateOf(false) }
                    TextButton(onClick = { showOther = !showOther }) { Text(if (showOther) S.details.hideOther else S.details.showOther) }
                    if (showOther) other.forEach { field(it) }
                }
            }
        }
    }

    wrong?.let { p ->
        AlertDialog(
            onDismissRequest = { wrong = null },
            title = { Text(S.details.wrongTitle) },
            text = { Text(S.details.wrongText(label(p)) + " " + hint(p, format)) },
            confirmButton = { TextButton(onClick = { wrong = null }) { Text(S.details.fix) } },
            dismissButton = {
                TextButton(onClick = {
                    props.filter(::isWrong).forEach { typed.remove(it.key) }
                    finish()
                }) { Text(S.details.dropChange) }
            },
        )
    }
}

private fun label(p: DocProp): String = if (p.part == PropPart.CUSTOM) p.name else S.details.label(p.name)

/** Cum trebuie scris câmpul. */
private fun hint(p: DocProp, format: PropFormat): String =
    if (p.kind == PropKind.DATE) S.details.dateHint(format.example()) else S.details.numberHint

@Composable
private fun SectionTitle(text: String) {
    Text(
        text,
        style = MaterialTheme.typography.titleSmall,
        color = MaterialTheme.colorScheme.primary,
        modifier = Modifier.padding(top = 14.dp),
    )
}

@Composable
private fun ReadOnly(label: String, value: String) {
    Column(Modifier.fillMaxWidth()) {
        Text(label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(value, style = MaterialTheme.typography.bodyLarge)
    }
}

@Composable
private fun PropField(p: DocProp, text: String, wrong: Boolean, format: PropFormat, onChange: (String) -> Unit) {
    when (p.kind) {
        PropKind.READ_ONLY -> if (p.value.isNotEmpty()) ReadOnly(label(p), p.value)
        PropKind.BOOL -> {
            val on = text == "true" || text == "1"
            Row(
                Modifier
                    .fillMaxWidth()
                    .toggleable(value = on, role = Role.Switch) { onChange(it.toString()) }
                    .padding(vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(label(p), Modifier.weight(1f))
                Switch(checked = on, onCheckedChange = null)
            }
        }
        else -> {
            var picking by remember { mutableStateOf(false) }
            OutlinedTextField(
                value = text,
                onValueChange = onChange,
                label = { Text(label(p)) },
                isError = wrong,
                supportingText = if (wrong) {
                    { Text(hint(p, format)) }
                } else null,
                singleLine = p.kind != PropKind.TEXT || p.name in setOf("title", "creator", "lastModifiedBy", "Company", "Manager"),
                maxLines = if (p.kind == PropKind.TEXT) 5 else 1,
                keyboardOptions = KeyboardOptions(
                    keyboardType = when (p.kind) {
                        PropKind.INTEGER -> KeyboardType.Number
                        PropKind.DECIMAL -> KeyboardType.Decimal
                        else -> KeyboardType.Text
                    }
                ),
                trailingIcon = if (p.kind == PropKind.DATE) {
                    {
                        Tip(S.details.pickDate) {
                            IconButton(onClick = { picking = true }) { Icon(Icons.Outlined.CalendarMonth, contentDescription = S.details.pickDate) }
                        }
                    }
                } else null,
                modifier = Modifier.fillMaxWidth(),
            )
            if (picking) DayDialog(text, format, onDismiss = { picking = false }) {
                picking = false
                onChange(it)
            }
        }
    }
}

/** Calendarul: schimbă ziua și păstrează ora din câmp. E în limba aplicației, chiar dacă telefonul e în alta. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun DayDialog(text: String, format: PropFormat, onDismiss: () -> Unit, onPick: (String) -> Unit) {
    val state = remember {
        DatePickerState(
            locale = I18n.locale,
            initialSelectedDateMillis = format.day(text)?.atStartOfDay()?.toInstant(ZoneOffset.UTC)?.toEpochMilli(),
        )
    }
    val context = LocalContext.current
    val localized = remember(context, I18n.lang) {
        context.createConfigurationContext(Configuration(context.resources.configuration).apply { setLocale(I18n.locale) })
    }
    DatePickerDialog(
        onDismissRequest = onDismiss,
        confirmButton = {
            TextButton(
                enabled = state.selectedDateMillis != null,
                onClick = { state.selectedDateMillis?.let { onPick(format.withDay(text, Instant.ofEpochMilli(it).atOffset(ZoneOffset.UTC).toLocalDate())) } },
            ) { Text(S.details.done) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(S.common.cancel) } },
    ) {
        // Fereastra are contextul ei, în limba telefonului: îl schimbăm înăuntru.
        CompositionLocalProvider(LocalContext provides localized, LocalConfiguration provides localized.resources.configuration) {
            DatePicker(state)
        }
    }
}
