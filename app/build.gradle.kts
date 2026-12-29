plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
}
android {
    namespace = "com.milliongoods.overlay"
    compileSdk = 35
    defaultConfig {
        applicationId = "com.milliongoods.overlay"
        minSdk = 26
        targetSdk = 35
        versionCode = 7
        versionName = "2.3-smart-sidebar"
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions { jvmTarget = "17" }
}