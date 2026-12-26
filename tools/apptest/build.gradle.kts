// Teste pe aplicația întreagă, cu ecranele ei adevărate, rulate pe calculator prin Robolectric (fără telefon virtual).
// Aici stau situațiile în care se poate pierde sau strica un document (lista e în ROADMAP.md, „A14”).
//
//   ./gradlew -p tools/apptest testDebugUnitTest          (din rădăcina proiectului; cere Android SDK)
//
// E un proiect separat: bibliotecile de test de mai jos nu ajung niciodată în APK.
plugins {
    id("com.android.application") version "8.10.1"
    id("org.jetbrains.kotlin.android") version "2.1.21"
    id("org.jetbrains.kotlin.plugin.compose") version "2.1.21"
}

val appDir = file("../../app")

android {
    namespace = "com.editordocs.app"
    compileSdk = 35
    defaultConfig { minSdk = 26; targetSdk = 35 }
    sourceSets.getByName("main") {
        manifest.srcFile("$appDir/src/main/AndroidManifest.xml")
        java.srcDirs("$appDir/src/main/java")
        res.srcDirs("$appDir/src/main/res")
    }
    // Documentul de probă e cel din coretest.
    sourceSets.getByName("test") { java.srcDirs("src/test/kotlin", layout.buildDirectory.dir("proba")) }
    compileOptions { sourceCompatibility = JavaVersion.VERSION_17; targetCompatibility = JavaVersion.VERSION_17 }
    kotlinOptions { jvmTarget = "17" }
    buildFeatures { compose = true }
    testOptions.unitTests {
        isIncludeAndroidResources = true
        all {
            it.maxHeapSize = "2g"
            it.maxParallelForks = 2
            // Fiecare grupă în procesul ei: pașii de ecran rămași de la una ar opri de tot ecranul celei de după ea.
            it.setForkEvery(1)
            it.systemProperty("robolectric.graphicsMode", "NATIVE")
            // Pauzele (`delay`) merg după ceasul telefonului simulat, nu după cel adevărat.
            it.systemProperty("kotlinx.coroutines.main.delay", "true")
            System.getProperty("robolectric.dependency.repo.url")?.let { url -> it.systemProperty("robolectric.dependency.repo.url", url) }
            it.testLogging {
                events("passed", "failed", "skipped")
                showStandardStreams = false
                exceptionFormat = org.gradle.api.tasks.testing.logging.TestExceptionFormat.FULL
            }
        }
    }
}

val proba by tasks.registering(Sync::class) {
    from("../coretest/src/test/kotlin/Sample.kt")
    into(layout.buildDirectory.dir("proba"))
}
tasks.matching { it.name.startsWith("compile") && it.name.endsWith("UnitTestKotlin") }.configureEach { dependsOn(proba) }

dependencies {
    // Bibliotecile aplicației se citesc din fișierul ei, ca testele să ruleze mereu pe aceleași versiuni.
    val gradle = File(appDir, "build.gradle.kts").readText()
    val bom = platform(Regex("""platform\("([^"]+)"\)""").find(gradle)!!.groupValues[1])
    implementation(bom)
    Regex("""(?m)^\s*implementation\("([^"]+)"\)""").findAll(gradle).forEach { implementation(it.groupValues[1]) }

    testImplementation(bom)
    testImplementation("androidx.compose.ui:ui-test-junit4")
    testImplementation("androidx.test:core:1.6.1")
    testImplementation("junit:junit:4.13.2")
    testImplementation("org.robolectric:robolectric:4.16")
}
