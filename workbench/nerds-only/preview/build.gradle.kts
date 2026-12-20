plugins {
    id("com.android.application")
}

android {
    namespace = "com.homehost.nerdsonly.preview"
    compileSdk = 35

    defaultConfig {
        applicationId = "com.homehost.nerdsonly.preview"
        minSdk = 26
        targetSdk = 34
        versionCode = 1
        versionName = "0.1.0"
    }

    buildFeatures {
        buildConfig = false
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
}

dependencies {
    implementation(project(":device-status"))
    implementation(project(":feature"))
    implementation(project(":cute-theme"))
    implementation(project(":jarvis-theme"))
}
