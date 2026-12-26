package com.editordocs.app

import android.system.ErrnoException
import android.system.OsConstants
import java.io.File
import java.io.IOException
import java.util.UUID

object Storage {
    /** Eroarea [e] înseamnă că s-a terminat locul de pe telefon? */
    fun isFull(e: Throwable): Boolean =
        generateSequence(e) { it.cause }.take(5).any { x ->
            x is ErrnoException && (x.errno == OsConstants.ENOSPC || x.errno == OsConstants.EDQUOT) ||
                // Când eroarea vine de la altă aplicație (cea care ține fișierul), rămâne doar textul ei.
                x is IOException && x.message.orEmpty().let { m -> NO_SPACE.any { it in m } }
        }

    private val NO_SPACE = listOf("ENOSPC", "EDQUOT", "No space left on device")

    /** Numele fișierelor temporare încep cu asta, apoi cu semnul pornirii de acum a aplicației. */
    private const val TEMP = "temp-"
    private val run = UUID.randomUUID().toString().take(8)
    private var count = 0
    private val swept = HashSet<File>()
    /** Numele folosite până la v0.1.68, câte unul singur de fiecare fel. */
    private val OLD = Regex("(salvare|export|original|ciorna_deschisa|in_lucru)\\.\\w+|editare-\\d+\\.pdf")

    /**
     * Un nume nou de fișier temporar în [folder] („[what].[ext]”), pe care nu-l mai are nimeni: două treburi pornite odată
     * nu scriu niciodată în fișierul celeilalte. Îl șterge cine l-a cerut; ce a rămas de la o pornire de dinainte
     * (aplicația a fost închisă la mijloc) se șterge aici.
     */
    @Synchronized fun temp(folder: File, what: String, ext: String): File {
        if (swept.add(folder)) {
            folder.listFiles { f -> f.name.startsWith(TEMP) && !f.name.startsWith("$TEMP$run-") || OLD.matches(f.name) }?.forEach { it.delete() }
        }
        return File(folder, "$TEMP$run-${++count}-$what.$ext")
    }
}

/**
 * Un fișier temporar ținut de un ecran. Se șterge când ecranul a plecat ([release]) și s-a terminat și ultima treabă
 * care îl folosește: o salvare începută merge până la capăt și după ce ai trecut la alt fișier.
 */
class ScreenFile(val file: File) {
    private var users = 1

    fun <T> use(block: () -> T): T {
        synchronized(this) { users++ }
        try {
            return block()
        } finally {
            release()
        }
    }

    @Synchronized fun release() {
        if (--users == 0) file.delete()
    }
}
