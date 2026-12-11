plugins {
    alias(libs.plugins.android.library)
}

android {
    namespace = "com.github.oxeanbits.redukt"
    compileSdk = 36

    defaultConfig {
        minSdk = 26
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
}

dependencies {
    implementation(libs.kotlinx.coroutines.core)

    testImplementation(libs.junit)
}

tasks.withType<Test>().configureEach {
    testLogging {
        events("standardOut", "started", "passed", "skipped", "failed")
    }
}
