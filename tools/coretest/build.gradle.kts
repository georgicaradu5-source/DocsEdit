// Teste pentru partea de bază (core/) și pentru texte (i18n/), fără Android.
//
// Testele automate (rulează și pe GitHub, înaintea fiecărei versiuni; dacă pică unul, versiunea nu se publică):
//   ./gradlew -p tools/coretest test          (din rădăcina proiectului)
//
// Verificări de mână, pe un document adevărat (din acest folder):
//   gradle -q run --args="<fișier.docx> <folder-ieșire>"
//   Alte moduri: "search <docx> <ieșire.docx>", "stats <docx>", "toc <docx> <ieșire.docx>".
plugins { kotlin("jvm") version "2.1.21"; application }
repositories { mavenCentral() }
dependencies {
    implementation("org.jsoup:jsoup:1.18.3")
    testImplementation("org.junit.jupiter:junit-jupiter:5.11.4")
    testRuntimeOnly("org.junit.platform:junit-platform-launcher")
}
application { mainClass.set("MainKt") }
val app = "../../app/src/main/java/com/editordocs/app"
sourceSets {
    main { kotlin.srcDir("$app/core") }
    // Textele aplicației: doar fișierele fără Android. Ce mai folosesc din aplicație e în src/test/kotlin/Stubs.kt.
    test { kotlin.srcDir("$app/i18n"); kotlin.exclude("I18n.kt") }
}
tasks.test {
    useJUnitPlatform()
    maxHeapSize = "1g"
    // Un fișier „otrăvit” nu are voie să blocheze programul.
    systemProperty("junit.jupiter.execution.timeout.default", "60 s")
    systemProperty("junit.jupiter.execution.timeout.thread.mode.default", "SEPARATE_THREAD")
    testLogging {
        events("passed", "failed", "skipped")
        exceptionFormat = org.gradle.api.tasks.testing.logging.TestExceptionFormat.FULL
    }
}
