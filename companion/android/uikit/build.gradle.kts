plugins {
    id("com.android.library")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
    id("maven-publish")
}

// The Church Drive UI kit: VERBATIM copies of the real app files (same packages, same code) the Entrance wall panel needs so its bars, pills and theme are
// exactly the app's: BarSlider, Presence (and its pill), Pending, HaApi, Theme, StateColors, UiKit and the Home Assistant models they use. The originals in
// :core and :app are untouched. Never edit these copies to change the design: change the original, then re-copy (see README.md).
android {
    namespace = "com.churchdrive.uikit"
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
    publishing {
        singleVariant("release") { withSourcesJar() }
    }
}

dependencies {
    val composeBom = platform("androidx.compose:compose-bom:2024.10.01")
    api(composeBom)
    api("androidx.compose.runtime:runtime")
    api("androidx.compose.foundation:foundation")
    api("androidx.compose.material3:material3")
    implementation("androidx.lifecycle:lifecycle-runtime-compose:2.8.7")
    api("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.9.0")
    testImplementation("junit:junit:4.13.2")
    testImplementation("org.json:json:20240303")
}

// Published as com.churchdrive:uikit:<version> (JitPack builds it from a git tag; a repository can also be added here later).
afterEvaluate {
    publishing {
        publications {
            create<MavenPublication>("release") {
                from(components["release"])
                groupId = "com.churchdrive"
                artifactId = "uikit"
                version = (project.findProperty("uikitVersion") as String?) ?: "0.1.0"
            }
        }
    }
}
