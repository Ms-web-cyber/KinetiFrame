plugins {
    id("kinetiframe.jvm.library")
    id("org.jetbrains.kotlin.plugin.serialization")
}
dependencies {
    api(project(":core"))
    testImplementation(libs.kotlinx.serialization.json)
}
