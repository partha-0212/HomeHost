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

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    // Keep the normal product build voice-free. The isolated Moсhi Cuteness Lab
    // flavour carries optional pre-generated Kiki clips and local voice controls.
    flavorDimensions += "edition"
    productFlavors {
        create("standard") {
            dimension = "edition"
            buildConfigField("boolean", "MOCHI_CUTENESS_LAB", "false")
        }
        create("mochiLab") {
            dimension = "edition"
            applicationIdSuffix = ".mochilab"
            versionNameSuffix = "-mochi-lab"
            buildConfigField("boolean", "MOCHI_CUTENESS_LAB", "true")
        }
    }

    androidResources {
        noCompress += "ogg"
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
