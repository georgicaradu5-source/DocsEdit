package com.editordocs.app

import android.content.Context
import android.net.Uri
import android.os.SystemClock
import java.io.File
import java.io.FileOutputStream
import java.io.InputStream
import java.io.OutputStream
import java.security.MessageDigest
import java.util.concurrent.ConcurrentHashMap

/**
 * Scrierea sigură a unui fișier ales de tine (prin „Salvează”, „Salvează ca…” sau „Restaurează”).
 *
 * Fișierele de pe telefon nu se pot înlocui „dintr-o bucată” (aplicațiile primesc doar acces la
 * fișier, nu la folderul lui), așa că facem cel mai sigur lucru posibil:
 * 1. scriem tot într-un fișier temporar din aplicație și îl verificăm;
 * 2. abia apoi îl copiem peste destinație și îl citim înapoi, ca să vedem că e identic;
 * 3. dacă nu e, mai încercăm o dată, iar dacă tot nu merge sau apare orice eroare, punem la loc versiunea de dinainte
 *    (copia de siguranță făcută chiar înainte de scriere).
 */
object SafeSave {

    /** De ce n-a reușit salvarea, ca mesajul să spună exact ce s-a întâmplat cu fișierul. */
    enum class Failure {
        /** Fișierul temporar n-a ieșit corect; destinația nu a fost atinsă. */
        NOT_TOUCHED,
        /** Destinația n-a ieșit corect; am pus la loc versiunea de dinainte. */
        RESTORED,
        /** Destinația n-a ieșit corect și n-am putut pune la loc versiunea de dinainte (o găsești în Copii de siguranță). */
        NOT_RESTORED,
        /** Fișierul nou n-a ieșit corect (nu exista o versiune de dinainte). */
        NEW_FILE_BAD,
        /** Ai ales să scriem și fără copie de siguranță, iar destinația n-a ieșit corect. */
        NO_BACKUP,
    }

    class SaveException(val failure: Failure, cause: Throwable? = null) :
        java.io.IOException("Salvare neverificată: $failure", cause)

    /** Scrie un fișier local și îl forțează pe disc (nu doar în memoria tampon a sistemului). */
    fun writeLocal(file: File, block: (OutputStream) -> Unit) {
        FileOutputStream(file).use { fos ->
            val buffered = fos.buffered()
            block(buffered)
            buffered.flush()
            fos.fd.sync()
        }
    }

    /**
     * Scrie [src] în fișierul ales de om. Pe aici trec toate scrierile în afara aplicației: dacă în [target] era ceva,
     * versiunea aceea devine întâi copie de siguranță, abia apoi se scrie peste ea. [name] = numele lui [target];
     * [known] = ultima lui versiune știută, folosită dacă nu se poate citi.
     * Dacă nu se poate face copia, nu scrie nimic și aruncă [NoBackupException]; cu [anyway] (omul a ales „Salvează oricum”) scrie.
     */
    fun overwrite(context: Context, src: File, target: Uri, name: String, known: File? = null, anyway: Boolean = false) {
        synchronized(turns.computeIfAbsent(target.toString()) { Any() }) {
            val previous = try {
                Backups.beforeOverwrite(context, target, name, known)
            } catch (e: NoBackupException) {
                if (!anyway) throw e
                return withoutBackup(context, src, target, known?.takeIf { it.exists() })
            }
            try {
                replace(context, src, target, previous)
            } finally {
                Backups.release(previous)
            }
        }
    }

    /**
     * Două scrieri în același fișier merg pe rând, în ordinea în care au fost cerute. Altfel, a doua ar păstra drept „versiunea
     * de dinainte” fișierul scris pe jumătate de prima, iar prima ar putea ajunge peste ea.
     */
    private val turns = ConcurrentHashMap<String, Any>()

    /** Scrie fără copie de siguranță. Dacă nu iese, tot încearcă să pună la loc ultima versiune știută. */
    private fun withoutBackup(context: Context, src: File, target: Uri, known: File?) {
        try {
            replace(context, src, target, known)
        } catch (e: SaveException) {
            throw if (e.failure == Failure.RESTORED) e else SaveException(Failure.NO_BACKUP, e.cause)
        }
    }

