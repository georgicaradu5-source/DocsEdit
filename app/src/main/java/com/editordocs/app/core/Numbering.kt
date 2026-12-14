package com.editordocs.app.core

import org.jsoup.nodes.Document
import org.jsoup.nodes.Element

class NumLevel(
    val format: String,
    val text: String,
    val start: Int,
    val pPr: PPr,
    val rPr: RPr,
    /** Ce urmează după număr: "tab", "space" sau "nothing". */
    val suffix: String,
)

/** Listele numerotate și cu buline din numbering.xml. */
class Numbering(var doc: Document?, private val styles: Styles) {
    private val abstractLevels = HashMap<String, Array<NumLevel?>>()
    private val numToAbstract = HashMap<String, String>()
    private val startOverrides = HashMap<String, Map<Int, Int>>()
    private val levelOverrides = HashMap<String, Map<Int, NumLevel>>()

    init {
        reload()
    }

    fun reload() {
        abstractLevels.clear()
        numToAbstract.clear()
        startOverrides.clear()
        levelOverrides.clear()
        val root = doc ?: return
        for (an in root.getElementsByTag("w:abstractNum")) {
            val levels = arrayOfNulls<NumLevel>(9)
            for (lvl in an.childrenNamed("w:lvl")) {
                val i = lvl.intAttr("w:ilvl") ?: continue
                if (i in 0..8) levels[i] = parseLevel(lvl)
            }
            abstractLevels[an.attr("w:abstractNumId")] = levels
        }
        for (num in root.getElementsByTag("w:num")) {
            val id = num.attr("w:numId")
            num.child("w:abstractNumId")?.attr("w:val")?.let { numToAbstract[id] = it }
            val starts = HashMap<Int, Int>()
            val lvls = HashMap<Int, NumLevel>()
            for (o in num.childrenNamed("w:lvlOverride")) {
                val i = o.intAttr("w:ilvl") ?: continue
                o.child("w:startOverride")?.intAttr("w:val")?.let { starts[i] = it }
                o.child("w:lvl")?.let { lvls[i] = parseLevel(it) }
            }
            if (starts.isNotEmpty()) startOverrides[id] = starts
            if (lvls.isNotEmpty()) levelOverrides[id] = lvls
        }
    }

    private fun parseLevel(lvl: Element) = NumLevel(
        format = lvl.child("w:numFmt")?.attr("w:val") ?: "decimal",
        text = lvl.child("w:lvlText")?.attr("w:val") ?: "",
        start = lvl.child("w:start")?.intAttr("w:val") ?: 1,
        pPr = PPr.parse(lvl.child("w:pPr")),
        rPr = styles.parseRPr(lvl.child("w:rPr")),
        suffix = lvl.child("w:suff")?.attr("w:val") ?: "tab",
    )

    fun level(numId: String?, ilvl: Int): NumLevel? {
        if (numId == null || numId == "0") return null
        levelOverrides[numId]?.get(ilvl)?.let { return it }
        val abs = numToAbstract[numId] ?: return null
        return abstractLevels[abs]?.getOrNull(ilvl)
    }

    fun abstractOf(numId: String): String? = numToAbstract[numId]

    fun isBullet(numId: String?, ilvl: Int): Boolean = level(numId, ilvl)?.format == "bullet"

    /** Calculează etichetele listelor („1.”, „a)”, „•”) pentru paragrafe, în ordinea din document. */
    inner class Counter {
        private val counters = HashMap<String, IntArray>()
        private val seenNums = HashSet<String>()

        fun next(numId: String, ilvl: Int): String? {
            val lvl = level(numId, ilvl) ?: return null
            val key = numToAbstract[numId] ?: numId
            val arr = counters.getOrPut(key) { IntArray(9) { Int.MIN_VALUE } }
            if (seenNums.add(numId)) {
                startOverrides[numId]?.forEach { (i, start) -> if (i in 0..8) arr[i] = start - 1 }
            }
            arr[ilvl] = if (arr[ilvl] == Int.MIN_VALUE) lvl.start else arr[ilvl] + 1
            for (deeper in ilvl + 1 until 9) arr[deeper] = Int.MIN_VALUE
            if (lvl.format == "bullet") return bulletText(lvl)
            if (lvl.format == "none") return ""
            var text = lvl.text
            for (i in 0..ilvl) {
                val l = level(numId, i) ?: continue
                val value = if (arr[i] == Int.MIN_VALUE) l.start else arr[i]
                text = text.replace("%${i + 1}", formatNumber(value, l.format))
            }
            return text
        }
    }

