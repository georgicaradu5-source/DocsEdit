import com.editordocs.app.i18n.*
import org.junit.jupiter.api.Assertions.*
import org.junit.jupiter.api.Test
import java.lang.reflect.Method
import java.lang.reflect.Modifier

/** Textele aplicației, în română și engleză: niciunul gol, niciunul uitat, aceeași structură. */
class StringsTest {
    /** Parcurge toate textele; cele cu parametri sunt chemate cu mai multe valori. Întoarce „cale” -> text. */
    private fun collect(root: Any, type: Class<*>): Map<String, String> {
        val out = LinkedHashMap<String, String>()
        fun visit(path: String, v: Any?, declared: Class<*>) {
            when (v) {
                null -> fail<Unit>("$path e null")
                is String -> out[path] = v
                is List<*> -> { out["$path.numar"] = "${v.size}"; v.forEachIndexed { i, x -> visit("$path[$i]", x, x!!.javaClass) } }
                is Map<*, *> -> v.forEach { (k, x) -> visit("$path[$k]", x, x!!.javaClass) }
                is GuideSection -> { visit("$path.title", v.title, String::class.java); visit("$path.lines", v.lines, List::class.java) }
                is Number, is Boolean, is Char, is Enum<*> -> {}
                is Function1<*, *> -> @Suppress("UNCHECKED_CAST") for (n in 1..9) visit("$path#$n", (v as Function1<Any, Any?>)(n), String::class.java)
                else -> {
                    val methods = declared.methods.filter { it.declaringClass != Any::class.java && !Modifier.isStatic(it.modifiers) }.sortedBy(Method::getName)
                    for (m in methods) for ((i, args) in samples(m).withIndex()) {
                        m.isAccessible = true
                        val label = if (args.isEmpty()) m.name.removePrefix("get") else "${m.name}#$i"
                        visit("$path.$label", m.invoke(v, *args.toTypedArray()), m.returnType)
                    }
                }
            }
        }
        visit("S", root, type)
        return out
    }

    private fun samples(m: Method): List<List<Any?>> =
        m.parameterTypes.fold(listOf(emptyList())) { acc, t -> acc.flatMap { a -> values(t, m).map { a + it } } }

    private fun values(t: Class<*>, m: Method): List<Any?> = when {
        t == String::class.java -> listOf("abc")
        t == Int::class.java || t == Integer::class.java -> listOf(0, 1, 2, 20, 101)
        t == Long::class.java -> listOf(0L, 1L, 2L, 5_000_000L)
        t == Float::class.java -> listOf(1f, 11.5f)
        t == Boolean::class.java -> listOf(true, false)
        t.isEnum -> t.enumConstants.toList()
        t.name.endsWith("FileLimitException") -> com.editordocs.app.core.FileLimitException.Reason.entries.map { com.editordocs.app.core.FileLimitException(it, 100L * 1024 * 1024) }
        else -> fail("${m.name}: adaugă în test valori pentru ${t.name}")
    }

    private val ro by lazy { collect(RoStrings, Strings::class.java) }
    private val en by lazy { collect(EnStrings, Strings::class.java) }

    @Test fun `niciun text gol`() {
        for ((lang, texts) in mapOf("RO" to ro, "EN" to en)) {
            assertTrue(texts.size > 200, "$lang: am găsit doar ${texts.size} texte")
            assertEquals(emptyList<String>(), texts.filterValues { it.isBlank() }.keys.toList(), "$lang: texte goale")
        }
    }

    @Test fun `aceeasi structura in ambele limbi`() {
        assertEquals(ro.keys.toList(), en.keys.toList())
        val sizes = { m: Map<String, String> -> m.filterKeys { it.endsWith(".numar") } }
        assertEquals(sizes(ro), sizes(en))
    }

    @Test fun `textele englezesti nu au litere romanesti`() {
        // Puse dinadins: butonul „ă = a”, exemplul lui și numele limbii, ca să le recunoască și un român.
        val allowed = listOf("ă = a", "operațiuni", "Limba aplicației", "română")
        val odd = en.mapValues { (_, v) -> allowed.fold(v) { t, a -> t.replace(a, "") } }.filterValues { v -> v.any { it in "ăâîșțĂÂÎȘȚşţ" } }
        assertEquals(emptyMap<String, String>(), odd)
    }
}
