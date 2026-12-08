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
        versionCode = 6
        versionName = "0.6.0-fullscreen-usb"
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions { jvmTarget = "17" }
}
