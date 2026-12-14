package com.editordocs.app.ui.editor

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.FormatAlignLeft
import androidx.compose.material.icons.automirrored.filled.FormatAlignRight
import androidx.compose.material.icons.automirrored.filled.FormatIndentDecrease
import androidx.compose.material.icons.automirrored.filled.FormatIndentIncrease
import androidx.compose.material.icons.automirrored.filled.FormatListBulleted
import androidx.compose.material.icons.automirrored.filled.Redo
import androidx.compose.material.icons.automirrored.filled.Undo
import androidx.compose.material.icons.filled.FormatAlignCenter
import androidx.compose.material.icons.filled.FormatAlignJustify
import androidx.compose.material.icons.filled.FormatBold
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.TextFields
import androidx.compose.material.icons.filled.FormatColorFill
import androidx.compose.material.icons.filled.FormatColorText
import androidx.compose.material.icons.filled.FormatItalic
import androidx.compose.material.icons.filled.FormatLineSpacing
import androidx.compose.material.icons.filled.FormatListNumbered
import androidx.compose.material.icons.filled.FormatStrikethrough
import androidx.compose.material.icons.filled.FormatUnderlined
import androidx.compose.material.icons.filled.Subscript
import androidx.compose.material.icons.filled.Superscript
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconToggleButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.editordocs.app.ui.Tip
import com.editordocs.app.ui.TipMenuItem
import androidx.compose.ui.unit.sp
import com.editordocs.app.core.FontKind
import com.editordocs.app.core.VertAlign

private val TextColors = listOf(
    "Automat (negru)" to Color.Black,
    "Gri închis" to Color(0xFF595959),
    "Roșu" to Color(0xFFC00000),
    "Roșu aprins" to Color(0xFFFF0000),
    "Portocaliu" to Color(0xFFED7D31),
    "Galben închis" to Color(0xFFBF8F00),
    "Verde" to Color(0xFF00B050),
    "Verde închis" to Color(0xFF375623),
    "Albastru" to Color(0xFF0070C0),
    "Albastru închis" to Color(0xFF002060),
    "Mov" to Color(0xFF7030A0),
)

/** Culorile de evidențiere din Word. */
private val HighlightColors = listOf(
    "Fără" to NO_HIGHLIGHT,
    "Galben" to Color(0xFFFFFF00),
    "Verde" to Color(0xFF00FF00),
    "Turcoaz" to Color(0xFF00FFFF),
    "Roz" to Color(0xFFFF00FF),
    "Albastru" to Color(0xFF0000FF),
    "Roșu" to Color(0xFFFF0000),
    "Gri deschis" to Color(0xFFC0C0C0),
)

private val FontSizes = listOf(8, 9, 10, 10.5f, 11, 12, 14, 16, 18, 20, 22, 24, 28, 36, 48, 72).map { it.toFloat() }

private val LineSpacings = listOf("1,0" to 240, "1,15" to 276, "1,5" to 360, "2,0" to 480, "2,5" to 600, "3,0" to 720)

