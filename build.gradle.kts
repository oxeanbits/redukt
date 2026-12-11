plugins {
    alias(libs.plugins.android.library) apply false
    alias(libs.plugins.kotlin.android) apply false
}

allprojects {
    group = "com.github.oxeanbits.redukt"
    version = "0.1.4"
}
