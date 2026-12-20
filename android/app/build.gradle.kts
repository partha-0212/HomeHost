plugins {
    id("com.android.application")
}

android {
    namespace = "com.homehost.redmipad"
    compileSdk = 35

    defaultConfig {
        applicationId = "com.homehost.redmipad"
        minSdk = 26
        targetSdk = 34
        versionCode = 3
        versionName = "1.2.0"
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    buildFeatures {
        buildConfig = false
    }
}

dependencies {
    implementation(project(":device-status"))
    implementation(project(":nerds-only-access"))
    implementation(project(":nerds-only-jarvis"))
    implementation(project(":nerds-only-mochi"))
    implementation("androidx.core:core:1.15.0")
    testImplementation("junit:junit:4.13.2")

    implementation(platform("com.google.firebase:firebase-bom:35.3.0"))
    implementation("com.google.firebase:firebase-auth")
    implementation("com.google.firebase:firebase-database")

    implementation("io.github.webrtc-sdk:android:150.7871.10")
}
