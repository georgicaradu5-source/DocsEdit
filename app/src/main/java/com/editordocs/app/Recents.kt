package com.editordocs.app

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.OpenableColumns
import org.json.JSONArray
import org.json.JSONObject

enum class FileKind { PDF, DOCX, OTHER }

/** Un fișier deschis recent. [size] în octeți; 0 = nu se știe. */
data class RecentFile(val uri: Uri, val name: String, val kind: FileKind, val time: Long, val location: String = "", val size: Long = 0)

/** Se mai poate deschide un fișier din listă? */
enum class Reach {
    OK,
    /** Nu e de găsit: mutat, redenumit, șters sau (ex. în Google Drive) nedisponibil acum. */
    GONE,
    /** Telefonul nu ne mai lasă la el: venit din altă aplicație cu „Deschide cu” sau, la multe telefoane, șters ori mutat. */
    NO_ACCESS,
}

/** Lista fișierelor deschise recent (ultimele 20), păstrată în setările aplicației. */
object Recents {
    private const val PREFS = "recente"
    private const val KEY = "lista"
    /** Fișierele scoase din listă al căror drept de deschidere nu l-am eliberat încă (mai poți apăsa „Anulează”). */
    private const val PENDING = "de_eliberat"
    private const val MAX = 20

    fun list(context: Context): List<RecentFile> {
        val raw = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString(KEY, null) ?: return emptyList()
        return try {
            val arr = JSONArray(raw)
            (0 until arr.length()).mapNotNull { i ->
                val o = arr.getJSONObject(i)
                val kind = runCatching { FileKind.valueOf(o.getString("kind")) }.getOrNull() ?: return@mapNotNull null
                RecentFile(Uri.parse(o.getString("uri")), o.getString("name"), kind, o.getLong("time"), o.optString("location", ""), o.optLong("size", 0))
            }
        } catch (_: Exception) {
            emptyList()
        }
    }

    private fun save(context: Context, list: List<RecentFile>) {
        val arr = JSONArray()
        for (r in list.take(MAX)) {
            arr.put(JSONObject().put("uri", r.uri.toString()).put("name", r.name).put("kind", r.kind.name).put("time", r.time).put("location", r.location).put("size", r.size))
        }
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putString(KEY, arr.toString()).apply()
    }

    /** Adaugă fișierul în listă și cere voie să-l putem deschide și mai târziu. */
    @Synchronized
    fun add(context: Context, uri: Uri, name: String, kind: FileKind) {
        if (kind == FileKind.OTHER) return
        val cr = context.contentResolver
        try {
            cr.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION)
        } catch (_: Exception) {
            try {
                cr.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
            } catch (_: Exception) {
                // Fișiere primite prin „Deschide cu”: nu putem păstra accesul; le încercăm oricum.
            }
        }
        val old = list(context)
        // Locația și mărimea le aflăm separat, în fundal (vezi updateDetails), ca să nu blocăm ecranul.
        val known = old.firstOrNull { it.uri == uri }
        save(
            context,
            listOf(RecentFile(uri, name, kind, System.currentTimeMillis(), known?.location ?: "", known?.size ?: 0)) + old.filter { it.uri != uri },
        )
    }

    /** Ține minte locația și mărimea aflate pentru un fișier din listă; ce nu s-a putut afla ("" sau 0) rămâne cum era. */
    @Synchronized
    fun updateDetails(context: Context, uri: Uri, location: String, size: Long) {
        val old = list(context)
        val new = old.map {
            if (it.uri != uri) it else it.copy(location = location.ifEmpty { it.location }, size = if (size > 0) size else it.size)
        }
        if (new != old) save(context, new)
    }

    /** Mărimea fișierului, în octeți, sau 0 dacă aplicația de unde vine nu o spune. */
    fun sizeOf(context: Context, uri: Uri): Long = knownSize(context, uri) ?: 0

    /** La fel, dar null dacă nu se știe: 0 înseamnă aici că fișierul e gol. */
    fun knownSize(context: Context, uri: Uri): Long? = try {
        context.contentResolver.query(uri, arrayOf(OpenableColumns.SIZE), null, null, null)?.use { c ->
            if (c.moveToFirst() && !c.isNull(0)) c.getLong(0).coerceAtLeast(0) else null
        }
    } catch (_: Exception) {
        null
    }

    /**
     * Scoate fișierul din listă. Dreptul de a-l deschide îl păstrăm până nu mai poți apăsa „Anulează”:
     * odată eliberat, nu mai poate fi luat înapoi și fișierul pus la loc nu s-ar mai deschide. Apoi urmează [release].
     */
    @Synchronized
    fun remove(context: Context, uri: Uri) {
        setPending(context, pending(context) + uri.toString())
        save(context, list(context).filter { it.uri != uri })
    }

    /** „Anulează”: fișierul scos se întoarce la locul lui. */
    @Synchronized
    fun putBack(context: Context, r: RecentFile) {
        val old = list(context)
        if (old.none { it.uri == r.uri }) save(context, (old + r).sortedByDescending { it.time })
    }

    /** Eliberează dreptul de a deschide un fișier scos din listă; dacă între timp s-a întors în ea, îl păstrează. */
    @Synchronized
    fun release(context: Context, uri: Uri) {
        val waiting = pending(context)
        if (uri.toString() !in waiting) return
        if (list(context).none { it.uri == uri }) {
            try {
                context.contentResolver.releasePersistableUriPermission(
                    uri, Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION
                )
            } catch (_: Exception) {
            }
        }
        setPending(context, waiting - uri.toString())
    }

    /** Ce a rămas neeliberat (ai plecat de pe ecran sau s-a închis aplicația cu „Anulează” încă la vedere). */
    @Synchronized
    fun releasePending(context: Context) = pending(context).forEach { release(context, Uri.parse(it)) }

    private fun pending(context: Context): Set<String> =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getStringSet(PENDING, null).orEmpty().toSet()

    private fun setPending(context: Context, uris: Set<String>) =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putStringSet(PENDING, uris).apply()

    /** Se mai poate deschide fișierul? Poate dura (ex. Google Drive), deci nu pe firul principal. */
    fun reach(context: Context, uri: Uri): Reach = try {
        val input = context.contentResolver.openInputStream(uri)
        runCatching { input?.close() } // s-a deschis: o eroare la închidere nu contează
        if (input != null) Reach.OK else Reach.GONE
    } catch (_: SecurityException) {
        Reach.NO_ACCESS
    } catch (_: Exception) {
        Reach.GONE
    }
}
