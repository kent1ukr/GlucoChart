import java.util.Properties

plugins {
    alias(libs.plugins.android.library)
    alias(libs.plugins.koin.compiler)
}

val localProperties = Properties().apply {
    val file = rootProject.file("local.properties")
    if (file.isFile) file.inputStream().use { load(it) }
}

fun localProperty(key: String): String = localProperties.getProperty(key)?.trim().orEmpty()

fun String.asJavaString(): String =
    "\"" + replace("\\", "\\\\").replace("\"", "\\\"") + "\""

android {
    namespace = "com.kent1ukr.glucochart.core.presentation"
    compileSdk {
        version = release(37) { minorApiLevel = 1 }
    }

    defaultConfig {
        minSdk = 30
    }
    buildTypes {
        release {
            // Release builds never carry credentials.
            buildConfigField("String", "DEBUG_EMAIL", "\"\"")
            buildConfigField("String", "DEBUG_PASSWORD", "\"\"")
        }
        debug {
            // From local.properties so the credentials never end up in git.
            buildConfigField("String", "DEBUG_EMAIL", localProperty("debug.login.email").asJavaString())
            buildConfigField("String", "DEBUG_PASSWORD", localProperty("debug.login.password").asJavaString())
        }
        create("demo") {
            // Signs in to the fake server only: never prefill the real credentials.
            initWith(getByName("debug"))
            buildConfigField("String", "DEBUG_EMAIL", "\"demo@example.com\"")
            buildConfigField("String", "DEBUG_PASSWORD", "\"demo\"")
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    testOptions {
        unitTests.isReturnDefaultValues = true
    }
    buildFeatures {
        buildConfig = true
    }
}

dependencies {
    api(project(":core:data"))
    api(libs.androidx.lifecycle.viewmodel)
    implementation(libs.kotlinx.coroutines.android)
    implementation(platform(libs.koin.bom))
    implementation(libs.koin.android)

    testImplementation(project(":core:testing"))
    testImplementation(libs.junit)
    testImplementation(libs.kotlinx.coroutines.test)
}
