package com.editordocs.app.core

/** Familiile de fonturi pe care aplicația le poate afișa (cu fonturi incluse în aplicație). */
enum class FontKind(val displayName: String, val canonical: String) {
    SERIF("Times New Roman", "Times New Roman"),
    SANS("Arial", "Arial"),
    CALIBRI("Calibri", "Calibri"),
    MONO("Courier New", "Courier New");

    companion object {
        fun of(name: String?): FontKind {
            val n = name?.lowercase()?.trim() ?: return SERIF
            return when {
                n.contains("calibri") || n.contains("carlito") || n.contains("aptos") || n.contains("candara") -> CALIBRI
                n.contains("courier") || n.contains("consolas") || n.contains("mono") || n.contains("lucida console") -> MONO
                n.contains("arial") || n.contains("helvetica") || n.contains("liberation sans") || n.contains("arimo") ||
                    n.contains("verdana") || n.contains("tahoma") || n.contains("segoe") || n.contains("roboto") ||
                    n.contains("open sans") || n.contains("trebuchet") || n.contains("century gothic") ||
                    n.contains("sans") -> SANS
                else -> SERIF
            }
        }

        fun same(a: String, b: String) = a == b || of(a) == of(b)
    }
}
