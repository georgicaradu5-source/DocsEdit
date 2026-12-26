package com.editordocs.app.core

import java.io.ByteArrayOutputStream
import java.io.File
import java.io.InputStream
import java.io.OutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipException
import java.util.zip.ZipFile
import java.util.zip.ZipOutputStream

/**
 * Arhiva .docx: o colecție de fișiere („părți”). Le păstrăm pe toate exact cum sunt
 * și înlocuim doar părțile pe care le modificăm.
 */
class DocxPackage private constructor(
    /** Numele părților, în ordinea originală, și conținutul lor. */
    private val parts: LinkedHashMap<String, ByteArray>,
) {
    val names: Set<String> get() = parts.keys

    fun bytes(name: String): ByteArray? = parts[name]

    fun text(name: String): String? = parts[name]?.toString(Charsets.UTF_8)

    fun put(name: String, bytes: ByteArray) {
        parts[name] = bytes
    }

    fun remove(name: String) {
        parts.remove(name)
    }

    fun putText(name: String, text: String) = put(name, text.toByteArray(Charsets.UTF_8))

    fun write(out: OutputStream) {
        val zip = ZipOutputStream(out)
        // [Content_Types].xml trebuie să fie primul fișier din arhivă.
        val ordered = parts.keys.sortedBy { if (it == CONTENT_TYPES) 0 else 1 }
        for (name in ordered) {
            zip.putNextEntry(ZipEntry(name))
            zip.write(parts.getValue(name))
            zip.closeEntry()
        }
        zip.finish()
        zip.flush()
    }

    // ---------- Relații între părți ----------

    /** Calea părții principale (de obicei word/document.xml). */
    fun mainDocumentPath(): String {
        val rels = text("_rels/.rels")?.let { Xml.parse(it) }
        val target = rels?.getElementsByTag("Relationship")
            ?.firstOrNull { it.attr("Type").endsWith("/officeDocument") }
            ?.attr("Target")
        return target?.removePrefix("/") ?: "word/document.xml"
    }

    /** Relațiile unei părți: id -> (tip, cale absolută în arhivă). */
    fun relationships(partPath: String): Map<String, Pair<String, String>> {
        val relsPath = relsPathOf(partPath)
        val xml = text(relsPath) ?: return emptyMap()
        val dir = partPath.substringBeforeLast('/', "")
        val result = HashMap<String, Pair<String, String>>()
        for (rel in Xml.parse(xml).getElementsByTag("Relationship")) {
            if (rel.attr("TargetMode") == "External") continue
            result[rel.attr("Id")] = rel.attr("Type") to resolvePath(dir, rel.attr("Target"))
        }
        return result
    }

    /** Găsește partea legată de [partPath] cu tipul care se termină în [typeSuffix]. */
    fun relatedPart(partPath: String, typeSuffix: String): String? =
        relationships(partPath).values.firstOrNull { it.first.endsWith(typeSuffix) }?.second

    /** Adaugă o relație nouă de la [partPath] spre [targetPath]. Întoarce id-ul ei. */
    fun addRelationship(partPath: String, type: String, targetPath: String): String {
        val relsPath = relsPathOf(partPath)
        val doc = Xml.parse(
            text(relsPath)
                ?: """<?xml version="1.0" encoding="UTF-8" standalone="yes"?><Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships"></Relationships>"""
        )
        val root = doc.getElementsByTag("Relationships").first()!!
        val used = root.getElementsByTag("Relationship").map { it.attr("Id") }.toSet()
        var n = used.size + 1
        while ("rId$n" in used) n++
        val id = "rId$n"
        val dir = partPath.substringBeforeLast('/', "")
        val relative = when {
            partPath.isEmpty() -> targetPath // relațiile arhivei întregi
            dir.isNotEmpty() && targetPath.startsWith("$dir/") -> targetPath.removePrefix("$dir/")
            else -> "/$targetPath"
        }
        root.appendChild(Xml.el("Relationship").set("Id", id).set("Type", type).set("Target", relative))
        putText(relsPath, Xml.serialize(doc))
        return id
    }

    /** Înregistrează tipul unei părți noi în [Content_Types].xml. */
    fun addContentTypeOverride(partPath: String, contentType: String) {
        val doc = Xml.parse(text(CONTENT_TYPES) ?: return)
        val types = doc.getElementsByTag("Types").first() ?: return
        val partName = "/$partPath"
        if (types.getElementsByTag("Override").any { it.attr("PartName") == partName }) return
        types.appendChild(Xml.el("Override").set("PartName", partName).set("ContentType", contentType))
        putText(CONTENT_TYPES, Xml.serialize(doc))
    }

    companion object {
        const val CONTENT_TYPES = "[Content_Types].xml"

        /**
         * Deschide arhiva cu limitele [limits]. Mărimile le numărăm din datele citite efectiv
         * (o arhivă „otrăvită” poate minți în antet), iar citirea se oprește imediat ce o limită e depășită.
         */
        fun open(file: File, limits: DocxLimits = DocxLimits()): DocxPackage {
            if (file.length() > limits.maxFileBytes) throw FileLimitException(FileLimitException.Reason.FILE_TOO_LARGE, limits.maxFileBytes)
            val parts = LinkedHashMap<String, ByteArray>()
            var total = 0L
            ZipFile(file).use { zip ->
                var count = 0
                for (entry in zip.entries()) {
                    if (entry.isDirectory) continue
                    if (++count > limits.maxParts) throw FileLimitException(FileLimitException.Reason.TOO_MANY_PARTS, limits.maxParts.toLong())
                    val partLimit = if (isXml(entry.name)) limits.maxXmlPartBytes else limits.maxPartBytes
                    val bytes = readTolerant(zip.getInputStream(entry)) { read ->
                        if (read > partLimit) throw FileLimitException(FileLimitException.Reason.PART_TOO_LARGE, partLimit)
                        if (total + read > limits.maxTotalBytes) throw FileLimitException(FileLimitException.Reason.TOTAL_TOO_LARGE, limits.maxTotalBytes)
                        val packed = entry.compressedSize
                        if (read > limits.ratioCheckFromBytes && packed > 0 && read / packed > limits.maxRatio) {
                            throw FileLimitException(FileLimitException.Reason.SUSPICIOUS_COMPRESSION, limits.maxRatio.toLong())
                        }
                    }
                    total += bytes.size
                    parts[entry.name] = bytes
                }
            }
            if (parts["word/document.xml"] == null && parts["_rels/.rels"] == null) {
                throw InvalidDocxException("Fișierul nu este un document Word (.docx) valid.")
            }
            return DocxPackage(parts)
        }

        /**
         * Verifică un fișier tocmai scris: se deschide ca arhivă, sumele de control (CRC) sunt corecte
         * și conține exact părțile din [expected], cu aceiași octeți. Altfel aruncă [SaveCheckException].
         */
        fun verifyWritten(file: File, expected: DocxPackage) {
            val seen = HashSet<String>()
            try {
                ZipFile(file).use { zip ->
                    for (entry in zip.entries()) {
                        if (entry.isDirectory) continue
                        val want = expected.parts[entry.name] ?: throw SaveCheckException("parte în plus: ${entry.name}")
                        val got = zip.getInputStream(entry).use { it.readBytes() } // aici un CRC greșit aruncă eroare
                        if (!got.contentEquals(want)) throw SaveCheckException("parte diferită: ${entry.name}")
                        seen.add(entry.name)
                    }
                }
            } catch (e: ZipException) {
                throw SaveCheckException("arhivă deteriorată: ${e.message}")
            }
            val missing = expected.parts.keys - seen
            if (missing.isNotEmpty()) throw SaveCheckException("lipsesc părți: ${missing.take(3)}")
        }

        private fun isXml(name: String): Boolean {
            val n = name.lowercase()
            return n.endsWith(".xml") || n.endsWith(".rels")
        }

        fun fromParts(parts: LinkedHashMap<String, ByteArray>) = DocxPackage(parts)

        /**
         * Citește tot conținutul unei intrări. Dacă suma de control (CRC) e greșită, păstrăm
         * totuși datele citite: altfel un singur fișier deteriorat ar bloca tot documentul.
         */
        private fun readTolerant(input: InputStream, check: (Long) -> Unit = {}): ByteArray {
            val out = ByteArrayOutputStream()
            val buffer = ByteArray(64 * 1024)
            var read = 0L
            try {
                input.use {
                    while (true) {
                        val n = it.read(buffer)
                        if (n < 0) break
                        read += n
                        check(read)
                        out.write(buffer, 0, n)
                    }
                }
            } catch (_: ZipException) {
                // CRC greșit: datele au fost deja citite integral.
            }
            return out.toByteArray()
        }

        fun relsPathOf(partPath: String): String {
            val dir = partPath.substringBeforeLast('/', "")
            val name = partPath.substringAfterLast('/')
            return if (dir.isEmpty()) "_rels/$name.rels" else "$dir/_rels/$name.rels"
        }

        fun resolvePath(dir: String, target: String): String {
            if (target.startsWith("/")) return target.removePrefix("/")
            val parts = (if (dir.isEmpty()) emptyList() else dir.split('/')).toMutableList()
            for (seg in target.split('/')) {
                when (seg) {
                    "", "." -> {}
                    ".." -> if (parts.isNotEmpty()) parts.removeAt(parts.lastIndex)
                    else -> parts.add(seg)
                }
            }
            return parts.joinToString("/")
        }
    }
}

