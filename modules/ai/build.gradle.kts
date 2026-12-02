plugins {
    id("kinetiframe.jvm.library")
    id("org.jetbrains.kotlin.plugin.serialization")
}
dependencies {
    api(project(":director"))
    implementation(libs.kotlinx.coroutines.core)
    implementation(libs.kotlinx.serialization.json)
    testImplementation(libs.kotlinx.coroutines.test)
}
