import android.system.ErrnoException
import android.system.OsConstants
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isRoot
import androidx.core.graphics.Insets
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import com.editordocs.app.*
import com.editordocs.app.i18n.S
import org.junit.Assert.*
import org.junit.Test
import java.io.File
import java.io.IOException
import java.nio.file.Files

/** Bănuiala b6: când se termină locul de pe telefon, aplicația o spune, și spune ce s-a întâmplat cu fișierul. */
class NoSpaceTest : AppTest() {
    /**
     * De acum, fiecare fișier temporar [what] din [folder] e o legătură spre /dev/full: orice octet scris acolo dă eroarea
     * adevărată a sistemului, „nu mai e loc”. Numele merg la rând, deci le știm pe următoarele.
     */
    private fun full(folder: File, what: String): List<File> {
        folder.mkdirs()
        val (run, next) = Regex("temp-(\\w+)-(\\d+)-.*").matchEntire(Storage.temp(folder, "x", "y").name)!!.destructured
        return (1..30).map { File(folder, "temp-$run-${next.toInt() + it}-$what") }.onEach { Files.createSymbolicLink(it.toPath(), File("/dev/full").toPath()) }
    }
    private val copies get() = File(context.filesDir, "copii_de_siguranta")
    private fun text() = screen().joinToString("\n")
    /** Eroarea pe care o dă Androidul când nu mai e loc în locul ales. */
    private fun noSpace() = IOException("write failed: ENOSPC (No space left on device)", ErrnoException("write", OsConstants.ENOSPC))
    private fun seen(): String { val all = LinkedHashSet<String>(); repeat(50) { rule.mainClock.advanceTimeBy(100); rule.waitForIdle(); Thread.sleep(20); all += screen() }; return all.joinToString("\n") }
    private val mentions = Regex("nu mai e loc pe telefon", RegexOption.IGNORE_CASE)

    @Test fun `memoria plina la pregatirea documentului`() {
        val a = docx("A.docx", "Documentul A"); val before = a.data
        start(a, "Documentul A"); type("Documentul A", "UNU ")
        val links = full(context.cacheDir, "salvare.docx"); tapIcon(S.common.save); tap(S.editor.overwrite)
        waitFor("mesajul") { mentions in text() }; settle(6000); assertTrue("a dispărut înainte să fie citit", mentions in text())
        val text = seen(); assertTrue(text, mentions in text); assertFalse(text, S.editor.cannotWriteOriginal in text)
        assertEquals(0, a.writes); assertArrayEquals(before, a.data)
        links.forEach { it.delete() } // ai eliberat loc: „Salvează” merge în același fișier
        tapIcon(S.common.save); tap(S.editor.overwrite); waitFor("salvarea") { a.data.isNotEmpty() && "UNU" in a.text }
        settle(300); assertFalse("mesajul vechi a rămas", mentions in text())
    }

    @Test fun `memoria plina la copia de siguranta`() {
        val a = docx("A.docx", "Documentul A"); val before = a.data
        start(a, "Documentul A"); type("Documentul A", "UNU ")
        val links = full(copies, "copie.tmp"); tapIcon(S.common.save); tap(S.editor.overwrite); waitText(S.backups.cannotKeepTitle)
        val text = text(); assertTrue(text, mentions in text); assertFalse(text, "Nu pot citi" in text)
        assertEquals(0, a.writes); assertArrayEquals(before, a.data)
        links.forEach { it.delete() }
        tap(S.common.discard); settle(300); tapIcon(S.common.save); tap(S.editor.overwrite); waitFor("salvarea") { a.data.isNotEmpty() && "UNU" in a.text }
        assertArrayEquals(before, Backups.list(context).single().file.readBytes())
    }

    @Test fun `memoria plina la scrierea documentului`() {
        val a = docx("A.docx", "Documentul A"); val before = a.data
        a.onWrite = { n -> if (n == 1) throw noSpace() }
        start(a, "Documentul A"); type("Documentul A", "UNU "); tapIcon(S.common.save); tap(S.editor.overwrite)
        val text = seen(); assertTrue(text, mentions in text); assertTrue(text, "pus la loc" in text); assertArrayEquals(before, a.data)
    }

    @Test fun `mesajul se vede deasupra tastaturii`() {
        val a = docx("A.docx", "Documentul A"); a.onWrite = { n -> if (n == 1) throw noSpace() }
        start(a, "Documentul A"); type("Documentul A", "UNU ")
        val keyboard = 900
        app!!.onActivity {
            val insets = WindowInsetsCompat.Builder().setInsets(WindowInsetsCompat.Type.ime(), Insets.of(0, 0, 0, keyboard)).setVisible(WindowInsetsCompat.Type.ime(), true).build()
            ViewCompat.dispatchApplyWindowInsets(it.window.decorView, insets)
        }
        settle(500); tapIcon(S.common.save); tap(S.editor.overwrite); waitFor("mesajul") { mentions in text() }; settle(300)
        val message = rule.onNode(hasText("nu mai e loc pe telefon", substring = true)).fetchSemanticsNode().boundsInRoot
        val height = rule.onAllNodes(isRoot()).fetchSemanticsNodes().maxOf { it.size.height }
        assertTrue("mesajul e la ${message.top}–${message.bottom}, iar tastatura începe la ${height - keyboard}", message.bottom <= height - keyboard && message.top > 0)
    }

    @Test fun `memoria plina la un PDF nou si la restaurare`() {
        val p = pdf("P.pdf"); val out = remote("P nou.pdf")
        start(p, "Pagina 1"); settle(1000); tapIcon(S.pdf.pen); draw(.4f)
        full(context.cacheDir, "salvare.pdf"); tapIcon(S.common.save); choose(out)
        var text = seen(); assertTrue(text, mentions in text); assertEquals(0, out.writes)
        val a = docx("A.docx", "Documentul A"); Backups.beforeOverwrite(context, a.uri, "A.docx", null) { it }; val now = docx("A2.docx", "Alt text").data; a.data = now
        back(); tap(S.common.exitWithoutSaving); waitText(S.home.newDocument); tap(S.home.backups); waitText("A.docx")
        full(copies, "copie.tmp"); tapIcon(S.home.options); tap(S.backups.restore); waitText(S.backups.restoreTitle); tap(S.backups.restore)
        waitText(S.backups.cannotKeepTitle); text = text(); assertTrue(text, mentions in text); assertArrayEquals(now, a.data)
    }

    @Test fun `memoria plina la deschidere`() {
        full(context.cacheDir, "original.docx"); full(context.cacheDir, "editare.pdf")
        val a = docx("A.docx", "Documentul A"); start(); openFromOutside(a); var text = seen(); assertTrue(text, mentions in text)
        openFromOutside(pdf("P.pdf")); text = seen(); assertTrue(text, mentions in text)
    }

    @Test fun `alte erori nu sunt luate drept lipsa de loc`() {
        assertTrue(Storage.isFull(noSpace())); assertTrue(Storage.isFull(IOException("No space left on device")))
        assertTrue(Storage.isFull(java.io.FileNotFoundException("/x: open failed: ENOSPC (No space left on device)")))
        assertTrue(Storage.isFull(SafeSave.SaveException(SafeSave.Failure.RESTORED, noSpace())))
        assertFalse(Storage.isFull(IOException("write failed: EIO (I/O error)", ErrnoException("write", OsConstants.EIO)))); assertFalse(Storage.isFull(IOException()))
        assertEquals(S.errors.noSpace, FileUtils.friendlyError(java.io.FileNotFoundException("/x: open failed: ENOSPC (No space left on device)")))
    }
}
