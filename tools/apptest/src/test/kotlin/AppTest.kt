import android.app.Activity
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Matrix
import android.graphics.Rect
import android.graphics.pdf.PdfDocument
import android.graphics.pdf.PdfRenderer
import android.net.Uri
import android.os.ParcelFileDescriptor
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.test.core.app.ActivityScenario
import com.editordocs.app.MainActivity
import com.editordocs.app.i18n.I18n
import com.editordocs.app.i18n.S
import com.tom_roush.pdfbox.android.PDFBoxResourceLoader
import com.tom_roush.pdfbox.pdmodel.PDDocument
import com.tom_roush.pdfbox.pdmodel.PDPage
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import org.junit.After
import org.junit.Before
import org.junit.Rule
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows
import org.robolectric.annotation.Config
import org.robolectric.annotation.Implementation
import org.robolectric.annotation.Implements
import org.robolectric.shadow.api.Shadow
import java.io.*
import java.util.concurrent.CountDownLatch
import java.util.zip.ZipInputStream

/** Afișarea paginilor PDF nu există pe calculator: aici paginile sunt albe, restul ecranului e cel adevărat. */
@Implements(PdfRenderer::class)
class BlankRenderer {
    private var pages = 1
    @Implementation fun __constructor__(fd: ParcelFileDescriptor) { pages = PDDocument.load(FileInputStream(fd.fileDescriptor)).use { it.numberOfPages } }
    @Implementation fun getPageCount() = pages
    @Implementation fun openPage(i: Int): PdfRenderer.Page = Shadow.newInstanceOf(PdfRenderer.Page::class.java)
    @Implementation fun close() {}
}

@Implements(PdfRenderer.Page::class)
class BlankPage {
    @Implementation fun getWidth() = 595
    @Implementation fun getHeight() = 842
    @Implementation fun render(b: Bitmap, r: Rect?, m: Matrix?, mode: Int) {}
    @Implementation fun close() {}
}

/** Nici scrisul PDF-urilor din Android nu există pe calculator: ies tot atâtea pagini, goale. */
@Implements(PdfDocument::class)
class BlankWriter {
    private var pages = 0
    @Implementation fun __constructor__() {}
    @Implementation fun startPage(info: PdfDocument.PageInfo): PdfDocument.Page = PdfDocument.Page::class.java
        .getDeclaredConstructor(Canvas::class.java, PdfDocument.PageInfo::class.java).apply { isAccessible = true }
        .newInstance(Canvas(Bitmap.createBitmap(info.pageWidth, info.pageHeight, Bitmap.Config.ARGB_8888)), info)
    @Implementation fun finishPage(page: PdfDocument.Page) { pages++ }
    @Implementation fun writeTo(out: OutputStream) = PDDocument().use { d -> repeat(pages) { d.addPage(PDPage()) }; out.write(ByteArrayOutputStream().also { d.save(it) }.toByteArray()) }
    @Implementation fun close() {}
}

/**
 * Un fișier al altei aplicații (WhatsApp, Drive, Fișiere). [slowRead] și [slowWrite] țin operația pe loc, ca o rețea lentă;
 * [failAfter] = la a câta scriere (de la 1) câți octeți intră până se oprește cu eroare, ca la memorie plină.
 */
class Remote(context: Context, val uri: Uri, @Volatile var data: ByteArray) {
    @Volatile var slowRead: CountDownLatch? = null
    @Volatile var slowWrite: CountDownLatch? = null
    @Volatile var writing = false
    /** Cineva așteaptă acum să citească fișierul ([slowRead]). */
    @Volatile var reading = false
    @Volatile var writes = 0
    var canRead = true
    var failAfter: (Int) -> Int? = { null }
    /** Scrierea pare reușită, dar în fișier ajung doar atâția octeți. */
    var silentCut: (Int) -> Int? = { null }
    var openError: (Int) -> Exception? = { null }
    /** Totul s-a scris, dar închiderea dă eroare (ex. Drive n-a putut trimite fișierul). */
    var closeError: (Int) -> Exception? = { null }
    /** Imediat ce fișierul s-a deschis pentru scriere (și s-a golit). */
    var onWrite: (Int) -> Unit = {}

