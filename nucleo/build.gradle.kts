import org.jetbrains.kotlin.gradle.dsl.JvmTarget

// Kotlin puro: este módulo no puede depender de Android.
plugins {
    alias(libs.plugins.kotlin.jvm)
    alias(libs.plugins.kotlin.serialization)
}

java {
    sourceCompatibility = JavaVersion.VERSION_17
    targetCompatibility = JavaVersion.VERSION_17
}

kotlin {
    compilerOptions { jvmTarget = JvmTarget.JVM_17 }
}

dependencies {
    implementation(libs.serialization.json)
    testImplementation(libs.junit)
}

// Las pruebas también validan el catálogo y el ejemplo reales del repositorio.
val catalogoReal = rootProject.layout.projectDirectory.file("catalogo.json")
val ejemplo = rootProject.layout.projectDirectory.file("ejemplos/carga-inicial.json")
tasks.test {
    inputs.files(catalogoReal, ejemplo).withPathSensitivity(PathSensitivity.NONE)
    systemProperty("catalogo", catalogoReal.asFile.path)
    systemProperty("ejemplo", ejemplo.asFile.path)
}
