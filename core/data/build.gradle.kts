plugins {
    alias(libs.plugins.android.library)
    alias(libs.plugins.kotlin.ksp)
    alias(libs.plugins.jetbrains.kotlin.serialization)
    alias(libs.plugins.koin.compiler)
}

android {
    namespace = "com.kent1ukr.glucochart.core.data"
    compileSdk {
        version = release(37) { minorApiLevel = 1 }
    }

    defaultConfig {
        minSdk = 30
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
        buildConfigField("String", "BASE_URL", "\"https://api.libreview.io\"")
        // The LibreLinkUp app version this app reports; raise it when LibreLinkUp stops accepting it.
        buildConfigField("String", "LLU_VERSION", "\"4.16.0\"")
    }
    buildTypes {
        // The apps' demo build (README screenshots): the fake LibreLinkUp server in
        // tools/mock-server, reached through `adb reverse tcp:8080 tcp:8080`. Loopback, because
        // Android 17 keeps apps off local-network addresses such as the emulator's 10.0.2.2.
        create("demo") {
            initWith(getByName("debug"))
            buildConfigField("String", "BASE_URL", "\"http://127.0.0.1:8080\"")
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
    buildFeatures {
        buildConfig = true
    }
    sourceSets {
        // Migration tests read the exported schemas.
        getByName("androidTest").assets.directories.add("$projectDir/schemas")
    }
}

ksp {
    // Room writes the database schema here; keep it in git to be able to write migrations.
    arg("room.schemaLocation", "$projectDir/schemas")
}

dependencies {
    api(project(":core:domain"))
    // Apps see DAOs and Retrofit APIs through the DI graph.
    api(libs.room3.runtime)
    api(libs.retrofit)
    implementation(libs.retrofit.converter.kotlinx.serialization)
    implementation(libs.logging.interceptor)
    implementation(libs.kotlinx.serialization.json)
    implementation(libs.kotlinx.coroutines.android)
    implementation(libs.datastore.preferences)
    implementation(libs.tink.android)
    implementation(platform(libs.koin.bom))
    implementation(libs.koin.android)
    ksp(libs.room3.compiler)

    testImplementation(project(":core:testing"))
    testImplementation(libs.junit)
    testImplementation(libs.kotlinx.coroutines.test)
    testImplementation(libs.mockwebserver)
    androidTestImplementation(libs.androidx.test.runner)
    androidTestImplementation(libs.androidx.test.ext.junit)
    androidTestImplementation(libs.kotlinx.coroutines.test)
    androidTestImplementation(libs.room3.testing)
}