    init {
        val resolver = Shadows.shadowOf(context.contentResolver)
        resolver.registerInputStreamSupplier(uri) {
            slowRead?.let { reading = true; it.await(); reading = false }
            if (canRead) ByteArrayInputStream(data) else object : InputStream() { override fun read(): Int = throw IOException("nu se poate citi") }
        }
        resolver.registerOutputStreamSupplier(uri) {
            val n = ++writes
            openError(n)?.let { throw RuntimeException(it) }
            data = ByteArray(0)
            onWrite(n)
            object : OutputStream() {
                val got = ByteArrayOutputStream()
                override fun write(b: Int) = write(byteArrayOf(b.toByte()), 0, 1)
                override fun write(b: ByteArray, off: Int, len: Int) {
                    val max = failAfter(n) ?: silentCut(n) ?: Int.MAX_VALUE
                    got.write(b, off, minOf(len, max - got.size()).coerceAtLeast(0))
                    data = got.toByteArray()
                    if (got.size() == max && failAfter(n) != null) throw IOException("write failed: ENOSPC (No space left on device)")
                }
                override fun close() { writing = true; slowWrite?.await(); writing = false; closeError(n)?.let { throw it } }
            }
        }
    }

    /** Textul documentului Word din fișier. */
    val text: String get() = documentXml(data)
    val pages: Int get() = PDDocument.load(data).use { it.numberOfPages }
    /** Câte linii desenate sunt pe prima pagină a PDF-ului din fișier. */
    val lines: Int get() = PDDocument.load(data).use { d ->
        d.getPage(0).contents?.readBytes()?.toString(Charsets.ISO_8859_1)?.let { Regex("(?m)(^|\\s)S(\\s|$)").findAll(it).count() } ?: 0
    }
}

fun documentXml(docx: ByteArray): String = ZipInputStream(ByteArrayInputStream(docx)).use { z ->
    generateSequence { z.nextEntry }.first { it.name == "word/document.xml" }
    z.readBytes().toString(Charsets.UTF_8)
}

/** Aplicația pornită de-adevăratelea, folosită ca un om: atingi, scrii, apeși Înapoi, primești fișiere din alte aplicații. */
@OptIn(ExperimentalTestApi::class, ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "ro-w411dp-h891dp-xhdpi", shadows = [BlankRenderer::class, BlankPage::class, BlankWriter::class])
abstract class AppTest {
    /**
     * Ca pe telefon: ce urmează după o treabă din fundal (salvare, deschidere) rulează tot pe firul ecranului.
     * Fără [StandardTestDispatcher], bancul de probă continua direct pe firul din fundal și strica uneori ecranul.
     */
    @get:Rule val rule = createEmptyComposeRule(StandardTestDispatcher())
    @get:Rule val dir = TemporaryFolder()
    protected val context: Context get() = RuntimeEnvironment.getApplication()
    protected var app: ActivityScenario<MainActivity>? = null

    @Before fun prepare() { I18n.init(context); PDFBoxResourceLoader.init(context) }
    @After fun stop() { app?.close() }

    // ---------- Fișiere ----------

    /** Un document cu un singur paragraf, [body]. [weight] = câți octeți în plus, ca scrierea să se poată opri la jumătate. */
    protected fun docx(name: String, body: String, weight: Int = 0): Remote {
        val f = Sample.zip(File(dir.root, name), Sample.parts().also {
            it["word/document.xml"] = Sample.documentXml(Sample.p(Sample.run(body))).toByteArray()
            if (weight > 0) it["word/media/mare.bin"] = kotlin.random.Random(body.hashCode()).nextBytes(weight)
        })
        return remote(name, f.readBytes())
    }
    protected fun pdf(name: String, pages: Int = 1): Remote {
        val out = ByteArrayOutputStream()
        PDDocument().use { d -> repeat(pages) { d.addPage(PDPage()) }; d.save(out) }
        return remote(name, out.toByteArray())
    }
    protected fun remote(name: String, data: ByteArray = ByteArray(0)) = Remote(context, Uri.parse("content://alta.aplicatie/$name"), data)

    // ---------- Aplicația ----------

