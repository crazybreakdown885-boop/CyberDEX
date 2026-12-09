plugins {
    id("com.android.application")
}
dependencies {
    implementation("org.apache.commons:commons-compress:1.27.1")
    implementation("org.tukaani:xz:1.10")
    implementation("com.squareup.okhttp3:okhttp:4.12.0")
}
android {
    namespace = "com.cyberdex"
    compileSdk = 35
    defaultConfig {
        applicationId = "com.cyberdex"
        minSdk = 21
        targetSdk = 28
        versionCode = 15
        versionName = "0.3.0-linux-runtime"
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
}
