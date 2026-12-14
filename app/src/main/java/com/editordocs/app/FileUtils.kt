package com.editordocs.app

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns

enum class FileKind { PDF, DOCX, OTHER }

object FileUtils {
    const val MIME_PDF = "application/pdf"
    const val MIME_DOCX = "application/vnd.openxmlformats-officedocument.wordprocessingml.document"

    fun displayName(context: Context, uri: Uri): String {
        try {
            context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)
                ?.use { c ->
                    if (c.moveToFirst()) {
                        val name = c.getString(0)
                        if (!name.isNullOrBlank()) return name
                    }
                }
        } catch (_: Exception) {
        }
        return uri.lastPathSegment?.substringAfterLast('/') ?: "document"
    }

    fun kindOf(context: Context, uri: Uri): FileKind {
        val mime = try {
            context.contentResolver.getType(uri)
        } catch (_: Exception) {
            null
        }
        if (mime == MIME_PDF) return FileKind.PDF
        if (mime == MIME_DOCX) return FileKind.DOCX
        val name = displayName(context, uri).lowercase()
        return when {
            name.endsWith(".pdf") -> FileKind.PDF
            name.endsWith(".docx") -> FileKind.DOCX
            else -> FileKind.OTHER
        }
    }

    /** Un mesaj pe înțeles pentru o eroare la citirea sau scrierea unui fișier. */
    fun friendlyError(e: Throwable): String = when (e) {
        is java.io.FileNotFoundException -> "Fișierul nu mai există sau aplicația nu mai are acces la el."
        is SecurityException -> "Aplicația nu are voie să folosească acest fișier. Deschide-l din nou cu „Deschide”."
        is java.util.zip.ZipException -> "Fișierul nu este un document Word valid (.docx) sau este deteriorat."
        is OutOfMemoryError -> "Fișierul este prea mare pentru memoria telefonului."
        is java.io.IOException -> e.message?.takeIf { it.isNotBlank() } ?: "Eroare la citirea sau scrierea fișierului."
        else -> "Eroare neașteptată (${e.javaClass.simpleName}${e.message?.let { ": $it" } ?: ""})."
    }

    fun openIn(context: Context, uri: Uri): java.io.InputStream =
        context.contentResolver.openInputStream(uri) ?: throw java.io.IOException("Fișierul nu a putut fi deschis.")

    fun openOut(context: Context, uri: Uri): java.io.OutputStream =
        context.contentResolver.openOutputStream(uri, "wt") ?: throw java.io.IOException("Fișierul nu a putut fi scris.")

    /** "raport.docx" -> "raport" */
    fun baseName(name: String): String = name.substringBeforeLast('.', name)
}
