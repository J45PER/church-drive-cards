plugins {
    id("com.android.library")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
}

// The Home Assistant connection every app shares: the websocket client, sign-in storage, the icon pack, the registry, sessions and the
// update check. No screens. The screens and design are in :core, which depends on this. Package names are unchanged (com.churchdrive.app.*),
// so moving code between :link and :core never changes an import. Its own version rule: docs/VERSIONING.md.
android {
    namespace = "com.churchdrive.link"
    compileSdk = 35

    defaultConfig {
        minSdk = 26
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions {
        jvmTarget = "17"
    }
    buildFeatures {
        compose = true
    }
}

dependencies {
    val composeBom = platform("androidx.compose:compose-bom:2024.10.01")
    api(composeBom)
    api("androidx.compose.runtime:runtime")
    implementation("androidx.compose.ui:ui-graphics")
    api("androidx.security:security-crypto:1.1.0-alpha06")
    api("com.squareup.okhttp3:okhttp:4.12.0")
    // The same libraries as :core, so both resolve to the same versions of everything they share.
    implementation("androidx.compose.foundation:foundation")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.activity:activity-compose:1.9.3")
    implementation("androidx.lifecycle:lifecycle-runtime-compose:2.8.7")
    implementation("com.google.android.play:app-update:2.1.0")
    api("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.9.0")
}
