import java.util.Properties

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.android)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.ksp)            // Necesario para que Room genere su código
    alias(libs.plugins.kover)          // Mide la cobertura de las pruebas unitarias
}

// Datos de la firma del APK. Se leen de keystore.properties (en la raíz del proyecto),
// que NO se sube a GitHub porque contiene las contraseñas. Ver keystore.properties.example
val firmaProps = Properties().apply {
    val archivo = rootProject.file("keystore.properties")
    if (archivo.exists()) archivo.inputStream().use { load(it) }
}

android {
    namespace = "com.example.solitrack"
    compileSdk = 36

    defaultConfig {
        applicationId = "com.example.solitrack"
        minSdk = 24
        targetSdk = 36
        versionCode = 1
        versionName = "1.0"

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }

    // Firma digital del APK release con nuestro archivo .jks
    signingConfigs {
        create("release") {
            if (!firmaProps.isEmpty) {
                storeFile = rootProject.file(firmaProps.getProperty("storeFile"))
                storePassword = firmaProps.getProperty("storePassword")
                keyAlias = firmaProps.getProperty("keyAlias")
                keyPassword = firmaProps.getProperty("keyPassword")
            }
        }
    }

    buildTypes {
        release {
            // Solo se firma si existe keystore.properties (así el proyecto compila igual sin él)
            if (!firmaProps.isEmpty) {
                signingConfig = signingConfigs.getByName("release")
            }
            isMinifyEnabled = false
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_11
        targetCompatibility = JavaVersion.VERSION_11
    }
    kotlinOptions {
        jvmTarget = "11"
    }
    buildFeatures {
        compose = true
    }
    // Los tests unitarios corren sobre la plataforma JUnit 5 (necesaria para Kotest)
    testOptions {
        unitTests.all {
            it.useJUnitPlatform()
        }
    }
}

dependencies {

    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(libs.androidx.activity.compose)
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.ui)
    implementation(libs.androidx.ui.graphics)
    implementation(libs.androidx.ui.tooling.preview)
    implementation(libs.androidx.material3)

    // Íconos extendidos (Error, PhotoCamera, Category, etc.)
    implementation(libs.androidx.material.icons.extended)

    // Navegación entre pantallas
    implementation(libs.androidx.navigation.compose)

    // ViewModel para Compose (viewModel(), viewModelFactory)
    implementation(libs.androidx.lifecycle.viewmodel.compose)

    // Room: persistencia local
    implementation(libs.androidx.room.runtime)
    implementation(libs.androidx.room.ktx)
    ksp(libs.androidx.room.compiler)

    // Coil: mostrar la foto de evidencia desde su Uri
    implementation(libs.coil.compose)

    // Retrofit + Gson: consumir la API REST del catálogo de servicios
    implementation(libs.retrofit)
    implementation(libs.retrofit.converter.gson)

    // Corrutinas para las llamadas a la API en segundo plano
    implementation(libs.kotlinx.coroutines.android)
    implementation("androidx.compose.material:material-icons-extended")
    implementation("androidx.lifecycle:lifecycle-viewmodel-ktx:2.9.4")




    // ---------- Testing unitario (Guía 15) ----------
    testImplementation(libs.junit)                    // JUnit 4 (tests existentes)
    testImplementation(libs.junit.jupiter)            // JUnit 5
    testRuntimeOnly(libs.junit.vintage.engine)        // Ejecuta los tests JUnit 4 sobre JUnit 5
    testImplementation(libs.kotest.runner.junit5)     // Kotest: estilo StringSpec
    testImplementation(libs.kotest.assertions.core)   // shouldBe, shouldContain, ...
    testImplementation(libs.mockk)                    // Objetos simulados (mocks)
    testImplementation(libs.kotlinx.coroutines.test)  // Probar corrutinas y viewModelScope

    // ---------- Testing de UI en el emulador ----------
    androidTestImplementation(libs.androidx.junit)
    androidTestImplementation(libs.androidx.espresso.core)
    androidTestImplementation(platform(libs.androidx.compose.bom))
    androidTestImplementation(libs.androidx.ui.test.junit4)
    debugImplementation(libs.androidx.ui.tooling)
    debugImplementation(libs.androidx.ui.test.manifest)
}

// Cobertura: se mide solo la lógica (ViewModel, Repository, modelos).
// Se excluye lo que no se prueba con tests unitarios: pantallas Compose,
// tema visual, navegación, código generado por Room y las clases que solo
// llaman a Android (cámara, notificaciones, WhatsApp, armado de BD y Retrofit).
kover {
    reports {
        filters {
            excludes {
                annotatedBy("androidx.compose.runtime.Composable")
                packages(
                    "com.example.solitrack.ui.theme",
                    "com.example.solitrack.ui.navigation"
                )
                classes(
                    "*_Impl", "*_Impl\$*",          // código generado por Room
                    "*.BuildConfig",
                    "*ComposableSingletons*",
                    "*.MainActivity",
                    "*.SoliTrackApp",
                    "*.AppDatabase", "*.AppDatabase\$*",
                    "*.RetrofitInstance",
                    "*.IndicadoresInstance",
                    "*.BackendInstance",
                    "*.CamaraUtils",
                    "*.CompartirUtils",
                    "*.NotificacionUtils"
                )
            }
        }
    }
}
