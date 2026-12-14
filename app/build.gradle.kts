plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
}

android {
    namespace = "com.editordocs.app"
    compileSdk = 35

    defaultConfig {
        applicationId = "com.editordocs.app"
        minSdk = 26
        targetSdk = 35
        // La fiecare construire pe GitHub, numărul versiunii crește automat.
        versionCode = (System.getenv("GITHUB_RUN_NUMBER") ?: "1").toInt()
        versionName = "0.1.${System.getenv("GITHUB_RUN_NUMBER") ?: "0"}"
    }

    signingConfigs {
        // Aceeași cheie la fiecare construire, ca să poți actualiza aplicația
        // pe telefon fără să o dezinstalezi.
        getByName("debug") {
            storeFile = file("debug.keystore")
            storePassword = "android"
            keyAlias = "androiddebugkey"
            keyPassword = "android"
        }
    }

    buildTypes {
        debug {
            signingConfig = signingConfigs.getByName("debug")
        }
        // Versiunea pe care o instalezi: micșorată (se scot părțile nefolosite) și semnată
        // cu aceeași cheie, ca actualizarea să meargă peste versiunea veche.
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            signingConfig = signingConfigs.getByName("debug")
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions {
        jvmTarget = "17"
    }
    buildFeatures {
        compose = true
    }
    packaging {
        resources {
            excludes += setOf(
                "/META-INF/{AL2.0,LGPL2.1}",
                "META-INF/DEPENDENCIES",
                "META-INF/LICENSE*",
                "META-INF/NOTICE*",
            )
        }
    }
}

dependencies {
    val composeBom = platform("androidx.compose:compose-bom:2025.06.00")
    implementation(composeBom)
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.ui:ui-tooling-preview")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.compose.material:material-icons-extended")
    debugImplementation("androidx.compose.ui:ui-tooling")

    implementation("androidx.core:core-ktx:1.16.0")
    implementation("androidx.activity:activity-compose:1.10.1")

    // Editor de text cu formatare (bold, italic, liste, aliniere...)
    implementation("com.mohamedrejeb.richeditor:richeditor-compose:1.0.0-rc13")
    // Citire și scriere HTML/XML (pentru fișierele .docx)
    implementation("org.jsoup:jsoup:1.18.3")
    // Modificarea fișierelor PDF
    implementation("com.tom-roush:pdfbox-android:2.0.27.0")
}
