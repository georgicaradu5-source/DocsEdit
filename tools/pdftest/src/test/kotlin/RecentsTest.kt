import android.content.ContentProvider
import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.content.pm.ProviderInfo
import android.database.Cursor
import android.database.MatrixCursor
import android.net.Uri
import android.os.ParcelFileDescriptor
import android.provider.OpenableColumns
import com.editordocs.app.FileKind
import com.editordocs.app.Reach
import com.editordocs.app.Recents
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import java.io.File
import java.io.FileNotFoundException

/** Lista Recente: ce scoți se poate pune la loc, cu tot cu dreptul de a deschide fișierul. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class RecentsTest {
    private val context: Context = RuntimeEnvironment.getApplication()
    private val a = Uri.parse("content://proba/a.docx")
    private val b = Uri.parse("content://proba/b.pdf")

    /** Un loc cu fișiere, ca „Descărcări” sau Google Drive. */
    class Files : ContentProvider() {
        override fun onCreate() = true
        override fun getType(uri: Uri) = null
        override fun insert(uri: Uri, values: ContentValues?) = null
        override fun delete(uri: Uri, s: String?, a: Array<out String>?) = 0
        override fun update(uri: Uri, v: ContentValues?, s: String?, a: Array<out String>?) = 0
        override fun query(uri: Uri, p: Array<out String>?, s: String?, a: Array<out String>?, o: String?): Cursor =
            MatrixCursor(arrayOf(OpenableColumns.SIZE)).apply { addRow(arrayOf<Any?>(if (uri.lastPathSegment == "faramarime") null else 6_500_000L)) }

        override fun openFile(uri: Uri, mode: String): ParcelFileDescriptor = when (uri.lastPathSegment) {
            "sters" -> throw FileNotFoundException()
            "interzis" -> throw SecurityException()
            "ciudat" -> throw IllegalStateException()
            else -> ParcelFileDescriptor.open(File.createTempFile("proba", null), ParcelFileDescriptor.MODE_READ_ONLY)
        }
    }

    private fun withFiles() {
        Robolectric.buildContentProvider(Files::class.java).create(ProviderInfo().apply { authority = "proba" })
    }

    private fun names() = Recents.list(context).map { it.name }
    private fun mayOpen(uri: Uri) = context.contentResolver.persistedUriPermissions.any { it.uri == uri }
    private fun addBoth() {
        Recents.add(context, a, "a.docx", FileKind.DOCX)
        Thread.sleep(3)
        Recents.add(context, b, "b.pdf", FileKind.PDF)
    }

    @Test
    fun `scos din lista si pus la loc, fisierul se deschide in continuare`() {
        addBoth()
        val r = Recents.list(context).first { it.uri == a }
        Recents.remove(context, a)
        assertEquals(listOf("b.pdf"), names())
        assertTrue("dreptul rămâne cât mai poți anula", mayOpen(a))
        Recents.putBack(context, r)
        assertEquals("la locul lui", listOf("b.pdf", "a.docx"), names())
        Recents.release(context, a) // mesajul cu „Anulează” dispare abia acum
        assertTrue(mayOpen(a))
    }

    @Test
    fun `dreptul se elibereaza dupa ce nu mai poti anula`() {
        addBoth()
        Recents.remove(context, a)
        Recents.release(context, a)
        assertFalse(mayOpen(a))
        assertTrue("celelalte rămân", mayOpen(b))
    }

    @Test
    fun `un fisier redeschis intre timp isi pastreaza dreptul`() {
        addBoth()
        Recents.remove(context, a)
        Recents.add(context, a, "a.docx", FileKind.DOCX)
        Recents.release(context, a)
        Recents.releasePending(context)
        assertTrue(mayOpen(a))
        assertEquals(listOf("a.docx", "b.pdf"), names())
    }

    @Test
    fun `daca aplicatia se inchide cu mesajul pe ecran, dreptul se elibereaza la urmatoarea pornire`() {
        addBoth()
        Recents.remove(context, a)
        Recents.releasePending(context)
        assertFalse(mayOpen(a))
        assertTrue(mayOpen(b))
    }

    @Test
    fun `de ce nu se poate deschide un fisier`() {
        withFiles()
        fun reach(name: String) = Recents.reach(context, Uri.parse("content://proba/$name"))
        assertEquals(Reach.OK, reach("bun"))
        assertEquals(Reach.GONE, reach("sters"))
        assertEquals(Reach.NO_ACCESS, reach("interzis"))
        assertEquals(Reach.GONE, reach("ciudat"))
    }

    @Test
    fun `marimea se afla si se tine minte`() {
        withFiles()
        addBoth()
        assertEquals(6_500_000L, Recents.sizeOf(context, a))
        assertEquals(0L, Recents.sizeOf(context, Uri.parse("content://proba/faramarime")))
        Recents.updateDetails(context, a, "Memorie internă", 6_500_000L)
        Recents.updateDetails(context, a, "", 0L) // aflat nimic nou: rămâne ce știam
        val r = Recents.list(context).first { it.uri == a }
        assertEquals("Memorie internă" to 6_500_000L, r.location to r.size)
        Recents.add(context, a, "a.docx", FileKind.DOCX)
        assertEquals("și după redeschidere", 6_500_000L, Recents.list(context).first().size)
    }

    @Test
    fun `lista salvata de versiunile vechi se citeste`() {
        val old = """[{"uri":"content://proba/a.docx","name":"a.docx","kind":"DOCX","time":5,"location":"Memorie internă"}]"""
        context.getSharedPreferences("recente", Context.MODE_PRIVATE).edit().putString("lista", old).commit()
        val r = Recents.list(context).single()
        assertEquals("a.docx" to 0L, r.name to r.size)
    }
}
