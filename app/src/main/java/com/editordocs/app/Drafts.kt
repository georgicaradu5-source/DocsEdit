package com.editordocs.app

import android.content.Context
import android.net.Uri
import com.editordocs.app.core.DocxDocument
import org.json.JSONObject
import java.io.File

/**
 * Ciorna salvată automat: o copie a documentului cu modificările nesalvate, ținută în aplicație.
 * Dacă telefonul închide aplicația din fundal, la pornire te întrebăm dacă vrei să le recuperezi.
 * Fișierul original nu e atins până nu apeși tu pe „Salvează”.
 */
object Drafts {
    data class Info(val uri: Uri?, val name: String, val time: Long)

    private fun dir(context: Context) = File(context.filesDir, "ciorna").apply { mkdirs() }
    fun file(context: Context) = File(dir(context), "ciorna.docx")
    private fun meta(context: Context) = File(dir(context), "ciorna.json")

    /**
     * Scrie ciorna (în fundal). Întâi într-un fișier temporar, pe care îl verificăm, ca să nu rămână
     * niciodată o ciornă pe jumătate în locul celei bune.
     */
    fun write(context: Context, job: DocxDocument.SaveJob, uri: Uri?, name: String) {
        val tmp = File(dir(context), "ciorna.tmp")
        SafeSave.writeLocal(tmp) { job.writeTo(it) }
        job.verify(tmp)
        tmp.renameTo(file(context)).let { ok -> if (!ok) { tmp.copyTo(file(context), overwrite = true); tmp.delete() } }
        meta(context).writeText(
            JSONObject()
                .put("uri", uri?.toString() ?: "")
                .put("name", name)
                .put("time", System.currentTimeMillis())
                .toString()
        )
    }

    fun read(context: Context): Info? = try {
        if (!file(context).exists() || !meta(context).exists()) null
        else {
            val o = JSONObject(meta(context).readText())
            Info(o.optString("uri").takeIf { it.isNotEmpty() }?.let(Uri::parse), o.optString("name", "Document.docx"), o.optLong("time"))
        }
    } catch (_: Exception) {
        null
    }

    fun clear(context: Context) {
        file(context).delete()
        meta(context).delete()
    }
}
