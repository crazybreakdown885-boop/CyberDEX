plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
}
android {
    namespace = "com.cyberdex"
    compileSdk = 35
    defaultConfig {
        applicationId = "com.cyberdex"
        minSdk = 21
        targetSdk = 28
        versionCode = 11
        versionName = "0.9.2-surface-lifecycle"
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions { jvmTarget = "17" }
}
