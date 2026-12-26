package com.editordocs.app

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import android.system.ErrnoException
import android.system.OsConstants
import com.editordocs.app.core.DocxLimits
import com.editordocs.app.core.FileLimitException
import com.editordocs.app.core.FileSniffer
import com.editordocs.app.core.FileSort
import com.editordocs.app.core.InvalidDocxException
import com.editordocs.app.i18n.S
import com.editordocs.app.core.PdfProblem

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
        is FileLimitException -> S.errors.limit(e.reason, e.limit)
        is PdfProblem -> S.pdf.problem(e.reason, e.pages)
        is SafeSave.SaveException -> S.errors.saveCheck(e.failure)
        is java.io.FileNotFoundException -> S.errors.fileGone
        is SecurityException -> S.errors.noPermission
        is java.util.zip.ZipException, is InvalidDocxException -> S.errors.notDocx
        is OutOfMemoryError -> S.errors.tooLarge
        is java.io.IOException -> if (isNoSpace(e)) S.errors.noSpace else e.message?.takeIf { it.isNotBlank() } ?: S.errors.readWrite
        else -> S.errors.unexpected(e.javaClass.simpleName + (e.message?.let { ": $it" } ?: ""))
    }

    /** S-a terminat locul de pe telefon? */
    fun isNoSpace(e: Throwable): Boolean =
        generateSequence(e) { it.cause }.take(5).any { it is ErrnoException && it.errno == OsConstants.ENOSPC }

    /** Ce tipuri lăsăm să fie alese cu „Deschide”: și cele pe care nu le putem deschide, ca să spunem ce se poate face cu ele. */
    val PICKABLE = arrayOf(
        MIME_DOCX,
        MIME_PDF,
        "application/msword",
        "application/vnd.oasis.opendocument.text",
        "application/rtf",
        "text/rtf",
        "application/vnd.openxmlformats-officedocument.wordprocessingml.template",
        "application/vnd.ms-word.document.macroenabled.12",
        "application/vnd.ms-word.document.macroEnabled.12",
        "application/vnd.ms-word.template.macroenabled.12",
        "application/vnd.ms-word.template.macroEnabled.12",
    )

    /** Ce e de fapt fișierul, după conținut. Îl copiem o clipă în aplicație, ca să ne putem uita în el. */
    fun identify(context: Context, uri: Uri): FileSort {
        val copy = java.io.File.createTempFile("tip-", null, context.cacheDir)
        try {
            openIn(context, uri).use { copyLimited(it, copy) }
            return FileSniffer.of(copy)
        } finally {
            copy.delete()
        }
    }

    fun openIn(context: Context, uri: Uri): java.io.InputStream =
        context.contentResolver.openInputStream(uri) ?: throw java.io.IOException(S.errors.cannotOpen)

    fun openOut(context: Context, uri: Uri): java.io.OutputStream =
        context.contentResolver.openOutputStream(uri, "wt") ?: throw java.io.IOException(S.errors.cannotWrite)

    /** Cel mai mare fișier pe care îl copiem în aplicație ca să-l deschidem. */
    const val MAX_FILE_BYTES = 300L * DocxLimits.MB

    /**
     * Limitele la deschiderea unui .docx, după memoria pe care o are aplicația pe acest telefon.
     * Textul documentului (XML) ocupă în memorie de ~10 ori mai mult decât pe disc, de aceea
     * limita pentru el e mai mică.
     */
    fun docxLimits(): DocxLimits {
        val heap = Runtime.getRuntime().maxMemory()
        return DocxLimits(
            maxFileBytes = MAX_FILE_BYTES,
            maxPartBytes = minOf(200L * DocxLimits.MB, heap / 4),
            maxXmlPartBytes = minOf(64L * DocxLimits.MB, heap / 16),
            maxTotalBytes = minOf(400L * DocxLimits.MB, heap / 3),
        )
    }

    /** Copiază un fișier deschis în aplicație, dar se oprește dacă e mai mare de [max] octeți. */
    fun copyLimited(input: java.io.InputStream, target: java.io.File, max: Long = MAX_FILE_BYTES) {
        target.outputStream().use { out ->
            val buffer = ByteArray(64 * 1024)
            var total = 0L
            while (true) {
                val n = input.read(buffer)
                if (n < 0) break
                total += n
                if (total > max) throw FileLimitException(FileLimitException.Reason.FILE_TOO_LARGE, max)
                out.write(buffer, 0, n)
            }
        }
    }

    /** "raport.docx" -> "raport" */
    fun baseName(name: String): String = name.substringBeforeLast('.', name)
}
