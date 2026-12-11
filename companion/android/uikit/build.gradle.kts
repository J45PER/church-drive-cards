plugins {
    id("com.android.library")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
    id("maven-publish")
}

// The Church Drive UI kit: the bars and presence logic every Church Drive screen shares, with no Material, no Home Assistant types and no JSON, so a
// second app (the Entrance wall panel) can use the very same code. Colours and sizes are passed in; each app maps its own theme onto them.
android {
    namespace = "com.churchdrive.uikit"
    compileSdk = 35

    defaultConfig {
        minSdk = 24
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
    testImplementation("junit:junit:4.13.2")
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