/** Bara de formatare, jos deasupra tastaturii; apare doar cât editezi un paragraf. */
@Composable
fun FormatToolbar(controller: EditorController) {
    // Citim revizia ca bara să se actualizeze după fiecare schimbare.
    @Suppress("UNUSED_VARIABLE") val rev = controller.revision
    val editor = controller.editor
    val enabled = controller.active != null && editor != null
    // currentSpanStyle se schimbă când muți cursorul; îl citim ca să se reafișeze bara.
    @Suppress("UNUSED_VARIABLE") val span = editor?.currentSpanStyle
    val f = controller.activeFormat
    val doc = controller.doc

    var panel by remember { mutableStateOf(Panel.NONE) }
    val keyboard = androidx.compose.ui.platform.LocalSoftwareKeyboardController.current
    val focus = androidx.compose.ui.platform.LocalFocusManager.current

    Column(
        Modifier
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.surfaceContainer)
    ) {
        HorizontalDivider()
        // ---- Panoul ales (deasupra barei principale) ----
        if (panel == Panel.TEXT) {
            ToolRow {
            // Stilul paragrafului
            TextMenu(
                tip = "Stil",
                label = if (enabled) doc.styles.displayName(f?.styleId) else "Stil",
                enabled = enabled,
                width = 116,
            ) { close ->
                styleChoices(controller).forEach { (id, name, level) ->
                    TipMenuItem(
                        tip = styleTip(name, level),
                        text = {
                            Text(
                                name,
                                fontWeight = if (level != null) FontWeight.Bold else FontWeight.Normal,
                                fontSize = when (level) { 0 -> 20.sp; 1 -> 18.sp; 2 -> 16.sp; null -> 14.sp; else -> 15.sp },
                            )
                        },
                        onClick = {
                            close()
                            controller.setParagraphStyle(id)
                        },
                    )
                }
            }

            // Fontul
            TextMenu(tip = "Font", label = if (enabled) controller.currentFontName else "Font", enabled = enabled, width = 112) { close ->
                FontKind.entries.forEach { kind ->
                    TipMenuItem(
                        tip = fontTip(kind),
                        text = { Text(kind.displayName, fontFamily = AppFonts.family(kind)) },
                        onClick = {
                            close()
                            controller.setFont(kind)
                        },
                    )
                }
            }

            // Mărimea
            TextMenu(tip = "Mărime", label = if (enabled) formatSize(controller.currentSizePt) else "12", enabled = enabled, width = 52) { close ->
                FontSizes.forEach { size ->
                    TipMenuItem(
                        tip = sizeTip(size),
                        text = { Text(formatSize(size)) },
                        onClick = {
                            close()
                            controller.setFontSize(size)
                        },
                    )
                }
            }
            Sep()
            Toggle(Icons.Filled.FormatStrikethrough, "Tăiat", enabled && controller.isStrike, enabled) { controller.toggleStrike() }
            Toggle(Icons.Filled.Superscript, "Exponent", enabled && controller.vertAlign == VertAlign.SUPER, enabled) {
                controller.setVertAlign(VertAlign.SUPER)
            }
            Toggle(Icons.Filled.Subscript, "Indice", enabled && controller.vertAlign == VertAlign.SUB, enabled) {
                controller.setVertAlign(VertAlign.SUB)
            }
            }
            HorizontalDivider()
        }
        if (panel == Panel.PARAGRAPH) {
            ToolRow {
            val align = f?.align
            Toggle(Icons.AutoMirrored.Filled.FormatAlignLeft, "Aliniere la stânga", enabled && align == "left", enabled) {
                controller.setAlignment("left")
            }
            Toggle(Icons.Filled.FormatAlignCenter, "Centrat", enabled && align == "center", enabled) {
                controller.setAlignment("center")
            }
            Toggle(Icons.AutoMirrored.Filled.FormatAlignRight, "Aliniere la dreapta", enabled && align == "right", enabled) {
                controller.setAlignment("right")
            }
            Toggle(Icons.Filled.FormatAlignJustify, "Aliniere stânga-dreapta", enabled && align == "both", enabled) {
                controller.setAlignment("both")
            }
            Sep()
            val isList = f?.numId != null && f.numId != "0"
            val isBullet = isList && doc.numbering.isBullet(f!!.numId!!, f.ilvl)
            Toggle(Icons.AutoMirrored.Filled.FormatListBulleted, "Listă cu buline", enabled && isBullet, enabled) {
                controller.toggleList(bullet = true)
            }
            Toggle(Icons.Filled.FormatListNumbered, "Listă numerotată", enabled && isList && !isBullet, enabled) {
                controller.toggleList(bullet = false)
            }
            Tip("Micșorează retragerea") {
                IconButton(onClick = { controller.changeIndent(-1) }, enabled = enabled) {
                    Icon(Icons.AutoMirrored.Filled.FormatIndentDecrease, contentDescription = "Micșorează retragerea")
                }
            }
            Tip("Mărește retragerea") {
                IconButton(onClick = { controller.changeIndent(1) }, enabled = enabled) {
                    Icon(Icons.AutoMirrored.Filled.FormatIndentIncrease, contentDescription = "Mărește retragerea")
                }
            }
            IconMenu(Icons.Filled.FormatLineSpacing, "Spațiere între rânduri", enabled) { close ->
                LineSpacings.forEach { (label, value) ->
                    val current = f != null && f.lineRule == "auto" && f.line == value
                    TipMenuItem(
                        tip = spacingTip(label, value),
                        text = { Text(if (current) "$label  ✓" else label) },
                        onClick = {
                            close()
                            controller.setLineSpacing(value)
                        },
                    )
                }
            }
            Sep()
            Tip("Pagină nouă") {
                TextButton(onClick = { controller.togglePageBreakBefore() }, enabled = enabled) {
                    Text(if (f?.pageBreakBefore == true) "Pagină nouă ✓" else "Pagină nouă")
                }
            }
            }
            HorizontalDivider()
        }
        // ---- Bara principală (butonul ✓ „Gata” stă fix în dreapta, mereu vizibil) ----
        Row(verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.weight(1f)) {
        ToolRow {
            Toggle(Icons.Filled.FormatBold, "Îngroșat", enabled && controller.isBold, enabled) { controller.toggleBold() }
            Toggle(Icons.Filled.FormatItalic, "Cursiv", enabled && controller.isItalic, enabled) { controller.toggleItalic() }
            Toggle(Icons.Filled.FormatUnderlined, "Subliniat", enabled && controller.isUnderline, enabled) { controller.toggleUnderline() }
            IconMenu(Icons.Filled.FormatColorText, "Culoare text", enabled) { close ->
                TextColors.forEach { (label, color) ->
                    TipMenuItem(
                        tip = if (color == Color.Black) "Automat: culoarea obișnuită a textului (negru). Scoate o culoare pusă înainte."
                        else "Literele textului selectat devin: ${label.lowercase()}.",
                        text = { Text(label) },
                        leadingIcon = { ColorDot(color) },
                        onClick = {
                            close()
                            controller.setColor(color)
                        },
                    )
                }
            }
            IconMenu(Icons.Filled.FormatColorFill, "Evidențiere", enabled) { close ->
                HighlightColors.forEach { (label, color) ->
                    TipMenuItem(
                        tip = if (color == NO_HIGHLIGHT) "Fără: scoate evidențierea de pe textul selectat."
                        else "Textul selectat primește fundal ${label.lowercase()}, ca un marker.",
                        text = { Text(label) },
                        leadingIcon = { ColorDot(color) },
                        onClick = {
                            close()
                            controller.setHighlight(color)
                        },
                    )
                }
            }
            Sep()
            Toggle(Icons.Filled.TextFields, "Text: stil, font, mărime", panel == Panel.TEXT, enabled) {
                panel = if (panel == Panel.TEXT) Panel.NONE else Panel.TEXT
            }
            Toggle(Icons.Filled.FormatAlignJustify, "Paragraf: aliniere, liste, spațiere", panel == Panel.PARAGRAPH, enabled) {
                panel = if (panel == Panel.PARAGRAPH) Panel.NONE else Panel.PARAGRAPH
            }
            Sep()
            Tip("Notă de subsol") {
                TextButton(onClick = { controller.insertFootnote() }, enabled = enabled && controller.canInsertFootnote) {
                    Text("Notă¹")
                }
            }
        }
        }
            VerticalDivider(Modifier.height(28.dp))
            Tip("Gata") {
                IconButton(onClick = {
                    controller.deactivate()
                    focus.clearFocus()
                    keyboard?.hide()
                }) {
                    Icon(Icons.Filled.Check, contentDescription = "Gata", tint = MaterialTheme.colorScheme.primary)
                }
            }
        }
    }
}

