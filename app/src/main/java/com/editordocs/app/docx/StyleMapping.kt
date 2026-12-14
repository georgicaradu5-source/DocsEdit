package com.editordocs.app.docx

import java.util.Locale

/** Conversii comune între stilurile din editor (CSS) și cele din Word. */
object StyleMapping {
    /** Câte puncte Word (pt) înseamnă un pixel din editor. 16px în editor = 12pt în Word. */
    const val PT_PER_PX = 0.75

    /** Mărimea normală a textului în Word, în puncte. */
    const val DEFAULT_PT = 12.0

    private val highlightColors = mapOf(
        "yellow" to "FFFF00", "green" to "00FF00", "cyan" to "00FFFF",
        "magenta" to "FF00FF", "blue" to "0000FF", "red" to "FF0000",
        "darkBlue" to "000080", "darkCyan" to "008080", "darkGreen" to "008000",
        "darkMagenta" to "800080", "darkRed" to "800000", "darkYellow" to "808000",
        "darkGray" to "808080", "lightGray" to "C0C0C0", "black" to "000000",
        "white" to "FFFFFF",
    )

    fun highlightToHex(name: String): String? = highlightColors[name]

    private val namedColors = mapOf(
        "black" to "000000", "white" to "FFFFFF", "red" to "FF0000", "green" to "008000",
        "blue" to "0000FF", "yellow" to "FFFF00", "gray" to "808080", "grey" to "808080",
        "orange" to "FFA500", "purple" to "800080",
    )

    /** Transformă o culoare CSS (#abc, #aabbcc, rgb(), rgba(), nume) în "RRGGBB". */
    fun cssColorToHex(value: String): String? {
        val v = value.trim().lowercase(Locale.US)
        namedColors[v]?.let { return it }
        if (v.startsWith("#")) {
            val hex = v.substring(1)
            return when (hex.length) {
                3 -> hex.map { "$it$it" }.joinToString("").uppercase(Locale.US)
                6 -> hex.uppercase(Locale.US)
                8 -> hex.substring(0, 6).uppercase(Locale.US)
                else -> null
            }
        }
        val match = Regex("^rgba?\\(([^)]*)\\)$").find(v) ?: return null
        val parts = match.groupValues[1].split(",").map { it.trim() }
        if (parts.size < 3) return null
        if (parts.size >= 4) {
            val alpha = parts[3].removeSuffix("%").toDoubleOrNull() ?: 1.0
            if (alpha == 0.0) return null // complet transparent = fără culoare
        }
        val rgb = parts.take(3).map { p ->
            val n = if (p.endsWith("%")) (p.removeSuffix("%").toDoubleOrNull() ?: return null) * 2.55
            else p.toDoubleOrNull() ?: return null
            n.toInt().coerceIn(0, 255)
        }
        return rgb.joinToString("") { "%02X".format(it) }
    }

    /** Transformă o mărime CSS (ex. "24px", "1.5em", "18pt") în puncte Word. */
    fun cssSizeToPt(value: String): Double? {
        val v = value.trim().lowercase(Locale.US)
        val number = Regex("^([0-9]*\\.?[0-9]+)").find(v)?.groupValues?.get(1)?.toDoubleOrNull() ?: return null
        return when {
            v.endsWith("pt") -> number
            v.endsWith("em") || v.endsWith("rem") -> number * DEFAULT_PT
            v.endsWith("%") -> number / 100.0 * DEFAULT_PT
            else -> number * PT_PER_PX // px, sp sau fără unitate
        }
    }
}
