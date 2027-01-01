plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
}
val numero = (System.getenv("NUMERO") ?: System.getenv("GITHUB_RUN_NUMBER") ?: "1").toInt()
val chiavi = System.getenv("FIRMA_FILE")
android {
    namespace = "it.navigatore.italia"
    compileSdk = 36
    defaultConfig {
        applicationId = "it.navigatore.italia"
        minSdk = 26
        targetSdk = 36
        versionCode = numero
        versionName = "2.13" // quello che si legge; Android confronta versionCode
        buildConfigField("String", "DEPOSITO", "\"${System.getenv("GITHUB_REPOSITORY") ?: "Lenotedelfaro/navigatore-italia"}\"")
    }
    signingConfigs {
        if (chiavi != null) create("mia") {
            storeFile = file(chiavi); storePassword = System.getenv("FIRMA_PASSWORD"); keyAlias = System.getenv("FIRMA_ALIAS") ?: "navigatore"; keyPassword = System.getenv("FIRMA_PASSWORD")
        }
    }
    buildTypes {
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "regole.pro")
            signingConfig = signingConfigs.findByName("mia") ?: signingConfigs.getByName("debug")
        }
    }
    // «sito» e «nav» si aggiornano da sole con il loro zip; «play» la aggiorna Google Play, che vieta alle app di farlo da sé
    flavorDimensions += "canale"
    productFlavors {
        create("sito") { dimension = "canale"; buildConfigField("boolean", "DA_SITO", "true"); buildConfigField("String", "FILE", "\"aggiornamento.zip\"") }
        // «PartiOra Nav»: come quella del sito, ma con un nome interno suo, così sta sullo stesso telefono insieme a quella del Play
        create("nav") { dimension = "canale"; applicationIdSuffix = ".nav"; buildConfigField("boolean", "DA_SITO", "true"); buildConfigField("String", "FILE", "\"partiora-nav.zip\"") }
        // solo per le prove: le schermate di Android Auto nel simulatore di un'auto con Android a bordo. Non si distribuisce
        create("vettura") { dimension = "canale"; buildConfigField("boolean", "DA_SITO", "false"); buildConfigField("String", "FILE", "\"\""); minSdk = 29 }
        create("play") { dimension = "canale"; buildConfigField("boolean", "DA_SITO", "false"); buildConfigField("String", "FILE", "\"\""); versionCode = 1000 + numero }
    }
    // nel file per Google Play ci sono tutti i processori: è il Play che manda a ogni telefono solo il suo
    splits { abi { isEnable = gradle.startParameter.taskNames.none { it.contains("bundle", true) }; reset(); include("arm64-v8a", "armeabi-v7a", "x86_64"); isUniversalApk = false } }
    compileOptions { sourceCompatibility = JavaVersion.VERSION_11; targetCompatibility = JavaVersion.VERSION_11 }
    buildFeatures { compose = true; buildConfig = true }
    androidResources { noCompress += listOf("glb", "pbf") }
    packaging { resources.excludes += "/META-INF/{AL2.0,LGPL2.1}" }
    lint { checkReleaseBuilds = false; abortOnError = false }
}
kotlin { compilerOptions { jvmTarget.set(org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_11) } }
dependencies {
    implementation(project(":core"))
    implementation("org.maplibre.gl:android-sdk:13.8.1")
    implementation("com.google.android.filament:filament-android:1.71.5")
    implementation("com.google.android.filament:gltfio-android:1.71.5")
    implementation("com.google.android.filament:filament-utils-android:1.71.5")
    implementation(platform("androidx.compose:compose-bom:2025.10.01"))
    implementation("androidx.compose.foundation:foundation")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.activity:activity-compose:1.11.0")
    implementation("androidx.lifecycle:lifecycle-viewmodel-compose:2.9.4")
    implementation("androidx.lifecycle:lifecycle-runtime-compose:2.9.4")
    implementation("com.google.android.gms:play-services-auth:21.4.0")
    // Android Auto
    implementation("androidx.car.app:app:1.8.0")
    listOf("sito", "nav", "play").forEach { "${it}Implementation"("androidx.car.app:app-projected:1.8.0") }
    "vetturaImplementation"("androidx.car.app:app-automotive:1.8.0")
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.10.2")
}