private enum class Panel { NONE, TEXT, PARAGRAPH }

@Composable
private fun ToolRow(content: @Composable androidx.compose.foundation.layout.RowScope.() -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState())
            .padding(horizontal = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
        content = content,
    )
}

private fun formatSize(pt: Float): String =
    if (pt % 1f == 0f) pt.toInt().toString() else String.format(java.util.Locale.ROOT, "%.1f", pt).replace('.', ',')

/** Stilurile oferite în meniu: (id, nume afișat, nivel de titlu). */
private fun styleChoices(controller: EditorController): List<Triple<String, String, Int?>> {
    val styles = controller.doc.styles
    val all = styles.paragraphStyles.filter { !it.hidden }
    val quick = all.filter { it.quickFormat || it.isDefault }.ifEmpty { all }
    val wanted = (quick + all.filter { styles.headingLevel(it.id) in 1..3 }).distinctBy { it.id }
    return wanted
        .map { Triple(it.id, styles.displayName(it.id), styles.headingLevel(it.id)) }
        .sortedWith(compareBy({ if (it.third == null) if (it.second == "Normal") -1 else 100 else it.third }, { it.second }))
        .take(30)
}

/** Explicațiile pentru opțiunile din meniuri (apăsare lungă). */
private fun styleTip(name: String, level: Int?): String = when {
    level == null && name == "Normal" -> "Normal: stilul obișnuit pentru textul documentului."
    level == null -> "Stilul „$name” din document: fontul, mărimea și spațierea lui se aplică întregului paragraf."
    level == 0 -> "„$name”: titlul principal al documentului. Nu apare de obicei în cuprins."
    else -> "„$name”: titlu de nivel $level. Apare în cuprins" +
        (if (level == 1) " (de exemplu titlul unui capitol)." else ", sub titlurile de nivel ${level - 1}.")
}

