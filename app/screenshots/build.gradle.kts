import org.jetbrains.kotlin.gradle.dsl.JvmTarget

plugins {
    alias(libs.plugins.androidLibrary)
    alias(libs.plugins.kotlin.compose.compiler)
    alias(libs.plugins.composeScreenshot)
}

// Capturas dibujadas en la computadora (pruebas de captura de Compose Preview).
// Renderizan las escenas del registro compartido de :app:docs:showcase sin arrancar
// ningun emulador: segundos por corrida, y las imagenes salen como artefacto.
// El emulador sigue siendo obligatorio para la entrega final (abrir y ver que funciona).
android {
    namespace = "com.dot.gallery.screenshots"
    compileSdk = 37

    defaultConfig {
        minSdk = 29
    }

    buildFeatures {
        compose = true
    }

    // Sin esto el plugin no crea la tarea de capturas.
    experimentalProperties["android.experimental.enableScreenshotTest"] = true

    // El plugin de capturas exige los recursos de Android en las pruebas de unidad;
    // sin esto falla con "Android resources are excluded from unit tests".
    testOptions {
        unitTests.isIncludeAndroidResources = true
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
}

kotlin {
    compilerOptions {
        jvmTarget.set(JvmTarget.JVM_17)
    }
}

dependencies {
    // Las escenas ya traen datos falsos (fotos, fechas, albumes) y el tema de la app.
    screenshotTestImplementation(project(":app:docs:showcase"))
    screenshotTestImplementation(libs.compose.ui.tooling.preview)
    screenshotTestImplementation("com.android.tools.compose:compose-preview-renderer:0.0.1-alpha16")
}
