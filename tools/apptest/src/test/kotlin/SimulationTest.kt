import com.editordocs.app.*
import com.editordocs.app.SafeSave.Failure
import com.editordocs.app.i18n.S
import org.junit.Assert.*
import org.junit.Test
import java.io.File
import java.io.FileNotFoundException
import java.io.IOException
import kotlin.random.Random

/** Defecte provocate în timpul scrierii. Regula: ori în fișier e versiunea nouă, întreagă, ori cea veche există încă, întreagă. */
class SimulationTest : AppTest() {
    private fun kept(old: ByteArray) = Backups.list(context).any { it.file.readBytes().contentEquals(old) }

    @Test fun `defecte la intamplare - versiunea veche nu se pierde niciodata`() {
        val ends = HashMap<String, Int>()
        for (seed in 1..400) {
            val r = Random(seed); val isPdf = r.nextInt(4) == 0
            val old = (if (isPdf) "%PDF-1.4 vechi $seed " else "vechi $seed ").toByteArray() + r.nextBytes(r.nextInt(1, 40_000))
            val new = "nou $seed ".toByteArray() + r.nextBytes(r.nextInt(1, 40_000))
            val f = remote(if (isPdf) "f$seed.pdf" else "f$seed.docx", old)
            // Fiecare deschidere pentru scriere are soarta ei; după un timp, cu noroc, totul merge iar.
            val fate = List(12) { if (r.nextInt(4) == 0) 0 else r.nextInt(8) }
            fun at(n: Int) = fate.getOrElse(n - 1) { 0 }
            var keptBefore = true
            f.failAfter = { n -> if (at(n) == 1) (n * 977) % new.size else null }
            f.silentCut = { n -> if (at(n) == 2) (n * 1201) % new.size else null }
            f.openError = { n -> when (at(n)) { 3 -> SecurityException("acces retras"); 4 -> FileNotFoundException("șters"); else -> null } }
            f.closeError = { n -> if (at(n) == 5) IOException("fără internet") else null }
            f.onWrite = { n ->
                if (n == 1) keptBefore = kept(old) // dacă aplicația moare exact acum, versiunea veche e deja la adăpost
                if (at(n) == 6) f.canRead = false
                if (at(n) == 7) throw IOException("s-a deschis, s-a golit și a căzut")
            }
            val src = File(dir.root, "nou").apply { writeBytes(new) }; val name = "seed $seed, soarta $fate"
            val end = try { SafeSave.overwrite(context, src, f.uri, f.uri.lastPathSegment!!); null } catch (e: Exception) { e }
            assertTrue("$name: a scris înainte să facă copia", keptBefore)
            when {
                end == null -> assertArrayEquals("$name: a zis că a mers", new, f.data)
                end is SafeSave.SaveException && end.failure == Failure.RESTORED -> assertArrayEquals("$name: a zis că a pus la loc", old, f.data)
                end is SafeSave.SaveException -> { assertEquals(name, Failure.NOT_RESTORED, end.failure); assertTrue("$name: nu e în copii", kept(old)) }
                else -> assertArrayEquals("$name: $end, dar fișierul e schimbat", old, f.data)
            }
            ends.merge(if (end is SafeSave.SaveException) "${end.failure}" else end?.javaClass?.simpleName ?: "a mers", 1, Int::plus)
        }
        println("SIMULARE: $ends")
        assertTrue("$ends", ends.keys.containsAll(listOf("a mers", "RESTORED", "NOT_RESTORED")) && ends.values.all { it >= 5 })
    }

    @Test fun `acces retras cat scrii - alegi alt loc si nu pierzi nimic`() {
        val a = docx("A.docx", "Documentul A"); val before = a.data; val out = remote("Alt loc.docx")
        start(a, "Documentul A"); type("Documentul A", "MUNCA ")
        a.canRead = false; a.openError = { SecurityException("Permission Denial") }
        tapIcon(S.common.save); tap(S.editor.overwrite); waitText(S.editor.cannotWriteOriginal); assertArrayEquals(before, a.data)
        settle(6000); tapIcon(S.common.save); choose(out); waitFor("salvarea în alt loc") { out.data.isNotEmpty() && "MUNCA" in out.text }
        assertArrayEquals(before, a.data); assertTrue(kept(before))
    }

    @Test fun `fisierul sters dupa prima salvare - intreaba, apoi alegi alt loc`() {
        val a = docx("A.docx", "Documentul A"); val out = remote("Alt loc.docx")
        start(a, "Documentul A"); type("Documentul A", "UNU "); tapIcon(S.common.save); tap(S.editor.overwrite); waitFor("prima") { a.data.isNotEmpty() && "UNU" in a.text }; settle(4000)
        val saved = a.data; type("Documentul A", "DOI ")
        a.canRead = false; a.openError = { FileNotFoundException("Missing file") }
        tapIcon(S.common.save); tap(S.editor.overwrite); waitText(S.backups.cannotKeepTitle); assertTrue(shown(S.backups.cannotKeepText("A.docx", noSpace = false)))
        assertArrayEquals(saved, a.data); tap(S.editor.saveAs); choose(out); waitFor("salvarea în alt loc") { out.data.isNotEmpty() && "DOI" in out.text }
        assertTrue("UNU" in out.text)
    }

    @Test fun `Drive fara internet - nu se poate citi, nu scrie fara sa intrebe`() {
        val a = docx("A.docx", "Documentul A")
        start(a, "Documentul A"); type("Documentul A", "UNU "); tapIcon(S.common.save); tap(S.editor.overwrite); waitFor("prima") { a.data.isNotEmpty() && "UNU" in a.text }; settle(4000)
        val saved = a.data; val writes = a.writes; type("Documentul A", "DOI "); a.canRead = false
        tapIcon(S.common.save); tap(S.editor.overwrite); waitText(S.backups.cannotKeepTitle); assertEquals(writes, a.writes); assertArrayEquals(saved, a.data)
        tap(S.common.discard); settle(500); a.canRead = true // a revenit internetul
        tapIcon(S.common.save); tap(S.editor.overwrite); waitFor("salvarea") { a.data.isNotEmpty() && "DOI" in a.text }; assertTrue(kept(saved))
    }

    @Test fun `Drive fara internet la trimitere - versiunea veche ramane in copii si se restaureaza`() {
        val a = docx("A.docx", "Documentul A"); val before = a.data
        // Scrierea se deschide și golește fișierul, dar la închidere cade; cât nu e net, nici punerea la loc nu merge.
        a.closeError = { IOException("fără internet") }; a.silentCut = { 0 }
        start(a, "Documentul A"); type("Documentul A", "MUNCA "); tapIcon(S.common.save); tap(S.editor.overwrite)
        waitText(S.editor.saveFailed(S.errors.saveCheck(Failure.NOT_RESTORED))); assertTrue(shown("Documentul A")); assertTrue(kept(before))
        a.closeError = { null }; a.silentCut = { null } // a revenit internetul
        settle(12_000); backToQuestion(); tap(S.common.exitWithoutSaving); waitText(S.home.newDocument); tap(S.home.backups); waitText("A.docx")
        tapIcon(S.home.options); tap(S.backups.restore); waitText(S.backups.restoreTitle); tap(S.backups.restore)
        waitFor("restaurarea") { a.data.contentEquals(before) }
    }
}
