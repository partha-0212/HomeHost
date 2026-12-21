plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("com.facebook.react")
}

react {
    // Bundle JS into the debug APK so the preview opens without Metro.
    debuggableVariants = emptyList()
    autolinkLibrariesWithApp()
}

android {
    namespace = "com.homehost.redmipad"
    compileSdk = 36
    buildToolsVersion = "36.0.0"
    ndkVersion = "28.2.13676358"

    defaultConfig {
        applicationId = "com.homehost.redmipad"
        minSdk = 26
        targetSdk = 34
        versionCode = 3
        versionName = "1.2.0"
    }

    // Ogg/Opus voice clips must remain directly accessible to MediaPlayer.
    androidResources {
        noCompress += "ogg"
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    buildFeatures {
        buildConfig = true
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

    // React Native is mounted only by LittleWorldActivity; native arcade/game screens stay Java.
    implementation("com.facebook.react:react-android")
    implementation("com.facebook.react:hermes-android")
}
