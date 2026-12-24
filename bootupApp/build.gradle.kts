plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
}

// BootUp: Rovian's startup and device-care app. Built for Android 8.0 (API 26), the platform its spec targets.
// It installs on newer Android too, where the post-boot startup arrives as a notification (Android 10 stops apps
// opening screens on their own after boot).
android {
    namespace = "com.rovian.bootup"
    compileSdk = 35

    defaultConfig {
        applicationId = "com.rovian.bootup"
        minSdk = 26
        targetSdk = 35
        versionCode = (System.getenv("GITHUB_RUN_NUMBER")?.toIntOrNull() ?: 1)
        versionName = "0.1." + (System.getenv("GITHUB_RUN_NUMBER") ?: "0")
    }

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
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"))
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions { jvmTarget = "17" }
    buildFeatures { compose = true }
    testOptions { unitTests.isReturnDefaultValues = true }
}

dependencies {
    implementation(platform("androidx.compose:compose-bom:2025.05.01"))
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.foundation:foundation")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.activity:activity-compose:1.10.1")
    implementation("androidx.core:core-ktx:1.16.0")
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.10.2")
    testImplementation("junit:junit:4.13.2")
}
