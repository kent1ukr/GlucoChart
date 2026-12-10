plugins {
    alias(libs.plugins.android.library)
    alias(libs.plugins.kotlin.compose)
}

// Compose UI shared by the watch and phone apps. Only compose-ui and foundation: no Wear or
// phone Material, so each app passes its own theme's colours and text styles in.
android {
    namespace = "com.kent1ukr.glucochart.core.ui"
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
    api(project(":core:presentation"))
    implementation(platform(libs.compose.bom))
    api(libs.ui)
    implementation(libs.ui.graphics)
    implementation(libs.compose.foundation)
}
