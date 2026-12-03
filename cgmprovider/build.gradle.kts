import java.util.Properties

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.kotlin.ksp)
    // Generates serializers for @Serializable classes (API DTOs, navigation routes).
    alias(libs.plugins.jetbrains.kotlin.serialization)
    alias(libs.plugins.koin.compiler)
}

val localProperties = Properties().apply {
    val file = rootProject.file("local.properties")
    if (file.isFile) file.inputStream().use { load(it) }
}

fun localProperty(key: String): String = localProperties.getProperty(key)?.trim().orEmpty()

/** Quotes a value as a Java string literal for buildConfigField. */
fun String.asJavaString(): String =
    "\"" + replace("\\", "\\\\").replace("\"", "\\\"") + "\""

android {
    namespace = "com.kent1ukr.cgmprovider"
    compileSdk {
        version = release(37)
    }

    defaultConfig {
        applicationId = "com.kent1ukr.cgmprovider"
        minSdk = 30
        targetSdk = 37
        versionCode = 1
        versionName = "1.0"
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
        buildConfigField("String", "BASE_URL", "\"https://api.libreview.io\"")
        buildConfigField("String", "BASE_URL_EU", "\"https://api-eu.libreview.io\"")
    }

    buildTypes {
        release {
            optimization {
                enable = false
            }
            // Release builds never carry credentials.
            buildConfigField("String", "DEBUG_EMAIL", "\"\"")
            buildConfigField("String", "DEBUG_PASSWORD", "\"\"")
        }
        debug {
            // Prefill values for the login screen, read from local.properties (not committed).
            // Missing keys fall back to empty strings.
            buildConfigField("String", "DEBUG_EMAIL", localProperty("debug.login.email").asJavaString())
            buildConfigField("String", "DEBUG_PASSWORD", localProperty("debug.login.password").asJavaString())
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    testOptions {
        // Android framework stubs return defaults instead of throwing in JVM unit tests.
        unitTests.isReturnDefaultValues = true
    }
    useLibrary("wear-sdk")
    buildFeatures {
        compose = true
        buildConfig = true // Enables the generation of the BuildConfig class
    }
}

ksp {
    // Room writes the database schema here; keep it in git to be able to write migrations.
    arg("room.schemaLocation", "$projectDir/schemas")
}

dependencies {
    implementation(platform(libs.compose.bom))
    implementation(libs.activity.compose)
    implementation(libs.compose.foundation)
    implementation(libs.compose.material3)
    implementation(libs.compose.ui.tooling)
    implementation(libs.core.splashscreen)
    implementation(libs.guava)
    implementation(libs.play.services.wearable)
    implementation(libs.protolayout)
    implementation(libs.protolayout.material3)
    implementation(libs.tiles)
    implementation(libs.tiles.tooling.preview)
    implementation(libs.ui)
    implementation(libs.ui.graphics)
    implementation(libs.ui.tooling.preview)
    implementation(libs.watchface.complications.data.source.ktx)
    implementation(libs.wear.tooling.preview)
    testImplementation(libs.junit)
    testImplementation(platform(libs.koin.bom))
    testImplementation(libs.koin.test.junit4)
    testImplementation(libs.kotlinx.coroutines.test)
    testImplementation(libs.mockwebserver)
    androidTestImplementation(platform(libs.compose.bom))
    androidTestImplementation(libs.ui.test.junit4)
    androidTestImplementation(libs.androidx.test.runner)
    androidTestImplementation(libs.androidx.test.ext.junit)
    androidTestImplementation(libs.kotlinx.coroutines.test)
    debugImplementation(libs.tiles.renderer)
    debugImplementation(libs.tiles.tooling)
    debugImplementation(libs.ui.test.manifest)
    debugImplementation(libs.ui.tooling)
    implementation(libs.retrofit)
    implementation(libs.retrofit.converter.kotlinx.serialization)
    implementation(libs.room3.runtime)
    implementation(libs.androidx.navigation3.ui)
    implementation(libs.androidx.navigation3.runtime)
    implementation(libs.androidx.lifecycle.viewmodel.navigation3)
    implementation(libs.wear.compose.navigation3)
    implementation(libs.kotlinx.serialization.json)
    implementation(platform(libs.koin.bom))
    implementation(libs.koin.android)
    implementation(libs.koin.compose.viewmodel)
    implementation(libs.datastore.preferences)
    implementation(libs.tink.android)
    implementation(libs.kotlinx.coroutines.android)
    implementation(libs.logging.interceptor)
    ksp(libs.room3.compiler)
}