import java.util.Properties

plugins {
    id("com.android.library")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
    `maven-publish`
}

// Church Drive UI kit: the pure presence logic, the bar slider, the presence bar and the design tokens they use, shared by the Church Drive
// Android app and the Entrance wall panel (github.com/J45PER/PanelElevateForClive). See README.md. No Material 3, no org.json, no Home
// Assistant types: each host maps its own colours in (CdTheme) and does its own JSON parsing.
// Versioned on its own (version.properties), not with the house version: tag `cd-ui-kit-v<version>` publishes it (.github/workflows/cd-ui-kit-publish.yml).
val kitVersion = Properties().apply { file("version.properties").inputStream().use { load(it) } }.getProperty("version")

android {
    namespace = "com.churchdrive.uikit"
    compileSdk = 35

    defaultConfig {
        minSdk = 24 // the panel's minSdk; the phone app's is 26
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
    implementation(composeBom)
    // Only foundation (gestures, layout, BasicText) and ui: never Material.
    api("androidx.compose.runtime:runtime")
    api("androidx.compose.ui:ui")
    api("androidx.compose.foundation:foundation")

    testImplementation("junit:junit:4.13.2")
}

afterEvaluate {
    publishing {
        publications {
            create<MavenPublication>("release") {
                from(components["release"])
                groupId = "com.churchdrive"
                artifactId = "cd-ui-kit"
                version = kitVersion
            }
        }
        repositories {
            maven {
                name = "GitHubPackages"
                url = uri("https://maven.pkg.github.com/J45PER/church-drive-cards")
                credentials {
                    username = System.getenv("GITHUB_ACTOR")
                    password = System.getenv("GITHUB_TOKEN")
                }
            }
        }
    }
}