    /**
     * Copiază [src] peste [target], apoi verifică. [previous] = versiunea de dinainte. Din clipa în care fișierul s-a deschis
     * pentru scriere, el poate fi deja golit: orice eroare de atunci încolo pune la loc [previous].
     * Dacă nu se deschide deloc (ex. fără permisiune), eroarea trece mai departe neschimbată: nu s-a scris nimic.
     */
    fun replace(context: Context, src: File, target: Uri, previous: File?) {
        val want = digest(src)
        // Unele locuri nu lasă fișierul să fie citit; acolo n-avem cum verifica și credem scrierea pe cuvânt.
        // Dacă însă se putea citi și după scriere nu se mai poate, ceva nu e în regulă.
        val readable = canRead(context, target)
        var began = false
        var cause: Throwable? = null
        try {
            repeat(2) { if (write(context, src, want, target, mustRead = readable) { began = true }) return }
        } catch (e: Throwable) {
            val emptied = previous != null && look(context, target, EMPTY) == Look.SAME // golit chiar de deschiderea nereușită
            if (!began && !emptied) throw e
            cause = e
        }
        throw SaveException(
            when {
                previous == null -> Failure.NEW_FILE_BAD
                putBack(context, previous, target) -> Failure.RESTORED
                else -> Failure.NOT_RESTORED
            },
            cause,
        )
    }

    /** Pune la loc versiunea de dinainte; mai încearcă, pentru că fișierul poate fi doar o clipă de negăsit. true = e sigur la loc. */
    private fun putBack(context: Context, previous: File, target: Uri): Boolean {
        for (wait in PAUSES) {
            if (wait > 0) SystemClock.sleep(wait)
            try {
                if (write(context, previous, digest(previous), target, mustRead = true) {}) return true
            } catch (_: Exception) {
            }
        }
        return false
    }

    /** Scrie [src] în [target] și citește înapoi. true = a ieșit identic (sau nu se poate citi și nici nu trebuia: [mustRead] = false). */
    private fun write(context: Context, src: File, want: Digest, target: Uri, mustRead: Boolean, began: () -> Unit): Boolean {
        copyInto(context, src, target, began)
        // Unele locații (ex. Drive) termină scrierea cu o mică întârziere: mai citim de câteva ori.
        for (wait in PAUSES) {
            if (wait > 0) SystemClock.sleep(wait)
            when (look(context, target, want)) {
                Look.SAME -> return true
                Look.UNREADABLE -> if (!mustRead) return true
                Look.DIFFERENT -> {}
            }
        }
        return false
    }

    private val PAUSES = longArrayOf(0, 400, 1200)

    /**
     * Scrie conținutul lui [src] în [target], de la zero. Încercăm întâi modul care trunchiază sigur
     * fișierul și ne lasă să forțăm scrierea pe disc; unele aplicații (ex. Drive) acceptă doar modul simplu.
     * [began] se cheamă imediat ce s-a deschis: de atunci fișierul nu mai e cel de dinainte.
     */
    private fun copyInto(context: Context, src: File, target: Uri, began: () -> Unit) {
        val pfd = try {
            context.contentResolver.openFileDescriptor(target, "rwt")
        } catch (_: Exception) {
            null
        }
        if (pfd != null) {
            began()
            pfd.use {
                FileOutputStream(it.fileDescriptor).use { out ->
                    src.inputStream().use { input -> input.copyTo(out, 64 * 1024) }
                    out.flush()
                    try {
                        out.fd.sync()
                    } catch (_: Exception) {
                        // Nu toate locațiile permit forțarea pe disc; citirea înapoi verifică oricum.
                    }
                }
            }
            return
        }
        val out = FileUtils.openOut(context, target)
        began()
        out.use { o -> src.inputStream().use { input -> input.copyTo(o, 64 * 1024) } }
    }

    private enum class Look { SAME, DIFFERENT, UNREADABLE }

    /** E în [target] exact [want]? */
    private fun look(context: Context, target: Uri, want: Digest): Look = try {
        when (context.contentResolver.openInputStream(target)?.use { digest(it) }) {
            null -> Look.UNREADABLE
            want -> Look.SAME
            else -> Look.DIFFERENT
        }
    } catch (_: Exception) {
        Look.UNREADABLE
    }

    private fun canRead(context: Context, target: Uri): Boolean = try {
        context.contentResolver.openInputStream(target)?.use { it.read(); true } ?: false
    } catch (_: Exception) {
        false
    }

    data class Digest(val size: Long, val sha256: String)

    private val EMPTY = digest(ByteArray(0).inputStream())

    fun digest(file: File): Digest = file.inputStream().use { digest(it) }

    fun digest(input: InputStream): Digest {
        val md = MessageDigest.getInstance("SHA-256")
        val buffer = ByteArray(64 * 1024)
        var size = 0L
        while (true) {
            val n = input.read(buffer)
            if (n < 0) break
            md.update(buffer, 0, n)
            size += n
        }
        return Digest(size, md.digest().joinToString("") { "%02x".format(it) })
    }
}
