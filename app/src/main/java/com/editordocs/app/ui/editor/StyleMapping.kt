package com.editordocs.app.ui.editor

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.BaselineShift
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.TextUnitType
import androidx.compose.ui.unit.sp
import com.editordocs.app.core.CharStyle
import com.editordocs.app.core.FontKind
import com.editordocs.app.core.VertAlign
import kotlin.math.roundToInt

/** „Fără evidențiere” ales explicit (diferit de transparentul folosit intern de editor). */
val NO_HIGHLIGHT = Color(0x00FFFFFF)

/** Textul la indice/exponent e afișat mai mic, ca în Word. */
private const val SCRIPT_SCALE = 0.65f

fun hexToColor(hex: String): Color = Color(0xFF000000 or hex.toLong(16))

fun colorToHex(c: Color): String {
    val r = (c.red * 255).roundToInt()
    val g = (c.green * 255).roundToInt()
    val b = (c.blue * 255).roundToInt()
    return "%02X%02X%02X".format(r, g, b)
}

/** Stilul unui caracter din document, ca stil de afișare. [zoom] = sp pe punct. */
fun CharStyle.toSpanStyle(zoom: Float): SpanStyle {
    val decorations = buildList {
        if (underline) add(TextDecoration.Underline)
        if (strike) add(TextDecoration.LineThrough)
    }
    val scripted = vertAlign != VertAlign.NONE
    return SpanStyle(
        fontFamily = AppFonts.family(font),
        fontSize = (sizeHalfPt / 2f * zoom * (if (scripted) SCRIPT_SCALE else 1f)).sp,
        fontWeight = if (bold) FontWeight.Bold else FontWeight.Normal,
        fontStyle = if (italic) FontStyle.Italic else FontStyle.Normal,
        textDecoration = if (decorations.isEmpty()) TextDecoration.None else TextDecoration.combine(decorations),
        color = color?.let { hexToColor(it) } ?: Color.Black,
        background = highlight?.let { hexToColor(it) } ?: Color.Unspecified,
        baselineShift = when (vertAlign) {
            VertAlign.SUPER -> BaselineShift.Superscript
            VertAlign.SUB -> BaselineShift.Subscript
            VertAlign.NONE -> null
        },
    )
}

/** Aplică peste [this] proprietățile stabilite în [s] (cele nespecificate rămân). */
fun CharStyle.applySpan(s: SpanStyle, zoom: Float): CharStyle {
    var r = this
    AppFonts.kindOf(s.fontFamily)?.let { kind -> if (FontKind.of(r.font) != kind) r = r.copy(font = kind.canonical) }
    s.fontWeight?.let { r = r.copy(bold = it.weight >= 600) }
    s.fontStyle?.let { r = r.copy(italic = it == FontStyle.Italic) }
    s.textDecoration?.let { d ->
        r = r.copy(underline = d.contains(TextDecoration.Underline), strike = d.contains(TextDecoration.LineThrough))
    }
    s.baselineShift?.let { b ->
        r = r.copy(
            vertAlign = when {
                b.multiplier > 0.1f -> VertAlign.SUPER
                b.multiplier < -0.1f -> VertAlign.SUB
                else -> VertAlign.NONE
            }
        )
    }
    if (s.fontSize.type == TextUnitType.Sp) {
        val scale = if (r.vertAlign != VertAlign.NONE) SCRIPT_SCALE else 1f
        r = r.copy(sizeHalfPt = (s.fontSize.value / scale / zoom * 2f).roundToInt().coerceIn(2, 3276))
    }
    if (s.color != Color.Unspecified) {
        r = r.copy(color = if (s.color == Color.Black) (r.color.takeIf { it == "000000" }) else colorToHex(s.color))
    }
    when {
        s.background == Color.Unspecified -> {}
        s.background == Color.Transparent -> {} // editorul ascunde temporar fundalul textului selectat
        s.background == NO_HIGHLIGHT || s.background.alpha == 0f -> r = r.copy(highlight = null)
        else -> r = r.copy(highlight = colorToHex(s.background))
    }
    return r
}
