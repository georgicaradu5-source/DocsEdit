package com.editordocs.app.core

import java.util.Locale

/** Cum arătăm numele lungi în liste. */
object FileNames {
    /**
     * Numele întreg, dacă încape ([fits]); altfel începutul și finalul lui, cu „…” între ele.
     * Finalul contează cel mai mult: acolo sunt „varianta 3”, „semnat” și .docx sau .pdf.
     */
    fun fit(name: String, fits: (String) -> Boolean): String {
        if (fits(name)) return name
        var lo = 0
        var hi = name.length - 1
        while (lo < hi) {
            val keep = (lo + hi + 1) / 2
            if (fits(cut(name, keep))) lo = keep else hi = keep - 1
        }
        return cut(name, lo)
    }

    /** Păstrează cam [keep] semne: jumătate de la început, jumătate de la sfârșit. */
    private fun cut(name: String, keep: Int): String {
        var head = keep - keep / 2
        var from = name.length - keep / 2
        // Un emoji sau o literă cu semn alăturat nu se rupe în două.
        if (head > 0 && name[head - 1].isHighSurrogate()) head--
        while (from < name.length && (name[from].isLowSurrogate() || name[from].category == CharCategory.NON_SPACING_MARK)) from++
        return name.substring(0, head).trimEnd() + "…" + name.substring(from).trimStart()
    }
}

/** Mărimea unui fișier, scurt: „84 KB”, „6,2 MB”. */
object FileSize {
    private const val KB = 1024.0

    fun text(bytes: Long, locale: Locale): String {
        fun decimal(v: Double, unit: String) = String.format(locale, if (v < 99.95) "%.1f %s" else "%.0f %s", v, unit)
        val kb = Math.ceil(bytes / KB)
        return when {
            kb < KB -> String.format(locale, "%.0f KB", kb)
            bytes < KB * KB * KB -> decimal(bytes / (KB * KB), "MB")
            else -> decimal(bytes / (KB * KB * KB), "GB")
        }
    }
}