/** Fișierul nu e un document Word valid. Mesajul e pentru jurnal; aplicația arată propriul mesaj, în limba aleasă. */
class InvalidDocxException(message: String) : IllegalArgumentException(message)

/**
 * Limitele la deschiderea unui .docx, ca un fișier uriaș sau o „bombă” de arhivă (câțiva KB care se
 * despachetează în gigaocteți) să nu blocheze telefonul. Valorile implicite sunt pentru teste;
 * aplicația le calculează după memoria telefonului.
 */
data class DocxLimits(
    /** Mărimea fișierului .docx (comprimat). */
    val maxFileBytes: Long = 300L * MB,
    /** Numărul de fișiere din arhivă (un document obișnuit are 10–100). */
    val maxParts: Int = 10_000,
    /** Mărimea despachetată a unei părți oarecare (ex. o imagine). */
    val maxPartBytes: Long = 200L * MB,
    /** Mărimea despachetată a unei părți XML (textul documentului ocupă în memorie de ~10 ori mai mult). */
    val maxXmlPartBytes: Long = 64L * MB,
    /** Mărimea despachetată a tuturor părților la un loc. */
    val maxTotalBytes: Long = 400L * MB,
    /** De câte ori poate fi mai mare o parte despachetată decât comprimată (XML-ul obișnuit: 5–20). */
    val maxRatio: Int = 200,
    /** Raportul îl verificăm doar la părțile mai mari decât atât. */
    val ratioCheckFromBytes: Long = 4L * MB,
) {
    companion object {
        const val MB = 1024L * 1024L
    }
}

/** Un fișier depășește o limită de siguranță. [limit] e în octeți (sau număr de părți / raport, după [reason]). */
class FileLimitException(val reason: Reason, val limit: Long) : RuntimeException("$reason (limita: $limit)") {
    enum class Reason { FILE_TOO_LARGE, TOO_MANY_PARTS, PART_TOO_LARGE, TOTAL_TOO_LARGE, SUSPICIOUS_COMPRESSION }
}

/** Fișierul scris nu e identic cu ce trebuia scris. */
class SaveCheckException(message: String) : java.io.IOException(message)
