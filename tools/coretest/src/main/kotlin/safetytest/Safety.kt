package safetytest

import com.editordocs.app.core.*
import java.io.File
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

/**
 * Verifică limitele de siguranță la deschidere și verificarea fișierului salvat.
 * Rulare: gradle -q run --args="safety <folder-temporar>"
 */
fun safetyTest(dir: File) {
    dir.mkdirs()
    var failed = 0
    fun check(name: String, ok: Boolean) {
        println((if (ok) "OK   " else "PICĂ ") + name)
        if (!ok) failed++
    }
    fun expectLimit(name: String, file: File, limits: DocxLimits, reason: FileLimitException.Reason) {
        val got = try { DocxPackage.open(file, limits); null } catch (e: FileLimitException) { e.reason }
        check("$name -> $reason (primit: $got)", got == reason)
    }

    // 1. Un document normal se deschide, se salvează și trece verificarea.
    val normal = File(dir, "normal.docx")
    val doc = DocxDocument.createNew()
    doc.prepareSave().let { job -> normal.outputStream().use { job.writeTo(it) }; job.verify(normal) }
    check("document nou: salvat și verificat", true)
    val reopened = DocxDocument.open(normal)
    val job = reopened.prepareSave()
    val saved = File(dir, "resalvat.docx")
    saved.outputStream().use { job.writeTo(it) }
    check("redeschis și resalvat: verificare", runCatching { job.verify(saved) }.isSuccess)

    // 2. Fișier scris pe jumătate (trunchiat) -> verificarea pică.
    val truncated = File(dir, "trunchiat.docx")
    truncated.writeBytes(saved.readBytes().copyOf(saved.length().toInt() / 2))
    check("fișier trunchiat: verificarea pică", runCatching { job.verify(truncated) }.exceptionOrNull() is java.io.IOException)

    // 3. Fișier mai lung (scris peste unul vechi fără trunchiere) -> verificarea pică sau trece doar dacă e identic.
    val longer = File(dir, "mai_lung.docx")
    longer.writeBytes(saved.readBytes() + ByteArray(5000) { 7 })
    val longerOk = runCatching { job.verify(longer) }.isSuccess
    println("     (fișier cu gunoi la coadă: verificare ${if (longerOk) "trece (ZIP citit din coadă, conținut identic)" else "pică"})")

    // 4. Un octet schimbat într-o parte -> verificarea pică.
    val other = DocxDocument.createNew()
    other.body.allParagraphs().first().let { p -> other.applyEdit(p, "alt text", "alt text".map { other.baseStyle(p) }) }
    val otherFile = File(dir, "altul.docx")
    other.prepareSave().let { j -> otherFile.outputStream().use { j.writeTo(it) } }
    check("alt conținut: verificarea pică", runCatching { job.verify(otherFile) }.exceptionOrNull() is SaveCheckException)

    // 5. Bombă de arhivă: 300 MB de zerouri, comprimate în ~300 KB.
    val bomb = File(dir, "bomba.docx")
    ZipOutputStream(bomb.outputStream()).use { z ->
        z.putNextEntry(ZipEntry("[Content_Types].xml")); z.write("<Types/>".toByteArray()); z.closeEntry()
        z.putNextEntry(ZipEntry("word/media/image1.png"))
        val zeros = ByteArray(1024 * 1024)
        repeat(300) { z.write(zeros) }
        z.closeEntry()
    }
    println("     (bomba are ${bomb.length() / 1024} KB comprimată)")
    expectLimit("bombă de arhivă", bomb, DocxLimits(), FileLimitException.Reason.SUSPICIOUS_COMPRESSION)
    expectLimit("bombă, fără verificarea raportului", bomb, DocxLimits(maxRatio = Int.MAX_VALUE), FileLimitException.Reason.PART_TOO_LARGE)
    expectLimit("bombă, limită totală mică", bomb, DocxLimits(maxRatio = Int.MAX_VALUE, maxPartBytes = Long.MAX_VALUE, maxTotalBytes = 50L * DocxLimits.MB), FileLimitException.Reason.TOTAL_TOO_LARGE)

    // 6. Prea multe părți.
    val many = File(dir, "multe.docx")
    ZipOutputStream(many.outputStream()).use { z ->
        repeat(12_000) { i -> z.putNextEntry(ZipEntry("x/$i.bin")); z.write(i); z.closeEntry() }
    }
    expectLimit("prea multe părți", many, DocxLimits(), FileLimitException.Reason.TOO_MANY_PARTS)

    // 7. XML prea mare.
    expectLimit("XML prea mare", normal, DocxLimits(maxXmlPartBytes = 100), FileLimitException.Reason.PART_TOO_LARGE)
    // 8. Fișier prea mare.
    expectLimit("fișier prea mare", normal, DocxLimits(maxFileBytes = 100), FileLimitException.Reason.FILE_TOO_LARGE)

    // 9. Un fișier care nu e arhivă.
    val text = File(dir, "text.docx").apply { writeText("nu sunt un document") }
    val err = runCatching { DocxPackage.open(text) }.exceptionOrNull()
    check("fișier text: eroare de arhivă (primit: ${err?.javaClass?.simpleName})", err is java.util.zip.ZipException || err is InvalidDocxException)

    println(if (failed == 0) "TOTUL OK" else "$failed VERIFICĂRI AU PICAT")
    if (failed > 0) kotlin.system.exitProcess(1)
}
