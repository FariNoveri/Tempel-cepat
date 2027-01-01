plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
}

android {
    namespace = "id.tempelcepat"
    compileSdk = 34

    defaultConfig {
        applicationId = "id.tempelcepat"
        minSdk = 29
        targetSdk = 34
        versionCode = System.getenv("VERSION_CODE")?.toInt() ?: 1
        versionName = "1.$versionCode"
    }
    // Kunci tetap, supaya update bisa menimpa versi lama.
    signingConfigs {
        getByName("debug") {
            System.getenv("KEYSTORE_FILE")?.let {
                storeFile = file(it)
                storePassword = System.getenv("KEYSTORE_PASS")
                keyAlias = "tempel"
                keyPassword = System.getenv("KEYSTORE_PASS")
            }
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions { jvmTarget = "17" }
}

dependencies {
    implementation("androidx.core:core-ktx:1.13.1")
    implementation("androidx.activity:activity-ktx:1.9.1")
}
