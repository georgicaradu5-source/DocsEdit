package com.editordocs.app

import android.content.ContentUris
import android.content.Context
import android.net.Uri
import android.os.Build
import android.provider.DocumentsContract
import android.provider.MediaStore
import android.system.Os
import com.editordocs.app.i18n.EnStrings
import com.editordocs.app.i18n.RoStrings
import com.editordocs.app.i18n.S

/**
 * Descrie pe scurt unde se află un fișier („Memorie internă › Download › WhatsApp”),
 * pornind de la adresa primită de la Android. Nu toate aplicațiile spun calea exactă;
 * atunci arătăm măcar de unde vine (WhatsApp, Google Drive, Descărcări...).
 */
object FileLocation {
    private const val SEP = " › "

    /** Aplicații cunoscute care dau fișiere fără cale. */
    private fun knownApps() = mapOf(
        "com.whatsapp" to "WhatsApp",
        "com.google.android.apps.docs" to "Google Drive",
        "com.google.android.gm" to "Gmail",
        "com.microsoft.skydrive" to "OneDrive",
        "com.dropbox" to "Dropbox",
        "org.telegram" to "Telegram",
        "com.android.providers.downloads" to S.files.downloads,
        "com.mi.android.globalFileexplorer" to S.files.fileManager,
        "com.google.android.apps.nbu.files" to "Files by Google",
        "com.android.providers.media" to S.files.internalStorage,
        "com.google.android.providers.media" to S.files.internalStorage,
    )

    /**
     * Locațiile din Recente sunt salvate în limba de atunci; la afișare traducem
     * începutul lor („Memorie internă” ↔ „Internal storage”) în limba aleasă acum.
     */
    fun localize(location: String): String {
        val first = location.substringBefore(SEP)
        val rest = location.substring(first.length)
        for (f in listOf(RoStrings.files, EnStrings.files)) {
            val now = when (first) {
                f.internalStorage -> S.files.internalStorage
                f.sdCard -> S.files.sdCard
                f.downloads -> S.files.downloads
                f.fileManager -> S.files.fileManager
                else -> null
            }
            if (now != null) return now + rest
        }
        return location
    }

    fun describe(context: Context, uri: Uri): String = try {
        describeOrNull(context, uri) ?: ""
    } catch (_: Exception) {
        ""
    }

    private fun describeOrNull(context: Context, uri: Uri): String? {
        if (uri.scheme == "file") return uri.path?.let { folderOfPath(it) }
        val authority = uri.authority ?: return null
        // Cea mai sigură cale: deschidem fișierul și întrebăm sistemul ce cale reală are.
        // Merge pentru Recente, Media, Descărcări, Manager de fișiere, WhatsApp etc.
        realPath(context, uri)?.let { return folderOfPath(it) }

        if (DocumentsContract.isDocumentUri(context, uri)) {
            val docId = DocumentsContract.getDocumentId(uri)
            when (authority) {
                // Memoria telefonului sau cardul SD: „primary:Download/WhatsApp/x.docx”
                "com.android.externalstorage.documents" -> {
                    val volume = docId.substringBefore(':')
                    val path = docId.substringAfter(':', "")
                    val root = if (volume.equals("primary", ignoreCase = true)) S.files.internalStorage else S.files.sdCard
                    val folder = path.substringBeforeLast('/', "")
                    return listOf(root).plus(folder.split('/').filter { it.isNotBlank() }).joinToString(SEP)
                }
                "com.android.providers.downloads.documents" -> {
                    if (docId.startsWith("raw:")) return folderOfPath(docId.removePrefix("raw:"))
                    val id = docId.substringAfter(':').toLongOrNull()
                    if (id != null && Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                        relativePath(context, ContentUris.withAppendedId(MediaStore.Files.getContentUri("external"), id))?.let { return it }
                    }
                    return S.files.downloads
                }
                "com.android.providers.media.documents" -> {
                    val id = docId.substringAfter(':').toLongOrNull()
                    if (id != null && Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                        relativePath(context, ContentUris.withAppendedId(MediaStore.Files.getContentUri("external"), id))?.let { return it }
                    }
                }
            }
        }
        if (authority == MediaStore.AUTHORITY && Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            relativePath(context, uri)?.let { return it }
        }
        // Unele aplicații dau calea direct în adresă (…/storage/emulated/0/Download/x.docx).
        uri.path?.let { p ->
            val i = p.indexOf("/storage/")
            if (i >= 0) return folderOfPath(p.substring(i))
        }
        knownApps().entries.firstOrNull { authority.startsWith(it.key) }?.let { return it.value }
        // Altfel: numele aplicației care a dat fișierul.
        val provider = context.packageManager.resolveContentProvider(authority, 0) ?: return null
        return provider.applicationInfo?.loadLabel(context.packageManager)?.toString()
    }

