package com.editordocs.app

import android.content.Context
import android.net.Uri
import com.editordocs.app.core.FileSniffer
import com.editordocs.app.core.FileSort
import org.json.JSONObject
import java.io.File
import java.io.IOException
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/** Versiunea de acum a fișierului [name] nu se poate păstra, deci nu scriem peste el până nu hotărăște omul. */
class NoBackupException(val name: String, cause: Throwable?) : IOException("Fără copie de siguranță", cause) {
    /** Fișierul se citește, dar pe telefon nu mai e loc pentru copie. */
    val noSpace: Boolean get() = Storage.isFull(this)
}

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
     * folosim [fallback] (copia făcută la deschidere). [write] primește fișierul copiei, ca să-l poată
     * pune la loc dacă scrierea nu iese bine, sau null dacă fișierul e nou și n-are ce păstra. Cât scrie, copia nu se șterge.
     * Dacă are ce păstra și nu se poate, aruncă [NoBackupException]: atunci nu se scrie nimic fără să întrebăm.
     */
    fun <T> beforeOverwrite(context: Context, target: Uri, name: String, fallback: File?, write: (File?) -> T): T {
        val copy = holdCurrent(context, target, name, fallback)
        try {
            return write(copy)
        } finally {
            release(copy)
        }
    }

    /** Copia versiunii de acum, deja trecută în [inUse]: între „am găsit-o” și „o folosesc” n-o poate șterge nimeni. */
    private fun holdCurrent(context: Context, target: Uri, name: String, fallback: File?): File? {
        val folder = dir(context)
        val tmp = Storage.temp(folder, "copie", "tmp")
        try {
            val now = take(context, target, tmp)
            if (now != Taken.ALL) {
                if (fallback != null && fallback.exists()) SafeSave.writeLocal(tmp) { out -> fallback.inputStream().use { it.copyTo(out) } }
                else if (now == Taken.NOTHING) return null
                else throw NoBackupException(name, null)
            }
            val sha256 = SafeSave.digest(tmp).sha256
            val location = Recents.list(context).firstOrNull { it.uri == target }?.location.orEmpty()
            return synchronized(inUse) {
                // Dacă ultima copie a acestui document e identică, n-are rost s-o mai păstrăm o dată.
                (list(context).firstOrNull { it.uri == target }?.takeIf { it.sha256 == sha256 }?.file
                    ?: keep(context, tmp, name, target, location, sha256)).also { inUse.add(it) }
            }
        } catch (e: NoBackupException) {
            throw e
        } catch (e: Exception) {
            throw NoBackupException(name, e)
        } finally {
            tmp.delete()
        }
    }

    /** Face din [tmp] o copie de siguranță și lasă loc doar câte trebuie. */
    private fun keep(context: Context, tmp: File, name: String, target: Uri, location: String, sha256: String): File {
        val now = System.currentTimeMillis()
        val stamp = SimpleDateFormat("yyyy-MM-dd_HH-mm-ss-SSS", Locale.ROOT).format(Date(now))
        val ext = (if (isWord(tmp, name)) Drawer.WORD else Drawer.PDF).ext
        val file = generateSequence(0) { it + 1 }.map { File(dir(context), "copie_$stamp${if (it == 0) "" else "-$it"}.$ext") }.first { !it.exists() }
        try {
            // Întâi numele și data, apoi copia: așa nu poate rămâne o copie despre care nu știm a cui e.
            metaOf(file).writeText(
                JSONObject()
                    .put("name", name)
                    .put("uri", target.toString())
                    .put("location", location)
                    .put("time", now)
                    .put("sha256", sha256)
                    .toString()
            )
            if (!tmp.renameTo(file)) throw IOException("copia nu s-a putut muta la locul ei")
        } catch (e: Exception) {
            metaOf(file).delete()
            throw e
        }
        prune(context, keep = file)
        return file
    }

    private enum class Taken { ALL, NOTHING, UNREADABLE }

    /** Copiază în [tmp] ce e acum în [target]. O eroare la scrierea copiei (nu la citirea fișierului) trece mai departe. */
    private fun take(context: Context, target: Uri, tmp: File): Taken {
        val input = try {
            context.contentResolver.openInputStream(target)
        } catch (_: Exception) {
            null
        }
        var readable = input != null
        if (input != null) SafeSave.writeLocal(tmp) { out ->
            val buffer = ByteArray(64 * 1024)
            while (true) {
                val n = try {
                    input.read(buffer)
                } catch (_: Exception) {
                    readable = false
                    break
                }
                if (n < 0) break
                out.write(buffer, 0, n)
            }
            runCatching { input.close() }
        }
        if (readable && tmp.length() > 0) return Taken.ALL
        // N-am citit nimic. Fișierul tocmai creat e chiar gol; altfel are ceva în el și nu ajungem la el.
        val size = Recents.knownSize(context, target)
        return if (size == 0L || readable && size == null) Taken.NOTHING else Taken.UNREADABLE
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
        if (copy != null) synchronized(inUse) { inUse.add(copy) }
        try {
            return block()
        } finally {
            release(copy)
        }
    }

    private fun release(copy: File?) {
        synchronized(inUse) { inUse.remove(copy) }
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
