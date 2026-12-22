plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
    id("org.jetbrains.kotlin.plugin.serialization")
}

android {
    namespace = "com.leantrack"
    compileSdk = 35

    defaultConfig {
        applicationId = "com.leantrack"
        minSdk = 26
        targetSdk = 35
        versionCode = 5
        // Map tile key comes from the CARTO_KEY build secret, never from the repo. Empty means the OpenStreetMap fallback.
        val cartoKey = (System.getenv("CARTO_KEY") ?: "").trim()
        buildConfigField("String", "CARTO_KEY", "\"$cartoKey\"")
        // Supabase Crew Up multiplayer secrets (publishable/anon client key only). Empty disables online Crew gracefully.
        val supabaseUrl = (System.getenv("SUPABASE_URL") ?: "").trim()
        val supabaseKey = (System.getenv("SUPABASE_KEY") ?: "").trim()
        buildConfigField("String", "SUPABASE_URL", "\"$supabaseUrl\"")
        buildConfigField("String", "SUPABASE_KEY", "\"$supabaseKey\"")
        versionName = "0.0.2"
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

// Keep transitive AndroidX/Kermit versions compatible with AGP 8.7.3 and
// compileSdk 35. Newer releases currently require AGP 8.9+/9.1+ and API 36/37.
configurations.configureEach {
    resolutionStrategy.force(
        "androidx.browser:browser:1.8.0",
        "androidx.lifecycle:lifecycle-runtime-compose:2.8.7",
        "androidx.lifecycle:lifecycle-runtime-compose-android:2.8.7",
        "co.touchlab:kermit-android:2.0.5",
        "co.touchlab:kermit-core-android:2.0.5"
    )
}

dependencies {
    implementation(platform("androidx.compose:compose-bom:2024.12.01"))
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.foundation:foundation")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.compose.animation:animation")
    implementation("androidx.activity:activity-compose:1.9.3")

    // Supabase Kotlin SDK (Crew Up multiplayer: anonymous auth + realtime broadcast & presence)
    implementation(platform("io.github.jan-tennert.supabase:bom:3.9.0"))
    implementation("io.github.jan-tennert.supabase:auth-kt")
    implementation("io.github.jan-tennert.supabase:realtime-kt")
    implementation("io.ktor:ktor-client-okhttp:3.0.3")
    implementation("org.jetbrains.kotlinx:kotlinx-serialization-json:1.7.3")
}
