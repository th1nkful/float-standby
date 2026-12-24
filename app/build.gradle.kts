plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
}

android {
    namespace = "dev.floatclock"
    compileSdk {
        version = release(37) { minorApiLevel = 2 }
    }

    defaultConfig {
        applicationId = "dev.floatclock"
        minSdk = 34 // The Pixel 8a shipped with Android 14.
        targetSdk = 36
        versionCode = 4
        versionName = "1.1.1"
    }

    // Personal sideloading key: kept out of the repository, and needed only so that later builds
    // install over earlier ones. Without it, builds use the machine's own debug key.
    val sideloadKey = rootProject.file("sideload.jks")
    if (sideloadKey.exists()) {
        signingConfigs.create("sideload") {
            storeFile = sideloadKey
            storePassword = "floatclock"
            keyAlias = "sideload"
            keyPassword = "floatclock"
        }
    }
    val signing = signingConfigs.findByName("sideload") ?: signingConfigs.getByName("debug")

    buildTypes {
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"))
            signingConfig = signing
        }
        debug { signingConfig = signing }
    }

    buildFeatures { compose = true }
}

dependencies {
    implementation(platform(libs.compose.bom))
    implementation(libs.compose.foundation)
    implementation(libs.compose.ui.tooling.preview)
    implementation(libs.activity.compose)
    debugImplementation(libs.compose.ui.tooling)
    testImplementation(libs.junit)
}
