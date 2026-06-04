pluginManagement {
    repositories {
        google()
        mavenCentral()
        gradlePluginPortal()
    }
}
dependencyResolutionManagement {
    @Suppress("UnstableApiUsage")
    repositoriesMode.set(RepositoriesMode.FAIL_ON_PROJECT_REPOS)
    repositories {
        google()
        mavenCentral()
        // Cling 库（4thline Maven）
        maven {
            url = uri("http://4thline.org/m2")
            isAllowInsecureProtocol = true
        }
    }
}
rootProject.name = "DLNA-Android"
include(":app")
include(":core:player")
include(":core:lyrics")
include(":core:dlna")
include(":core:dmr")
include(":feature:renderer")
include(":tests:core:lyrics")
include(":tests:core:player")
