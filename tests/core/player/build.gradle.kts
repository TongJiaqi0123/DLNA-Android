plugins {
    id("org.jetbrains.kotlin.jvm")
}

kotlin {
    jvmToolchain(17)
}

dependencies {
    testImplementation(project(":core:player"))
    testImplementation("junit:junit:4.13.2")
}
