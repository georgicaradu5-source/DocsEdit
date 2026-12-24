package com.editordocs.app.core

/**
 * Un cuvânt înlocuit poate avea din întâmplare o literă comună cu cel vechi („cuvânt” → „termen”: t).
 * Bucățile de 1–2 litere din interiorul unui cuvânt schimbat și înainte, și după ele nu sunt „aceleași litere”.
 */
internal fun withoutChanceMatches(old: String, new: String, origin: IntArray): IntArray {
    val out = origin.copyOf()
    var i = 0
    while (i < origin.size) {
        if (origin[i] < 0) { i++; continue }
        var j = i + 1
        while (j < origin.size && origin[j] == origin[j - 1] + 1) j++
        val from = origin[i]
        val to = origin[j - 1] + 1
        val oldBefore = (i - 1 downTo 0).firstOrNull { origin[it] >= 0 }?.let { origin[it] + 1 } ?: 0
        val oldAfter = (j until origin.size).firstOrNull { origin[it] >= 0 }?.let { origin[it] } ?: old.length
        fun letter(s: String, k: Int) = s.getOrNull(k)?.isLetterOrDigit() == true
        val changedBefore = (from > oldBefore && letter(old, from - 1)) || (i > 0 && origin[i - 1] < 0 && letter(new, i - 1))
        val changedAfter = (to < oldAfter && letter(old, to)) || (j < origin.size && origin[j] < 0 && letter(new, j))
        if (j - i <= 2 && changedBefore && changedAfter && (i until j).all { new[it].isLetterOrDigit() }) {
            for (k in i until j) out[k] = -1
        }
        i = j
    }
    return out
}

/**
 * Pentru fiecare caracter din [new], indicele caracterului corespunzător din [old]
 * (sau -1 dacă e text nou). Folosește cea mai lungă subsecvență comună.
 *
 * [caret] = unde a rămas cursorul în [new] (sau -1). Când textul se repetă („foarte foarte”), doar cursorul spune
 * care dintre bucăți a fost ștearsă: ce e după el nu s-a schimbat.
 */
fun mapChars(old: String, new: String, caret: Int = -1): IntArray {
    val result = IntArray(new.length) { -1 }
    val maxPrefix = minOf(old.length, new.length)
    val tail = if (caret in 0..new.length) new.length - caret else 0
    val fixed = if (tail <= old.length && old.regionMatches(old.length - tail, new, new.length - tail, tail)) tail else 0
    var prefix = 0
    while (prefix < maxPrefix - fixed && old[prefix] == new[prefix]) {
        result[prefix] = prefix
        prefix++
    }
    var suffix = 0
    while (suffix < maxPrefix - prefix &&
        old[old.length - 1 - suffix] == new[new.length - 1 - suffix]
    ) {
        result[new.length - 1 - suffix] = old.length - 1 - suffix
        suffix++
    }
    val oStart = prefix
    val oEnd = old.length - suffix
    val nStart = prefix
    val nEnd = new.length - suffix
    val n = oEnd - oStart
    val m = nEnd - nStart
    if (n == 0 || m == 0) return result
    if (n.toLong() * m.toLong() > 4_000_000L) return result // prea mare: considerăm mijlocul text nou

    // Programare dinamică pe porțiunea din mijloc.
    val dp = Array(n + 1) { IntArray(m + 1) }
    for (i in n - 1 downTo 0) {
        val oc = old[oStart + i]
        val row = dp[i]
        val below = dp[i + 1]
        for (j in m - 1 downTo 0) {
            row[j] = if (oc == new[nStart + j]) below[j + 1] + 1 else maxOf(below[j], row[j + 1])
        }
    }
    var i = 0
    var j = 0
    while (i < n && j < m) {
        if (old[oStart + i] == new[nStart + j]) {
            result[nStart + j] = oStart + i
            i++; j++
        } else if (dp[i + 1][j] >= dp[i][j + 1]) {
            i++
        } else {
            j++
        }
    }
    return result
}
