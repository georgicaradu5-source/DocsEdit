package com.editordocs.app.core

import org.jsoup.nodes.Document
import org.jsoup.nodes.Element
import java.time.DateTimeException
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.OffsetDateTime
import java.time.ZoneId
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import java.time.format.ResolverStyle
import java.time.temporal.ChronoUnit

/** Cele trei locuri din .docx unde stau detaliile fișierului. */
enum class PropPart(internal val path: String, internal val relType: String, internal val contentType: String, internal val empty: String) {
    /** Titlu, autor, date… */
    CORE(
        "docProps/core.xml",
        "http://schemas.openxmlformats.org/package/2006/relationships/metadata/core-properties",
        "application/vnd.openxmlformats-package.core-properties+xml",
        """<cp:coreProperties xmlns:cp="$NS_CP" xmlns:dc="$NS_DC" xmlns:dcterms="$NS_TERMS" xmlns:dcmitype="http://purl.org/dc/dcmitype/" xmlns:xsi="$NS_XSI"></cp:coreProperties>""",
    ),
    /** Companie, aplicație, timp de editare… */
    APP(
        "docProps/app.xml",
        "http://schemas.openxmlformats.org/officeDocument/2006/relationships/extended-properties",
        "application/vnd.openxmlformats-officedocument.extended-properties+xml",
        """<Properties xmlns="$NS_APP" xmlns:vt="$NS_VT"></Properties>""",
    ),
    /** Proprietățile puse de om în Word (Fișier → Informații → Proprietăți complexe → Particularizare). */
    CUSTOM(
        "docProps/custom.xml",
        "http://schemas.openxmlformats.org/officeDocument/2006/relationships/custom-properties",
        "application/vnd.openxmlformats-officedocument.custom-properties+xml",
        """<Properties xmlns="$NS_CUSTOM" xmlns:vt="$NS_VT"></Properties>""",
    ),
}

private const val NS_CP = "http://schemas.openxmlformats.org/package/2006/metadata/core-properties"
private const val NS_DC = "http://purl.org/dc/elements/1.1/"
private const val NS_TERMS = "http://purl.org/dc/terms/"
private const val NS_XSI = "http://www.w3.org/2001/XMLSchema-instance"
private const val NS_APP = "http://schemas.openxmlformats.org/officeDocument/2006/extended-properties"
private const val NS_CUSTOM = "http://schemas.openxmlformats.org/officeDocument/2006/custom-properties"
private const val NS_VT = "http://schemas.openxmlformats.org/officeDocument/2006/docPropsVTypes"

enum class PropKind { TEXT, INTEGER, DECIMAL, DATE, BOOL, READ_ONLY }

/** Un detaliu al fișierului. */
data class DocProp(
    val part: PropPart,
    /** Numele din fișier („title”, „Company”); la cele proprii, numele dat de om. */
    val name: String,
    val kind: PropKind,
    /** Exact cum e scris în fișier; gol dacă lipsește. */
    val value: String,
) {
    val key get() = "$part:$name"
}

object DocProps {
    private class Known(val name: String, val ns: String, val kind: PropKind = PropKind.TEXT, /** Îl arătăm și când lipsește, ca să poată fi completat. */ val offered: Boolean = false)