    protected fun start() { app = ActivityScenario.launch(Intent(context, MainActivity::class.java)); settle(6000) }
    protected fun start(file: Remote, shows: String) { app = ActivityScenario.launch(view(file)); waitText(shows); settle(6000) }
    private fun view(f: Remote) = Intent(Intent.ACTION_VIEW, f.uri).setClass(context, MainActivity::class.java)
    /** Alege „Deschide cu Documénté” în altă aplicație, cu Documénté deja pornit: activitatea e una singură (singleTask). */
    protected fun openFromOutside(f: Remote) {
        app!!.onActivity { a -> MainActivity::class.java.getDeclaredMethod("onNewIntent", Intent::class.java).apply { isAccessible = true }.invoke(a, view(f)) }
        rule.waitForIdle()
    }
    protected fun back() { app!!.onActivity { it.onBackPressedDispatcher.onBackPressed() }; rule.waitForIdle() }
    /** Ecranul telefonului de ales locul răspunde cu [target]. */
    protected fun choose(target: Remote) {
        rule.waitForIdle()
        app!!.onActivity { a ->
            val s = Shadows.shadowOf(a)
            val asked = s.nextStartedActivityForResult ?: error("aplicația n-a cerut un loc pentru fișier")
            s.receiveResult(asked.intent, Activity.RESULT_OK, Intent().setData(target.uri))
        }
        rule.waitForIdle()
    }

    /** S-a deschis ecranul telefonului de ales locul? */
    protected fun asksForPlace(): Boolean { var asks = false; app!!.onActivity { asks = Shadows.shadowOf(it).peekNextStartedActivityForResult() != null }; return asks }

    // ---------- Ecranul ----------

    /** Lasă să treacă [ms] pe ecran (animații, pauze) și puțin timp adevărat, pentru ce se scrie în fundal. */
    protected fun settle(ms: Long) { rule.mainClock.advanceTimeBy(ms); rule.waitForIdle(); Thread.sleep(150); rule.waitForIdle() }
    protected fun shown(t: String) = rule.onAllNodes(hasText(t, substring = true)).fetchSemanticsNodes().isNotEmpty()
    protected fun screen() = rule.onAllNodes(SemanticsMatcher("text") { SemanticsProperties.Text in it.config }).fetchSemanticsNodes()
        .flatMap { it.config[SemanticsProperties.Text] }.map { it.text }
    protected fun waitFor(what: String, ok: () -> Boolean) = try {
        rule.waitUntil(what, 15_000) { ok() }
    } catch (e: ComposeTimeoutException) {
        throw AssertionError("nu s-a întâmplat: $what; pe ecran: ${screen()}", e)
    }
    protected fun waitText(t: String) = waitFor(t) { shown(t) }
    protected fun tap(t: String) { waitText(t); rule.onAllNodes(hasText(t) and hasClickAction()).onLast().performClick(); rule.waitForIdle() }
    /** Apasă [t] dacă aplicația întreabă; altfel ajunge singură la [orElse]. Așteptăm una din două, oricât ar dura scrierea din fundal. */
    protected fun tapIfAsked(t: String, orElse: String) { waitFor("$t sau $orElse") { shown(t) || shown(orElse) }; if (shown(t)) tap(t) }
    protected fun tapIcon(description: String) { rule.onAllNodes(hasContentDescription(description)).onFirst().performClick(); rule.waitForIdle() }
    protected fun enabled(description: String) = rule.onAllNodes(hasContentDescription(description) and isEnabled()).fetchSemanticsNodes().isNotEmpty()

    /** Scrie [s] la începutul paragrafului [paragraph] (sau unde e cursorul, dacă editezi deja). */
    protected fun type(paragraph: String, s: String) {
        fun editing() = rule.onAllNodes(hasSetTextAction()).fetchSemanticsNodes().isNotEmpty()
        if (!editing()) {
            rule.onAllNodes(hasText(paragraph, substring = true)).onFirst().performTouchInput { click(centerLeft + Offset(4f, 0f)) }
            waitFor("editarea paragrafului") { editing() }
            rule.mainClock.advanceTimeBy(100)
        }
        rule.onAllNodes(hasSetTextAction()).onFirst().performTextInput(s)
        rule.waitForIdle()
    }
    protected fun draw(at: Float) {
        rule.onRoot().performTouchInput { down(Offset(width * .2f, height * at)); repeat(8) { moveBy(Offset(width * .05f, 6f)) }; up() }
        rule.waitForIdle()
    }
    /** Înapoi, până apare întrebarea de ieșire (primul Înapoi închide doar editarea paragrafului). */
    protected fun backToQuestion() { back(); if (!shown(S.editor.saveBeforeExit)) back(); waitText(S.editor.saveBeforeExit) }
}