    /**
     * Calea reală a fișierului din spatele adresei, citită din /proc/self/fd.
     * Întoarce doar căi din memoria comună (/storage/...), nu fișiere temporare ale altor aplicații.
     */
    private fun realPath(context: Context, uri: Uri): String? = try {
        context.contentResolver.openFileDescriptor(uri, "r")?.use { pfd ->
            val p = Os.readlink("/proc/self/fd/${pfd.fd}")
            normalize(p)
        }
    } catch (_: Throwable) {
        null
    }

    /** „/mnt/user/0/emulated/0/x” sau „/sdcard/x” -> „/storage/emulated/0/x”. */
    private fun normalize(p: String): String? {
        val i = p.indexOf("/emulated/")
        if (i >= 0) return "/storage" + p.substring(i)
        if (p.startsWith("/sdcard/")) return "/storage/emulated/0/" + p.removePrefix("/sdcard/")
        if (p.startsWith("/storage/")) return p
        val m = Regex("^/mnt/(?:media_rw|user/\\d+)/([0-9A-Fa-f]{4}-[0-9A-Fa-f]{4})/(.*)$").find(p)
        if (m != null) return "/storage/${m.groupValues[1]}/${m.groupValues[2]}"
        return null
    }

    /** Dosarul din MediaStore (Android 10+), ex. „Download/WhatsApp/”. */
    private fun relativePath(context: Context, uri: Uri): String? {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) return null
        context.contentResolver.query(uri, arrayOf(MediaStore.MediaColumns.RELATIVE_PATH), null, null, null)?.use { c ->
            if (c.moveToFirst()) {
                val rel = c.getString(0) ?: return null
                return listOf(S.files.internalStorage).plus(rel.split('/').filter { it.isNotBlank() }).joinToString(SEP)
            }
        }
        return null
    }

    /** „/storage/emulated/0/Download/x.docx” -> „Memorie internă › Download”. */
    private fun folderOfPath(path: String): String {
        val folder = path.substringBeforeLast('/')
        val parts = folder.split('/').filter { it.isNotBlank() }
        val rest = when {
            parts.size >= 3 && parts[0] == "storage" && parts[1] == "emulated" -> listOf(S.files.internalStorage) + parts.drop(3)
            parts.size >= 2 && parts[0] == "storage" -> listOf(S.files.sdCard) + parts.drop(2)
            else -> parts
        }
        return tidy(rest).joinToString(SEP)
    }

    /** „Android › media › com.whatsapp › WhatsApp › …” -> „WhatsApp › …” (mai scurt și mai clar). */
    private fun tidy(parts: List<String>): List<String> {
        val i = parts.indexOf("Android")
        if (i < 0 || i + 2 >= parts.size || parts[i + 1] !in setOf("media", "data")) return parts
        val pkg = parts[i + 2]
        val app = knownApps().entries.firstOrNull { pkg.startsWith(it.key) }?.value
        val after = parts.drop(i + 3)
        return if (app != null && after.firstOrNull() == app) parts.take(i) + after
        else parts.take(i) + listOf(app ?: pkg) + after
    }
}
