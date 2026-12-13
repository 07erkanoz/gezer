import java.util.Properties

plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.plugin.compose")
}

// Yayın imzası: anahtar ve şifreleri depoda DEĞİL, kök dizindeki keystore.properties'te (git dışı).
val imza = Properties().apply {
    val f = rootProject.file("keystore.properties")
    if (f.exists()) f.inputStream().use { load(it) }
}
val imzasizDerleme = providers.gradleProperty("gezer.imzasiz").map(String::toBoolean).orElse(false)

android {
    namespace = "com.erkanoz.gezer"
    compileSdk = 36

    defaultConfig {
        applicationId = "com.erkanoz.gezer"
        minSdk = 33
        targetSdk = 36
        versionCode = 16
        versionName = "0.1.15"
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }

    signingConfigs {
        if (imza.getProperty("storeFile") != null) create("yayin") {
            storeFile = file(imza.getProperty("storeFile"))
            storePassword = imza.getProperty("storePassword")
            keyAlias = imza.getProperty("keyAlias")
            keyPassword = imza.getProperty("keyPassword")
        }
    }

    buildTypes {
        debug {
            applicationIdSuffix = ".dev"
            manifestPlaceholders["uygulamaAdi"] = "Gezer Dev"
            // Geliştirmede AvukatOS web sunucusu (Vite, 5173) emülatörden 10.0.2.2 ile görülür.
            buildConfigField("boolean", "AVUKATOS_YEREL", "true")
        }
        create("preview") {
            initWith(getByName("debug"))
            matchingFallbacks += listOf("debug")
            applicationIdSuffix = ".preview"
            versionNameSuffix = "-deneme.15"
            manifestPlaceholders["uygulamaAdi"] = "Gezer Deneme"
            buildConfigField("boolean", "AVUKATOS_YEREL", "false")
        }
        release {
            manifestPlaceholders["uygulamaAdi"] = "Gezer"
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
            signingConfig = if (imzasizDerleme.get()) null
                else signingConfigs.findByName("yayin") ?: signingConfigs.getByName("debug")
            buildConfigField("boolean", "AVUKATOS_YEREL", "false")
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    buildFeatures { compose = true; buildConfig = true }
}

kotlin {
    jvmToolchain(21)
    compilerOptions { jvmTarget.set(org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_17) }
}

dependencies {
    val bom = platform("androidx.compose:compose-bom:2026.06.01")
    implementation(bom)
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.foundation:foundation")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.compose.material:material-icons-extended:1.7.8")
    implementation("androidx.activity:activity-compose:1.12.4")
    implementation("androidx.lifecycle:lifecycle-runtime-compose:2.9.4")
    implementation("androidx.core:core-ktx:1.17.0")
    implementation("androidx.webkit:webkit:1.15.0")
    implementation("androidx.window:window:1.5.0")
    implementation("androidx.biometric:biometric:1.1.0")
    implementation("androidx.fragment:fragment-ktx:1.8.9")
    implementation("com.google.zxing:core:3.5.3") // sayfanın QR kodu, eşitleme QR'ı
    // Eşitleme: arka planda tur ve QR tarayıcı (kamera görüntüsü cihazda çözülür).
    implementation("androidx.work:work-runtime-ktx:2.10.1")
    val camera = "1.4.2"
    implementation("androidx.camera:camera-camera2:$camera")
    implementation("androidx.camera:camera-lifecycle:$camera")
    implementation("androidx.camera:camera-view:$camera")

    testImplementation("junit:junit:4.13.2")
    testImplementation("org.json:json:20250517")
}
