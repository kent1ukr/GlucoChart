import java.util.Properties

plugins {
    alias(libs.plugins.android.application)
}

android {
    namespace = "com.kent1ukr.glucochart.watchface"
    compileSdk {
        version = release(37) { minorApiLevel = 1 }
    }

    defaultConfig {
        applicationId = "com.kent1ukr.glucochart.watchface"
        minSdk = 36
        targetSdk = 37
        versionCode = 1
        versionName = "1.0.0"
    }

    // Signed with the same release key as the apps (keystore.properties, see wear/build.gradle.kts).
    // Without it, release builds are unsigned.
    val keystoreProperties = rootProject.file("keystore.properties").takeIf { it.exists() }
        ?.let { file -> Properties().apply { file.inputStream().use(::load) } }
    signingConfigs {
        if (keystoreProperties != null) {
            create("release") {
                storeFile = file(keystoreProperties.getProperty("storeFile"))
                storePassword = keystoreProperties.getProperty("storePassword")
                keyAlias = keystoreProperties.getProperty("keyAlias")
                keyPassword = keystoreProperties.getProperty("keyPassword")
            }
        }
    }

    buildTypes {
        release {
            // R8 drops the generated R class: a Watch Face Format bundle may not contain any dex.
            optimization {
                enable = true
            }
            if (keystoreProperties != null) {
                signingConfig = signingConfigs.getByName("release")
            }
        }
    }

    // A Watch Face Format face has no code, so there is nothing to optimize or compile.
    enableKotlin = false
}