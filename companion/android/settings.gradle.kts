pluginManagement {
    repositories {
        google()
        mavenCentral()
        gradlePluginPortal()
    }
}
dependencyResolutionManagement {
    repositoriesMode.set(RepositoriesMode.FAIL_ON_PROJECT_REPOS)
    repositories {
        google()
        mavenCentral()
    }
}
rootProject.name = "church-drive"
include(":link")
include(":core")
include(":cd-ui-kit")
include(":app")
include(":wear")
include(":todo")
include(":satellites")
include(":admin")
include(":reference")
include(":uikit")
