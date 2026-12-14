// Program de test pentru partea de bază (core/), fără Android.
// Rulare (din acest folder): gradle -q run --args="<fișier.docx> <folder-ieșire>"
// Alte moduri: "safety <folder>", "new <ieșire.docx>", "search <docx> <ieșire.docx>", "stats <docx>", "toc <docx> <ieșire.docx>".
plugins { kotlin("jvm") version "2.1.21"; application }
repositories { mavenCentral() }
dependencies { implementation("org.jsoup:jsoup:1.18.3") }
application { mainClass.set("MainKt") }
kotlin { jvmToolchain(21) }
sourceSets {
    main {
        kotlin.srcDir("../../app/src/main/java/com/editordocs/app/core")
    }
}
