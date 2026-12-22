plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
}

android {
    namespace = "com.leantrack"
    compileSdk = 35

    defaultConfig {
        applicationId = "com.leantrack"
        minSdk = 26
        targetSdk = 35
        versionCode = 4
        // Map tile key comes from the CARTO_KEY build secret, never from the repo. Empty means the OpenStreetMap fallback.
        val cartoKey = (System.getenv("CARTO_KEY") ?: "").trim()
        buildConfigField("String", "CARTO_KEY", "\"$cartoKey\"")
        versionName = "0.0.1a2"
    }

    signingConfigs {
        getByName("debug") {
            storeFile = file("debug.p12")
            storeType = "pkcs12"
            storePassword = "android"
            keyAlias = "androiddebugkey"
            keyPassword = "android"
        }
    }

    buildFeatures {
        compose = true
        buildConfig = true
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
}

kotlin { jvmToolchain(17) }

dependencies {
    implementation(platform("androidx.compose:compose-bom:2024.12.01"))
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.foundation:foundation")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.compose.animation:animation")
    implementation("androidx.activity:activity-compose:1.9.3")
}
