plugins {
    id("com.android.application")
}
android {
    namespace = "com.cyberdex"
    compileSdk = 35
    defaultConfig {
        applicationId = "com.cyberdex"
        minSdk = 21
        targetSdk = 28
        versionCode = 13
        versionName = "1.0.0-rebuild"
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
}
