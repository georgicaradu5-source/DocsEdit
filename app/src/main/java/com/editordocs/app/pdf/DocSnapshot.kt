package com.editordocs.app.pdf

import com.editordocs.app.core.AtomKind
import com.editordocs.app.core.Block
import com.editordocs.app.core.CharStyle
import com.editordocs.app.core.ContainerKind
import com.editordocs.app.core.DocxDocument
import com.editordocs.app.core.FooterTemplate
import com.editordocs.app.core.PageSetup
import com.editordocs.app.core.ParaContent
import com.editordocs.app.core.ParaFormat
import com.editordocs.app.core.ParagraphBlock
import com.editordocs.app.core.TableBlock

/** Un paragraf „înghețat”: tot ce trebuie pentru așezarea în pagini. */
class PSnap(
    val id: Long,
    val content: ParaContent,
    val f: ParaFormat,
    val base: CharStyle,
    val mark: CharStyle,
    val label: String?,
    val labelStyle: CharStyle?,
    val sectionEnd: Boolean,
    val inNote: Boolean,
)

class TSnap(val id: Long, val rows: List<RowSnap>, val gridWidths: List<Int>)
class RowSnap(val cells: List<CellSnap>, val isHeader: Boolean)
class CellSnap(val blocks: List<Any>, val gridSpan: Int, val vMerge: String?, val shading: String?)

/**
 * O copie a documentului făcută pe firul principal, ca așezarea în pagini (care durează)
 * să poată rula în fundal fără să citească documentul în timp ce îl modifici.
 */
class DocSnapshot(
    val body: List<Any>,
    val notes: Map<String, List<Any>>,
    val sections: List<Pair<PageSetup, FooterTemplate?>>,
    val images: Map<String, ByteArray>,
    /** Stilul obișnuit al documentului („Normal”). */
    val normal: CharStyle,
    /** Vezi [DocxDocument.addsParagraphSpacing]. */
    val addsParagraphSpacing: Boolean = false,
) {
    companion object {
        fun imageKey(rel: String, inNote: Boolean) = (if (inNote) "n:" else "d:") + rel

        fun of(doc: DocxDocument): DocSnapshot {
            val images = HashMap<String, ByteArray>()
            fun para(p: ParagraphBlock): PSnap {
                val inNote = p.container.kind == ContainerKind.FOOTNOTE
                for (ci in p.content.info) {
                    val a = ci.atom ?: continue
                    if (a.kind == AtomKind.IMAGE && a.imageRel != null) {
                        val key = imageKey(a.imageRel, inNote)
                        if (key !in images) doc.imageBytes(a.imageRel, inNote)?.let { images[key] = it }
                    }
                }
                val label = doc.listLabel(p)
                return PSnap(
                    id = p.id,
                    content = p.content,
                    f = doc.paraFormat(p),
                    base = doc.baseStyle(p),
                    mark = doc.markStyle(p),
                    label = label,
                    labelStyle = label?.let { doc.listLabelStyle(p) },
                    sectionEnd = doc.hasSectionBreak(p) && p.container.kind == ContainerKind.BODY,
                    inNote = inNote,
                )
            }
            fun blocks(list: List<Block>): List<Any> = list.map { b ->
                when (b) {
                    is ParagraphBlock -> para(b)
                    is TableBlock -> TSnap(
                        b.id,
                        b.rows.map { r -> RowSnap(r.cells.map { c -> CellSnap(blocks(c.content.blocks), c.gridSpan, c.vMerge, c.shading) }, r.isHeader) },
                        b.gridWidths,
                    )
                }
            }
            val body = blocks(doc.body.blocks)
            val notes = doc.footnotes.mapNotNull { c -> c.noteId?.let { it to blocks(c.blocks) } }.toMap()
            val sections = doc.sectionSetups().map { (el, setup) -> setup to doc.footerTemplate(el) }
                .ifEmpty { listOf(doc.pageSetup() to null) }
            return DocSnapshot(body, notes, sections, images, doc.styles.paragraphRPr(null).resolve(), doc.addsParagraphSpacing)
        }
    }
}

/** Rezultatul așezării în pagini: pe ce pagină începe fiecare bloc și ce note are fiecare pagină. */
class PageMap(
    /** id bloc -> indexul paginii (de la 0). */
    val blockPage: Map<Long, Int>,
    /** Pentru fiecare pagină: notele de subsol de pe ea, în ordine. */
    val notesByPage: List<List<String>>,
    /** Numărul afișat al fiecărei pagini (poate fi i, ii... sau să înceapă de la alt număr). */
    val pageLabels: List<String>,
)
