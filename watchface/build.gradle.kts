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
        versionName = "1.0"
    }

    // A Watch Face Format face has no code, so there is nothing to optimize or compile.
    enableKotlin = false
}