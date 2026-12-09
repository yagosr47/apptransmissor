import java.util.Properties

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.android)
    alias(libs.plugins.kotlin.compose)
}

// -----------------------------------------------------------------------------
// Assinatura do release.
// Se keystore.properties existir na raiz, ele é usado. Caso contrário, o APK de
// release é assinado com o keystore de debug (apenas para validação interna).
// Para distribuir, crie keystore.properties a partir de keystore.properties.example.
// -----------------------------------------------------------------------------
val keystorePropertiesFile = rootProject.file("keystore.properties")
val keystoreProperties = Properties().apply {
    if (keystorePropertiesFile.exists()) {
        runCatching { load(keystorePropertiesFile.inputStream()) }
    }
}

// -----------------------------------------------------------------------------
// versionCode automático
// No CI (GitHub Actions) usa o número da execução, que é sempre crescente — assim
// cada release pode ser instalada por cima da anterior como atualização. Localmente
// fica 1, a menos que seja passado -PversionCode=<n>.
// -----------------------------------------------------------------------------
val appVersionCode: Int =
    (project.findProperty("versionCode") as? String)?.toIntOrNull()
        ?: System.getenv("GITHUB_RUN_NUMBER")?.toIntOrNull()
        ?: 1

android {
    namespace = "com.apptransmissor.app"
    compileSdk = 36

    defaultConfig {
        applicationId = "com.apptransmissor.app"
        minSdk = 26                 // Android 8.0+
        targetSdk = 36
        versionCode = appVersionCode
        versionName = "1.0.0"

        vectorDrawables { useSupportLibrary = true }
    }

    signingConfigs {
        if (keystorePropertiesFile.exists()) {
            create("release") {
                storeFile = file(keystoreProperties.getProperty("STORE_FILE")!!)
                storePassword = keystoreProperties.getProperty("STORE_PASSWORD")
                keyAlias = keystoreProperties.getProperty("KEY_ALIAS")
                keyPassword = keystoreProperties.getProperty("KEY_PASSWORD")
            }
        }
    }

    buildTypes {
        debug {
            applicationIdSuffix = ".debug"
            isMinifyEnabled = false
        }
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
            signingConfig = if (keystorePropertiesFile.exists()) {
                signingConfigs.getByName("release")
            } else {
                signingConfigs.getByName("debug")
            }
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
        buildConfig = true
    }

    packaging {
        resources {
            excludes += "/META-INF/{AL2.0,LGPL2.1}"
            excludes += "/META-INF/INDEX.LIST"
        }
    }

    testOptions {
        // Testes unitários locais usam android.util.Log (download/servidor HTTP).
        unitTests.isReturnDefaultValues = true
    }

    // APK enxuto: divide por ABI é opcional; aqui mantemos um único APK universal
    // (compatível com TVs ARM e emuladores x86_64) e deixamos o R8 enxugar o código.
}

dependencies {
    // Core
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.androidx.activity.compose)

    // Compose (BOM)
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.graphics)
    implementation(libs.androidx.compose.ui.tooling.preview)
    implementation(libs.androidx.compose.foundation)
    implementation(libs.androidx.compose.material3)
    implementation(libs.androidx.compose.material.icons)
    debugImplementation(libs.androidx.compose.ui.tooling)
    debugImplementation(libs.androidx.compose.ui.test.manifest)

    // Navegação
    implementation(libs.androidx.navigation.compose)

    // Compose for TV — androidx.tv.material3 (obrigatório na interface da TV)
    implementation(libs.androidx.tv.material)
    implementation(libs.androidx.tv.foundation)

    // Media3 / ExoPlayer — HLS, DASH e MP4
    implementation(libs.androidx.media3.exoplayer)
    implementation(libs.androidx.media3.exoplayer.hls)
    implementation(libs.androidx.media3.exoplayer.dash)
    implementation(libs.androidx.media3.exoplayer.smoothstreaming)
    implementation(libs.androidx.media3.ui)
    implementation(libs.androidx.media3.common)

    // Google Cast (descoberta de Chromecast integrado das TVs TCL)
    implementation(libs.play.services.cast.framework)
    implementation(libs.androidx.mediarouter)

    // WebSocket local (receptor leve na TV + controle no celular)
    implementation(libs.java.websocket)
    implementation(libs.kotlinx.coroutines.android)

    // Imagens
    implementation(libs.coil.compose)

    // Testes
    testImplementation(libs.junit)
    testImplementation(libs.kotlinx.coroutines.test)
    testImplementation(libs.org.json)
    androidTestImplementation(libs.androidx.junit)
    androidTestImplementation(libs.androidx.espresso.core)
    androidTestImplementation(platform(libs.androidx.compose.bom))
    androidTestImplementation(libs.androidx.compose.ui.test.junit4)
}