    private val CORE = listOf(
        Known("title", NS_DC, offered = true),
        Known("subject", NS_DC, offered = true),
        Known("creator", NS_DC, offered = true),
        Known("keywords", NS_CP, offered = true),
        Known("category", NS_CP, offered = true),
        Known("description", NS_DC, offered = true),
        Known("contentStatus", NS_CP),
        Known("language", NS_DC),
        Known("identifier", NS_DC),
        Known("version", NS_CP),
        Known("created", NS_TERMS, PropKind.DATE, offered = true),
        Known("modified", NS_TERMS, PropKind.DATE, offered = true),
        Known("lastModifiedBy", NS_CP, offered = true),
        Known("lastPrinted", NS_CP, PropKind.DATE),
        Known("revision", NS_CP, PropKind.INTEGER),
    )
    private val APP = listOf(
        Known("Company", NS_APP, offered = true),
        Known("Manager", NS_APP, offered = true),
        Known("TotalTime", NS_APP, PropKind.INTEGER),
        Known("Application", NS_APP),
        Known("AppVersion", NS_APP),
        Known("Template", NS_APP),
    ) + listOf("Pages", "Words", "Characters", "CharactersWithSpaces", "Lines", "Paragraphs", "DocSecurity").map { Known(it, NS_APP, PropKind.INTEGER) } +
        listOf("ScaleCrop", "LinksUpToDate", "SharedDoc", "HyperlinksChanged").map { Known(it, NS_APP, PropKind.BOOL) }

    private fun known(part: PropPart) = when (part) {
        PropPart.CORE -> CORE
        PropPart.APP -> APP
        PropPart.CUSTOM -> emptyList()
    }

    /** Toate detaliile, în ordinea în care le arătăm; cele necunoscute, la sfârșit, cu numele din fișier. */
    fun read(pkg: DocxPackage): List<DocProp> = PropPart.entries.flatMap { part ->
        val root = root(pkg, linked(pkg, part) ?: part.path)
        if (part == PropPart.CUSTOM) return@flatMap custom(root).map { (e, v) -> DocProp(part, e.attr("name"), customKind(v), v.wholeText()) }
        val left = root?.children().orEmpty().toMutableList()
        val out = ArrayList<DocProp>()
        for (k in known(part)) {
            val e = left.firstOrNull { it.isIt(part, k) }
            if (e != null) {
                left.remove(e)
                out.add(prop(part, k.name, k.kind, e))
            } else if (k.offered) {
                out.add(DocProp(part, k.name, k.kind, ""))
            }
        }
        val names = out.mapTo(HashSet()) { it.name }
        for (e in left) if (names.add(e.local)) out.add(prop(part, e.local, PropKind.TEXT, e))
        out
    }

    private fun prop(part: PropPart, name: String, kind: PropKind, e: Element) =
        if (e.children().isEmpty()) DocProp(part, name, kind, e.wholeText())
        else DocProp(part, name, PropKind.READ_ONLY, e.getAllElements().filter { it.children().isEmpty() }.map { it.text() }.filter { it.isNotEmpty() }.joinToString(", "))

    /** Proprietățile proprii și elementul cu valoarea fiecăreia. */
    private fun custom(root: Element?): List<Pair<Element, Element>> = root?.children().orEmpty()
        .filter { it.local == "property" && it.attr("name").isNotEmpty() }.distinctBy { it.attr("name") }
        .mapNotNull { e -> e.children().firstOrNull()?.let { e to it } }

    private fun customKind(v: Element): PropKind = when (v.local) {
        "lpwstr", "lpstr", "bstr" -> PropKind.TEXT
        "i1", "i2", "i4", "i8", "int", "ui1", "ui2", "ui4", "ui8", "uint" -> PropKind.INTEGER
        "r4", "r8", "decimal" -> PropKind.DECIMAL
        "filetime", "date" -> PropKind.DATE
        "bool" -> PropKind.BOOL
        else -> PropKind.READ_ONLY
    }

