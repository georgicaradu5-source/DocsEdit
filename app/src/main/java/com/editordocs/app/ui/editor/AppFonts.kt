package com.editordocs.app.ui.editor

import android.content.Context
import android.graphics.Typeface
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.core.content.res.ResourcesCompat
import com.editordocs.app.R
import com.editordocs.app.core.FontKind

/**
 * Fonturile incluse în aplicație, ca documentele să arate la fel pe orice telefon
 * (nu cu fontul ales în tema telefonului).
 */
object AppFonts {
    val serif = FontFamily(
        Font(R.font.liberation_serif_regular, FontWeight.Normal, FontStyle.Normal),
        Font(R.font.liberation_serif_bold, FontWeight.Bold, FontStyle.Normal),
        Font(R.font.liberation_serif_italic, FontWeight.Normal, FontStyle.Italic),
        Font(R.font.liberation_serif_bold_italic, FontWeight.Bold, FontStyle.Italic),
    )
    val sans = FontFamily(
        Font(R.font.liberation_sans_regular, FontWeight.Normal, FontStyle.Normal),
        Font(R.font.liberation_sans_bold, FontWeight.Bold, FontStyle.Normal),
        Font(R.font.liberation_sans_italic, FontWeight.Normal, FontStyle.Italic),
        Font(R.font.liberation_sans_bold_italic, FontWeight.Bold, FontStyle.Italic),
    )
    val calibri = FontFamily(
        Font(R.font.carlito_regular, FontWeight.Normal, FontStyle.Normal),
        Font(R.font.carlito_bold, FontWeight.Bold, FontStyle.Normal),
        Font(R.font.carlito_italic, FontWeight.Normal, FontStyle.Italic),
        Font(R.font.carlito_bold_italic, FontWeight.Bold, FontStyle.Italic),
    )

    fun family(kind: FontKind): FontFamily = when (kind) {
        FontKind.SERIF -> serif
        FontKind.SANS -> sans
        FontKind.CALIBRI -> calibri
        FontKind.MONO -> FontFamily.Monospace
    }

    fun family(fontName: String): FontFamily = family(FontKind.of(fontName))

    fun kindOf(family: FontFamily?): FontKind? = when (family) {
        serif -> FontKind.SERIF
        sans -> FontKind.SANS
        calibri -> FontKind.CALIBRI
        FontFamily.Monospace -> FontKind.MONO
        else -> null
    }

    // ---------- Pentru desenarea PDF-ului (Android Canvas) ----------

    private val typefaces = java.util.concurrent.ConcurrentHashMap<String, Typeface>()

    fun typeface(context: Context, kind: FontKind, bold: Boolean, italic: Boolean): Typeface {
        val key = "$kind-$bold-$italic"
        typefaces[key]?.let { return it }
        val res = when (kind) {
            FontKind.SERIF -> pick(bold, italic, R.font.liberation_serif_regular, R.font.liberation_serif_bold, R.font.liberation_serif_italic, R.font.liberation_serif_bold_italic)
            FontKind.SANS -> pick(bold, italic, R.font.liberation_sans_regular, R.font.liberation_sans_bold, R.font.liberation_sans_italic, R.font.liberation_sans_bold_italic)
            FontKind.CALIBRI -> pick(bold, italic, R.font.carlito_regular, R.font.carlito_bold, R.font.carlito_italic, R.font.carlito_bold_italic)
            FontKind.MONO -> null
        }
        val tf = res?.let { ResourcesCompat.getFont(context, it) }
            ?: Typeface.create(Typeface.MONOSPACE, (if (bold) Typeface.BOLD else 0) or (if (italic) Typeface.ITALIC else 0))
        typefaces[key] = tf
        return tf
    }

    private fun pick(bold: Boolean, italic: Boolean, r: Int, b: Int, i: Int, bi: Int) = when {
        bold && italic -> bi
        bold -> b
        italic -> i
        else -> r
    }
}
