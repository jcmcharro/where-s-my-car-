plugins {
    id("com.android.application") version "9.5.2" apply false
    // AGP 9 trae Kotlin integrado: el plugin org.jetbrains.kotlin.android ya NO se aplica
    // (KGP lo gestiona AGP; KSP 2.3.x va desacoplado de la versión de Kotlin).
    id("com.google.devtools.ksp") version "2.3.14" apply false
}
