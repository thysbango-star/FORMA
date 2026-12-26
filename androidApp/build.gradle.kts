plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
    id("org.jetbrains.kotlin.plugin.serialization")
}

android {
    namespace = "com.rovian.forma"
    compileSdk = 35

    defaultConfig {
        applicationId = "com.rovian.forma"
        minSdk = 26
        targetSdk = 35
        versionCode = (System.getenv("GITHUB_RUN_NUMBER")?.toIntOrNull() ?: 1)
        versionName = "0.1." + (System.getenv("GITHUB_RUN_NUMBER") ?: "0")
        // Galaxy A-series and S-series are arm64; dropping other ABIs keeps the APK small.
        // 64-bit and 32-bit ARM, so one APK installs on any phone from Android 8 up (many Android 8 phones run
        // 32-bit Android). Override with -Pabi=x86_64 for the CI emulator smoke test.
        ndk { abiFilters += ((project.findProperty("abi") as String?)?.let { listOf(it) } ?: listOf("arm64-v8a", "armeabi-v7a")) }
    }

    // The Rovian release key, from the ROVIAN_KEYSTORE_BASE64 and ROVIAN_KEY_PASSWORD secrets (the build workflow writes
    // the key to a temporary file and sets ROVIAN_KEYSTORE). Every Rovian app shares it, so Soreno and Rovian Defender can
    // tell an official update from anything else. Without it the APK is signed with the build's throwaway debug key:
    // it installs, but a later build won't install over it.
    val keystorePath = System.getenv("ROVIAN_KEYSTORE")?.takeIf { it.isNotBlank() }
    signingConfigs {
        if (keystorePath != null) {
            create("rovian") {
                storeFile = file(keystorePath)
                storeType = "pkcs12"
                storePassword = System.getenv("ROVIAN_KEY_PASSWORD")
                keyAlias = System.getenv("ROVIAN_KEY_ALIAS") ?: "rovian"
                keyPassword = System.getenv("ROVIAN_KEY_PASSWORD")
            }
        }
    }

    buildTypes {
        release {
            signingConfig = if (keystorePath != null) signingConfigs.getByName("rovian") else signingConfigs.getByName("debug")
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
            isDebuggable = false
        }
        // The release build as its own app, "Glass lab" (src/benchmark), signed with the build's throwaway key. CI
        // builds it to measure the glass engine on an Android 8 emulator, and it installs next to Forma on a real
        // phone or tablet for real numbers. Never published.
        create("benchmark") {
            initWith(getByName("release"))
            applicationIdSuffix = ".lab"
            signingConfig = signingConfigs.getByName("debug")
            matchingFallbacks += listOf("release")
            isDebuggable = false
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions { jvmTarget = "17" }
    buildFeatures { compose = true }
    packaging { resources.excludes += "/META-INF/{AL2.0,LGPL2.1}" }
}

dependencies {
    implementation(project(":shared"))
    implementation(platform("androidx.compose:compose-bom:2025.05.01"))
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.foundation:foundation")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.activity:activity-compose:1.10.1")
    implementation("androidx.core:core-ktx:1.16.0")
    // Installs the baseline profiles Compose ships, so screens are precompiled instead of interpreted.
    implementation("androidx.profileinstaller:profileinstaller:1.4.1")
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.10.2")
    implementation("org.jetbrains.kotlinx:kotlinx-serialization-json:1.8.1")
    implementation("com.google.android.gms:play-services-mlkit-subject-segmentation:16.0.0-beta1")
    implementation("com.google.mlkit:image-labeling:17.0.9")
    implementation("com.google.mlkit:text-recognition:16.0.1")
    implementation("com.google.mlkit:smart-reply:17.0.4")
}
