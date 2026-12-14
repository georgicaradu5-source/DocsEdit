package com.editordocs.app

import android.content.Context
import android.content.Intent
import android.net.Uri
import org.json.JSONArray
import org.json.JSONObject

/** Un fișier deschis recent. */
data class RecentFile(val uri: Uri, val name: String, val kind: FileKind, val time: Long, val location: String = "")

/** Lista fișierelor deschise recent (ultimele 20), păstrată în setările aplicației. */
object Recents {
    private const val PREFS = "recente"
    private const val KEY = "lista"
    private const val MAX = 20

    fun list(context: Context): List<RecentFile> {
        val raw = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString(KEY, null) ?: return emptyList()
        return try {
            val arr = JSONArray(raw)
            (0 until arr.length()).mapNotNull { i ->
                val o = arr.getJSONObject(i)
                val kind = runCatching { FileKind.valueOf(o.getString("kind")) }.getOrNull() ?: return@mapNotNull null
                RecentFile(Uri.parse(o.getString("uri")), o.getString("name"), kind, o.getLong("time"), o.optString("location", ""))
            }
        } catch (_: Exception) {
            emptyList()
        }
    }

    private fun save(context: Context, list: List<RecentFile>) {
        val arr = JSONArray()
        for (r in list.take(MAX)) {
            arr.put(JSONObject().put("uri", r.uri.toString()).put("name", r.name).put("kind", r.kind.name).put("time", r.time).put("location", r.location))
        }
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putString(KEY, arr.toString()).apply()
    }

    /** Adaugă fișierul în listă și cere voie să-l putem deschide și mai târziu. */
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
        // Locația o aflăm separat, în fundal (vezi updateLocation), ca să nu blocăm ecranul.
        val location = old.firstOrNull { it.uri == uri }?.location ?: ""
        save(context, listOf(RecentFile(uri, name, kind, System.currentTimeMillis(), location)) + old.filter { it.uri != uri })
    }

    /** Ține minte locația aflată pentru un fișier din listă. */
    fun updateLocation(context: Context, uri: Uri, location: String) {
        val old = list(context)
        if (old.none { it.uri == uri && it.location != location }) return
        save(context, old.map { if (it.uri == uri) it.copy(location = location) else it })
    }

    fun remove(context: Context, uri: Uri) {
        save(context, list(context).filter { it.uri != uri })
        try {
            context.contentResolver.releasePersistableUriPermission(
                uri, Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION
            )
        } catch (_: Exception) {
        }
    }

    /** Se mai poate deschide fișierul? */
    fun isReachable(context: Context, uri: Uri): Boolean = try {
        context.contentResolver.openInputStream(uri)?.use { true } ?: false
    } catch (_: Exception) {
        false
    }
}
