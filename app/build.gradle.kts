plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.kotlin.serialization)
    alias(libs.plugins.ksp)
    alias(libs.plugins.room)
}

// Los esquemas se guardan en el repositorio: hacen falta para migrar los datos en versiones futuras.
room {
    schemaDirectory("$projectDir/schemas")
}

// El workflow de versión entrega estos datos. Al compilar a mano valen los de aquí.
val codigo = providers.gradleProperty("versionCode").map { it.toInt() }.orElse(5)
val nombreVersion = providers.gradleProperty("versionName").orElse("0.5.0")

// De este repositorio se baja el catálogo. GitHub Actions define la variable, así un fork usa el suyo.
val repositorio = providers.environmentVariable("GITHUB_REPOSITORY").orElse("Fmondaca1991/maestia-app")

android {
    namespace = "cl.maestria.app"
    compileSdk {
        version = release(37) { minorApiLevel = 2 }
    }

    defaultConfig {
        applicationId = "cl.maestria.app"
        minSdk = 26
        targetSdk = 37
        versionCode = codigo.get()
        versionName = nombreVersion.get()
        buildConfigField("String", "DIRECCION_CATALOGO", "\"https://raw.githubusercontent.com/${repositorio.get()}/main/catalogo.json\"")
    }

    buildTypes {
        debug {
            // Permite tenerla instalada junto a la versión firmada.
            applicationIdSuffix = ".debug"
            versionNameSuffix = "-debug"
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    buildFeatures {
        compose = true
        buildConfig = true
    }

    lint {
        warningsAsErrors = true
        // Avisos que dependen de la fecha y no del código: harían fallar un pull request sin cambios.
        disable += setOf("GradleDependency", "NewerVersionAvailable", "AndroidGradlePluginVersion", "OldTargetApi")
    }

    testOptions { unitTests.isIncludeAndroidResources = true }
}

// La APK lleva una copia de catalogo.json, que vive solo en la raíz del repositorio.
abstract class CopiarCatalogo : DefaultTask() {
    @get:InputFile
    @get:PathSensitive(PathSensitivity.NONE)
    abstract val origen: RegularFileProperty

    @get:OutputDirectory
    abstract val destino: DirectoryProperty

    @TaskAction
    fun copiar() {
        origen.get().asFile.copyTo(destino.file("catalogo.json").get().asFile, overwrite = true)
    }
}

val copiarCatalogo = tasks.register<CopiarCatalogo>("copiarCatalogo") {
    origen = rootProject.layout.projectDirectory.file("catalogo.json")
}

androidComponents {
    onVariants { variante ->
        variante.sources.assets?.addGeneratedSourceDirectory(copiarCatalogo, CopiarCatalogo::destino)
    }
}

dependencies {
    implementation(project(":nucleo"))
    implementation(platform(libs.compose.bom))
    implementation(libs.compose.material3)
    implementation(libs.activity.compose)
    implementation(libs.lifecycle.runtime.compose)
    implementation(libs.lifecycle.viewmodel.compose)
    implementation(libs.navigation.compose)
    implementation(libs.serialization.json)
    implementation(libs.room.runtime)
    implementation(libs.room.ktx)
    implementation(libs.glance.appwidget)
    implementation(libs.glance.material3)
    // Glance la usa para actualizar los widgets, pero pide una versión antigua.
    implementation(libs.work.runtime)
    ksp(libs.room.compiler)

    testImplementation(platform(libs.compose.bom))
    testImplementation(libs.compose.ui.test.junit4)
    testImplementation(libs.junit)
    testImplementation(libs.robolectric)
    testImplementation(libs.work.testing)
}
