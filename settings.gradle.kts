pluginManagement {
    repositories {
        google()
        mavenCentral()
        gradlePluginPortal()
    }
}
dependencyResolutionManagement {
    @Suppress("UnstableApiUsage")
    repositories {
        google()
        mavenCentral()
    }
}
rootProject.name = "DLNA-Android"
include(":app")
include(":core:player")
include(":core:lyrics")
include(":feature:renderer")
include(":tests:core:lyrics")
include(":tests:core:player")
