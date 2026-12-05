plugins {
    // Descarga el JDK 21 si el PC no lo tiene (Android Studio Quail trae JDK 25, que Gradle 8.14 no soporta)
    id("org.gradle.toolchains.foojay-resolver-convention") version "1.0.0"
}
rootProject.name = "solitrack-backend"
