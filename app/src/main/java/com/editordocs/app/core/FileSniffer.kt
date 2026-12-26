package com.editordocs.app.core

import java.io.File
import java.io.InputStream
import java.util.zip.ZipFile

/** Ce e de fapt un fișier. */
enum class FileSort {
    DOCX,
    PDF,
    /** Document Office cu parolă la deschidere. */
    PROTECTED,
    /** Word 97–2003. */
    DOC,
    ODT,
    RTF,
    /** Șablon Word. */
    DOTX,
    /** Document sau șablon Word cu macrocomenzi. */
    DOCM,
    /** Tabel sau prezentare (Excel, PowerPoint, LibreOffice). */
    OTHER_OFFICE,
    EMPTY,
    UNKNOWN,
}

/** Recunoaște fișierul după conținut, nu după nume: numele poate minți, iar un .docx cu parolă nici nu e un .docx pe dinăuntru. */
object FileSniffer {
    fun of(file: File): FileSort = try {
        val head = file.inputStream().use { it.readUpTo(1024) }
        when {
            head.isEmpty() -> FileSort.EMPTY
            head.startsWith(OLE) -> old(file)
            head.startsWith("PK".toByteArray()) -> zip(file)
            head.startsWith("{\\rt".toByteArray()) -> FileSort.RTF
            "%PDF-" in String(head, Charsets.ISO_8859_1) -> FileSort.PDF
            else -> FileSort.UNKNOWN
        }
    } catch (_: Exception) {
        FileSort.UNKNOWN
    }

    private val OLE = intArrayOf(0xD0, 0xCF, 0x11, 0xE0, 0xA1, 0xB1, 0x1A, 0xE1).map { it.toByte() }.toByteArray()

    /** Formatul vechi Office e un mic sistem de fișiere: căutăm în el intrările care spun ce conține. */
    private fun old(file: File): FileSort {
        val names = mapOf(
            "EncryptedPackage" to FileSort.PROTECTED,
            "WordDocument" to FileSort.DOC,
            "Workbook" to FileSort.OTHER_OFFICE,
            "Book" to FileSort.OTHER_OFFICE,
            "PowerPoint Document" to FileSort.OTHER_OFFICE,
        ).map { (name, sort) -> name.toByteArray(Charsets.UTF_16LE) to sort }
        val found = HashSet<FileSort>()
        // O intrare are 128 de octeți și stă la un multiplu de 128: numele, iar la octetul 64 lungimea lui.
        val block = ByteArray(64 * 1024)
        file.inputStream().use { input ->
            while (true) {
                val n = input.fill(block)
                for (at in 0..n - ENTRY step ENTRY) for ((name, sort) in names) {
                    if (block[at] == name[0] && block[at + 64] == (name.size + 2).toByte() && block[at + 65] == 0.toByte() && name.indices.all { block[at + it] == name[it] }) found.add(sort)
                }
                if (n < block.size) break
            }
        }
        return listOf(FileSort.PROTECTED, FileSort.DOC, FileSort.OTHER_OFFICE).firstOrNull { it in found } ?: FileSort.UNKNOWN
    }

    private const val ENTRY = 128

    private fun zip(file: File): FileSort = ZipFile(file).use { z ->
        fun text(name: String) = z.getEntry(name)?.let { e -> z.getInputStream(e).use { String(it.readUpTo(MAX_TEXT), Charsets.UTF_8) } }.orEmpty()
        val open = text("mimetype")
        val types = text(DocxPackage.CONTENT_TYPES)
        fun has(type: String) = types.contains(type, ignoreCase = true)
        when {
            open.startsWith("application/vnd.oasis.opendocument.text") -> FileSort.ODT
            open.startsWith("application/vnd.oasis.opendocument.") -> FileSort.OTHER_OFFICE
            // Întâi Word: un document poate avea înăuntru un tabel Excel.
            has("wordprocessingml.document.main+xml") -> FileSort.DOCX
            has("wordprocessingml.template.main+xml") -> FileSort.DOTX
            has("ms-word.document.macroEnabled") || has("ms-word.template.macroEnabled") -> FileSort.DOCM
            has("spreadsheetml") || has("presentationml") || has("ms-excel") || has("ms-powerpoint") -> FileSort.OTHER_OFFICE
            else -> FileSort.UNKNOWN
        }
    }

    private const val MAX_TEXT = 1024 * 1024

    private fun InputStream.readUpTo(max: Int): ByteArray = ByteArray(max).let { it.copyOf(fill(it)) }

    /** Umple [into], cât are de unde; întoarce câți octeți a citit. */
    private fun InputStream.fill(into: ByteArray): Int {
        var n = 0
        while (n < into.size) {
            val r = read(into, n, into.size - n)
            if (r < 0) break
            n += r
        }
        return n
    }

    private fun ByteArray.startsWith(start: ByteArray) = size >= start.size && start.indices.all { this[it] == start[it] }
}
