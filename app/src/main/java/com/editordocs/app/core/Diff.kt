package com.editordocs.app.core

/**
 * Pentru fiecare caracter din [new], indicele caracterului corespunzător din [old]
 * (sau -1 dacă e text nou). Folosește cea mai lungă subsecvență comună.
 */
fun mapChars(old: String, new: String): IntArray {
    val result = IntArray(new.length) { -1 }
    var prefix = 0
    val maxPrefix = minOf(old.length, new.length)
    while (prefix < maxPrefix && old[prefix] == new[prefix]) {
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
