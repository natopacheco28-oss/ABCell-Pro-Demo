plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
    id("com.chaquo.python")
}

// ---------------------------------------------------------------------------
// Núcleo Python: el código de negocio es el mismo del proyecto (config/,
// core/, database/, services/, integrations/whatsapp_center.py). Se copia
// tal cual a assets/python para Chaquopy: una sola fuente de verdad.
// ---------------------------------------------------------------------------
// Se calcula desde la propia ubicación del módulo (android/app -> ../.. =
// raíz del repo) y NO desde rootProject: con configuración paralela de
// Gradle, un subproyecto no puede acceder al estado del proyecto raíz
// desde su hilo de configuración ("state lock").
// En Kotlin, File.parent devuelve String; para seguir subiendo en el
// sistema de archivos se usa parentFile (File -> File).
val repoRoot = project.projectDir.parentFile.parentFile
val pythonAssetsDir = layout.buildDirectory.dir("generated/python-assets/python")

tasks.register<Copy>("copyPythonAssets") {
    // Se copia desde la raíz del repo con `include` para PRESERVAR la
    // estructura de paquetes (config/, core/, database/, ...). Si se usara
    // `from(carpeta)` por cada módulo, Gradle aplanaría los contenidos y
    // colidirían los __init__.py de cada paquete en la misma ruta.
    from(repoRoot) {
        include("config/**")
        include("core/**")
        include("database/**")
        include("services/**")
        include("integrations/whatsapp_center.py")
        include("integrations/__init__.py")
    }
    // Facade y trial de Android (módulos de nivel superior).
    from("$projectDir/../python_src")

    into(pythonAssetsDir)
    exclude("**/__pycache__/**")
    exclude("**/*.pyc")
}

android {
    namespace = "com.abccell.pro.demo"
    compileSdk = 34

    defaultConfig {
        applicationId = "com.abccell.pro.demo"
        minSdk = 24
        targetSdk = 34
        versionCode = 1
        versionName = "7.0-demo"

        // Python es un componente nativo: Chaquopy exige indicar qué ABIs
        // incluir. Con esto cubrimos dispositivos actuales y emuladores.
        ndk {
            abiFilters += listOf("arm64-v8a", "x86_64")
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = false
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro",
            )
        }
    }

    buildFeatures {
        compose = true
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    kotlinOptions {
        jvmTarget = "17"
    }

    // Las assets de Python se generan en build/ y se incluyen en el APK.
    // Se registra la carpeta PADRE: AGP mete el contenido de un srcDir en
    // la raíz de assets/, así el subdirectorio `python/` del copiado queda
    // exactamente en assets/python/ — la ruta donde Chaquopy busca los
    // módulos Python a runtime.
    sourceSets["main"].assets.srcDir(layout.buildDirectory.dir("generated/python-assets"))

    packaging {
        resources {
            excludes += "/META-INF/{AL2.0,LGPL2.1}"
        }
    }
}

chaquopy {
    defaultConfig {
        version = "3.11"
        // Sin paquetes de pip: el núcleo solo usa stdlib.
        // Si no se define buildPython, Chaquopy lo detecta del sistema
        // (en Windows intenta: py -3.11, py -3, python). Para forzar una
        // ruta concreta: ./gradlew assembleDebug -PchaquoBuildPython="C:/ruta/python.exe"
        providers.gradleProperty("chaquoBuildPython").orNull?.let { buildPython(it) }
    }
}

tasks.named("preBuild") {
    dependsOn("copyPythonAssets")
}

dependencies {
    val composeBom = platform("androidx.compose:compose-bom:2024.09.02")
    implementation(composeBom)

    implementation("androidx.core:core-ktx:1.13.1")
    implementation("androidx.activity:activity-compose:1.9.2")
    implementation("androidx.lifecycle:lifecycle-runtime-ktx:2.8.5")

    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.ui:ui-graphics")
    implementation("androidx.compose.ui:ui-tooling-preview")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.compose.material:material-icons-extended")
    implementation("androidx.navigation:navigation-compose:2.8.1")

    debugImplementation("androidx.compose.ui:ui-tooling")
}
