import java.util.Properties

plugins {
    id("com.android.application")
    id("com.google.devtools.ksp")
}

// Firma de subida: keystore.properties (NUNCA versionado) junto a settings.gradle.kts.
// Si no existe, release se compila sin firmar (vale para pruebas locales y lint).
val keystorePropertiesFile = rootProject.file("keystore.properties")
val keystoreProperties = Properties().apply {
    if (keystorePropertiesFile.exists()) keystorePropertiesFile.inputStream().use { load(it) }
}

android {
    namespace = "com.juanca.wheremycar"
    compileSdk = 37

    defaultConfig {
        applicationId = "com.juanca.wheremycar"
        minSdk = 30
        // v0.4.0: objetivo Android 17 (API 37) — requisito para publicar en Play (2026).
        targetSdk = 37
        versionCode = 13
        // Nightly (workflow .github/workflows/nightly.yml): -Pnightly=YYYYMMDD →
        // versionName 0.4.3-nightly.YYYYMMDD. El versionCode se queda en 13 a
        // propósito: así una release futura de Play (14) se puede instalar
        // ENCIMA de cualquier nightly (Android solo permite subir el código).
        val nightlyTag = providers.gradleProperty("nightly").orNull
        versionName = if (nightlyTag != null) "0.4.3-nightly.$nightlyTag" else "0.4.3"
    }

    signingConfigs {
        if (keystorePropertiesFile.exists()) {
            create("release") {
                // rutas de keystore.properties relativas a la RAÍZ del proyecto
                storeFile = rootProject.file(keystoreProperties.getProperty("storeFile"))
                storePassword = keystoreProperties.getProperty("storePassword")
                keyAlias = keystoreProperties.getProperty("keyAlias")
                keyPassword = keystoreProperties.getProperty("keyPassword")
            }
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = false
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
            if (keystorePropertiesFile.exists()) {
                signingConfig = signingConfigs.getByName("release")
            }
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    buildFeatures {
        viewBinding = true
    }
}

dependencies {
    implementation("androidx.core:core-ktx:1.19.1")
    implementation("androidx.appcompat:appcompat:1.8.0")
    // v0.3.6: orientación EXIF de las fotos (BitmapFactory la ignora: la cámara
    // guarda la imagen acostada y el TAG dice cómo rotarla).
    implementation("androidx.exifinterface:exifinterface:1.4.2")
    implementation("com.google.android.material:material:1.14.0")
    implementation("androidx.constraintlayout:constraintlayout:2.2.2")
    implementation("androidx.recyclerview:recyclerview:1.4.0")
    implementation("androidx.lifecycle:lifecycle-viewmodel-ktx:2.11.1")
    implementation("androidx.lifecycle:lifecycle-runtime-ktx:2.11.1")
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.11.0")

    implementation("androidx.room:room-runtime:2.8.5")
    implementation("androidx.room:room-ktx:2.8.5")
    ksp("androidx.room:room-compiler:2.8.5")
}
