// Fakes shared by the unit tests of every module (test-only dependency).
plugins {
    alias(libs.plugins.android.library)
}

android {
    namespace = "com.kent1ukr.glucochart.core.testing"
    compileSdk {
        version = release(37) { minorApiLevel = 1 }
    }
    defaultConfig {
        minSdk = 30
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
}

dependencies {
    api(project(":core:data"))
    implementation(libs.kotlinx.coroutines.core)
}