    private fun bulletText(lvl: NumLevel): String {
        val t = lvl.text
        if (t.isEmpty()) return "•"
        val c = t[0]
        // Bulinele din fonturile Symbol/Wingdings folosesc coduri speciale (F0xx).
        return when (c.code) {
            0xF0B7, 0x00B7 -> "•"
            0xF0A7 -> "▪"
            0xF0D8 -> "➢"
            0xF076 -> "❖"
            0xF0FC -> "✓"
            0xF0A8 -> "□"
            0xF06E -> "■"
            0xF071 -> "❑"
            0xF0E8 -> "➔"
            0xF02D, 0x002D -> "–"
            else -> if (c.code in 0xF000..0xF0FF) "•" else if (t == "o" && lvl.rPr.font?.contains("Courier") == true) "○" else t
        }
    }

    companion object {
        fun formatNumber(n: Int, format: String): String = when (format) {
            "lowerLetter" -> letters(n).lowercase()
            "upperLetter" -> letters(n)
            "lowerRoman" -> roman(n).lowercase()
            "upperRoman" -> roman(n)
            "decimalZero" -> if (n < 10) "0$n" else "$n"
            else -> n.toString()
        }

        private fun letters(n: Int): String {
            if (n <= 0) return n.toString()
            val letter = ('A' + (n - 1) % 26).toString()
            return letter.repeat((n - 1) / 26 + 1)
        }

        private fun roman(n: Int): String {
            if (n <= 0 || n >= 4000) return n.toString()
            val values = intArrayOf(1000, 900, 500, 400, 100, 90, 50, 40, 10, 9, 5, 4, 1)
            val symbols = arrayOf("M", "CM", "D", "CD", "C", "XC", "L", "XL", "X", "IX", "V", "IV", "I")
            var x = n
            val sb = StringBuilder()
            for (i in values.indices) while (x >= values[i]) {
                sb.append(symbols[i]); x -= values[i]
            }
            return sb.toString()
        }
    }

    // ---------- Crearea de liste noi ----------

    /**
     * Găsește sau creează o listă (numId) cu buline sau cu numere.
     * Întoarce numId-ul. [createDoc] creează numbering.xml dacă lipsește.
     */
    fun ensureList(bullet: Boolean, createDoc: () -> Document): String {
        for ((numId, abs) in numToAbstract) {
            val l0 = abstractLevels[abs]?.get(0) ?: continue
            if (bullet && l0.format == "bullet" && (l0.text == "•" || l0.text.firstOrNull()?.code == 0xF0B7)) return numId
            if (!bullet && l0.format == "decimal" && l0.text == "%1.") return numId
        }
        val root = doc ?: createDoc().also { doc = it }
        val numbering = root.getElementsByTag("w:numbering").first()!!
        val absId = ((abstractLevels.keys.mapNotNull { it.toIntOrNull() }.maxOrNull() ?: -1) + 1).toString()
        val numId = ((numToAbstract.keys.mapNotNull { it.toIntOrNull() }.maxOrNull() ?: 0) + 1).toString()
        val an = Xml.el("w:abstractNum").set("w:abstractNumId", absId)
        an.appendChild(Xml.el("w:multiLevelType").set("w:val", "hybridMultilevel"))
        val bullets = listOf("•", "o", "▪")
        val formats = listOf("decimal", "lowerLetter", "lowerRoman")
        for (i in 0..8) {
            val lvl = Xml.el("w:lvl").set("w:ilvl", i.toString())
            lvl.appendChild(Xml.el("w:start").set("w:val", "1"))
            lvl.appendChild(Xml.el("w:numFmt").set("w:val", if (bullet) "bullet" else formats[i % 3]))
            lvl.appendChild(Xml.el("w:lvlText").set("w:val", if (bullet) bullets[i % 3] else "%${i + 1}."))
            lvl.appendChild(Xml.el("w:lvlJc").set("w:val", "left"))
            val pPr = Xml.el("w:pPr")
            pPr.appendChild(Xml.el("w:ind").set("w:left", (720 * (i + 1)).toString()).set("w:hanging", "360"))
            lvl.appendChild(pPr)
            an.appendChild(lvl)
        }
        // abstractNum trebuie să stea înaintea tuturor elementelor w:num
        val firstNum = numbering.childrenNamed("w:num").firstOrNull()
        if (firstNum != null) firstNum.before(an) else numbering.appendChild(an)
        val num = Xml.el("w:num").set("w:numId", numId)
        num.appendChild(Xml.el("w:abstractNumId").set("w:val", absId))
        // w:num trebuie să stea înaintea lui w:numIdMacAtCleanup, dacă există
        val cleanup = numbering.child("w:numIdMacAtCleanup")
        if (cleanup != null) cleanup.before(num) else numbering.appendChild(num)
        reload()
        return numId
    }
}
