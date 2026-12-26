import com.editordocs.app.CrashReport
import com.editordocs.app.i18n.S
import org.junit.After
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test
import java.io.File

/** Aplicația se închide din eroare: ce n-a apucat să intre în ciorna obișnuită intră într-una de urgență, lângă ea. */
class CrashDraftTest : AppTest() {
    private val folder get() = File(context.filesDir, "ciorna")
    private fun files() = folder.listFiles().orEmpty().filter { it.isFile }.associate { it.name to it.readBytes() }
    private fun drafts() = files().filterKeys { it.endsWith(".docx") }.mapValues { runCatching { documentXml(it.value) }.getOrDefault("") }

    // Ce face telefonul după noi (închide procesul) aici nu trebuie să se întâmple.
    private var before: Thread.UncaughtExceptionHandler? = null
    @Before fun quiet() { before = Thread.getDefaultUncaughtExceptionHandler(); Thread.setDefaultUncaughtExceptionHandler { _, _ -> } }
    @After fun restore() { Thread.setDefaultUncaughtExceptionHandler(before) }

    /** O eroare pe firul ecranului. Pe telefon, din clipa aceea nu mai rulează nimic; aici punem la loc fișierele de atunci. */
    private fun crash() {
        app!!.onActivity { Thread.getDefaultUncaughtExceptionHandler()!!.uncaughtException(Thread.currentThread(), IllegalStateException("probă")) }
        val left = files()
        assertNotNull("eroarea se arată la pornire", CrashReport.read(context)); CrashReport.clear(context)
        settle(100); app!!.close(); Thread.sleep(700)
        folder.listFiles().orEmpty().forEach { it.deleteRecursively() }
        left.forEach { (name, data) -> File(folder, name).writeBytes(data) }
    }

    private fun typedWithGoodDraft(): Remote {
        val a = docx("A.docx", "Documentul A")
        start(a, "Documentul A"); type("Documentul A", "BUN "); settle(5100)
        waitFor("ciorna obișnuită") { drafts().values.any { "BUN" in it } }
        type("Documentul A", "NOU ")
        return a
    }

    @Test fun `se inchide din eroare inainte de prima ciorna`() {
        val a = docx("A.docx", "Documentul A")
        start(a, "Documentul A"); type("Documentul A", "MUNCA "); crash()
        assertTrue("ce am scris s-a pierdut", drafts().values.any { "MUNCA" in it })
        start(); tap(S.main.recover); waitText("MUNCA")
        assertFalse("originalul nu se atinge", "MUNCA" in a.text)
    }

    @Test fun `ciorna de urgenta nu o inlocuieste pe cea buna`() {
        typedWithGoodDraft(); val good = files(); crash()
        for ((name, data) in good) assertArrayEquals("ciorna bună s-a schimbat: $name", data, files()[name])
        assertEquals("ciorna bună și cea de urgență", 2, drafts().size)
        // Întâi e oferită cea de urgență; dacă renunț la ea, cea bună.
        start(); waitText(S.main.recover); tap(S.main.discardChanges); waitText(S.main.recover); tap(S.main.recover)
        waitText("BUN"); assertFalse(shown("NOU"))
    }

    @Test fun `recuperez ciorna de urgenta si salvez - nu mai ramane nicio ciorna`() {
        val a = typedWithGoodDraft(); crash()
        start(); tap(S.main.recover); waitText("NOU"); settle(1000)
        assertEquals("până salvez, rămân amândouă", 2, drafts().size)
        tapIcon(S.common.save); settle(500)
        if (shown(S.editor.overwrite)) tap(S.editor.overwrite)
        waitFor("salvarea") { runCatching { a.text }.getOrDefault("").let { "NOU" in it && "BUN" in it } } // cât se scrie, fișierul e pe jumătate
        waitFor("ciornele șterse") { drafts().isEmpty() }
    }

    @Test fun `ciorna de urgenta nu se poate scrie - ramane cea buna`() {
        typedWithGoodDraft(); val good = files()
        val key = good.keys.first { it.endsWith(".docx") }.removeSuffix(".docx")
        File(folder, "$key-urgenta-0.tmp").mkdirs() // scrierea ei dă eroare
        crash()
        assertEquals(good.keys, files().keys)
        for ((name, data) in good) assertArrayEquals("ciorna bună s-a schimbat: $name", data, files()[name])
    }

    @Test fun `fara modificari noi nu apare nicio ciorna de urgenta`() {
        val a = docx("A.docx", "Documentul A")
        start(a, "Documentul A"); crash(); assertEquals(0, drafts().size)
        start(a, "Documentul A"); type("Documentul A", "BUN "); settle(5100); waitFor("ciorna") { drafts().isNotEmpty() }; settle(300)
        crash(); assertEquals("ciorna obișnuită are deja tot", 1, drafts().size)
    }

    @Test fun `documentul recuperat inchide iar aplicatia - nu se aduna ciorne`() {
        val a = typedWithGoodDraft(); crash()
        val two = files().filterKeys { it.endsWith(".docx") }.mapValues { it.value.toList() }
        repeat(2) {
            start(); tap(S.main.recover); waitText("NOU"); crash()
            assertEquals("aceleași două ciorne", two, files().filterKeys { it.endsWith(".docx") }.mapValues { it.value.toList() })
        }
        assertFalse("NOU" in a.text)
    }
}