private fun fontTip(kind: FontKind): String = when (kind) {
    FontKind.SERIF -> "Times New Roman: fontul clasic, cu „piciorușe”, cerut des la lucrări și referate."
    FontKind.SANS -> "Arial: font simplu, fără „piciorușe”, ușor de citit pe ecran."
    FontKind.CALIBRI -> "Calibri: fontul obișnuit din Word-urile noi, rotunjit și aerisit."
    FontKind.MONO -> "Courier New: toate literele au aceeași lățime, ca la mașina de scris (bun pentru cod)."
}

private fun sizeTip(size: Float): String {
    val s = formatSize(size)
    return when {
        size < 10f -> "$s puncte: literă foarte mică (pentru note sau detalii)."
        size < 12f -> "$s puncte: literă mică (de exemplu pentru notele de subsol)."
        size == 12f -> "12 puncte: mărimea obișnuită pentru textul unei lucrări."
        size <= 16f -> "$s puncte: puțin mai mare decât textul obișnuit (bun pentru titluri)."
        else -> "$s puncte: literă mare, pentru titluri sau coperți."
    }
}

private fun spacingTip(label: String, value: Int): String = when (value) {
    240 -> "Spațiere $label: rândurile stau cât mai aproape (la un rând)."
    276 -> "Spațiere $label: puțin mai aerisit decât la un rând (ca în Word-urile noi)."
    360 -> "Spațiere $label (un rând și jumătate): cerută des la lucrări de licență."
    480 -> "Spațiere $label: un rând liber între rânduri (la două rânduri)."
    else -> "Spațiere $label: distanță foarte mare între rânduri."
}

@Composable
private fun Sep() {
    VerticalDivider(Modifier.height(28.dp).padding(horizontal = 2.dp))
}

@Composable
private fun Toggle(icon: ImageVector, description: String, checked: Boolean, enabled: Boolean, onClick: () -> Unit) {
    Tip(description) {
        IconToggleButton(checked = checked, onCheckedChange = { onClick() }, enabled = enabled) {
            Icon(icon, contentDescription = description)
        }
    }
}

@Composable
private fun IconMenu(
    icon: ImageVector,
    description: String,
    enabled: Boolean,
    items: @Composable (close: () -> Unit) -> Unit,
) {
    Box {
        var open by remember { mutableStateOf(false) }
        Tip(description) {
            IconButton(onClick = { open = true }, enabled = enabled) { Icon(icon, contentDescription = description) }
        }
        DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
            items { open = false }
        }
    }
}

@Composable
private fun TextMenu(
    tip: String,
    label: String,
    enabled: Boolean,
    width: Int,
    items: @Composable (close: () -> Unit) -> Unit,
) {
    Box {
        var open by remember { mutableStateOf(false) }
        Tip(tip) {
            TextButton(onClick = { open = true }, enabled = enabled, modifier = Modifier.width(width.dp)) {
                Text(label, maxLines = 1, softWrap = false, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis)
            }
        }
        DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
            items { open = false }
        }
    }
}

@Composable
private fun ColorDot(color: Color) {
    val shown = if (color.alpha == 0f) Color.White else color
    Box(
        Modifier
            .size(20.dp)
            .background(shown, CircleShape)
            .border(1.dp, Color.Gray, CircleShape)
    ) {
        if (color.alpha == 0f) {
            Text("✕", fontSize = 12.sp, color = Color.Gray, modifier = Modifier.align(Alignment.Center))
        }
    }
}
