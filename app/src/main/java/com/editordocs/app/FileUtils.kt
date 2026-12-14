package com.editordocs.app

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import com.editordocs.app.core.InvalidDocxException
import com.editordocs.app.i18n.S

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
        is java.io.FileNotFoundException -> S.errors.fileGone
        is SecurityException -> S.errors.noPermission
        is java.util.zip.ZipException, is InvalidDocxException -> S.errors.notDocx
        is OutOfMemoryError -> S.errors.tooLarge
        is java.io.IOException -> e.message?.takeIf { it.isNotBlank() } ?: S.errors.readWrite
        else -> S.errors.unexpected(e.javaClass.simpleName + (e.message?.let { ": $it" } ?: ""))
    }

    fun openIn(context: Context, uri: Uri): java.io.InputStream =
        context.contentResolver.openInputStream(uri) ?: throw java.io.IOException(S.errors.cannotOpen)

    fun openOut(context: Context, uri: Uri): java.io.OutputStream =
        context.contentResolver.openOutputStream(uri, "wt") ?: throw java.io.IOException(S.errors.cannotWrite)

    /** "raport.docx" -> "raport" */
    fun baseName(name: String): String = name.substringBeforeLast('.', name)
}
