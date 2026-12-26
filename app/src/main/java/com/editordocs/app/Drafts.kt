package com.editordocs.app

import android.content.Context
import android.net.Uri
import com.editordocs.app.core.DocxDocument
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import org.json.JSONObject
import java.io.File
import java.util.UUID

/**
 * Ciornele salvate automat: copii ale documentelor cu modificări nesalvate, ținute în aplicație.
 * Dacă telefonul închide aplicația din fundal, te întrebăm dacă vrei să le recuperezi.
 * Fișierul original nu e atins până nu apeși tu pe „Salvează”.
 *
 * Fiecare document deschis are ciorna lui ([Info.key]), ca una să n-o înlocuiască niciodată pe a altuia.
 * Ciorna unică de până la v0.1.58 („ciorna.docx”) se citește la fel ca restul.
 */
object Drafts {
    /** [key] = numele fișierelor ei, fără extensie. */
    data class Info(val key: String, val uri: Uri?, val name: String, val time: Long)

    /** Aici se scriu ciornele: o scriere începută se termină și dacă ecranul documentului s-a închis. */
    val background = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    /**
     * Ce mai facem dacă aplicația se închide din eroare: documentul deschis își scrie ciorna de urgență (vezi [DraftKeeper.rescue]).
     * Îl pune ecranul documentului și îl cheamă [CrashReport], pe firul ecranului.
     */
    @Volatile var rescue: (() -> Unit)? = null

    /** Ciorna de urgență a ciornei „x” e „x-urgenta”. */
    internal const val URGENT = "-urgenta"

    fun newKey(): String = "ciorna-" + UUID.randomUUID()

    private fun dir(context: Context) = File(context.filesDir, "ciorna").apply { mkdirs() }
    fun file(context: Context, key: String) = File(dir(context), "$key.docx")
    private fun meta(context: Context, key: String) = File(dir(context), "$key.json")

    /** Scrie documentul într-un fișier temporar al ciornei [key] și îl verifică; ciorna de până acum nu e atinsă. */
    internal fun prepare(context: Context, key: String, number: Int, job: DocxDocument.SaveJob): File {
        val tmp = File(dir(context), "$key-$number.tmp")
        try {
            SafeSave.writeLocal(tmp) { job.writeTo(it) }
            job.verify(tmp)
        } catch (e: Throwable) {
            tmp.delete()
            throw e
        }
        return tmp
    }

    /** Pune fișierul pregătit [tmp] în locul ciornei [key]. */
    internal fun put(context: Context, key: String, tmp: File, uri: Uri?, name: String) {
        // Întâi numele documentului, apoi ciorna: dacă aplicația e închisă între ele, ciorna tot are nume.
        val about = File(dir(context), "$key.json.tmp")
        about.writeText(
            JSONObject()
                .put("uri", uri?.toString() ?: "")
                .put("name", name)
                .put("time", System.currentTimeMillis())
                .toString()
        )
        replace(about, meta(context, key))
        replace(tmp, file(context, key))
    }

    private fun replace(from: File, to: File) {
        if (!from.renameTo(to)) { from.copyTo(to, overwrite = true); from.delete() }
    }

    /** Toate ciornele, cea mai nouă prima. */
    fun list(context: Context): List<Info> {
        // Rămase pe jumătate când telefonul a închis aplicația.
        val old = System.currentTimeMillis() - 3_600_000
        dir(context).listFiles { f -> f.name.endsWith(".tmp") && f.lastModified() < old }?.forEach { it.delete() }
        return dir(context).listFiles { f -> f.isFile && f.name.endsWith(".docx") }.orEmpty()
            .map { f ->
                val key = f.nameWithoutExtension
                try {
                    val o = JSONObject(meta(context, key).readText())
                    Info(key, o.optString("uri").takeIf { it.isNotEmpty() }?.let(Uri::parse), o.optString("name", "Document.docx"), o.optLong("time"))
                } catch (_: Exception) {
                    // Știm doar textul, nu și al cui era. Tot o oferim: e munca omului.
                    Info(key, null, "Document.docx", f.lastModified())
                }
            }
            .sortedByDescending { it.time }
    }

