plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.google.services)
    alias(libs.plugins.ksp)
}

// Modo demostración: datos ficticios SOLO si se pide al compilar (debug), por ejemplo
//   ./gradlew :app:assembleDebug -PcafeSmartDemo=true
// Sin la propiedad (o en release) la app nunca crea datos de ejemplo. Ver README, "Modo demostración".
val cafeSmartDemo = (findProperty("cafeSmartDemo") as String?)?.trim().equals("true", ignoreCase = true)

// Cobertura de pruebas (variante debug), solo si se pide: -Pcobertura=unitarias | instrumentadas | true (las dos).
// La de instrumentadas instrumenta el APK, así que `unitarias` permite medir sin alterar lo que arma assembleDebug.
val cafeSmartCoberturaModo = (findProperty("cobertura") as String?)?.trim()?.lowercase()
require(cafeSmartCoberturaModo == null || cafeSmartCoberturaModo in listOf("true", "false", "unitarias", "instrumentadas")) {
    "Valor no válido para -Pcobertura: '$cafeSmartCoberturaModo'. Usa unitarias, instrumentadas, true o false."
}
val cafeSmartCoberturaUnitarias = cafeSmartCoberturaModo == "true" || cafeSmartCoberturaModo == "unitarias"
val cafeSmartCoberturaInstrumentadas = cafeSmartCoberturaModo == "true" || cafeSmartCoberturaModo == "instrumentadas"

android {
    namespace = "com.cafesmart.app"
    compileSdk {
        version = release(37)
    }

    defaultConfig {
        applicationId = "com.cafesmart.app"
        minSdk = 24
        targetSdk = 37
        versionCode = 1
        versionName = "1.0"

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }

    buildTypes {
        debug {
            buildConfigField("boolean", "DATOS_DEMO", cafeSmartDemo.toString())
            // Cobertura JaCoCo (de AGP): apagada por defecto para no instrumentar el APK ni frenar las
            // pruebas del día a día. Ver README, "Cobertura de las pruebas".
            enableUnitTestCoverage = cafeSmartCoberturaUnitarias
            enableAndroidTestCoverage = cafeSmartCoberturaInstrumentadas
        }
        release {
            // En release el modo demostración no existe, aunque se pase la propiedad.
            buildConfigField("boolean", "DATOS_DEMO", "false")
            optimization {
                enable = false
            }
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_11
        targetCompatibility = JavaVersion.VERSION_11
    }
    buildFeatures {
        compose = true
        buildConfig = true
    }
}

dependencies {
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.compose.material3)
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.graphics)
    implementation(libs.androidx.compose.ui.tooling.preview)
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.androidx.navigation.compose)
    implementation(platform(libs.firebase.bom))
    implementation(libs.firebase.analytics)
    implementation(libs.firebase.auth)
    // Iniciar sesión con Google: Credential Manager + el token de Google que valida Firebase Auth.
    implementation(libs.androidx.credentials)
    implementation(libs.androidx.credentials.play.services.auth)
    implementation(libs.googleid)
    // Room: base de datos local (Negocio, Productor, Compra, Lote y Sublote).
    implementation(libs.androidx.room.runtime)
    implementation(libs.androidx.room.ktx)
    ksp(libs.androidx.room.compiler)
    testImplementation(libs.junit)
    testImplementation(libs.kotlinx.coroutines.test)
    androidTestImplementation(platform(libs.androidx.compose.bom))
    androidTestImplementation(libs.androidx.compose.ui.test.junit4)
    androidTestImplementation(libs.androidx.espresso.core)
    androidTestImplementation(libs.androidx.junit)
    debugImplementation(libs.androidx.compose.ui.test.manifest)
    debugImplementation(libs.androidx.compose.ui.tooling)
}