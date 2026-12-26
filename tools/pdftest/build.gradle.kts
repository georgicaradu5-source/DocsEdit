// Teste pentru așezarea în pagini și exportul PDF (pdf/), cu motorul de text adevărat din Android,
// rulat pe calculator prin Robolectric. Nu cer telefon și nici Android SDK.
// Tot aici stau testele altor bucăți mici care au nevoie de Android (lista Recente).
//
//   ./gradlew -p tools/pdftest test          (din rădăcina proiectului)
//
// Imagini cu paginile unui document (doar pentru verificări de mână):
//   PDFTEST_DOCX=<fișier.docx> PDFTEST_OUT=<folder> ./gradlew -p tools/pdftest test --tests RenderFile (mai multe: despărțite prin „:”)
plugins { kotlin("jvm") version "2.1.21" }
repositories { mavenCentral() }
val androidAll = "org.robolectric:android-all:15-robolectric-13954326"
dependencies {
    implementation("org.jsoup:jsoup:1.18.3")
    compileOnly(androidAll)
    testImplementation(androidAll)
    testImplementation("junit:junit:4.13.2")
    // Bucata din androidx.test de care are nevoie Robolectric la pornire e în src/test/java (nu folosim restul).
    testImplementation("org.robolectric:robolectric:4.16") { exclude(group = "androidx.test"); exclude(group = "androidx.test.espresso") }
}
val app = "../../app/src/main/java/com/editordocs/app"
sourceSets {
    main {
        // Restul din pdf/ are nevoie de aplicația întreagă sau citește PDF-uri gata făcute.
        kotlin.srcDir(app)
        kotlin.include("core/**", "pdf/DocPages.kt", "pdf/DocSnapshot.kt", "pdf/Pictures.kt", "Recents.kt")
    }
    test { kotlin.srcDir("../coretest/src/test/kotlin"); kotlin.include("Sample.kt", "Metafiles.kt", "Pdf*.kt", "Render*.kt", "Recents*.kt") }
}
tasks.test {
    useJUnit()
    maxHeapSize = "2g"
    systemProperty("fonts", file("../../app/src/main/res/font").absolutePath)
    inputs.dir("../../app/src/main/res/font")
    listOf("robolectric.dependency.repo.url").forEach { k -> System.getProperty(k)?.let { systemProperty(k, it) } }
    testLogging {
        events("passed", "failed", "skipped")
        exceptionFormat = org.gradle.api.tasks.testing.logging.TestExceptionFormat.FULL
    }
}
