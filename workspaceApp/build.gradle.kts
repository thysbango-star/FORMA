plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
}

// Rovian Workspace for Android: the Rovian Workspace web app (rovianwork.base44.app) as a proper app, with uploads,
// downloads, camera and microphone, back navigation and an offline screen. Plain Android views keep it light on
// Android 8.
android {
    namespace = "com.rovian.workspace"
    compileSdk = 35

    defaultConfig {
        applicationId = "com.rovian.workspace"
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
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions { jvmTarget = "17" }
}

dependencies {
    implementation("androidx.core:core-ktx:1.16.0")
    implementation("androidx.activity:activity-ktx:1.10.1")
    implementation("androidx.browser:browser:1.8.0")
}
