package com.editordocs.app

import android.content.Context
import android.net.Uri
import com.editordocs.app.core.FileSniffer
import com.editordocs.app.core.FileSort
import org.json.JSONObject
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Copiile de siguranță: înainte să scriem peste un fișier, păstrăm în aplicație
 * versiunea lui de dinainte. Le poți vedea, deschide, salva în altă parte sau restaura
 * din ecranul „Copii de siguranță”.
 *
 * Fiecare copie e un fișier .docx sau .pdf cu un fișier .json alături (numele, locul și data documentului).
 * Copiile mai vechi de v0.1.29 n-au .json; numele și data le aflăm din numele fișierului.
 */
object Backups {
    /** Câte copii păstrăm pentru fiecare document Word. */
    const val PER_DOCUMENT = 10
    /** Câte copii păstrăm pentru fiecare PDF. */
    const val PER_PDF = 3
    /** Câte copii păstrăm în fiecare sertar (cele mai vechi se șterg). */
    private const val MAX_TOTAL = 100

    /**
     * Copiile Word și cele PDF stau în sertare separate, fiecare cu limitele lui: un PDF poate avea sute de MB și, dacă
     * ar împărți locul cu documentele Word, le-ar scoate copiile. Așa, un PDF nu poate scoate decât copii de PDF-uri.
     * [maxBytes] = cât ocupă cel mult tot sertarul; cea mai nouă copie rămâne oricum, chiar dacă e ea singură mai mare.
     */
    private enum class Drawer(val ext: String, val perDocument: Int, val maxBytes: Long) {
        WORD("docx", PER_DOCUMENT, 300L * 1024 * 1024),
        PDF("pdf", PER_PDF, 100L * 1024 * 1024);

        fun holds(file: File) = file.extension == ext
    }

    class Info(
        val file: File,
        /** Numele documentului (ex. „Lucrare.docx”). */
        val name: String,
        /** Documentul de la care vine copia (null la copiile vechi). */
        val uri: Uri?,
        /** Locul documentului, ca în Recente (poate fi gol). */
        val location: String,
        val time: Long,
        val size: Long,
        val sha256: String,
    ) {
        val isPdf: Boolean get() = Drawer.PDF.holds(file)
        /** Copiile aceluiași document stau împreună. */
        val group: String get() = uri?.toString() ?: "name:$name"
    }

    private fun dir(context: Context) = File(context.filesDir, "copii_de_siguranta").apply { mkdirs() }
    private fun metaOf(file: File) = File(file.parentFile, file.nameWithoutExtension + ".json")

    /** Toate copiile, cele mai noi primele. */
    fun list(context: Context): List<Info> =
        dir(context).listFiles { f -> f.isFile && Drawer.entries.any { it.holds(f) } }
            .orEmpty()
            .mapNotNull { read(it) }
            .sortedByDescending { it.time }

    private fun read(file: File): Info? = try {
        val meta = metaOf(file)
        if (meta.exists()) {
            val o = JSONObject(meta.readText())
            Info(
                file = file,
                name = o.optString("name", file.name),
                uri = o.optString("uri").takeIf { it.isNotEmpty() }?.let(Uri::parse),
                location = o.optString("location"),
                time = o.optLong("time", file.lastModified()),
                size = file.length(),
                sha256 = o.optString("sha256"),
            )
        } else {
            // Copie veche: „Lucrare_2026-12-01_14-30-00.docx”.
            val base = file.nameWithoutExtension.replace(Regex("_\\d{4}-\\d{2}-\\d{2}_\\d{2}-\\d{2}-\\d{2}$"), "")
            Info(file, "$base.${file.extension}", null, "", file.lastModified(), file.length(), "")
        }
    } catch (_: Exception) {
        null
    }

