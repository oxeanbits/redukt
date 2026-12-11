plugins {
    alias(libs.plugins.android.library) apply false
    alias(libs.plugins.android.kotlin.multiplatform.library) apply false
    alias(libs.plugins.kotlin.multiplatform) apply false
    alias(libs.plugins.kotlin.jvm) apply false
    alias(libs.plugins.ksp) apply false
}

allprojects {
    group = "com.github.oxeanbits.redukt"
    version = "0.1.4"
}

val jitpack = System.getenv("JITPACK") == "true"

allprojects {
    group = if (jitpack) "${System.getenv("GROUP")}.${System.getenv("ARTIFACT")}" else "com.github.oxeanbits.redukt"
    version = if (jitpack) System.getenv("VERSION") else "0.2.0"
}
