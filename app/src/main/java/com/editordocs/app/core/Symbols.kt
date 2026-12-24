package com.editordocs.app.core

/**
 * Simbolurile din Word (`w:sym`) sunt coduri dintr-un font anume (Wingdings, Symbol...), pe care telefonul nu îl are.
 * Le arătăm cu semnul obișnuit cel mai apropiat; în fișier rămân exact cum erau.
 */
object Symbols {
    /** Un semn pe care nu îl cunoaștem: se vede că e ceva acolo. */
    const val UNKNOWN = '□'

    fun char(font: String?, hex: String?): Char {
        val raw = hex?.toIntOrNull(16) ?: return UNKNOWN
        // Fonturile de simboluri își au codurile la F000–F0FF; unele programe scriu doar 00FE.
        val code = if (raw in 0xF000..0xF0FF) raw - 0xF000 else raw
        val table = when (font?.trim()?.lowercase()) {
            "wingdings" -> WINGDINGS
            "wingdings 2" -> WINGDINGS_2
            "webdings" -> WEBDINGS
            "symbol" -> return SYMBOL[code] ?: ascii(code)
            else -> return if (raw in 0xE000..0xF8FF) UNKNOWN else if (raw in 0x20..0xFFFD && raw !in 0xD800..0xDFFF) raw.toChar() else UNKNOWN
        }
        return table[code] ?: UNKNOWN
    }

    private fun ascii(code: Int) = if (code in 0x20..0x7E) code.toChar() else UNKNOWN

    /** [first], apoi semnele la rând; un spațiu înseamnă „fără echivalent”. */
    private fun table(vararg rows: Pair<Int, String>): Map<Int, Char> = buildMap {
        for ((first, chars) in rows) chars.forEachIndexed { i, c -> if (c != ' ') put(first + i, c) }
    }

    private val WINGDINGS = table(
        0x21 to "✏✂✁", 0x28 to "☎✆✉", 0x3E to "✇✍", 0x41 to "✌", 0x45 to "☜☞☝☟", 0x4A to "☺ ☹ ☠⚐", 0x51 to "✈☼ ❄",
        0x56 to "✞ ✠✡☪☯ॐ☸", 0x5E to "♈♉♊♋♌♍♎♏♐♑♒♓", 0x6A to "&&●❍■□□❑❒⬧⧫◆❖⬥⌧⍓⌘❀✿❝❞",
        0x80 to "⓪①②③④⑤⑥⑦⑧⑨⑩⓿❶❷❸❹❺❻❼❽❾❿", 0x9E to "·•·○○○◉◎ ▪◻", 0xAA to "✦★✶✴✹✵ ⌖⟡⌑ ✪✰",
        0xD5 to "⌫⌦ ➢", 0xDC to "➲", 0xDF to "←→↑↓↖↗↙↘←➔⬆⬇↖↗↙↘⇦⇨⇧⇩⇔⇳⇖⇗⇙⇘▫▫", 0xFB to "✗✔☒☑",
    )
    private val WINGDINGS_2 = table(0x4F to "✗✓☒☑☒☒", 0x97 to "●", 0xA2 to "■□")
    private val WEBDINGS = table(0x33 to "◀▶▲▼", 0x61 to "✔ □", 0x67 to "■", 0x6E to "●", 0x72 to "✖")
    private val SYMBOL = table(
        0x22 to "∀", 0x24 to "∃", 0x27 to "∋", 0x2A to "∗", 0x2D to "−", 0x40 to "≅ΑΒΧΔΕΦΓΗΙϑΚΛΜΝΟΠΘΡΣΤΥςΩΞΨΖ", 0x5C to "∴", 0x5E to "⊥",
        0x61 to "αβχδεφγηιϕκλμνοπθρστυϖωξψζ", 0x7E to "∼", 0xA1 to "ϒ′≤⁄∞ƒ♣♦♥♠↔←↑→↓°±″≥×∝∂•÷≠≡≈…", 0xBF to "↵ℵℑℜ℘⊗⊕∅∩∪⊃⊇⊄⊂⊆∈∉∠∇®©™∏√⋅¬∧∨⇔⇐⇑⇒⇓◊〈",
        0xE5 to "∑", 0xF1 to "〉∫",
    )
}