    fun delete(context: Context, key: String) {
        file(context, key).delete()
        meta(context, key).delete()
    }

    /** Șterge ciorna [key] și pe toate celelalte ale aceluiași document: cea bună și cele de urgență. */
    fun deleteAll(context: Context, key: String) {
        val good = key.substringBefore(URGENT)
        list(context).map { it.key }.filter { it == good || it.startsWith(good + URGENT) }.forEach { delete(context, it) }
        delete(context, key)
    }
}

/**
 * La cât timp se scrie ciorna cât lucrezi: cel mult atât se poate pierde dacă aplicația se închide pe neașteptate.
 * La documentele mari se scrie mai rar, după cât a costat pe telefonul acesta ciorna de dinainte.
 * Când pleci din aplicație, ciorna se scrie imediat, oricât de mare ar fi documentul.
 */
class DraftPace {
    /** Pauza până la următoarea ciornă, în milisecunde. */
    @Volatile var pause = SHORTEST
        private set
    private var lastBlocked = 0L

    /** S-a scris o ciornă de [bytes] octeți, iar ecranul a stat pe loc [blocked] milisecunde cât am pregătit-o. */
    @Synchronized fun wrote(blocked: Long, bytes: Long) {
        // Numai dacă ecranul a stat pe loc de două ori la rând: o dată se întâmplă și la un document mic (ex. prima ciornă).
        val usual = minOf(blocked, lastBlocked)
        lastBlocked = blocked
        pause = maxOf(bytes * 60_000 / MAX_PER_MINUTE, if (usual > SMOOTH) usual * 200 else 0).coerceIn(SHORTEST, LONGEST)
    }

    companion object {
        const val SHORTEST = 5_000L
        /** Oricât de mare ar fi documentul, nu mai rar de atât. */
        const val LONGEST = 60_000L
        /** Cât poate sta ecranul pe loc fără să se simtă, în milisecunde. */
        const val SMOOTH = 50L
        /** Câți octeți scriem cel mult pe minut (până la [LONGEST]). */
        const val MAX_PER_MINUTE = 12L * 1024 * 1024
    }
}

/**
 * Ciorna documentului deschis acum. Scrierea ei ține uneori câteva clipe, iar între timp poți salva, ieși sau scrie mai departe:
 * o scriere începută înainte de [drop] nu mai lasă nimic în urmă, iar una mai veche n-o înlocuiește pe una mai nouă.
 */
class DraftKeeper(context: Context, private val key: String) {
    private val context = context.applicationContext
    private var asked = 0
    /** Scrierile până la aceasta inclusiv nu mai contează. */
    private var done = 0

    /** Numărul scrierii care începe acum (se cere odată cu documentul de scris). */
    @Synchronized fun next(): Int = ++asked

    /** În fundal: scrie ciorna cerută cu numărul [number], dacă mai e nevoie de ea. Întoarce câți octeți a scris pe disc. */
    fun write(number: Int, job: DocxDocument.SaveJob, uri: Uri?, name: String): Long {
        val tmp = Drafts.prepare(context, key, number, job)
        val bytes = tmp.length()
        synchronized(this) {
            if (number <= done) tmp.delete()
            else {
                Drafts.put(context, key, tmp, uri, name)
                done = number
            }
        }
        return bytes
    }

    /** Nu mai e nevoie de ciornă: totul e în fișier sau ai renunțat la modificări. */
    @Synchronized fun drop() {
        done = asked
        Drafts.deleteAll(context, key)
    }

    /**
     * Aplicația se închide din eroare: scrie o ciornă de urgență, verificată ca oricare alta, lângă cea bună, pe care n-o atinge
     * (după o eroare, documentul din memorie poate fi și el stricat). La pornire e oferită prima, fiind cea mai nouă.
     * Așteaptă cel mult câteva secunde, altfel telefonul ar spune că aplicația nu răspunde.
     */
    fun rescue(job: DocxDocument.SaveJob, uri: Uri?, name: String) {
        val urgent = key + Drafts.URGENT
        val writing = Thread { runCatching { Drafts.put(context, urgent, Drafts.prepare(context, urgent, 0, job), uri, name) } }
        writing.start()
        writing.join(4_000)
    }
}
