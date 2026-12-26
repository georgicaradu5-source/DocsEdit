package com.editordocs.app

import android.content.Context
import android.net.Uri
import com.editordocs.app.core.DocxDocument
import org.json.JSONObject
import java.io.File
import java.util.UUID

/**
 * Ciornele salvate automat: copii ale documentelor cu modificări nesalvate, ținute în aplicație.
 * Dacă telefonul închide aplicația din fundal, te întrebăm dacă vrei să le recuperezi.
 * Fișierul original nu e atins până nu apeși tu pe „Salvează”.
 *
 * Fiecare document deschis are ciorna lui ([Info.key]), ca una să n-o înlocuiască niciodată pe a altuia.
 * Ciorna unică de până la v0.1.58 („ciorna.docx”) se citește la fel ca restul.
 */
object Drafts {
    /** [key] = numele fișierelor ei, fără extensie. */
    data class Info(val key: String, val uri: Uri?, val name: String, val time: Long)

    fun newKey(): String = "ciorna-" + UUID.randomUUID()

    private fun dir(context: Context) = File(context.filesDir, "ciorna").apply { mkdirs() }
    fun file(context: Context, key: String) = File(dir(context), "$key.docx")
    private fun meta(context: Context, key: String) = File(dir(context), "$key.json")

    /**
     * Scrie ciorna [key] (în fundal). Întâi într-un fișier temporar, pe care îl verificăm, ca să nu rămână
     * niciodată o ciornă pe jumătate în locul celei bune.
     */
    fun write(context: Context, key: String, job: DocxDocument.SaveJob, uri: Uri?, name: String) {
        val tmp = File(dir(context), "$key.tmp")
        SafeSave.writeLocal(tmp) { job.writeTo(it) }
        job.verify(tmp)
        // Întâi numele documentului, apoi ciorna: dacă aplicația e închisă între ele, ciorna tot are nume.
        meta(context, key).writeText(
            JSONObject()
                .put("uri", uri?.toString() ?: "")
                .put("name", name)
                .put("time", System.currentTimeMillis())
                .toString()
        )
        val file = file(context, key)
        if (!tmp.renameTo(file)) { tmp.copyTo(file, overwrite = true); tmp.delete() }
    }

    /** Toate ciornele, cea mai nouă prima. */
    fun list(context: Context): List<Info> =
        dir(context).listFiles { f -> f.isFile && f.name.endsWith(".docx") }.orEmpty()
            .map { f ->
                val key = f.nameWithoutExtension
                try {
                    val o = JSONObject(meta(context, key).readText())
                    Info(key, o.optString("uri").takeIf { it.isNotEmpty() }?.let(Uri::parse), o.optString("name", "Document.docx"), o.optLong("time"))
                } catch (_: Exception) {
                    // Știm doar textul, nu și al cui era. Tot o oferim: e munca omului.
                    Info(key, null, "Document.docx", f.lastModified())
                }
            }
            .sortedByDescending { it.time }

    fun delete(context: Context, key: String) {
        file(context, key).delete()
        meta(context, key).delete()
    }
}
