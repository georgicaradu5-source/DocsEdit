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
        val relative = if (dir.isNotEmpty() && targetPath.startsWith("$dir/")) targetPath.removePrefix("$dir/") else "/$targetPath"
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

        fun open(file: File): DocxPackage {
            val parts = LinkedHashMap<String, ByteArray>()
            ZipFile(file).use { zip ->
                for (entry in zip.entries()) {
                    if (entry.isDirectory) continue
                    parts[entry.name] = readTolerant(zip.getInputStream(entry))
                }
            }
            if (parts["word/document.xml"] == null && parts["_rels/.rels"] == null) {
                throw InvalidDocxException("Fișierul nu este un document Word (.docx) valid.")
            }
            return DocxPackage(parts)
        }

        fun fromParts(parts: LinkedHashMap<String, ByteArray>) = DocxPackage(parts)

        /**
         * Citește tot conținutul unei intrări. Dacă suma de control (CRC) e greșită, păstrăm
         * totuși datele citite: altfel un singur fișier deteriorat ar bloca tot documentul.
         */
        private fun readTolerant(input: InputStream): ByteArray {
            val out = ByteArrayOutputStream()
            val buffer = ByteArray(64 * 1024)
            try {
                input.use {
                    while (true) {
                        val n = it.read(buffer)
                        if (n < 0) break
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
