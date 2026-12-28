import java.util.Properties

plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
}

// Firebase Crashlytics. Needs app/google-services.json (from the Firebase console);
// without it the app builds and simply sends no crash reports.
if (file("google-services.json").exists()) {
    apply(plugin = "com.google.gms.google-services")
    apply(plugin = "com.google.firebase.crashlytics")
}

android {
    namespace = "com.nourddinak.bandlock"
    compileSdk = 36

    defaultConfig {
        // Same app as BandLock 1.x: same ID and signing key, so 2.0 installs as an update.
        applicationId = "com.nourddinak.bandlock"
        minSdk = 29
        targetSdk = 36
        versionCode = 11
        versionName = "2.4.3"
    }

    signingConfigs {
        create("release") {
            // Local builds: keystore.properties (git-ignored). CI: environment secrets.
            // With neither, the release build is signed with the debug key so it still installs.
            val local = rootProject.file("keystore.properties")
            val path = System.getenv("BANDLOCK_KEYSTORE")
            if (local.exists()) {
                val p = Properties().apply { local.inputStream().use { load(it) } }
                storeFile = rootProject.file(p.getProperty("storeFile"))
                storePassword = p.getProperty("storePassword")
                keyAlias = p.getProperty("keyAlias")
                keyPassword = p.getProperty("keyPassword")
            } else if (path != null) {
                storeFile = file(path)
                storePassword = System.getenv("BANDLOCK_KEYSTORE_PASSWORD")
                keyAlias = System.getenv("BANDLOCK_KEY_ALIAS")
                keyPassword = System.getenv("BANDLOCK_KEY_PASSWORD")
            } else {
                initWith(getByName("debug"))
            }
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
            signingConfig = signingConfigs.getByName("release")
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    buildFeatures { compose = true }
    // Lists the app's languages for Android 13+ "App languages" (from res/values-*).
    androidResources { generateLocaleConfig = true }
}

kotlin { compilerOptions { jvmTarget.set(org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_17) } }

dependencies {
    val composeBom = platform("androidx.compose:compose-bom:2025.12.01")
    implementation(composeBom)
    implementation("androidx.compose.material3:material3")
    implementation("androidx.compose.material:material-icons-extended")
    implementation("androidx.compose.ui:ui")
    implementation("androidx.activity:activity-compose:1.10.1")
    implementation("androidx.core:core-ktx:1.17.0")
    // Per-app language on every Android version (stored by AppCompat below Android 13).
    implementation("androidx.appcompat:appcompat:1.7.1")
    implementation("androidx.work:work-runtime-ktx:2.10.5")
    implementation("com.google.zxing:core:3.5.3")
    implementation("com.google.android.gms:play-services-code-scanner:16.1.0")
    implementation("dev.rikka.shizuku:api:13.1.5")
    implementation("dev.rikka.shizuku:provider:13.1.5")
    implementation(platform("com.google.firebase:firebase-bom:35.2.0"))
    implementation("com.google.firebase:firebase-crashlytics")

    testImplementation("junit:junit:4.13.2")
    testImplementation("org.json:json:20240303") // Android stubs org.json in unit tests
}