    /**
     * Păstrează versiunea de acum a documentului [target], chiar înainte să fie suprascris.
     * O citim din fișier (poate s-a schimbat între timp în altă aplicație); dacă nu se poate citi,
     * folosim [fallback] (copia făcută la deschidere). Întoarce fișierul copiei, ca salvarea
     * să-l poată pune la loc dacă scrierea nu iese bine, sau null dacă n-a fost nimic de păstrat.
     */
    fun beforeOverwrite(context: Context, target: Uri, name: String, fallback: File?): File? {
        val folder = dir(context)
        val tmp = File(folder, "in_lucru.tmp")
        val ok = try {
            context.contentResolver.openInputStream(target)?.use { input ->
                tmp.outputStream().use { input.copyTo(it) }
                true
            } ?: false
        } catch (_: Exception) {
            false
        }
        if (!ok || tmp.length() == 0L) {
            if (fallback == null || !fallback.exists()) {
                tmp.delete()
                return null
            }
            fallback.copyTo(tmp, overwrite = true)
        }
        val digest = SafeSave.digest(tmp)
        // Dacă ultima copie a acestui document e identică, n-are rost s-o mai păstrăm o dată.
        val same = list(context).firstOrNull { it.uri == target }?.takeIf { it.sha256 == digest.sha256 }
        if (same != null) {
            tmp.delete()
            return same.file
        }
        val now = System.currentTimeMillis()
        val stamp = SimpleDateFormat("yyyy-MM-dd_HH-mm-ss-SSS", Locale.ROOT).format(Date(now))
        val file = File(folder, "copie_$stamp." + (if (isWord(tmp, name)) Drawer.WORD else Drawer.PDF).ext)
        if (!tmp.renameTo(file)) {
            tmp.copyTo(file, overwrite = true)
            tmp.delete()
        }
        val location = Recents.list(context).firstOrNull { it.uri == target }?.location.orEmpty()
        metaOf(file).writeText(
            JSONObject()
                .put("name", name)
                .put("uri", target.toString())
                .put("location", location)
                .put("time", now)
                .put("sha256", digest.sha256)
                .toString()
        )
        prune(context, keep = file)
        return file
    }

    /** În sertarul Word intră numai documente; orice altceva nu are voie să le ia locul. */
    private fun isWord(file: File, name: String): Boolean = when (FileSniffer.of(file)) {
        FileSort.PDF, FileSort.OTHER_OFFICE -> false
        FileSort.UNKNOWN, FileSort.EMPTY -> name.endsWith(".docx", ignoreCase = true) // poate un document stricat
        else -> true
    }

    /** Copiile folosite chiar acum: se restaurează sau stau de rezervă cât se scrie documentul. */
    private val inUse = ArrayList<File>()

    /** Cât ține [block], copia [copy] nu se șterge: nici ca să facă loc altora, nici la cerere. */
    fun <T> using(copy: File?, block: () -> T): T {
        if (copy == null) return block()
        synchronized(inUse) { inUse.add(copy) }
        try {
            return block()
        } finally {
            synchronized(inUse) { inUse.remove(copy) }
        }
    }

    fun delete(info: Info) {
        synchronized(inUse) {
            if (info.file in inUse) return
            info.file.delete()
            metaOf(info.file).delete()
        }
    }

    /**
     * Păstrează limitele fiecărui sertar. Copia proaspătă ([keep]) și cele folosite chiar acum rămân,
     * chiar dacă sunt peste limită: ies la următoarea copie, dacă tot nu mai au loc.
     */
    private fun prune(context: Context, keep: File) {
        val held = synchronized(inUse) { inUse + keep }
        val all = list(context)
        for (drawer in Drawer.entries) prune(all.filter { drawer.holds(it.file) }, drawer, held)
    }

    /** [all] = copiile din [drawer], cele mai noi primele. */
    private fun prune(all: List<Info>, drawer: Drawer, held: List<File>) {
        val extra = all.groupBy { it.group }.values.flatMap { it.drop(drawer.perDocument) }.filter { it.file !in held }
        extra.forEach(::delete)
        val rest = all - extra.toSet()
        var count = rest.size
        var total = rest.sumOf { it.size }
        for (oldest in rest.asReversed()) {
            if (count <= MAX_TOTAL && total <= drawer.maxBytes) break
            if (oldest.file in held) continue
            delete(oldest)
            count--
            total -= oldest.size
        }
    }
}
