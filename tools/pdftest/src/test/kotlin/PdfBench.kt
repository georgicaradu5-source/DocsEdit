import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import com.editordocs.app.core.DocxDocument
import com.editordocs.app.core.FontKind
import com.editordocs.app.pdf.DocPages
import com.editordocs.app.pdf.DocSnapshot
import com.editordocs.app.pdf.PageFonts
import com.editordocs.app.pdf.PageMap
import com.editordocs.app.pdf.PageSink
import java.io.File
import java.io.FileOutputStream

/** O bucată de text desenată: unde începe, linia de bază, cât e de mare și cu ce setări. */
class Ink(val text: String, val x: Float, val y: Float, val size: Float, val width: Float, val paint: Paint)

/** O foaie care desenează și ține minte ce s-a scris pe ea, în puncte. */
class RecordingCanvas(private val bitmap: Bitmap) : Canvas(bitmap) {
    val ink = ArrayList<Ink>()
    val pictures = ArrayList<RectF>()
    val boxes = ArrayList<RectF>()
    val lines = ArrayList<RectF>()
    private val stack = ArrayList<FloatArray>()
    private var dx = 0f
    private var dy = 0f
    private var k = 1f

    override fun save(): Int { stack.add(floatArrayOf(dx, dy, k)); return super.save() }
    override fun restore() { stack.removeAt(stack.size - 1).let { dx = it[0]; dy = it[1]; k = it[2] }; super.restore() }
    override fun translate(x: Float, y: Float) { dx += x * k; dy += y * k; super.translate(x, y) }
    override fun scale(sx: Float, sy: Float) { k *= sx; super.scale(sx, sy) }
    /** Mărirea întregii foi (pentru imagini mai clare); nu schimbă punctele notate. */
    fun zoom(by: Float) = super.scale(by, by)
    private fun at(r: RectF) = RectF(dx + r.left * k, dy + r.top * k, dx + r.right * k, dy + r.bottom * k)

    /** Unele desenări se cheamă una pe alta: o ținem minte doar pe prima. */
    private var inside = false
    private inline fun once(note: () -> Unit, draw: () -> Unit) {
        if (inside) return draw()
        note(); inside = true
        try { draw() } finally { inside = false }
    }
    private fun add(s: String, x: Float, y: Float, p: Paint) {
        ink.add(Ink(s, dx + x * k, dy + y * k, p.textSize * k, p.measureText(s) * k, Paint(p)))
    }
    override fun drawText(text: String, x: Float, y: Float, paint: Paint) { once({ add(text, x, y, paint) }) { super.drawText(text, x, y, paint) } }
    override fun drawText(text: CharSequence, start: Int, end: Int, x: Float, y: Float, paint: Paint) {
        once({ add(text.substring(start, end), x, y, paint) }) { super.drawText(text, start, end, x, y, paint) }
    }
    override fun drawTextRun(text: CharSequence, start: Int, end: Int, contextStart: Int, contextEnd: Int, x: Float, y: Float, isRtl: Boolean, paint: Paint) {
        once({ add(text.substring(start, end), x, y, paint) }) { super.drawTextRun(text, start, end, contextStart, contextEnd, x, y, isRtl, paint) }
    }
    override fun drawTextRun(text: CharArray, index: Int, count: Int, contextIndex: Int, contextCount: Int, x: Float, y: Float, isRtl: Boolean, paint: Paint) {
        once({ add(String(text, index, count), x, y, paint) }) { super.drawTextRun(text, index, count, contextIndex, contextCount, x, y, isRtl, paint) }
    }
    override fun drawBitmap(b: Bitmap, src: android.graphics.Rect?, dst: RectF, paint: Paint?) {
        pictures.add(at(dst)); super.drawBitmap(b, src, dst, paint)
    }
    override fun drawRect(r: RectF, paint: Paint) { boxes.add(at(r)); super.drawRect(r, paint) }
    override fun drawLine(x0: Float, y0: Float, x1: Float, y1: Float, paint: Paint) {
        lines.add(at(RectF(x0, y0, x1, y1))); super.drawLine(x0, y0, x1, y1, paint)
    }

    fun png(file: File) = FileOutputStream(file).use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }

    /** Rândurile paginii, de sus în jos: linia de bază și textul (bucățile de pe aceeași linie, lipite). */
    val rows: List<Pair<Float, String>> by lazy {
        ink.filter { it.text.isNotBlank() }.groupBy { Math.round(it.y * 2) }.toSortedMap().values
            .map { l -> l.first().y to l.sortedBy { it.x }.joinToString("") { it.text }.trim() }
    }
    fun row(part: String): Pair<Float, String> = rows.first { part in it.second }
    fun has(part: String) = rows.any { part in it.second }
}

class Pages(val pages: List<RecordingCanvas>, val map: PageMap) {
    fun pageOf(part: String): Int = pages.indexOfFirst { it.has(part) }
    /** Tot textul, ca la copierea din PDF. */
    val text get() = pages.joinToString("\n") { p -> p.rows.joinToString("\n") { it.second } }
}

object Bench {
    private val dir = File(System.getProperty("fonts"))
    private val cache = HashMap<String, Typeface>()

    val fonts = PageFonts { kind, bold, italic ->
        val family = when (kind) { FontKind.SERIF -> "liberation_serif"; FontKind.CALIBRI -> "carlito"; else -> "liberation_sans" }
        val name = family + when { bold && italic -> "_bold_italic"; bold -> "_bold"; italic -> "_italic"; else -> "_regular" }
        cache.getOrPut(name) { Typeface.createFromFile(File(dir, "$name.ttf")) }
    }

    fun render(doc: DocxDocument, scale: Float = 1f): Pages {
        val pages = ArrayList<RecordingCanvas>()
        val map = DocPages.layout(fonts, DocSnapshot.of(doc), object : PageSink {
            override fun startPage(width: Int, height: Int, number: Int): Canvas {
                val b = Bitmap.createBitmap((width * scale).toInt(), (height * scale).toInt(), Bitmap.Config.ARGB_8888)
                b.eraseColor(Color.WHITE)
                return RecordingCanvas(b).also { it.zoom(scale); pages.add(it) }
            }
            override fun finishPage() {}
        }, "Imagine care nu poate fi afișată")
        return Pages(pages, map)
    }
}
