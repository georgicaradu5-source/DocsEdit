package com.editordocs.app

import android.content.Context
import android.net.Uri
import org.json.JSONObject
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Copiile de siguranță: înainte de fiecare suprascriere a unui document, păstrăm în aplicație
 * versiunea lui de dinainte. Le poți vedea, deschide, salva în altă parte sau restaura
 * din ecranul „Copii de siguranță”.
 *
 * Fiecare copie e un fișier .docx cu un fișier .json alături (numele, locul și data documentului).
 * Copiile mai vechi de v0.1.29 n-au .json; numele și data le aflăm din numele fișierului.
 */
object Backups {
    /** Câte copii păstrăm pentru fiecare document. */
    const val PER_DOCUMENT = 10
    /** Câte copii păstrăm în total și cât spațiu ocupă cel mult (cele mai vechi se șterg). */
    private const val MAX_TOTAL = 100
    private const val MAX_TOTAL_BYTES = 300L * 1024 * 1024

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
        /** Copiile aceluiași document stau împreună. */
        val group: String get() = uri?.toString() ?: "name:$name"
    }

    private fun dir(context: Context) = File(context.filesDir, "copii_de_siguranta").apply { mkdirs() }
    private fun metaOf(file: File) = File(file.parentFile, file.nameWithoutExtension + ".json")

    /** Toate copiile, cele mai noi primele. */
    fun list(context: Context): List<Info> =
        dir(context).listFiles { f -> f.isFile && f.name.endsWith(".docx") }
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
            Info(file, "$base.docx", null, "", file.lastModified(), file.length(), "")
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
        val file = File(folder, "copie_$stamp.docx")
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
     * Păstrează ultimele [PER_DOCUMENT] copii ale fiecărui document și limitele totale. Copia proaspătă ([keep]) și cele
     * folosite chiar acum rămân, chiar dacă sunt peste limită: ies la următoarea copie, dacă tot nu mai au loc.
     */
    private fun prune(context: Context, keep: File) {
        val held = synchronized(inUse) { inUse + keep }
        val all = list(context)
        val extra = all.groupBy { it.group }.values.flatMap { it.drop(PER_DOCUMENT) }.filter { it.file !in held }
        extra.forEach(::delete)
        val rest = all - extra.toSet()
        var count = rest.size
        var total = rest.sumOf { it.size }
        for (oldest in rest.asReversed()) {
            if (count <= MAX_TOTAL && total <= MAX_TOTAL_BYTES) break
            if (oldest.file in held) continue
            delete(oldest)
            count--
            total -= oldest.size
        }
    }
}
