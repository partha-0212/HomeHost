plugins {
    id("com.android.application")
}

android {
    namespace = "com.homehost.nerdsonly.plugin"
    compileSdk = 35

    defaultConfig {
        applicationId = "com.homehost.nerdsonly.plugin"
        minSdk = 26
        targetSdk = 35
        versionCode = 1
        versionName = "1.0.0"
    }

    buildFeatures {
        buildConfig = false
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    testOptions {
        unitTests.isReturnDefaultValues = true
    }
}

dependencies {
    implementation(project(":device-status"))
    implementation(project(":feature"))
    implementation(project(":cute-theme"))
    implementation(project(":jarvis-theme"))
    testImplementation("junit:junit:4.13.2")
}