    /**
     * Scrie valorile noi ([changes]: cheia detaliului -> valoarea, ca în fișier). Se ating doar elementele schimbate.
     * Întoarce ce părți ale arhivei s-au schimbat și cum erau înainte. O parte adăugată acum rămâne în arhivă
     * și după „Anulează”, dar goală: legăturile ei pot fi amestecate cu altele puse între timp (o poză, o notă).
     */
    internal fun write(pkg: DocxPackage, changes: Map<String, String>): Map<String, ByteArray> {
        val before = LinkedHashMap<String, ByteArray>()
        val now = read(pkg).associateBy { it.key }
        for (part in PropPart.entries) {
            val mine = changes.mapNotNull { (key, v) -> now[key]?.takeIf { it.part == part && it.kind != PropKind.READ_ONLY }?.to(clean(v)) }
                .filter { (p, v) -> p.value != v }
            if (mine.isEmpty()) continue
            val linked = linked(pkg, part)
            val target = linked ?: part.path
            val isNew = target !in pkg.names
            before[target] = pkg.bytes(target) ?: (HEAD + part.empty).toByteArray()
            val root = root(pkg, target) ?: Xml.parse(HEAD + part.empty).children().first()!!
            for ((p, v) in mine) set(root, p, v)
            pkg.putText(target, Xml.serialize(root.ownerDocument()!!))
            if (linked == null) pkg.addRelationship("", part.relType, target)
            if (linked == null || isNew) pkg.addContentTypeOverride(target, part.contentType)
        }
        return before
    }

    private const val HEAD = "<?xml version=\"1.0\" encoding=\"UTF-8\" standalone=\"yes\"?>\n"

    private fun set(root: Element, p: DocProp, value: String) {
        if (p.part == PropPart.CUSTOM) {
            custom(root).firstOrNull { it.first.attr("name") == p.name }?.second?.put(value)
            return
        }
        val k = known(p.part).firstOrNull { it.name == p.name }
        val e = root.children().firstOrNull { if (k == null) it.local == p.name else it.isIt(p.part, k) }
        when {
            // O dată sau un număr nu pot fi goale: elementul dispare.
            e != null && value.isEmpty() && p.kind != PropKind.TEXT -> e.remove()
            e != null -> e.put(value)
            value.isNotEmpty() && k != null -> {
                val prefix = if (p.part == PropPart.APP) root.tagName().removeSuffix("Properties") else prefix(root, k.ns, PREFIXES.getValue(k.ns), forAttr = false)
                val new = Xml.el(prefix + k.name)
                if (k.ns == NS_TERMS) new.attr(prefix(root, NS_XSI, "xsi", forAttr = true) + "type", prefix(root, NS_TERMS, "dcterms", forAttr = false) + "W3CDTF")
                new.put(value)
                root.appendChild(new)
            }
        }
    }

    private val PREFIXES = mapOf(NS_CP to "cp", NS_DC to "dc", NS_TERMS to "dcterms")

    /** Prefixul folosit în fișier pentru [ns] („dc:”, sau nimic), declarat acum dacă lipsește. */
    private fun prefix(root: Element, ns: String, wanted: String, forAttr: Boolean): String {
        for (a in root.attributes()) {
            if (a.value != ns) continue
            if (a.key == "xmlns" && !forAttr) return ""
            if (a.key.startsWith("xmlns:")) return a.key.removePrefix("xmlns:") + ":"
        }
        var name = wanted
        while (root.hasAttr("xmlns:$name")) name += "1"
        root.attr("xmlns:$name", ns)
        return "$name:"
    }

    private fun Element.put(value: String) {
        empty()
        if (value.isNotEmpty()) appendText(value)
    }

    /** Fără semnele pe care XML nu le permite (rămân rândurile noi). */
    private fun clean(s: String) = s.filter { it == '\n' || it == '\t' || it == '\r' || it >= ' ' && it != '\uFFFE' && it != '\uFFFF' }

    /** Unde spune arhiva că e partea, sau null dacă nu spune (atunci o căutăm la locul ei obișnuit). */
    private fun linked(pkg: DocxPackage, part: PropPart): String? {
        val type = part.relType.substringAfterLast('/')
        // „extended-properties” sau, în varianta strictă a formatului, „extendedProperties”.
        val strict = type.replace("-p", "P")
        return try {
            pkg.relationships("").values.firstOrNull { (t, _) -> t.endsWith("/$type") || t.endsWith("/$strict") }?.second
        } catch (_: Exception) {
            null
        }
    }

