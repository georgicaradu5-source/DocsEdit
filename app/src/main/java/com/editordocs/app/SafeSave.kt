package com.editordocs.app

import android.content.Context
import android.net.Uri
import java.io.File
import java.io.FileOutputStream
import java.io.InputStream
import java.io.OutputStream
import java.security.MessageDigest

/**
 * Scrierea sigură a unui fișier ales de tine (prin „Salvează”, „Salvează ca…” sau „Restaurează”).
 *
 * Fișierele de pe telefon nu se pot înlocui „dintr-o bucată” (aplicațiile primesc doar acces la
 * fișier, nu la folderul lui), așa că facem cel mai sigur lucru posibil:
 * 1. scriem tot într-un fișier temporar din aplicație și îl verificăm;
 * 2. abia apoi îl copiem peste destinație și îl citim înapoi, ca să vedem că e identic;
 * 3. dacă nu e, mai încercăm o dată, iar dacă tot nu merge punem la loc versiunea de dinainte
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
     */
    fun overwrite(context: Context, src: File, target: Uri, name: String, known: File? = null) {
        val previous = Backups.beforeOverwrite(context, target, name, known)
        Backups.using(previous) { replace(context, src, target, previous) }
    }

    /**
     * Copiază [src] peste [target], apoi verifică. [previous] = versiunea de dinainte, pusă la loc
     * dacă scrierea s-a întrerupt la jumătate sau fișierul n-a ieșit identic.
     */
    fun replace(context: Context, src: File, target: Uri, previous: File?) {
        val want = digest(src)
        try {
            for (attempt in 0 until 2) {
                copyInto(context, src, target)
                // Unele locații (ex. Drive) termină scrierea cu o mică întârziere: mai citim de câteva ori.
                for (wait in longArrayOf(0, 400, 1200)) {
                    if (wait > 0) Thread.sleep(wait)
                    if (readBackMatches(context, target, want)) return
                }
            }
        } catch (e: PartialWrite) {
            fail(context, target, previous, e.cause)
        }
        fail(context, target, previous, null)
    }

    private fun fail(context: Context, target: Uri, previous: File?, cause: Throwable?): Nothing {
        if (previous == null) throw SaveException(Failure.NEW_FILE_BAD, cause)
        val restored = try {
            copyInto(context, previous, target)
            readBackMatches(context, target, digest(previous))
        } catch (_: Exception) {
            false
        }
        throw SaveException(if (restored) Failure.RESTORED else Failure.NOT_RESTORED, cause)
    }

    /** Scrierea a început, dar s-a oprit la jumătate (ex. memorie plină): fișierul poate fi stricat. */
    private class PartialWrite(cause: Throwable) : Exception(cause)

    /**
     * Scrie conținutul lui [src] în [target], de la zero. Încercăm întâi modul care trunchiază sigur
     * fișierul și ne lasă să forțăm scrierea pe disc; unele aplicații (ex. Drive) acceptă doar modul simplu.
     * Dacă fișierul nu se poate deschide deloc (ex. fără permisiune), eroarea trece mai departe neschimbată:
     * atunci nu s-a scris nimic.
     */
    private fun copyInto(context: Context, src: File, target: Uri) {
        val resolver = context.contentResolver
        val pfd = try {
            resolver.openFileDescriptor(target, "rwt")
        } catch (_: Exception) {
            null
        }
        if (pfd != null) {
            pfd.use {
                FileOutputStream(it.fileDescriptor).use { out ->
                    try {
                        src.inputStream().use { input -> input.copyTo(out, 64 * 1024) }
                        out.flush()
                    } catch (e: Exception) {
                        throw PartialWrite(e)
                    }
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
        try {
            out.use { o -> src.inputStream().use { input -> input.copyTo(o, 64 * 1024) } }
        } catch (e: Exception) {
            throw PartialWrite(e)
        }
    }

    /**
     * Citim fișierul înapoi și comparăm. Dacă nu-l putem citi deloc (unele locații nu permit),
     * nu putem verifica și acceptăm scrierea, ca înainte.
     */
    private fun readBackMatches(context: Context, target: Uri, want: Digest): Boolean {
        val got = try {
            context.contentResolver.openInputStream(target)?.use { digest(it) } ?: return true
        } catch (_: Exception) {
            return true
        }
        return got == want
    }

    data class Digest(val size: Long, val sha256: String)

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
