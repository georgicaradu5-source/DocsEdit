import android.os.Looper
import android.os.SystemClock
import android.view.Choreographer
import android.view.View
import android.view.ViewGroup
import android.view.inputmethod.EditorInfo
import android.view.inputmethod.InputConnection
import androidx.activity.compose.setContent
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.node.RootForTest
import androidx.test.core.app.ActivityScenario
import com.editordocs.app.MainActivity
import com.editordocs.app.core.DocxDocument
import com.editordocs.app.core.ParagraphBlock
import com.editordocs.app.i18n.I18n
import com.editordocs.app.pdf.DocPdfExporter
import com.editordocs.app.pdf.DocSnapshot
import com.editordocs.app.ui.editor.DocumentView
import com.editordocs.app.ui.editor.EditorController
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowChoreographer
import java.io.File
import java.time.Duration
import kotlin.random.Random

/**
 * Scrisul, cu ecranul adevărat al documentului. Aici ecranul merge cu pașii lui, unul câte unul, fără regula de teste Compose
 * (care îi strânge la un loc): o literă poate cădea între oricare doi, ca pe telefon. Ceasul e cel al telefonului simulat,
 * deci o pauză de o secundă nu ține o secundă (vezi `kotlinx.coroutines.main.delay` din build.gradle.kts).
 *
 * [Typist.text] ține minte ce ar trebui să fie în document: la sfârșit nu lipsește și nu s-a mutat nicio literă.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "ro-w411dp-h891dp-xhdpi")
class TypingTest {
    @get:Rule val dir = TemporaryFolder()

    private fun rootOf(v: View): View? =
        if (v is RootForTest) v else (v as? ViewGroup)?.let { g -> (0 until g.childCount).firstNotNullOfOrNull { rootOf(g.getChildAt(it)) } }

    private fun paragraphs(doc: DocxDocument) = doc.body.blocks.filterIsInstance<ParagraphBlock>()
    private fun textOf(doc: DocxDocument) = paragraphs(doc).joinToString("\n") { it.content.text }

    /** Omul care scrie. [caret] = locul cursorului în [text], unde paragrafele sunt despărțite de „\n”. */
    private inner class Typist(val doc: DocxDocument, val c: EditorController, val list: LazyListState, val root: View, val random: Random) {
        val main = Shadows.shadowOf(Looper.getMainLooper())
        var text = textOf(doc)
        var caret = 0
        var letters = 0
        /** Litere scrise cât nu era niciun paragraf în care să se scrie: tastatura nu are cui le da. */
        var nowhere = 0
        private var merged = false
        val done = HashMap<String, Int>()
        /** Ce s-a făcut de la ultima verificare, pentru mesajul de eroare. */
        val since = StringBuilder()
        /** Erorile din desenarea ecranului ajung aici, nu la cel care a cerut pasul. */
        var closed: Throwable? = null

        /** Tocmai a trecut un cadru. */
        private var framed = false
        private val onFrame = object : Choreographer.FrameCallback {
            override fun doFrame(time: Long) { framed = true; Choreographer.getInstance().postFrameCallback(this) }
        }

        init {
            Thread.currentThread().setUncaughtExceptionHandler { _, e -> if (closed == null) closed = e }
            Choreographer.getInstance().postFrameCallback(onFrame)
        }
        fun leave() = Choreographer.getInstance().removeFrameCallback(onFrame)

        /** Un singur pas al ecranului. Pe telefon, fiecare cadru se termină cu așezarea pe rânduri; aici o cerem noi, fiindcă nu se desenează nimic. */
        fun step() {
            val before = SystemClock.uptimeMillis()
            main.runOneTask()
            if (framed) { framed = false; (root as RootForTest).measureAndLayoutForTest() }
            if (SystemClock.uptimeMillis() == before && main.isIdle) main.idleFor(Duration.ofMillis(1))
            closed?.let { throw AssertionError("aplicația s-a închis după $letters litere; pași: $done", it) }
        }
        fun pass(ms: Long) { val until = SystemClock.uptimeMillis() + ms; while (SystemClock.uptimeMillis() < until) step() }

        /** Tastatura ține aceeași legătură cu câmpul până când el dispare; abia atunci cere alta. */
        private var link: InputConnection? = null
        /** Cuvântul la care lucrează tastatura (cel subliniat): la fiecare literă îl trimite din nou întreg. */
        private var word = ""
        private fun <T> onKeyboard(send: (InputConnection, Boolean) -> Boolean, sent: () -> T): T? {
            link?.let { if (send(it, false)) return sent() }
            word = ""
            link = root.onCreateInputConnection(EditorInfo())
            return if (link?.let { send(it, true) } == true) sent() else null
        }
        private fun insert(s: String) { text = text.substring(0, caret) + s + text.substring(caret); caret += s.length }
        /** Tastatura lasă cuvântul cum e: s-a mutat cursorul. */
        private fun endWord() { word = ""; link?.finishComposingText() }

        fun letter() {
            val l = ('a' + letters % 26).toString(); since.append(l)
            // Cuvinte de 7 litere, unul subliniat cât se scrie, unul nu (ca la tastaturile fără sugestii).
            val underlined = letters / 7 % 2 == 0
            if (letters % 7 == 0) endWord()
            onKeyboard({ k, fresh -> if (!underlined) k.commitText(l, 1) else k.setComposingText(if (fresh) l else word + l, 1) }) { insert(l); if (underlined) word += l; letters++ }
                ?: nowhere++
        }
        fun enter() { endWord(); onKeyboard({ k, _ -> k.commitText("\n", 1) }) { insert("\n") } }
        /**
         * Nu în aceeași clipă cu litera de dinainte: dacă după Backspace textul e iar cel desenat, Compose crede că nu s-a schimbat nimic
         * și îl ignoră. La fel, imediat după o unire de paragrafe, câmpul vechi nu mai are ce șterge. Litere nu se pierd nici atunci.
         */
        fun backspace() {
            pass(20)
            if (merged) while (c.leaving != null) step()
            merged = false
            if (caret == 0) return
            endWord()
            onKeyboard({ k, _ -> k.deleteSurroundingText(1, 0) }) { text = text.removeRange(caret - 1, caret); caret-- }
        }
        /** Cursorul la începutul paragrafului, apoi Backspace: se unește cu cel de dinainte. */
        fun backspaceAtStart() {
            pass(60) // până ajunge degetul acolo, Enterul de dinainte s-a văzut
            val start = text.lastIndexOf('\n', caret - 1) + 1
            if (start == 0) return
            endWord()
            c.activate(c.active ?: return, 0); caret = start
            pass(40) // tastatura află unde e cursorul după ce se desenează ecranul
            backspace()
            merged = true
        }
        /** Atingi un paragraf din apropiere. */
        fun touch() {
            endWord()
            val all = paragraphs(doc)
            val now = text.substring(0, caret).count { it == '\n' }
            val i = (now + random.nextInt(-2, 3)).coerceIn(0, all.lastIndex)
            val p = all[i]
            val same = c.active === p // atunci doar se mută cursorul
            val rows = text.split('\n')
            val at = random.nextInt((if (same) minOf(rows[i].length, p.content.length) else p.content.length) + 1)
            c.activate(p, at)
            if (!same) assertEquals("la trecerea în alt paragraf", text, textOf(doc))
            caret = rows.take(i).sumOf { it.length + 1 } + at
            if (same) pass(40)
        }
        fun undo() {
            endWord()
            val before = text
            c.undo()
            repeat(random.nextInt(6)) { link?.commitText("x", 1); step() } // n-are unde să ajungă: nu mai e cursor
            if (random.nextBoolean()) { c.redo(); assertEquals("Refă nu aduce înapoi tot", before, textOf(doc)) }
            text = textOf(doc)
            pass(40) // până atingi iar textul, ecranul s-a desenat de câteva ori
            val p = paragraphs(doc)[1]
            caret = paragraphs(doc)[0].content.length + 1
            c.activate(p, 0)
        }
        /** Tragi puțin lista cu degetul, în sus sau în jos, chiar cât scrii. */
        fun drag() { list.dispatchRawDelta(random.nextInt(-300, 300).toFloat()) }
        fun check() {
            c.commit()
            assertEquals("lipsesc litere sau s-au mutat; ultimele: $since", text, textOf(doc))
            since.clear()
        }
    }

    /** Un document cu [count] paragrafe; la peste 100, fiecare e lung (după primele) și au titluri. */
    private fun document(count: Int): DocxDocument {
        val long = count > 100
        val body = (1..count).joinToString("") { i ->
            if (long && i % 33 == 1) Sample.p(Sample.run("Capitolul ${i / 33 + 1}"), """<w:pStyle w:val="Heading1"/>""")
            else Sample.p(Sample.run("Paragraful $i, destul de lung cât să treacă pe rândul următor.".repeat(if (long && i > 5) 18 else 1)))
        }
        return DocxDocument.open(Sample.zip(File(dir.root, "scris.docx"), Sample.parts().also { it["word/document.xml"] = Sample.documentXml(body).toByteArray() }))
    }

    private fun typing(paragraphs: Int, seed: Int, work: Typist.() -> Unit) = typing(document(paragraphs), seed, work)

    private fun typing(doc: DocxDocument, seed: Int, work: Typist.() -> Unit) {
        val handler = Thread.currentThread().uncaughtExceptionHandler
        I18n.init(RuntimeEnvironment.getApplication())
        val screen = ActivityScenario.launch(MainActivity::class.java)
        try {
            run(screen, doc, seed, work)
        } finally {
            // Închidem ecranul și terminăm pașii rămași, și pe cei ai calculelor din fundal: dacă s-ar pierde,
            // ecranul testului următor n-ar mai porni.
            runCatching { screen.close() }
            for (i in 1..500) {
                runCatching { Shadows.shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(100)) }
                val busy = Thread.getAllStackTraces().any { (t, calls) -> t.name.startsWith("DefaultDispatcher") && calls.any { it.className.startsWith("com.editordocs") } }
                if (!busy && i > 5) break
                Thread.sleep(20)
            }
            Thread.currentThread().uncaughtExceptionHandler = handler
        }
    }

    private fun run(screen: ActivityScenario<MainActivity>, doc: DocxDocument, seed: Int, work: Typist.() -> Unit) {
        screen.onActivity { a ->
            var c: EditorController? = null
            var list: LazyListState? = null
            a.setContent {
                val scope = rememberCoroutineScope()
                DocumentView(remember { EditorController(doc, scope).also { c = it } }, rememberLazyListState().also { list = it })
            }
            // Prima desenare; o parte din pregătire e pe alte fire, deci așteptăm și timp adevărat.
            val main = Shadows.shadowOf(Looper.getMainLooper())
            for (i in 1..500) { if (c != null && rootOf(a.window.decorView) != null) break; main.idleFor(Duration.ofMillis(20)); Thread.sleep(10) }
            // 60 de cadre pe secundă, ca pe telefon.
            ShadowChoreographer.setFrameDelay(Duration.ofMillis(16))
            val t = Typist(doc, c!!, list!!, rootOf(a.window.decorView)!!, Random(seed))
            try {
                t.pass(1500); Thread.sleep(300)
                t.c.activate(paragraphs(doc)[1], 0); t.caret = paragraphs(doc)[0].content.length + 1
                t.pass(300)
                t.work()
                t.pass(300)
                t.check()
            } finally {
                t.leave()
            }
            println("scris: ${t.letters} litere, ${t.nowhere} fără loc; ${t.done}")
        }
    }

    /** Scrie [count] litere, cu pauze la întâmplare; multe se termină chiar când se reface lista (la 0,9 secunde de la ultima literă). */
    private fun Typist.write(count: Int, vararg also: Pair<String, () -> Unit>) {
        val stop = letters + count
        var next = 0L
        while (letters < stop) {
            if (SystemClock.uptimeMillis() < next) { step(); continue }
            if (also.isNotEmpty() && random.nextInt(12) == 0) also[random.nextInt(also.size)].let { (name, act) -> done.merge(name, 1, Int::plus); since.append(" [$name] "); act() }
            else letter()
            // Din când în când, după o pauză, documentul trebuie să aibă deja tot.
            if (random.nextInt(40) == 0) { pass(1200); assertEquals("după o pauză lipsesc litere sau s-au mutat; ultimele: $since", text, textOf(doc)); since.clear() }
            next = SystemClock.uptimeMillis() + when (random.nextInt(20)) {
                in 0..9 -> 0L // la pasul următor
                in 10..15 -> random.nextLong(1, 200)
                in 16..18 -> { done.merge("pauză", 1, Int::plus); random.nextLong(890, 960) }
                else -> { done.merge("pauză", 1, Int::plus); random.nextLong(960, 4000) }
            }
            step()
        }
    }

    @Test fun `ciorne scrise cat scriu fara pauza - aplicatia nu se inchide si nu lipseste nicio litera`() = typing(30, 1) {
        while (letters < 400) {
            when (random.nextInt(24)) { in 0..3 -> letter(); 4 -> c.commitForDraft() }
            step()
        }
    }

    @Test fun `scriu cu pauze la intamplare - document scurt`() = typing(30, 2) { write(3000) }

    @Test fun `scriu cu pauze la intamplare - document de 100 de pagini`() = typing(610, 3) {
        val pages = DocPdfExporter.paginate(RuntimeEnvironment.getApplication(), DocSnapshot.of(doc)).pageLabels.size
        assertTrue("documentul lung are $pages pagini", pages in 95..115)
        write(2000)
    }

    @Test fun `scriu si trag lista cu degetul`() = typing(30, 8) { write(1500, "trag" to ::drag) }

    @Test fun `scriu si apas Enter`() = typing(30, 4) { write(1500, "Enter" to ::enter) }

    @Test fun `scriu si apas Backspace, si la inceput de paragraf`() = typing(30, 5) { write(1500, "Enter" to ::enter, "Backspace" to ::backspace, "Backspace la început" to ::backspaceAtStart) }

    @Test fun `scriu si trec la alt paragraf`() = typing(30, 6) { write(1500, "alt paragraf" to ::touch) }

    @Test fun `scriu si apas Anuleaza`() = typing(30, 7) { write(1500, "Anulează" to ::undo) }

    @Test fun `ating fiecare paragraf fara sa scriu - documentul nu se schimba`() =
        typing(DocxDocument.open(Sample.zip(File(dir.root, "atins.docx"), Sample.parts())), 9) {
            for (p in doc.body.allParagraphs() + doc.footnotes.flatMap { it.allParagraphs() }) { c.activate(p, p.content.length); pass(50); c.commit() }
            assertTrue("doar atins, dar „nesalvat”", !c.hasUnsavedChanges && !doc.history.canUndo)
        }
}