    /** Rădăcina părții, sau null dacă e stricată (atunci pornim de la una goală). */
    private fun root(pkg: DocxPackage, path: String): Element? = try {
        val doc: Document = Xml.parse(pkg.text(path).orEmpty())
        doc.children().firstOrNull()?.takeIf { it.local == "coreProperties" || it.local == "Properties" }
    } catch (_: Exception) {
        null
    }

    /** E detaliul [k]? În app.xml toate au spațiul de nume al rădăcinii, altul în varianta strictă a formatului. */
    private fun Element.isIt(part: PropPart, k: Known) = local == k.name && (part == PropPart.APP || ns() == k.ns)

    private val Element.local get() = tagName().substringAfter(':')

    private fun Element.ns(): String {
        val prefix = tagName().substringBefore(':', "")
        val name = if (prefix.isEmpty()) "xmlns" else "xmlns:$prefix"
        var e: Element? = this
        while (e != null) {
            if (e.hasAttr(name)) return e.attr(name)
            e = e.parent()
        }
        return ""
    }
}

/** Cum arătăm și cum citim ce scrie omului în câmpuri: datele în ora telefonului, numerele cu virgulă sau punct. */
class PropFormat(private val zone: ZoneId, datePattern: String) {
    private val shown = DateTimeFormatter.ofPattern(datePattern)
    // La scris primim și „1.2.2026 9:05”.
    private val typed = DateTimeFormatter.ofPattern(datePattern.replace("dd", "d").replace("MM", "M").replace("yyyy", "uuuu").replace("HH", "H"))
        .withResolverStyle(ResolverStyle.STRICT)

    fun show(p: DocProp): String = if (p.kind != PropKind.DATE) p.value else instant(p.value)?.atZoneSameInstant(zone)?.format(shown) ?: p.value

    /** Valoarea de scris în fișier, sau null dacă [text] nu se potrivește (ex. o dată care nu există). */
    fun raw(p: DocProp, text: String): String? {
        val t = text.trim()
        return when {
            p.kind == PropKind.TEXT -> text
            t.isEmpty() -> if (p.part == PropPart.CUSTOM) null else ""
            else -> when (p.kind) {
                PropKind.INTEGER -> t.takeIf { it.matches(Regex("-?\\d{1,18}")) }
                PropKind.DECIMAL -> t.replace(',', '.').takeIf { it.matches(Regex("-?\\d{1,18}(\\.\\d{1,18})?")) }
                PropKind.DATE -> date(t)
                PropKind.BOOL -> t.takeIf { it == "true" || it == "false" }
                else -> null
            }
        }
    }

    /** O dată scrisă cum trebuie, ca exemplu. */
    fun example(): String = shown.format(LocalDateTime.of(2026, 12, 26, 14, 30))

    /** Ziua din [text], dacă e o dată bună. */
    fun day(text: String): LocalDate? = local(text)?.toLocalDate()

    /** Aceeași oră ca în [text] (sau 00:00), dar în ziua [day]. */
    fun withDay(text: String, day: LocalDate): String = shown.format(day.atTime(local(text)?.toLocalTime() ?: LocalTime.MIDNIGHT))

    private fun date(t: String): String? =
        local(t)?.atZone(zone)?.withZoneSameInstant(ZoneOffset.UTC)?.truncatedTo(ChronoUnit.SECONDS)?.format(DateTimeFormatter.ISO_INSTANT)

    private fun local(text: String): LocalDateTime? = try {
        val t = text.trim()
        LocalDateTime.parse(if (':' in t) t else "$t 0:00", typed)
    } catch (_: DateTimeException) {
        null
    }

    private fun instant(raw: String): OffsetDateTime? {
        val t = raw.trim()
        for (read in listOf<(String) -> OffsetDateTime>(
            { OffsetDateTime.parse(it) },
            { LocalDateTime.parse(it).atOffset(ZoneOffset.UTC) },
            { LocalDate.parse(it).atStartOfDay().atOffset(ZoneOffset.UTC) },
        )) try {
            return read(t)
        } catch (_: DateTimeException) {
        }
        return null
    }
}
